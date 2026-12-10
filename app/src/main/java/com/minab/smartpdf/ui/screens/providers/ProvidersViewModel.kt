package com.minab.smartpdf.ui.screens.providers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minab.smartpdf.ai.AiOrchestrator
import com.minab.smartpdf.core.AppBugLogger
import com.minab.smartpdf.core.KeystoreCrypto
import com.minab.smartpdf.data.local.AiProviderDao
import com.minab.smartpdf.data.local.AiProviderEntity
import com.minab.smartpdf.data.local.SettingsDataStore
import com.minab.smartpdf.data.local.toEntity
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiProviderType
import com.minab.smartpdf.domain.model.AppSettings
import com.minab.smartpdf.domain.model.ConnectionTestResult
import com.minab.smartpdf.domain.model.ProxyConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

data class ProvidersUiState(
    val providers: List<AiProviderConfig> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val testResults: Map<String, ConnectionTestResult> = emptyMap(),
    val testingProviderIds: Set<String> = emptySet(),
    val fetchingProviderIds: Set<String> = emptySet()
)

@HiltViewModel
class ProvidersViewModel @Inject constructor(
    private val providerDao: AiProviderDao,
    private val settingsDataStore: SettingsDataStore,
    private val aiOrchestrator: AiOrchestrator,
    private val crypto: KeystoreCrypto,
    private val json: Json
) : ViewModel() {

    private val testResultsFlow = MutableStateFlow<Map<String, ConnectionTestResult>>(emptyMap())
    private val testingIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val fetchingIdsFlow = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch { aiOrchestrator.ensureSeeded() }
    }

    val uiState: StateFlow<ProvidersUiState> = combine(
        providerDao.observeAll(),
        settingsDataStore.settingsFlow,
        testResultsFlow,
        testingIdsFlow,
        fetchingIdsFlow
    ) { entities: List<AiProviderEntity>, settings: AppSettings, results, testing, fetching ->
        ProvidersUiState(
            providers = entities.map { it.toDomain(json) },
            settings = settings,
            testResults = results,
            testingProviderIds = testing,
            fetchingProviderIds = fetching
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProvidersUiState())

    fun decryptKeysText(provider: AiProviderConfig): String =
        provider.encryptedKeys.map { crypto.decrypt(it) }.filter { it.isNotBlank() }.joinToString("\n")

    fun saveProvider(provider: AiProviderConfig, rawKeysMultiLine: String) {
        val encryptedList = rawKeysMultiLine
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { crypto.encrypt(it) }

        val keysChanged = encryptedList.size != provider.encryptedKeys.size ||
            decryptKeysText(provider).trim() != rawKeysMultiLine.trim()
        val updated = provider.copy(
            encryptedKeys = encryptedList,
            isVerified = if (keysChanged) false else provider.isVerified
        )
        viewModelScope.launch {
            providerDao.upsert(updated.toEntity(json))
        }
    }

    fun verifyAndSaveProvider(provider: AiProviderConfig, rawKeysMultiLine: String) {
        val encryptedList = rawKeysMultiLine
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { crypto.encrypt(it) }

        val savedConfig = provider.copy(encryptedKeys = encryptedList, isEnabled = true)
        viewModelScope.launch {
            providerDao.upsert(savedConfig.toEntity(json))
            testingIdsFlow.update { it + provider.id }
            val proxy = uiState.value.settings.proxyConfig
            val res = aiOrchestrator.testConnection(savedConfig, proxy)
            testResultsFlow.update { it + (provider.id to res) }

            if (res.success) {
                val modelsResult = aiOrchestrator.fetchModels(savedConfig, proxy)
                val models = modelsResult.getOrDefault(savedConfig.availableModels)
                val chosen = if (models.any { it.id == savedConfig.selectedModel }) {
                    savedConfig.selectedModel
                } else {
                    models.firstOrNull()?.id ?: savedConfig.selectedModel
                }
                providerDao.upsert(
                    savedConfig.copy(
                        availableModels = models,
                        selectedModel = chosen,
                        isVerified = true,
                        lastLatencyMs = res.latencyMs
                    ).toEntity(json)
                )
                AppBugLogger.i("AI", "Verified ${savedConfig.displayName}", "${res.latencyMs}ms, ${models.size} models")
            } else {
                providerDao.upsert(savedConfig.copy(isVerified = false).toEntity(json))
                AppBugLogger.w("AI", "Verify failed for ${savedConfig.displayName}", res.message)
            }
            testingIdsFlow.update { it - provider.id }
        }
    }

    fun setDefaultProvider(id: String) {
        viewModelScope.launch { providerDao.setDefault(id) }
    }

    fun toggleEnabled(provider: AiProviderConfig) {
        viewModelScope.launch {
            providerDao.upsert(provider.copy(isEnabled = !provider.isEnabled).toEntity(json))
        }
    }

    fun toggleFallback(provider: AiProviderConfig) {
        viewModelScope.launch {
            providerDao.upsert(provider.copy(isFallback = !provider.isFallback).toEntity(json))
        }
    }

    fun addCustomProvider(name: String, type: AiProviderType, baseUrl: String, modelId: String, rawKeys: String) {
        val encrypted = rawKeys.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { crypto.encrypt(it) }
        val config = AiProviderConfig(
            id = "custom-${UUID.randomUUID().toString().take(8)}",
            displayName = name.ifBlank { "Custom Provider" },
            type = type,
            baseUrl = baseUrl.trim(),
            encryptedKeys = encrypted,
            selectedModel = modelId.trim().ifEmpty { "gpt-4o-mini" },
            isEnabled = true,
            priorityOrder = uiState.value.providers.size
        )
        viewModelScope.launch { providerDao.upsert(config.toEntity(json)) }
    }

    fun deleteProvider(id: String) {
        viewModelScope.launch { providerDao.deleteById(id) }
    }

    fun fetchModels(provider: AiProviderConfig) {
        viewModelScope.launch {
            fetchingIdsFlow.update { it + provider.id }
            val result = aiOrchestrator.fetchModels(provider, uiState.value.settings.proxyConfig)
            result.onSuccess { models ->
                val chosen = if (models.any { it.id == provider.selectedModel }) {
                    provider.selectedModel
                } else {
                    models.firstOrNull()?.id ?: provider.selectedModel
                }
                providerDao.upsert(
                    provider.copy(
                        availableModels = models,
                        selectedModel = chosen,
                        isVerified = true
                    ).toEntity(json)
                )
                testResultsFlow.update {
                    it + (provider.id to ConnectionTestResult(true, 0L, "Fetched ${models.size} models", models.size))
                }
            }.onFailure { err ->
                AppBugLogger.w("AI", "Model fetch failed for ${provider.displayName}", err.message ?: "")
                testResultsFlow.update {
                    it + (provider.id to ConnectionTestResult(false, 0L, err.message ?: "Fetch failed"))
                }
            }
            fetchingIdsFlow.update { it - provider.id }
        }
    }

    fun saveProxyConfig(proxyConfig: ProxyConfig) {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(proxyConfig = proxyConfig) }
        }
    }
}
