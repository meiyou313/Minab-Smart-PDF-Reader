package com.minab.smartpdf.ui.screens.providers

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minab.smartpdf.R
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiProviderType
import com.minab.smartpdf.domain.model.ProxyConfig
import com.minab.smartpdf.domain.model.ProxyType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProvidersScreen(
    onBack: () -> Unit,
    viewModel: ProvidersViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.providers_title), fontWeight = FontWeight.Bold) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_provider))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Google AI Studio helper banner + monthly tokens
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.gemini_guide_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                            }) {
                                Icon(Icons.Default.Key, null, modifier = Modifier.padding(end = 6.dp))
                                Text(stringResource(R.string.get_gemini_key))
                            }
                            Text(
                                text = stringResource(
                                    R.string.monthly_tokens,
                                    state.settings.monthlyInputTokens,
                                    state.settings.monthlyOutputTokens
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // Network Proxy Card (HTTP / SOCKS5)
            item {
                ProxySettingsCard(
                    proxyConfig = state.settings.proxyConfig,
                    onSave = viewModel::saveProxyConfig
                )
            }

            // Provider Cards
            items(state.providers, key = { it.id }) { provider ->
                val decryptedKeysText = remember(provider.id, provider.encryptedKeys) {
                    viewModel.decryptKeysText(provider)
                }
                ProviderCard(
                    provider = provider,
                    initialKeysText = decryptedKeysText,
                    testResult = state.testResults[provider.id],
                    isTesting = provider.id in state.testingProviderIds,
                    isFetching = provider.id in state.fetchingProviderIds,
                    onSave = { updated, keys -> viewModel.saveProvider(updated, keys) },
                    onSetDefault = { viewModel.setDefaultProvider(provider.id) },
                    onToggleEnabled = { viewModel.toggleEnabled(provider) },
                    onToggleFallback = { viewModel.toggleFallback(provider) },
                    onFetchModels = { viewModel.fetchModels(provider) },
                    onTestConnection = { viewModel.testConnection(provider) },
                    onDelete = if (provider.id.startsWith("custom-")) {
                        { viewModel.deleteProvider(provider.id) }
                    } else null
                )
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(AiProviderType.CUSTOM_OPENAI) }
        var baseUrl by remember { mutableStateOf("http://127.0.0.1:11434/v1") }
        var modelId by remember { mutableStateOf("llama3.2") }
        var keys by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.add_provider)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.provider_name)) }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AiProviderType.CUSTOM_OPENAI, AiProviderType.DEEPSEEK, AiProviderType.GROQ).forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = {
                                    type = t
                                    baseUrl = when (t) {
                                        AiProviderType.DEEPSEEK -> "https://api.deepseek.com/v1"
                                        AiProviderType.GROQ -> "https://api.groq.com/openai/v1"
                                        else -> "http://127.0.0.1:11434/v1"
                                    }
                                },
                                label = { Text(t.name) }
                            )
                        }
                    }
                    OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text(stringResource(R.string.base_url)) }, singleLine = true)
                    OutlinedTextField(value = modelId, onValueChange = { modelId = it }, label = { Text(stringResource(R.string.model_id)) }, singleLine = true)
                    OutlinedTextField(value = keys, onValueChange = { keys = it }, label = { Text(stringResource(R.string.api_keys_hint)) })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCustomProvider(name, type, baseUrl, modelId, keys)
                    showAddDialog = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProxySettingsCard(
    proxyConfig: ProxyConfig,
    onSave: (ProxyConfig) -> Unit
) {
    var type by remember(proxyConfig) { mutableStateOf(proxyConfig.type) }
    var host by remember(proxyConfig) { mutableStateOf(proxyConfig.host) }
    var port by remember(proxyConfig) { mutableStateOf(proxyConfig.port.toString()) }
    var user by remember(proxyConfig) { mutableStateOf(proxyConfig.username) }
    var pass by remember(proxyConfig) { mutableStateOf(proxyConfig.password) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.proxy_settings), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProxyType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { type = t },
                        label = { Text(t.name) }
                    )
                }
            }
            if (type != ProxyType.DIRECT) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text(stringResource(R.string.proxy_host)) },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.proxy_port)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it },
                        label = { Text(stringResource(R.string.proxy_user)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text(stringResource(R.string.proxy_pass)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Button(
                onClick = {
                    onSave(
                        ProxyConfig(
                            type = type,
                            host = host.trim(),
                            port = port.toIntOrNull() ?: 10808,
                            username = user.trim(),
                            password = pass
                        )
                    )
                }
            ) {
                Text(stringResource(R.string.save))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderCard(
    provider: AiProviderConfig,
    initialKeysText: String,
    testResult: com.minab.smartpdf.domain.model.ConnectionTestResult?,
    isTesting: Boolean,
    isFetching: Boolean,
    onSave: (AiProviderConfig, String) -> Unit,
    onSetDefault: () -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleFallback: () -> Unit,
    onFetchModels: () -> Unit,
    onTestConnection: () -> Unit,
    onDelete: (() -> Unit)?
) {
    var keysText by remember(provider.id, initialKeysText) { mutableStateOf(initialKeysText) }
    var baseUrl by remember(provider.id, provider.baseUrl) { mutableStateOf(provider.baseUrl) }
    var modelId by remember(provider.id, provider.selectedModel) { mutableStateOf(provider.selectedModel) }
    var showModelMenu by remember { mutableStateOf(false) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(provider.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(provider.type.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                    }
                }
                Switch(checked = provider.isEnabled, onCheckedChange = { onToggleEnabled() })
            }

            OutlinedTextField(
                value = keysText,
                onValueChange = { keysText = it },
                label = { Text(stringResource(R.string.api_keys_hint)) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text(stringResource(R.string.base_url)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text(stringResource(R.string.model_id)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (provider.availableModels.isNotEmpty()) {
                    Box {
                        TextButton(onClick = { showModelMenu = true }) { Text("▾") }
                        DropdownMenu(expanded = showModelMenu, onDismissRequest = { showModelMenu = false }) {
                            provider.availableModels.take(25).forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("${m.displayName} (${m.id})") },
                                    onClick = {
                                        modelId = m.id
                                        showModelMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    onSave(provider.copy(baseUrl = baseUrl.trim(), selectedModel = modelId.trim()), keysText)
                }) { Text(stringResource(R.string.save)) }

                OutlinedButton(
                    onClick = {
                        onSave(provider.copy(baseUrl = baseUrl.trim(), selectedModel = modelId.trim()), keysText)
                        onFetchModels()
                    },
                    enabled = !isFetching
                ) {
                    if (isFetching) CircularProgressIndicator(modifier = Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Refresh, null, modifier = Modifier.padding(end = 4.dp))
                    Text(stringResource(R.string.fetch_models))
                }

                OutlinedButton(
                    onClick = {
                        onSave(provider.copy(baseUrl = baseUrl.trim(), selectedModel = modelId.trim()), keysText)
                        onTestConnection()
                    },
                    enabled = !isTesting
                ) {
                    if (isTesting) CircularProgressIndicator(modifier = Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
                    else Text(stringResource(R.string.test_connection))
                }
            }

            HorizontalDivider()

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = provider.isDefault,
                    onClick = onSetDefault,
                    label = { Text(stringResource(R.string.set_default)) }
                )
                FilterChip(
                    selected = provider.isFallback,
                    onClick = onToggleFallback,
                    label = { Text(stringResource(R.string.enable_fallback)) }
                )
            }

            if (testResult != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (testResult.success) Icons.Default.CheckCircle else Icons.Default.Error,
                        contentDescription = null,
                        tint = if (testResult.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (testResult.latencyMs > 0) "${testResult.message} • ${testResult.latencyMs}ms" else testResult.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (testResult.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
