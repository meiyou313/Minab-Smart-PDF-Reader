package com.minab.smartpdf.ai

import com.minab.smartpdf.ai.AiProvider
import com.minab.smartpdf.core.AppBugLogger
import com.minab.smartpdf.core.KeystoreCrypto
import com.minab.smartpdf.data.DefaultAiActions
import com.minab.smartpdf.data.local.AiActionDao
import com.minab.smartpdf.data.local.AiCacheDao
import com.minab.smartpdf.data.local.AiCacheEntity
import com.minab.smartpdf.data.local.AiProviderDao
import com.minab.smartpdf.data.local.SettingsDataStore
import com.minab.smartpdf.data.local.toEntity
import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiErrorType
import com.minab.smartpdf.domain.model.AiModelInfo
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiProviderType
import com.minab.smartpdf.domain.model.AiRequest
import com.minab.smartpdf.domain.model.AiStreamEvent
import com.minab.smartpdf.domain.model.ConnectionTestResult
import com.minab.smartpdf.domain.model.ProxyConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import java.security.MessageDigest

class AiOrchestrator(
    private val providerDao: AiProviderDao,
    private val actionDao: AiActionDao,
    private val cacheDao: AiCacheDao,
    private val settingsDataStore: SettingsDataStore,
    private val crypto: KeystoreCrypto,
    private val geminiProvider: GeminiProvider,
    private val openAiProvider: OpenAiCompatibleProvider,
    private val anthropicProvider: AnthropicProvider,
    private val json: Json
) {

    suspend fun ensureSeeded() {
        if (providerDao.getAll().isEmpty()) {
            providerDao.upsertAll(DefaultAiActions.defaultProviders().map { it.toEntity(json) })
        }
        if (actionDao.getAll().isEmpty()) {
            actionDao.upsertAll(DefaultAiActions.defaultActions().map { it.toEntity() })
        }
    }

    suspend fun resetActionsToDefault() {
        val customActions = actionDao.getAll().map { it.toDomain() }.filter { it.isCustom }
        actionDao.deleteAll()
        val combined = DefaultAiActions.defaultActions() + customActions
        actionDao.upsertAll(combined.map { it.toEntity() })
    }

    private fun providerFor(type: AiProviderType): AiProvider = when (type) {
        AiProviderType.GEMINI -> geminiProvider
        AiProviderType.ANTHROPIC -> anthropicProvider
        AiProviderType.OPENAI,
        AiProviderType.OPENROUTER,
        AiProviderType.DEEPSEEK,
        AiProviderType.GROQ,
        AiProviderType.CUSTOM_OPENAI -> openAiProvider
    }

    private fun decryptKeys(config: AiProviderConfig): List<String> =
        config.encryptedKeys.map { crypto.decrypt(it) }.filter { it.isNotBlank() }

    suspend fun fetchModels(config: AiProviderConfig, proxyConfig: ProxyConfig): Result<List<AiModelInfo>> =
        providerFor(config.type).listModels(config, decryptKeys(config), proxyConfig)

    suspend fun testConnection(config: AiProviderConfig, proxyConfig: ProxyConfig): ConnectionTestResult =
        providerFor(config.type).testConnection(config, decryptKeys(config), proxyConfig)

    fun runStreaming(
        action: AiAction?,
        providerOverride: AiProviderConfig?,
        modelOverride: String?,
        request: AiRequest,
        bypassCache: Boolean = false
    ): Flow<AiStreamEvent> = flow {
        ensureSeeded()
        val settings = settingsDataStore.getSnapshot()
        val allProviders = providerDao.getAll().map { it.toDomain(json) }

        val primary = providerOverride
            ?: action?.preferredProviderId?.let { id -> allProviders.firstOrNull { it.id == id && it.isEnabled } }
            ?: allProviders.firstOrNull { it.isDefault && it.isEnabled }
            ?: allProviders.firstOrNull { it.isEnabled }

        if (primary == null) {
            emit(AiStreamEvent.Error(AiErrorType.INVALID_API_KEY, "No enabled AI provider found."))
            return@flow
        }

        val resolvedModel = modelOverride?.takeIf { it.isNotBlank() }
            ?: action?.preferredModelId?.takeIf { it.isNotBlank() }
            ?: request.modelId.takeIf { it.isNotBlank() }
            ?: primary.selectedModel

        val hasImage = request.messages.any { !it.imageBase64.isNullOrBlank() }
        val canCache = settings.enableAiCache && !bypassCache && request.messages.size == 1 && !hasImage
        val cacheKey = if (canCache) {
            sha256("${primary.id}|$resolvedModel|${request.systemInstruction}|${request.messages.first().text}")
        } else ""

        if (canCache) {
            val cached = cacheDao.get(cacheKey)
            if (cached != null) {
                emit(AiStreamEvent.Delta(cached.responseMarkdown))
                emit(AiStreamEvent.Completed(cached.responseMarkdown))
                return@flow
            }
        }

        val primaryReq = request.copy(modelId = resolvedModel, thinkingBudget = primary.thinkingBudget)
        var lastError: AiStreamEvent.Error? = null
        var completedText: String? = null

        providerFor(primary.type)
            .streamCompletion(primary, decryptKeys(primary), primaryReq, settings.proxyConfig)
            .collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> emit(event)
                    is AiStreamEvent.Usage -> {
                        settingsDataStore.addTokenUsage(event.inputTokens.toLong(), event.outputTokens.toLong())
                        emit(event)
                    }
                    is AiStreamEvent.Completed -> {
                        completedText = event.fullText
                        if (canCache && event.fullText.isNotBlank()) {
                            cacheDao.put(
                                AiCacheEntity(
                                    cacheKey = cacheKey,
                                    responseMarkdown = event.fullText,
                                    providerName = primary.displayName,
                                    modelId = resolvedModel,
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        }
                        emit(event)
                    }
                    is AiStreamEvent.Error -> {
                        AppBugLogger.e("AI", "${primary.displayName} error (${event.type})", event.message)
                        lastError = event
                    }
                }
            }

        val err = lastError ?: return@flow
        val shouldTryFallback = settings.enableFallbackProvider &&
            completedText.isNullOrEmpty() &&
            (err.type == AiErrorType.RATE_LIMITED || err.type == AiErrorType.NETWORK_UNAVAILABLE || err.type == AiErrorType.UNKNOWN)

        if (shouldTryFallback) {
            val fallback = allProviders.firstOrNull {
                it.id != primary.id && it.isEnabled && it.isFallback && decryptKeys(it).isNotEmpty()
            }
            if (fallback != null) {
                val fallbackReq = request.copy(modelId = fallback.selectedModel, thinkingBudget = fallback.thinkingBudget)
                var fallbackErr: AiStreamEvent.Error? = null
                providerFor(fallback.type)
                    .streamCompletion(fallback, decryptKeys(fallback), fallbackReq, settings.proxyConfig)
                    .collect { event ->
                        when (event) {
                            is AiStreamEvent.Delta -> emit(event)
                            is AiStreamEvent.Usage -> {
                                settingsDataStore.addTokenUsage(event.inputTokens.toLong(), event.outputTokens.toLong())
                                emit(event)
                            }
                            is AiStreamEvent.Completed -> emit(event)
                            is AiStreamEvent.Error -> fallbackErr = event
                        }
                    }
                fallbackErr?.let { emit(it) }
                return@flow
            }
        }
        emit(err)
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
