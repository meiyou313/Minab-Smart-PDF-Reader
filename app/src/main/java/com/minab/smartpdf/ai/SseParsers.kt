package com.minab.smartpdf.ai

import com.minab.smartpdf.domain.model.AiErrorType
import com.minab.smartpdf.domain.model.AiModelInfo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ParsedSseChunk(
    val textDelta: String = "",
    val thinkingDelta: String = "",
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val blockedReason: String? = null
)

object SseParsers {

    fun mapHttpError(code: Int, body: String): Pair<AiErrorType, String> {
        val extractedMessage = extractErrorMessage(body)
        return when (code) {
            401, 403 -> AiErrorType.INVALID_API_KEY to (extractedMessage ?: "Invalid or unauthorized API key ($code).")
            404 -> AiErrorType.MODEL_NOT_FOUND to (extractedMessage ?: "Model or endpoint not found (404).")
            429 -> AiErrorType.RATE_LIMITED to (extractedMessage ?: "Rate limit or quota exceeded (429).")
            400 -> AiErrorType.UNKNOWN to (extractedMessage ?: "Bad request (400).")
            else -> AiErrorType.UNKNOWN to (extractedMessage ?: "API error ($code).")
        }
    }

    private fun extractErrorMessage(body: String): String? {
        if (body.isBlank()) return null
        return runCatching {
            val root = Json.parseToJsonElement(body).jsonObject
            root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                ?: root["message"]?.jsonPrimitive?.content
        }.getOrNull()
    }

    fun parseGeminiModelsList(jsonText: String): List<AiModelInfo> {
        val root = Json.parseToJsonElement(jsonText).jsonObject
        val models = root["models"]?.jsonArray ?: return emptyList()
        return models.mapNotNull { elem ->
            val obj = elem.jsonObject
            val rawName = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val id = rawName.removePrefix("models/")
            val methods = obj["supportedGenerationMethods"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.content } ?: emptyList()
            if (methods.isNotEmpty() && "generateContent" !in methods) return@mapNotNull null

            val displayName = obj["displayName"]?.jsonPrimitive?.content ?: id
            val inputLimit = obj["inputTokenLimit"]?.jsonPrimitive?.intOrNull ?: 0
            val outputLimit = obj["outputTokenLimit"]?.jsonPrimitive?.intOrNull ?: 0
            val isThinking = id.contains("2.5") || id.contains("thinking") || id.contains("pro")
            AiModelInfo(
                id = id,
                displayName = displayName,
                supportsVision = !id.contains("embedding") && !id.contains("aqa"),
                supportsThinking = isThinking,
                inputTokenLimit = inputLimit,
                outputTokenLimit = outputLimit
            )
        }.sortedByDescending { it.id.contains("flash") || it.id.contains("2.5") }
    }

    fun parseGeminiSseData(data: String): ParsedSseChunk {
        if (data.isBlank() || data == "[DONE]") return ParsedSseChunk()
        return runCatching {
            val root = Json.parseToJsonElement(data).jsonObject
            val promptFeedback = root["promptFeedback"]?.jsonObject
            val blockReason = promptFeedback?.get("blockReason")?.jsonPrimitive?.content

            val candidates = root["candidates"]?.jsonArray
            val firstCandidate = candidates?.firstOrNull()?.jsonObject
            val finishReason = firstCandidate?.get("finishReason")?.jsonPrimitive?.content
            val safetyBlocked = if (finishReason == "SAFETY" || finishReason == "RECITATION") finishReason else blockReason

            val parts = firstCandidate?.get("content")?.jsonObject?.get("parts")?.jsonArray
            val textSb = StringBuilder()
            val thinkSb = StringBuilder()
            parts?.forEach { p ->
                val partObj = p.jsonObject
                val text = partObj["text"]?.jsonPrimitive?.content ?: ""
                val isThought = partObj["thought"]?.jsonPrimitive?.booleanOrNull == true
                if (isThought) thinkSb.append(text) else textSb.append(text)
            }

            val usage = root["usageMetadata"]?.jsonObject
            val inTokens = usage?.get("promptTokenCount")?.jsonPrimitive?.intOrNull ?: 0
            val outTokens = (usage?.get("candidatesTokenCount")?.jsonPrimitive?.intOrNull ?: 0) +
                (usage?.get("thoughtsTokenCount")?.jsonPrimitive?.intOrNull ?: 0)

            ParsedSseChunk(
                textDelta = textSb.toString(),
                thinkingDelta = thinkSb.toString(),
                inputTokens = inTokens,
                outputTokens = outTokens,
                blockedReason = safetyBlocked
            )
        }.getOrDefault(ParsedSseChunk())
    }

    fun parseOpenAiModelsList(jsonText: String): List<AiModelInfo> {
        val root = Json.parseToJsonElement(jsonText).jsonObject
        val arr = root["data"]?.jsonArray ?: return emptyList()
        return arr.mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.content ?: id
            AiModelInfo(
                id = id,
                displayName = name,
                supportsVision = id.contains("vision") || id.contains("4o") ||
                    id.contains("gemini") || id.contains("claude") || id.contains("vl")
            )
        }.sortedBy { it.id }
    }

    fun parseOpenAiSseData(data: String): ParsedSseChunk {
        if (data.isBlank() || data == "[DONE]") return ParsedSseChunk()
        return runCatching {
            val root = Json.parseToJsonElement(data).jsonObject
            val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            val delta = choice?.get("delta")?.jsonObject
            val content = delta?.get("content")?.jsonPrimitive?.content ?: ""
            val reasoning = delta?.get("reasoning_content")?.jsonPrimitive?.content ?: ""
            val finishReason = choice?.get("finish_reason")?.jsonPrimitive?.content
            val blocked = if (finishReason == "content_filter") "CONTENT_FILTER" else null

            val usage = root["usage"]?.jsonObject
            val inTokens = usage?.get("prompt_tokens")?.jsonPrimitive?.intOrNull ?: 0
            val outTokens = usage?.get("completion_tokens")?.jsonPrimitive?.intOrNull ?: 0

            ParsedSseChunk(
                textDelta = content,
                thinkingDelta = reasoning,
                inputTokens = inTokens,
                outputTokens = outTokens,
                blockedReason = blocked
            )
        }.getOrDefault(ParsedSseChunk())
    }

    fun parseAnthropicSseEvent(eventName: String?, data: String): ParsedSseChunk {
        if (data.isBlank() || data == "[DONE]") return ParsedSseChunk()
        return runCatching {
            val root = Json.parseToJsonElement(data).jsonObject
            val type = root["type"]?.jsonPrimitive?.content ?: eventName ?: ""
            when (type) {
                "content_block_delta" -> {
                    val delta = root["delta"]?.jsonObject
                    val deltaType = delta?.get("type")?.jsonPrimitive?.content
                    when (deltaType) {
                        "thinking_delta" -> ParsedSseChunk(thinkingDelta = delta["thinking"]?.jsonPrimitive?.content ?: "")
                        else -> ParsedSseChunk(textDelta = delta?.get("text")?.jsonPrimitive?.content ?: "")
                    }
                }
                "message_start" -> {
                    val inTokens = root["message"]?.jsonObject?.get("usage")?.jsonObject
                        ?.get("input_tokens")?.jsonPrimitive?.intOrNull ?: 0
                    ParsedSseChunk(inputTokens = inTokens)
                }
                "message_delta" -> {
                    val outTokens = root["usage"]?.jsonObject?.get("output_tokens")?.jsonPrimitive?.intOrNull ?: 0
                    ParsedSseChunk(outputTokens = outTokens)
                }
                else -> ParsedSseChunk()
            }
        }.getOrDefault(ParsedSseChunk())
    }
}
