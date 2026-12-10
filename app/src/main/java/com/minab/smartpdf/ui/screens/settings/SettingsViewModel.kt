package com.minab.smartpdf.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minab.smartpdf.BuildConfig
import com.minab.smartpdf.ai.AiOrchestrator
import com.minab.smartpdf.core.AppLocaleManager
import com.minab.smartpdf.core.UpdateCheckResult
import com.minab.smartpdf.core.UpdateChecker
import com.minab.smartpdf.data.BackupManager
import com.minab.smartpdf.data.local.AiActionDao
import com.minab.smartpdf.data.local.AiActionEntity
import com.minab.smartpdf.data.local.AiCacheDao
import com.minab.smartpdf.data.local.AiProviderDao
import com.minab.smartpdf.data.local.AiProviderEntity
import com.minab.smartpdf.data.local.SettingsDataStore
import com.minab.smartpdf.data.local.toEntity
import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiActionCategory
import com.minab.smartpdf.domain.model.AppLanguage
import com.minab.smartpdf.domain.model.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val actions: List<AiAction> = emptyList(),
    val cacheCount: Int = 0,
    val isCheckingUpdate: Boolean = false,
    val updateResult: UpdateCheckResult? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val actionDao: AiActionDao,
    private val providerDao: AiProviderDao,
    private val cacheDao: AiCacheDao,
    private val aiOrchestrator: AiOrchestrator,
    private val backupManager: BackupManager,
    private val updateChecker: UpdateChecker,
    private val json: Json
) : ViewModel() {

    private val isCheckingUpdateFlow = MutableStateFlow(false)
    private val updateResultFlow = MutableStateFlow<UpdateCheckResult?>(null)

    init {
        viewModelScope.launch { aiOrchestrator.ensureSeeded() }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsDataStore.settingsFlow,
        actionDao.observeAll(),
        cacheDao.observeCount(),
        isCheckingUpdateFlow,
        updateResultFlow
    ) { settings: AppSettings, actions: List<AiActionEntity>, cacheCount: Int, checking: Boolean, updResult: UpdateCheckResult? ->
        SettingsUiState(
            settings = settings,
            actions = actions.map { it.toDomain() },
            cacheCount = cacheCount,
            isCheckingUpdate = checking,
            updateResult = updResult
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun checkForUpdates() {
        viewModelScope.launch {
            isCheckingUpdateFlow.value = true
            val proxy = settingsDataStore.getSnapshot().proxyConfig
            updateResultFlow.value = updateChecker.checkForUpdate(BuildConfig.VERSION_NAME, proxy)
            isCheckingUpdateFlow.value = false
        }
    }

    fun dismissUpdateResult() {
        updateResultFlow.value = null
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsDataStore.update(transform) }
    }

    fun setAppLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(appLanguage = lang) }
            AppLocaleManager.applyLanguage(lang)
        }
    }

    fun clearCache() {
        viewModelScope.launch { cacheDao.clearAll() }
    }

    fun resetAllSettings() {
        viewModelScope.launch { settingsDataStore.resetToDefaults() }
    }

    fun toggleActionEnabled(action: AiAction) {
        viewModelScope.launch { actionDao.upsert(action.copy(isEnabled = !action.isEnabled).toEntity()) }
    }

    fun toggleActionPinned(action: AiAction) {
        viewModelScope.launch {
            val all = actionDao.getAll().map { it.toDomain() }
            val pinnedCount = all.count { it.isPinned }
            if (!action.isPinned && pinnedCount >= 3) {
                // Unpin the oldest pinned item to maintain clean 3-pill floating bar limit
                val oldest = all.firstOrNull { it.isPinned && it.id != action.id }
                if (oldest != null) {
                    actionDao.upsert(oldest.copy(isPinned = false).toEntity())
                }
            }
            actionDao.upsert(action.copy(isPinned = !action.isPinned).toEntity())
        }
    }

    fun moveAction(action: AiAction, up: Boolean) {
        viewModelScope.launch {
            val list = actionDao.getAll().map { it.toDomain() }.sortedBy { it.sortOrder }.toMutableList()
            val idx = list.indexOfFirst { it.id == action.id }
            if (idx < 0) return@launch
            val swapIdx = if (up) idx - 1 else idx + 1
            if (swapIdx !in list.indices) return@launch
            val temp = list[idx]
            list[idx] = list[swapIdx]
            list[swapIdx] = temp
            val reindexed = list.mapIndexed { i, item -> item.copy(sortOrder = i).toEntity() }
            actionDao.upsertAll(reindexed)
        }
    }

    fun updateActionPrompt(action: AiAction, newTitle: String, newPrompt: String) {
        viewModelScope.launch {
            val lang = uiState.value.settings.appLanguage
            val updated = when (lang) {
                AppLanguage.FA -> action.copy(titleFa = newTitle, promptTemplate = newPrompt)
                AppLanguage.AR -> action.copy(titleAr = newTitle, promptTemplate = newPrompt)
                AppLanguage.EN -> action.copy(titleEn = newTitle, promptTemplate = newPrompt)
            }
            actionDao.upsert(updated.toEntity())
        }
    }

    fun addCustomAction(title: String, prompt: String, category: AiActionCategory) {
        if (title.isBlank() || prompt.isBlank()) return
        viewModelScope.launch {
            val count = actionDao.getAll().size
            actionDao.upsert(
                AiAction(
                    id = "custom-${UUID.randomUUID().toString().take(8)}",
                    titleFa = title.trim(),
                    titleEn = title.trim(),
                    titleAr = title.trim(),
                    category = category,
                    iconName = "AutoAwesome",
                    promptTemplate = prompt.trim(),
                    isEnabled = true,
                    isPinned = false,
                    sortOrder = count,
                    isCustom = true
                ).toEntity()
            )
        }
    }

    fun deleteCustomAction(id: String) {
        viewModelScope.launch { actionDao.deleteById(id) }
    }

    fun resetActionsToDefault() {
        viewModelScope.launch { aiOrchestrator.resetActionsToDefault() }
    }

    suspend fun exportBackupJson(stripApiKeys: Boolean): String {
        val settings = settingsDataStore.getSnapshot()
        val providers = providerDao.getAll().map { it.toDomain(json) }
        val actions = actionDao.getAll().map { it.toDomain() }
        return backupManager.exportBackupJson(settings, providers, actions, stripApiKeys)
    }

    fun importBackupJson(rawJson: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                val payload = backupManager.parseBackupJson(rawJson)
                settingsDataStore.update { payload.settings.copy(hasCompletedOnboarding = true) }
                if (payload.providers.isNotEmpty()) {
                    // Preserve existing encrypted keys when backup had keys stripped
                    val existingMap = providerDao.getAll().associateBy { it.id }
                    val merged = payload.providers.map { imported ->
                        val prev = existingMap[imported.id]?.toDomain(json)
                        if (imported.encryptedKeys.isEmpty() && prev != null) {
                            imported.copy(encryptedKeys = prev.encryptedKeys)
                        } else imported
                    }
                    providerDao.upsertAll(merged.map { it.toEntity(json) })
                }
                if (payload.actions.isNotEmpty()) {
                    actionDao.upsertAll(payload.actions.map { it.toEntity() })
                }
            }
            onResult(res.isSuccess)
        }
    }
}
