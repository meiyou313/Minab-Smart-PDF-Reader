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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.io.IOException

class AnthropicProvider(
    private val okHttpFactory: ProxyOkHttpFactory
) : AiProvider {

    private fun normalizedBase(baseUrl: String): String =
        baseUrl.trim().ifEmpty { "https://api.anthropic.com" }.trimEnd('/')

    override suspend fun listModels(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        proxyConfig: ProxyConfig
    ): Result<List<AiModelInfo>> = withContext(Dispatchers.IO) {
        val key = decryptedKeys.firstOrNull { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Missing Anthropic API key"))
        val url = "${normalizedBase(config.baseUrl)}/v1/models"
        val req = Request.Builder()
            .url(url)
            .addHeader("x-api-key", key)
            .addHeader("anthropic-version", "2023-06-01")
            .get()
            .build()

        runCatching {
            val client = okHttpFactory.create(proxyConfig)
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val (_, msg) = SseParsers.mapHttpError(resp.code, body)
                    throw IOException(msg)
                }
                val root = Json.parseToJsonElement(body).jsonObject
                root["data"]?.jsonArray?.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val name = obj["display_name"]?.jsonPrimitive?.content ?: id
                    AiModelInfo(id = id, displayName = name, supportsVision = true)
                } ?: emptyList()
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
        val key = decryptedKeys.firstOrNull { it.isNotBlank() }
        if (key.isNullOrBlank()) {
            trySend(AiStreamEvent.Error(AiErrorType.INVALID_API_KEY, "No API key configured for Anthropic."))
            close()
            return@callbackFlow
        }

        val client = okHttpFactory.create(proxyConfig)
        val url = "${normalizedBase(config.baseUrl)}/v1/messages"
        val modelId = request.modelId.ifBlank { config.selectedModel }

        val payload = buildJsonObject {
            put("model", modelId)
            put("stream", true)
            put("max_tokens", request.maxOutputTokens.coerceAtLeast(256))
            put("temperature", request.temperature)
            if (request.systemInstruction.isNotBlank()) {
                put("system", request.systemInstruction)
            }
            put("messages", buildJsonArray {
                request.messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == "assistant") "assistant" else "user")
                        if (msg.imageBase64.isNullOrBlank()) {
                            put("content", msg.text)
                        } else {
                            put("content", buildJsonArray {
                                add(buildJsonObject {
                                    put("type", "image")
                                    put("source", buildJsonObject {
                                        put("type", "base64")
                                        put("media_type", msg.imageMimeType)
                                        put("data", msg.imageBase64)
                                    })
                                })
                                if (msg.text.isNotBlank()) {
                                    add(buildJsonObject {
                                        put("type", "text")
                                        put("text", msg.text)
                                    })
                                }
                            })
                        }
                    })
                }
            })
        }

        val httpRequest = Request.Builder()
            .url(url)
            .addHeader("x-api-key", key)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val fullText = StringBuilder()
        var inTokens = 0
        var outTokens = 0

        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                val chunk = SseParsers.parseAnthropicSseEvent(type, data)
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

        val eventSource = EventSources.createFactory(client).newEventSource(httpRequest, listener)
        awaitClose { eventSource.cancel() }
    }
}
