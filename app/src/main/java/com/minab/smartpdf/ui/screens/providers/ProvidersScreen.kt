package com.minab.smartpdf.ui.screens.providers

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minab.smartpdf.R
import com.minab.smartpdf.domain.model.AiModelInfo
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiProviderType
import com.minab.smartpdf.domain.model.ConnectionTestResult
import com.minab.smartpdf.domain.model.ProxyConfig
import com.minab.smartpdf.domain.model.ProxyType
import java.util.Locale

private val VerifiedGreen = Color(0xFF16A34A)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProvidersScreen(
    onBack: () -> Unit,
    viewModel: ProvidersViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var expandedProviderId by remember { mutableStateOf<String?>("gemini-default") }
    var modelPickerProvider by remember { mutableStateOf<AiProviderConfig?>(null) }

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
            // Top summary / Google AI Studio banner
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.gemini_guide_banner),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                            }) {
                                Icon(Icons.Default.Key, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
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

            // Collapsible Network Proxy Card
            item {
                CollapsibleProxyCard(
                    proxyConfig = state.settings.proxyConfig,
                    onSave = viewModel::saveProxyConfig
                )
            }

            // Collapsible Provider Accordion Cards
            items(state.providers, key = { it.id }) { provider ->
                val decryptedKeysText = remember(provider.id, provider.encryptedKeys) {
                    viewModel.decryptKeysText(provider)
                }
                val isExpanded = expandedProviderId == provider.id
                CollapsibleProviderCard(
                    provider = provider,
                    initialKeysText = decryptedKeysText,
                    isExpanded = isExpanded,
                    testResult = state.testResults[provider.id],
                    isTesting = provider.id in state.testingProviderIds,
                    isFetching = provider.id in state.fetchingProviderIds,
                    onToggleExpand = {
                        expandedProviderId = if (isExpanded) null else provider.id
                    },
                    onSave = { updated, keys -> viewModel.saveProvider(updated, keys) },
                    onVerifyAndSave = { updated, keys -> viewModel.verifyAndSaveProvider(updated, keys) },
                    onOpenModelPicker = { currentModel ->
                        modelPickerProvider = provider.copy(selectedModel = currentModel)
                    },
                    onSetDefault = { viewModel.setDefaultProvider(provider.id) },
                    onToggleEnabled = { viewModel.toggleEnabled(provider) },
                    onToggleFallback = { viewModel.toggleFallback(provider) },
                    onFetchModels = { viewModel.fetchModels(provider) },
                    onDelete = if (provider.id.startsWith("custom-")) {
                        { viewModel.deleteProvider(provider.id) }
                    } else null
                )
            }
        }
    }

    // Modern Searchable Model Picker BottomSheet (with always-editable Custom Model ID)
    modelPickerProvider?.let { target ->
        ModelPickerBottomSheet(
            provider = target,
            onSelectOrEditModel = { chosenId ->
                val keys = viewModel.decryptKeysText(target)
                viewModel.saveProvider(target.copy(selectedModel = chosenId), keys)
                modelPickerProvider = null
            },
            onRefreshModels = { viewModel.fetchModels(target) },
            onDismiss = { modelPickerProvider = null }
        )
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
private fun CollapsibleProxyCard(
    proxyConfig: ProxyConfig,
    onSave: (ProxyConfig) -> Unit
) {
    var expanded by remember { mutableStateOf(proxyConfig.type != ProxyType.DIRECT) }
    var type by remember(proxyConfig) { mutableStateOf(proxyConfig.type) }
    var host by remember(proxyConfig) { mutableStateOf(proxyConfig.host) }
    var port by remember(proxyConfig) { mutableStateOf(proxyConfig.port.toString()) }
    var user by remember(proxyConfig) { mutableStateOf(proxyConfig.username) }
    var pass by remember(proxyConfig) { mutableStateOf(proxyConfig.password) }
    val chevronAngle by animateFloatAsState(if (expanded) 180f else 0f, label = "proxyChevron")

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Language, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.proxy_settings), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (proxyConfig.type == ProxyType.DIRECT) "DIRECT" else "${proxyConfig.type.name} • ${proxyConfig.host}:${proxyConfig.port}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (proxyConfig.type == ProxyType.DIRECT) MaterialTheme.colorScheme.onSurfaceVariant else VerifiedGreen
                    )
                }
                Icon(Icons.Default.ExpandMore, null, modifier = Modifier.rotate(chevronAngle))
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProxyType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollapsibleProviderCard(
    provider: AiProviderConfig,
    initialKeysText: String,
    isExpanded: Boolean,
    testResult: ConnectionTestResult?,
    isTesting: Boolean,
    isFetching: Boolean,
    onToggleExpand: () -> Unit,
    onSave: (AiProviderConfig, String) -> Unit,
    onVerifyAndSave: (AiProviderConfig, String) -> Unit,
    onOpenModelPicker: (String) -> Unit,
    onSetDefault: () -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleFallback: () -> Unit,
    onFetchModels: () -> Unit,
    onDelete: (() -> Unit)?
) {
    var keysText by remember(provider.id, initialKeysText) { mutableStateOf(initialKeysText) }
    var showKeys by remember { mutableStateOf(false) }
    var baseUrl by remember(provider.id, provider.baseUrl) { mutableStateOf(provider.baseUrl) }
    var modelId by remember(provider.id, provider.selectedModel) { mutableStateOf(provider.selectedModel) }
    var temperature by remember(provider.id, provider.temperature) { mutableFloatStateOf(provider.temperature) }
    var showAdvanced by remember { mutableStateOf(false) }

    val chevronAngle by animateFloatAsState(if (isExpanded) 180f else 0f, label = "providerChevron")
    val hasError = testResult != null && !testResult.success
    val isVerifiedNow = (testResult?.success == true) || (provider.isVerified && !hasError && provider.encryptedKeys.isNotEmpty())

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isExpanded) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Collapsed Header Row (always visible)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isVerifiedNow) VerifiedGreen.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isVerifiedNow) {
                        Icon(Icons.Default.CheckCircle, null, tint = VerifiedGreen, modifier = Modifier.size(22.dp))
                    } else if (hasError) {
                        Icon(Icons.Default.Error, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
                    } else {
                        Text(
                            text = provider.displayName.take(1).uppercase(),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = provider.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (provider.isDefault) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = stringResource(R.string.set_default),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(2.dp))

                    val statusText = when {
                        isVerifiedNow && provider.lastLatencyMs > 0 ->
                            "${stringResource(R.string.verified_badge)} • ${provider.lastLatencyMs}ms • $modelId"
                        isVerifiedNow -> "${stringResource(R.string.verified_badge)} • $modelId"
                        hasError -> testResult?.message ?: "Error"
                        provider.encryptedKeys.isNotEmpty() -> "${stringResource(R.string.key_saved_unverified)} • $modelId"
                        else -> "${stringResource(R.string.key_not_configured)} • $modelId"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            isVerifiedNow -> VerifiedGreen
                            hasError -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(checked = provider.isEnabled, onCheckedChange = { onToggleEnabled() })
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.ExpandMore, null, modifier = Modifier.rotate(chevronAngle))
            }

            // Expanded Body
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider()

                    // API Key Field with Eye toggle + Verify button
                    OutlinedTextField(
                        value = keysText,
                        onValueChange = { keysText = it },
                        label = { Text(stringResource(R.string.api_keys_hint)) },
                        visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isVerifiedNow) {
                                    Icon(
                                        Icons.Default.Verified,
                                        contentDescription = stringResource(R.string.verified_badge),
                                        tint = VerifiedGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { showKeys = !showKeys }) {
                                    Icon(
                                        if (showKeys) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null
                                    )
                                }
                            }
                        },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                onVerifyAndSave(
                                    provider.copy(
                                        baseUrl = baseUrl.trim(),
                                        selectedModel = modelId.trim(),
                                        temperature = temperature
                                    ),
                                    keysText
                                )
                            },
                            enabled = !isTesting,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                            } else if (isVerifiedNow) {
                                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                if (isVerifiedNow) stringResource(R.string.verified_badge)
                                else stringResource(R.string.verify_and_save_key)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                onSave(
                                    provider.copy(
                                        baseUrl = baseUrl.trim(),
                                        selectedModel = modelId.trim(),
                                        temperature = temperature
                                    ),
                                    keysText
                                )
                            }
                        ) {
                            Text(stringResource(R.string.save))
                        }
                    }

                    // Always-editable Model ID field + modern dropdown arrow to open Searchable Picker
                    OutlinedTextField(
                        value = modelId,
                        onValueChange = { modelId = it },
                        label = { Text(stringResource(R.string.model_id)) },
                        singleLine = true,
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        onSave(provider.copy(baseUrl = baseUrl.trim(), selectedModel = modelId.trim()), keysText)
                                        onFetchModels()
                                    },
                                    enabled = !isFetching
                                ) {
                                    if (isFetching) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.fetch_models))
                                    }
                                }
                                IconButton(onClick = { onOpenModelPicker(modelId) }) {
                                    Icon(Icons.Default.ExpandMore, contentDescription = stringResource(R.string.choose_model))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Quick Role Chips + Advanced Toggle
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        AssistChip(
                            onClick = { showAdvanced = !showAdvanced },
                            leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(16.dp)) },
                            label = { Text(stringResource(R.string.advanced_options)) }
                        )
                        if (onDelete != null) {
                            AssistChip(
                                onClick = onDelete,
                                leadingIcon = { Icon(Icons.Default.Delete, null, Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.delete)) }
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = baseUrl,
                                onValueChange = { baseUrl = it },
                                label = { Text(stringResource(R.string.base_url)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Temperature: ${String.format(Locale.US, "%.2f", temperature)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = temperature,
                                onValueChange = { temperature = it },
                                valueRange = 0f..1.5f
                            )
                        }
                    }

                    if (testResult != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (testResult.success) VerifiedGreen.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            ) {
                                Icon(
                                    if (testResult.success) Icons.Default.CheckCircle else Icons.Default.Error,
                                    contentDescription = null,
                                    tint = if (testResult.success) VerifiedGreen else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (testResult.latencyMs > 0) "${testResult.message} (${testResult.latencyMs}ms)" else testResult.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (testResult.success) VerifiedGreen else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelPickerBottomSheet(
    provider: AiProviderConfig,
    onSelectOrEditModel: (String) -> Unit,
    onRefreshModels: () -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var customInput by remember(provider.selectedModel) { mutableStateOf(provider.selectedModel) }
    val models: List<AiModelInfo> = provider.availableModels.ifEmpty {
        listOf(AiModelInfo(provider.selectedModel, provider.selectedModel))
    }
    val filtered = models.filter {
        search.isBlank() ||
            it.id.contains(search, ignoreCase = true) ||
            it.displayName.contains(search, ignoreCase = true)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${provider.displayName} — ${stringResource(R.string.choose_model)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRefreshModels) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.fetch_models))
                }
            }

            // Always-editable Custom Model ID bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it },
                    label = { Text(stringResource(R.string.custom_model_id)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { if (customInput.isNotBlank()) onSelectOrEditModel(customInput.trim()) },
                    enabled = customInput.isNotBlank()
                ) {
                    Text(stringResource(R.string.save))
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(stringResource(R.string.search)) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.id }) { m ->
                    val selected = m.id == provider.selectedModel
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectOrEditModel(m.id) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.displayName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = buildString {
                                        append(m.id)
                                        if (m.supportsVision) append(" • Vision")
                                        if (m.supportsThinking) append(" • Thinking")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
