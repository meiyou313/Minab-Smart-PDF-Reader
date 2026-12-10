package com.minab.smartpdf.ai

import com.minab.smartpdf.domain.model.AiErrorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SseParsersTest {

    @Test
    fun parseGeminiModelsList_filtersGenerateContentModels() {
        val payload = """
            {
              "models": [
                {
                  "name": "models/gemini-2.5-flash",
                  "displayName": "Gemini 2.5 Flash",
                  "inputTokenLimit": 1000000,
                  "outputTokenLimit": 8192,
                  "supportedGenerationMethods": ["generateContent", "countTokens"]
                },
                {
                  "name": "models/text-embedding-004",
                  "displayName": "Embedding 004",
                  "supportedGenerationMethods": ["embedContent"]
                }
              ]
            }
        """.trimIndent()

        val models = SseParsers.parseGeminiModelsList(payload)
        assertEquals(1, models.size)
        assertEquals("gemini-2.5-flash", models.first().id)
        assertTrue(models.first().supportsThinking)
    }

    @Test
    fun parseGeminiSseData_extractsTextThinkingAndUsage() {
        val chunk = """
            {
              "candidates": [{
                "content": {
                  "parts": [
                    {"text": "Let me reason...", "thought": true},
                    {"text": "Hello "}
                  ]
                }
              }],
              "usageMetadata": {
                "promptTokenCount": 42,
                "candidatesTokenCount": 15,
                "thoughtsTokenCount": 5
              }
            }
        """.trimIndent()

        val parsed = SseParsers.parseGeminiSseData(chunk)
        assertEquals("Hello ", parsed.textDelta)
        assertEquals("Let me reason...", parsed.thinkingDelta)
        assertEquals(42, parsed.inputTokens)
        assertEquals(20, parsed.outputTokens)
    }

    @Test
    fun parseOpenAiAndAnthropicSse_extractDeltasAndErrors() {
        val openAiChunk = """{"choices":[{"delta":{"content":"World"}}],"usage":{"prompt_tokens":10,"completion_tokens":4}}"""
        val o = SseParsers.parseOpenAiSseData(openAiChunk)
        assertEquals("World", o.textDelta)
        assertEquals(10, o.inputTokens)
        assertEquals(4, o.outputTokens)

        val claudeChunk = """{"type":"content_block_delta","delta":{"type":"text_delta","text":"Claude!"}}"""
        val a = SseParsers.parseAnthropicSseEvent("content_block_delta", claudeChunk)
        assertEquals("Claude!", a.textDelta)

        val (errType, msg) = SseParsers.mapHttpError(429, """{"error":{"message":"Quota exhausted"}}""")
        assertEquals(AiErrorType.RATE_LIMITED, errType)
        assertEquals("Quota exhausted", msg)
    }
}
