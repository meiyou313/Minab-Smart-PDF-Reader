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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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

class GeminiProvider(
    private val okHttpFactory: ProxyOkHttpFactory
) : AiProvider {

    private fun normalizedBase(baseUrl: String): String =
        baseUrl.trim().ifEmpty { "https://generativelanguage.googleapis.com" }.trimEnd('/')

    override suspend fun listModels(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        proxyConfig: ProxyConfig
    ): Result<List<AiModelInfo>> = withContext(Dispatchers.IO) {
        val key = decryptedKeys.firstOrNull { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Missing Google AI Studio API key"))
        val url = "${normalizedBase(config.baseUrl)}/v1beta/models"
        val req = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", key)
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
                SseParsers.parseGeminiModelsList(body)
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
                ConnectionTestResult(
                    success = true,
                    latencyMs = latency,
                    message = "Connected (${models.size} models)",
                    discoveredModelsCount = models.size
                )
            },
            onFailure = { err ->
                ConnectionTestResult(
                    success = false,
                    latencyMs = latency,
                    message = err.message ?: "Connection failed"
                )
            }
        )
    }

    override fun streamCompletion(
        config: AiProviderConfig,
        decryptedKeys: List<String>,
        request: AiRequest,
        proxyConfig: ProxyConfig
    ): Flow<AiStreamEvent> = callbackFlow {
        val keys = decryptedKeys.filter { it.isNotBlank() }
        if (keys.isEmpty()) {
            trySend(AiStreamEvent.Error(AiErrorType.INVALID_API_KEY, "No API key configured for Gemini."))
            close()
            return@callbackFlow
        }

        val client = okHttpFactory.create(proxyConfig)
        val modelId = request.modelId.ifBlank { config.selectedModel }.removePrefix("models/")
        val url = "${normalizedBase(config.baseUrl)}/v1beta/models/$modelId:streamGenerateContent?alt=sse"
        val payload = buildRequestPayload(request)
        val mediaType = "application/json; charset=utf-8".toMediaType()

        var activeEventSource: EventSource? = null
        var keyAttempt = 0
        val startKeyIndex = config.activeKeyIndex.coerceIn(0, keys.lastIndex)

        fun launchWithKey(idx: Int) {
            val apiKey = keys[idx]
            val httpRequest = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(mediaType))
                .build()

            val fullText = StringBuilder()
            var maxInTokens = 0
            var maxOutTokens = 0

            val listener = object : EventSourceListener() {
                override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                    val chunk = SseParsers.parseGeminiSseData(data)
                    if (chunk.blockedReason != null) {
                        trySend(AiStreamEvent.Error(AiErrorType.CONTENT_BLOCKED, "Blocked by safety filter: ${chunk.blockedReason}"))
                        eventSource.cancel()
                        close()
                        return
                    }
                    if (chunk.inputTokens > 0) maxInTokens = maxOf(maxInTokens, chunk.inputTokens)
                    if (chunk.outputTokens > 0) maxOutTokens = maxOf(maxOutTokens, chunk.outputTokens)
                    if (chunk.textDelta.isNotEmpty() || chunk.thinkingDelta.isNotEmpty()) {
                        fullText.append(chunk.textDelta)
                        trySend(AiStreamEvent.Delta(chunk.textDelta, chunk.thinkingDelta))
                    }
                }

                override fun onClosed(eventSource: EventSource) {
                    if (maxInTokens > 0 || maxOutTokens > 0) {
                        trySend(AiStreamEvent.Usage(maxInTokens, maxOutTokens))
                    }
                    trySend(AiStreamEvent.Completed(fullText.toString()))
                    close()
                }

                override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                    val code = response?.code ?: 0
                    val body = runCatching { response?.body?.string().orEmpty() }.getOrDefault("")
                    if (code == 429 && keyAttempt + 1 < keys.size) {
                        keyAttempt++
                        val nextIdx = (startKeyIndex + keyAttempt) % keys.size
                        launchWithKey(nextIdx)
                        return
                    }
                    if (code > 0) {
                        val (errType, msg) = SseParsers.mapHttpError(code, body)
                        trySend(AiStreamEvent.Error(errType, msg, code))
                    } else {
                        val msg = t?.message ?: "Network error while contacting Gemini"
                        val errType = if (msg.contains("proxy", ignoreCase = true) || msg.contains("SOCKS", ignoreCase = true)) {
                            AiErrorType.PROXY_ERROR
                        } else {
                            AiErrorType.NETWORK_UNAVAILABLE
                        }
                        trySend(AiStreamEvent.Error(errType, msg))
                    }
                    close()
                }
            }

            activeEventSource = EventSources.createFactory(client).newEventSource(httpRequest, listener)
        }

        launchWithKey(startKeyIndex)
        awaitClose { activeEventSource?.cancel() }
    }

    private fun buildRequestPayload(request: AiRequest): JsonObject = buildJsonObject {
        if (request.systemInstruction.isNotBlank()) {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", request.systemInstruction) })
                })
            })
        }
        put("contents", buildJsonArray {
            request.messages.forEach { msg ->
                val geminiRole = if (msg.role == "assistant") "model" else "user"
                add(buildJsonObject {
                    put("role", geminiRole)
                    put("parts", buildJsonArray {
                        if (msg.text.isNotBlank()) {
                            add(buildJsonObject { put("text", msg.text) })
                        }
                        if (!msg.imageBase64.isNullOrBlank()) {
                            add(buildJsonObject {
                                put("inlineData", buildJsonObject {
                                    put("mimeType", msg.imageMimeType)
                                    put("data", msg.imageBase64)
                                })
                            })
                        }
                    })
                })
            }
        })
        if (request.enableWebSearch) {
            put("tools", buildJsonArray {
                add(buildJsonObject {
                    put("google_search", buildJsonObject {})
                })
            })
        }
        put("generationConfig", buildJsonObject {
            put("temperature", request.temperature)
            put("maxOutputTokens", request.maxOutputTokens)
            if (request.thinkingBudget > 0) {
                put("thinkingConfig", buildJsonObject {
                    put("thinkingBudget", request.thinkingBudget)
                })
            }
        })
        // Prevent empty primitive warning
        JsonPrimitive(true)
    }
}
