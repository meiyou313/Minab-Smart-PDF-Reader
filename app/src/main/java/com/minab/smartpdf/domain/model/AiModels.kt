package com.minab.smartpdf.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AiProviderType {
    GEMINI,
    OPENAI,
    ANTHROPIC,
    OPENROUTER,
    DEEPSEEK,
    GROQ,
    CUSTOM_OPENAI
}

@Serializable
enum class AiActionCategory {
    UNDERSTAND_TRANSLATE,
    ACTIVE_LEARNING,
    VISUALIZE_STRUCTURE,
    CRITICAL_ANALYSIS
}

@Serializable
enum class DifficultyLevel(val stepIndex: Int) {
    CHILD_5(0),
    SIMPLE(1),
    MEDIUM(2),
    UNIVERSITY(3),
    EXPERT(4)
}

@Serializable
enum class ResponseLength {
    SHORT,
    MEDIUM,
    DETAILED
}

@Serializable
enum class ContextScope {
    SELECTION_ONLY,
    SURROUNDING_PARAGRAPH,
    FULL_PAGE
}

@Serializable
enum class ProxyType {
    DIRECT,
    HTTP,
    SOCKS5
}

@Serializable
data class ProxyConfig(
    val type: ProxyType = ProxyType.DIRECT,
    val host: String = "",
    val port: Int = 10808,
    val username: String = "",
    val password: String = ""
)

@Serializable
data class AiProviderConfig(
    val id: String,
    val displayName: String,
    val type: AiProviderType,
    val baseUrl: String,
    val encryptedKeys: List<String> = emptyList(),
    val activeKeyIndex: Int = 0,
    val selectedModel: String,
    val fastModel: String = "",
    val deepModel: String = "",
    val availableModels: List<AiModelInfo> = emptyList(),
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val isFallback: Boolean = false,
    val priorityOrder: Int = 0,
    val temperature: Float = 0.4f,
    val maxOutputTokens: Int = 2048,
    val thinkingBudget: Int = 0,
    val isVerified: Boolean = false,
    val lastLatencyMs: Long = 0L
)

@Serializable
data class AiModelInfo(
    val id: String,
    val displayName: String,
    val supportsVision: Boolean = true,
    val supportsThinking: Boolean = false,
    val inputTokenLimit: Int = 0,
    val outputTokenLimit: Int = 0
)

@Serializable
data class AiAction(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val titleAr: String = "",
    val category: AiActionCategory,
    val iconName: String,
    val promptTemplate: String,
    val isEnabled: Boolean = true,
    val isPinned: Boolean = false,
    val sortOrder: Int = 0,
    val isCustom: Boolean = false,
    val preferredProviderId: String? = null,
    val preferredModelId: String? = null,
    val supportsVision: Boolean = true
)

@Serializable
data class AiChatMessage(
    val role: String, // "user" or "assistant"
    val text: String,
    val imageBase64: String? = null,
    val imageMimeType: String = "image/jpeg"
)

data class AiRequest(
    val systemInstruction: String,
    val messages: List<AiChatMessage>,
    val modelId: String,
    val temperature: Float = 0.4f,
    val maxOutputTokens: Int = 2048,
    val thinkingBudget: Int = 0,
    val enableWebSearch: Boolean = false
)

enum class AiErrorType {
    INVALID_API_KEY,
    RATE_LIMITED,
    NETWORK_UNAVAILABLE,
    PROXY_ERROR,
    CONTENT_BLOCKED,
    MODEL_NOT_FOUND,
    UNKNOWN
}

sealed class AiStreamEvent {
    data class Delta(val text: String, val thinkingDelta: String = "") : AiStreamEvent()
    data class Usage(val inputTokens: Int, val outputTokens: Int) : AiStreamEvent()
    data class Completed(val fullText: String) : AiStreamEvent()
    data class Error(val type: AiErrorType, val message: String, val httpCode: Int = 0) : AiStreamEvent()
}

data class ConnectionTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val message: String,
    val discoveredModelsCount: Int = 0
)
