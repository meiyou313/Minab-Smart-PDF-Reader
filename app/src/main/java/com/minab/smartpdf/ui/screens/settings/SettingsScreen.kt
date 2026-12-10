package com.minab.smartpdf.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minab.smartpdf.R
import com.minab.smartpdf.core.UpdateCheckResult
import com.minab.smartpdf.domain.model.AccentPalette
import com.minab.smartpdf.domain.model.AppLanguage
import com.minab.smartpdf.domain.model.ContextScope
import com.minab.smartpdf.domain.model.ThemeMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSelectionMenuManager: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = state.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var stripKeysOnExport by remember { mutableStateOf(true) }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val data = pendingBackupJson
        pendingBackupJson = null
        if (uri != null && data != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(data.toByteArray()) }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (raw != null) {
                viewModel.importBackupJson(raw) { ok ->
                    Toast.makeText(context, if (ok) "Restored" else "Invalid backup", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun matches(vararg labels: String): Boolean =
        searchQuery.isBlank() || labels.any { it.contains(searchQuery, ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.search_settings)) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Appearance & Typography
            if (matches("appearance", "theme", "font", "dark", "amoled", "sepia", "ظاهر", "تم", "فونت")) {
                item {
                    SettingsSectionCard(title = stringResource(R.string.sec_appearance)) {
                        Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                ThemeMode.SYSTEM to R.string.theme_system,
                                ThemeMode.LIGHT to R.string.theme_light,
                                ThemeMode.DARK to R.string.theme_dark,
                                ThemeMode.AMOLED to R.string.theme_amoled,
                                ThemeMode.SEPIA to R.string.theme_sepia
                            ).forEach { (mode, res) ->
                                FilterChip(
                                    selected = s.themeMode == mode,
                                    onClick = { viewModel.updateSettings { it.copy(themeMode = mode) } },
                                    label = { Text(stringResource(res)) }
                                )
                            }
                        }

                        SettingsSwitchRow(
                            title = stringResource(R.string.dynamic_color),
                            checked = s.useDynamicColor,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(useDynamicColor = c) } }
                        )

                        Text(stringResource(R.string.accent_palette), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AccentPalette.entries.forEach { pal ->
                                FilterChip(
                                    selected = s.accentPalette == pal,
                                    onClick = { viewModel.updateSettings { it.copy(accentPalette = pal) } },
                                    label = { Text(pal.name.substringBefore('_')) }
                                )
                            }
                        }

                        Text("${stringResource(R.string.ui_font_scale)}: ${(s.fontScale * 100).toInt()}%")
                        Slider(
                            value = s.fontScale,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(fontScale = v) } },
                            valueRange = 0.85f..1.35f
                        )

                        Text("${stringResource(R.string.ai_font_scale)}: ${(s.aiResponseFontScale * 100).toInt()}%")
                        Slider(
                            value = s.aiResponseFontScale,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(aiResponseFontScale = v) } },
                            valueRange = 0.85f..1.4f
                        )

                        SettingsSwitchRow(
                            title = stringResource(R.string.haptic_feedback),
                            checked = s.hapticFeedback,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(hapticFeedback = c) } }
                        )
                    }
                }
            }

            // Language & Localization
            if (matches("language", "rtl", "persian", "english", "arabic", "زبان", "فارسی")) {
                item {
                    SettingsSectionCard(title = stringResource(R.string.sec_language)) {
                        Text(stringResource(R.string.app_language), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                AppLanguage.FA to "فارسی",
                                AppLanguage.EN to "English",
                                AppLanguage.AR to "العربية"
                            ).forEach { (lang, label) ->
                                FilterChip(
                                    selected = s.appLanguage == lang,
                                    onClick = { viewModel.setAppLanguage(lang) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text(stringResource(R.string.ai_output_language), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                AppLanguage.FA to "فارسی",
                                AppLanguage.EN to "English",
                                AppLanguage.AR to "العربية"
                            ).forEach { (lang, label) ->
                                FilterChip(
                                    selected = s.aiOutputLanguage == lang,
                                    onClick = { viewModel.updateSettings { it.copy(aiOutputLanguage = lang) } },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            // PDF Reader Behavior
            if (matches("reader", "volume", "screen", "toolbar", "orientation", "مطالعه‌گر", "ورق")) {
                item {
                    SettingsSectionCard(title = stringResource(R.string.sec_reader)) {
                        SettingsSwitchRow(
                            title = stringResource(R.string.keep_screen_on),
                            checked = s.keepScreenOn,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(keepScreenOn = c) } }
                        )
                        SettingsSwitchRow(
                            title = stringResource(R.string.volume_keys_paging),
                            checked = s.volumeKeysPaging,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(volumeKeysPaging = c) } }
                        )
                        SettingsSwitchRow(
                            title = stringResource(R.string.auto_hide_toolbar),
                            checked = s.autoHideToolbar,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(autoHideToolbar = c) } }
                        )
                        SettingsSwitchRow(
                            title = stringResource(R.string.lock_orientation),
                            checked = s.lockOrientation,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(lockOrientation = c) } }
                        )
                    }
                }
            }

            // Selection Menu & Prompt Templates
            if (matches("selection", "menu", "prompt", "action", "منوی", "پرامپت")) {
                item {
                    SettingsSectionCard(title = stringResource(R.string.sec_selection_menu)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenSelectionMenuManager)
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.manage_selection_menu), fontWeight = FontWeight.Medium)
                                Text(
                                    stringResource(R.string.manage_selection_menu_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        }
                        HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenProviders)
                                .padding(vertical = 4.dp)
                        ) {
                            Text(stringResource(R.string.providers_title), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        }
                    }
                }
            }

            // AI Behavior & Privacy
            if (matches("ai", "context", "cache", "fallback", "stream", "هوش", "کش")) {
                item {
                    SettingsSectionCard(title = stringResource(R.string.sec_ai_behavior)) {
                        Text(stringResource(R.string.context_scope), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                ContextScope.SELECTION_ONLY to R.string.scope_selection,
                                ContextScope.SURROUNDING_PARAGRAPH to R.string.scope_paragraph,
                                ContextScope.FULL_PAGE to R.string.scope_page
                            ).forEach { (scopeOpt, res) ->
                                FilterChip(
                                    selected = s.contextScope == scopeOpt,
                                    onClick = { viewModel.updateSettings { it.copy(contextScope = scopeOpt) } },
                                    label = { Text(stringResource(res)) }
                                )
                            }
                        }
                        SettingsSwitchRow(
                            title = stringResource(R.string.enable_ai_cache),
                            checked = s.enableAiCache,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(enableAiCache = c) } }
                        )
                        SettingsSwitchRow(
                            title = stringResource(R.string.enable_fallback_provider),
                            checked = s.enableFallbackProvider,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(enableFallbackProvider = c) } }
                        )
                        SettingsSwitchRow(
                            title = stringResource(R.string.enable_streaming),
                            checked = s.enableStreaming,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(enableStreaming = c) } }
                        )
                    }
                }
            }

            // Storage & Backup
            if (matches("backup", "storage", "cache", "export", "import", "reset", "پشتیبان", "کش")) {
                item {
                    SettingsSectionCard(title = stringResource(R.string.sec_storage_backup)) {
                        SettingsSwitchRow(
                            title = stringResource(R.string.strip_keys_backup),
                            checked = stripKeysOnExport,
                            onCheckedChange = { stripKeysOnExport = it }
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                scope.launch {
                                    pendingBackupJson = viewModel.exportBackupJson(stripKeysOnExport)
                                    exportBackupLauncher.launch("minab_pdf_backup.json")
                                }
                            }) { Text(stringResource(R.string.export_backup)) }

                            OutlinedButton(onClick = {
                                importBackupLauncher.launch(arrayOf("application/json"))
                            }) { Text(stringResource(R.string.import_backup)) }

                            OutlinedButton(onClick = { viewModel.clearCache() }) {
                                Text(stringResource(R.string.clear_ai_cache, state.cacheCount))
                            }

                            OutlinedButton(onClick = { viewModel.resetAllSettings() }) {
                                Text(stringResource(R.string.reset_all_settings))
                            }
                        }
                    }
                }
            }

            // Diagnostics, Updates & About
            if (matches("about", "license", "version", "log", "bug", "update", "درباره", "مجوز", "گزارش", "لاگ", "بروزرسانی")) {
                item {
                    SettingsSectionCard(title = stringResource(R.string.sec_about)) {
                        SettingsSwitchRow(
                            title = stringResource(R.string.auto_check_updates),
                            checked = s.autoCheckUpdates,
                            onCheckedChange = { c -> viewModel.updateSettings { it.copy(autoCheckUpdates = c) } }
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = viewModel::checkForUpdates,
                                enabled = !state.isCheckingUpdate
                            ) {
                                if (state.isCheckingUpdate) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(stringResource(R.string.check_updates))
                                }
                            }
                            OutlinedButton(onClick = onOpenLogs) {
                                Text(stringResource(R.string.bug_logs_title))
                            }
                        }
                        HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenAbout)
                                .padding(vertical = 4.dp)
                        ) {
                            Text(stringResource(R.string.about_app), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        }
                    }
                }
            }
        }
    }

    state.updateResult?.let { res ->
        when (res) {
            is UpdateCheckResult.UpdateAvailable -> {
                AlertDialog(
                    onDismissRequest = viewModel::dismissUpdateResult,
                    title = { Text("${stringResource(R.string.update_available_title)} (${res.release.tagName})") },
                    text = {
                        Text(res.release.notes.ifBlank { res.release.title })
                    },
                    confirmButton = {
                        Button(onClick = {
                            val target = res.release.apkDownloadUrl ?: res.release.releasePageUrl
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                            viewModel.dismissUpdateResult()
                        }) {
                            Text(stringResource(R.string.download_update))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissUpdateResult) {
                            Text(stringResource(R.string.close))
                        }
                    }
                )
            }
            is UpdateCheckResult.UpToDate -> {
                AlertDialog(
                    onDismissRequest = viewModel::dismissUpdateResult,
                    title = { Text(stringResource(R.string.up_to_date_title)) },
                    text = { Text("${res.currentVersion} (${res.latestVersion})") },
                    confirmButton = {
                        TextButton(onClick = viewModel::dismissUpdateResult) {
                            Text(stringResource(R.string.ok))
                        }
                    }
                )
            }
            is UpdateCheckResult.Error -> {
                AlertDialog(
                    onDismissRequest = viewModel::dismissUpdateResult,
                    title = { Text(stringResource(R.string.check_updates)) },
                    text = { Text(res.message) },
                    confirmButton = {
                        TextButton(onClick = viewModel::dismissUpdateResult) {
                            Text(stringResource(R.string.ok))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
