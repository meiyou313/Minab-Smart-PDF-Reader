package com.minab.smartpdf.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minab.smartpdf.R
import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiActionCategory
import com.minab.smartpdf.ui.components.actionIcon
import com.minab.smartpdf.ui.components.localizedLabel
import com.minab.smartpdf.ui.components.localizedTitle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SelectionMenuManagerScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lang = state.settings.appLanguage

    var editingAction by remember { mutableStateOf<AiAction?>(null) }
    var showAddCustom by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.manage_selection_menu), fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = viewModel::resetActionsToDefault) {
                        Icon(Icons.Default.RestartAlt, contentDescription = stringResource(R.string.reset_defaults))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddCustom = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_custom_action))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            items(state.actions, key = { it.id }) { action ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Icon(actionIcon(action.iconName), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                        ) {
                            Text(action.localizedTitle(lang), fontWeight = FontWeight.Medium)
                            Text(
                                action.category.localizedLabel(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.moveAction(action, up = true) }) {
                            Icon(Icons.Default.ArrowUpward, null)
                        }
                        IconButton(onClick = { viewModel.moveAction(action, up = false) }) {
                            Icon(Icons.Default.ArrowDownward, null)
                        }
                        IconButton(onClick = { viewModel.toggleActionPinned(action) }) {
                            Icon(
                                Icons.Default.PushPin,
                                contentDescription = stringResource(R.string.pin_quick_bar),
                                tint = if (action.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(onClick = { editingAction = action }) {
                            Icon(Icons.Default.Edit, null)
                        }
                        if (action.isCustom) {
                            IconButton(onClick = { viewModel.deleteCustomAction(action.id) }) {
                                Icon(Icons.Default.Delete, null)
                            }
                        }
                        Switch(checked = action.isEnabled, onCheckedChange = { viewModel.toggleActionEnabled(action) })
                    }
                }
            }
        }
    }

    editingAction?.let { action ->
        var title by remember(action) { mutableStateOf(action.localizedTitle(lang)) }
        var prompt by remember(action) { mutableStateOf(action.promptTemplate) }

        AlertDialog(
            onDismissRequest = { editingAction = null },
            title = { Text(action.localizedTitle(lang)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.action_title)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text(stringResource(R.string.prompt_template)) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("{{selection}}", "{{context}}", "{{target_language}}", "{{difficulty}}", "{{page_number}}", "{{book_title}}").forEach { v ->
                            AssistChip(onClick = { prompt += " $v" }, label = { Text(v, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateActionPrompt(action, title, prompt)
                    editingAction = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingAction = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showAddCustom) {
        var title by remember { mutableStateOf("") }
        var prompt by remember { mutableStateOf("Analyze the following text in {{target_language}}:\n{{selection}}") }
        var category by remember { mutableStateOf(AiActionCategory.UNDERSTAND_TRANSLATE) }

        AlertDialog(
            onDismissRequest = { showAddCustom = false },
            title = { Text(stringResource(R.string.add_custom_action)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.action_title)) },
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AiActionCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.localizedLabel(lang), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text(stringResource(R.string.prompt_template)) },
                        minLines = 3,
                        maxLines = 6
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCustomAction(title, prompt, category)
                    showAddCustom = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddCustom = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
