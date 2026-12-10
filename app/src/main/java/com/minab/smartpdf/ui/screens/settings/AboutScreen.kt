package com.minab.smartpdf.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minab.smartpdf.BuildConfig
import com.minab.smartpdf.R
import com.minab.smartpdf.core.UpdateCheckResult

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenLogs: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.about_app), fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = viewModel::checkForUpdates,
                            enabled = !state.isCheckingUpdate
                        ) {
                            if (state.isCheckingUpdate) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Text(stringResource(R.string.check_updates))
                            }
                        }
                        OutlinedButton(onClick = onOpenLogs) {
                            Text(stringResource(R.string.bug_logs_title))
                        }
                        OutlinedButton(onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/meiyou313/Minab-Smart-PDF-Reader"))
                            )
                        }) {
                            Text("GitHub")
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Open-Source Libraries", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("• Mozilla PDF.js — Apache License 2.0")
                    Text("• KaTeX, Marked, Mermaid, Chart.js, Highlight.js — MIT / BSD-3-Clause")
                    Text("• Vazirmatn Font — SIL Open Font License 1.1")
                    Text("• Jetpack Compose, Room, DataStore, Hilt, OkHttp, Kotlinx Serialization — Apache 2.0")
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
                    text = { Text(res.release.notes.ifBlank { res.release.title }) },
                    confirmButton = {
                        Button(onClick = {
                            val target = res.release.apkDownloadUrl ?: res.release.releasePageUrl
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                            viewModel.dismissUpdateResult()
                        }) { Text(stringResource(R.string.download_update)) }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissUpdateResult) { Text(stringResource(R.string.close)) }
                    }
                )
            }
            is UpdateCheckResult.UpToDate -> {
                AlertDialog(
                    onDismissRequest = viewModel::dismissUpdateResult,
                    title = { Text(stringResource(R.string.up_to_date_title)) },
                    text = { Text("${res.currentVersion} (${res.latestVersion})") },
                    confirmButton = {
                        TextButton(onClick = viewModel::dismissUpdateResult) { Text(stringResource(R.string.ok)) }
                    }
                )
            }
            is UpdateCheckResult.Error -> {
                AlertDialog(
                    onDismissRequest = viewModel::dismissUpdateResult,
                    title = { Text(stringResource(R.string.check_updates)) },
                    text = { Text(res.message) },
                    confirmButton = {
                        TextButton(onClick = viewModel::dismissUpdateResult) { Text(stringResource(R.string.ok)) }
                    }
                )
            }
        }
    }
}
