package com.minab.smartpdf.ai

import com.minab.smartpdf.domain.model.AiErrorType
import com.minab.smartpdf.domain.model.AiModelInfo
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiRequest
import com.minab.smartpdf.domain.model.AiStreamEvent
import com.minab.smartpdf.domain.model.ConnectionTestResult
import com.minab.smartpdf.domain.model.ProxyConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.io.IOException

class OpenAiCompatibleProvider(
    private val okHttpFactory: ProxyOkHttpFactory
) : AiProvider {

    private fun normalizedBase(baseUrl: String): String =
        baseUrl.trim().ifEmpty { "https://api.openai.com/v1" }.trimEnd('/')

    override suspend fun listModels(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        proxyConfig: ProxyConfig
    ): Result<List<AiModelInfo>> = withContext(Dispatchers.IO) {
        val key = decryptedKeys.firstOrNull { it.isNotBlank() }.orEmpty()
        val url = "${normalizedBase(config.baseUrl)}/models"
        val reqBuilder = Request.Builder().url(url).get()
        if (key.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $key")
        }

        runCatching {
            val client = okHttpFactory.create(proxyConfig)
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val (_, msg) = SseParsers.mapHttpError(resp.code, body)
                    throw IOException(msg)
                }
                SseParsers.parseOpenAiModelsList(body)
            }
        }
    }

    override suspend fun testConnection(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        proxyConfig: ProxyConfig
    ): ConnectionTestResult {
        val start = System.currentTimeMillis()
        val result = listModels(config, decryptedKeys, proxyConfig)
        val latency = System.currentTimeMillis() - start
        return result.fold(
            onSuccess = { models ->
                ConnectionTestResult(true, latency, "Connected (${models.size} models)", models.size)
            },
            onFailure = { err ->
                ConnectionTestResult(false, latency, err.message ?: "Connection failed")
            }
        )
    }

    override fun streamCompletion(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        request: AiRequest,
        proxyConfig: ProxyConfig
    ): Flow<AiStreamEvent> = callbackFlow {
        val key = decryptedKeys.firstOrNull { it.isNotBlank() }.orEmpty()
        val isLocalServer = config.baseUrl.contains("localhost") ||
            config.baseUrl.contains("127.0.0.1") ||
            config.baseUrl.contains("10.0.2.2")

        if (key.isBlank() && !isLocalServer) {
            trySend(AiStreamEvent.Error(AiErrorType.INVALID_API_KEY, "No API key configured for ${config.displayName}."))
            close()
            return@callbackFlow
        }

        val client = okHttpFactory.create(proxyConfig)
        val url = "${normalizedBase(config.baseUrl)}/chat/completions"
        val modelId = request.modelId.ifBlank { config.selectedModel }

        val payload = buildJsonObject {
            put("model", modelId)
            put("stream", true)
            put("temperature", request.temperature)
            put("max_tokens", request.maxOutputTokens)
            put("messages", buildJsonArray {
                if (request.systemInstruction.isNotBlank()) {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", request.systemInstruction)
                    })
                }
                request.messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", msg.role)
                        if (msg.imageBase64.isNullOrBlank()) {
                            put("content", msg.text)
                        } else {
                            put("content", buildJsonArray {
                                if (msg.text.isNotBlank()) {
                                    add(buildJsonObject {
                                        put("type", "text")
                                        put("text", msg.text)
                                    })
                                }
                                add(buildJsonObject {
                                    put("type", "image_url")
                                    put("image_url", buildJsonObject {
                                        put("url", "data:${msg.imageMimeType};base64,${msg.imageBase64}")
                                    })
                                })
                            })
                        }
                    })
                }
            })
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (key.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $key")
        }

        val fullText = StringBuilder()
        var inTokens = 0
        var outTokens = 0

        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                if (data == "[DONE]") {
                    if (inTokens > 0 || outTokens > 0) trySend(AiStreamEvent.Usage(inTokens, outTokens))
                    trySend(AiStreamEvent.Completed(fullText.toString()))
                    eventSource.cancel()
                    close()
                    return
                }
                val chunk = SseParsers.parseOpenAiSseData(data)
                if (chunk.blockedReason != null) {
                    trySend(AiStreamEvent.Error(AiErrorType.CONTENT_BLOCKED, "Response filtered: ${chunk.blockedReason}"))
                    eventSource.cancel()
                    close()
                    return
                }
                if (chunk.inputTokens > 0) inTokens = chunk.inputTokens
                if (chunk.outputTokens > 0) outTokens = chunk.outputTokens
                if (chunk.textDelta.isNotEmpty() || chunk.thinkingDelta.isNotEmpty()) {
                    fullText.append(chunk.textDelta)
                    trySend(AiStreamEvent.Delta(chunk.textDelta, chunk.thinkingDelta))
                }
            }

            override fun onClosed(eventSource: EventSource) {
                if (inTokens > 0 || outTokens > 0) trySend(AiStreamEvent.Usage(inTokens, outTokens))
                trySend(AiStreamEvent.Completed(fullText.toString()))
                close()
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val code = response?.code ?: 0
                val body = runCatching { response?.body?.string().orEmpty() }.getOrDefault("")
                if (code > 0) {
                    val (errType, msg) = SseParsers.mapHttpError(code, body)
                    trySend(AiStreamEvent.Error(errType, msg, code))
                } else {
                    trySend(AiStreamEvent.Error(AiErrorType.NETWORK_UNAVAILABLE, t?.message ?: "Network error"))
                }
                close()
            }
        }

        val eventSource = EventSources.createFactory(client).newEventSource(reqBuilder.build(), listener)
        awaitClose { eventSource.cancel() }
    }
}
