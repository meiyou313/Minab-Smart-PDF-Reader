package com.minab.smartpdf.ui.screens.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minab.smartpdf.R
import com.minab.smartpdf.core.PromptTemplateEngine
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AppSettings
import com.minab.smartpdf.domain.model.DifficultyLevel
import com.minab.smartpdf.domain.model.ResponseLength
import com.minab.smartpdf.ui.components.AiRichContentView
import com.minab.smartpdf.ui.components.localizedTitle
import com.minab.smartpdf.ui.theme.toRendererToken
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiResultPanelContent(
    panel: AiPanelState,
    providers: List<AiProviderConfig>,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onStop: () -> Unit,
    onRegenerate: () -> Unit,
    onDifficultyChange: (DifficultyLevel) -> Unit,
    onLengthChange: (ResponseLength) -> Unit,
    onSwitchProviderModel: (AiProviderConfig, String) -> Unit,
    onSendFollowUp: (String) -> Unit,
    onPinNote: () -> Unit,
    onSaveFlashcards: suspend () -> Int,
    onAcceptPrivacy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    val themeToken = settings.themeMode.toRendererToken(systemDark)
    val fontSizePx = (15 * settings.aiResponseFontScale).roundToInt().coerceIn(12, 24)

    var followUpInput by remember { mutableStateOf("") }
    var showModelPicker by remember { mutableStateOf(false) }

    if (panel.showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.privacy_notice_title)) },
            text = { Text(stringResource(R.string.privacy_notice_body)) },
            confirmButton = {
                Button(onClick = onAcceptPrivacy) {
                    Text(stringResource(R.string.privacy_notice_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Header row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = panel.activeAction?.localizedTitle(settings.appLanguage)
                        ?: stringResource(R.string.ai_assistant),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Box {
                    TextButton(
                        onClick = { showModelPicker = true },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${panel.activeProvider?.displayName ?: "AI"} • ${panel.activeModelId.ifBlank { "default" }}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = showModelPicker,
                        onDismissRequest = { showModelPicker = false }
                    ) {
                        providers.forEach { p ->
                            val models = p.availableModels.map { it.id }.ifEmpty { listOf(p.selectedModel) }
                            models.take(8).forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("${p.displayName} — $m") },
                                    onClick = {
                                        showModelPicker = false
                                        onSwitchProviderModel(p, m)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (panel.isStreaming) {
                IconButton(onClick = onStop) {
                    Icon(Icons.Default.Stop, contentDescription = stringResource(R.string.stop_generation))
                }
            } else {
                IconButton(onClick = onRegenerate) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.regenerate))
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
            }
        }

        if (panel.isStreaming) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            // Quote or Snip indicator
            if (panel.selectedText.isNotBlank() || panel.snippedImageBase64 != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (panel.snippedImageBase64 != null) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = panel.selectedText.ifBlank { stringResource(R.string.snip_region) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // 5-step Difficulty Slider + Length Chips
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = PromptTemplateEngine.difficultyDescription(panel.difficulty, settings.appLanguage)
                        .substringBefore(" ("),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        val prev = (panel.difficulty.stepIndex - 1).coerceAtLeast(0)
                        onDifficultyChange(DifficultyLevel.entries[prev])
                    },
                    enabled = panel.difficulty.stepIndex > 0 && !panel.isStreaming
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(stringResource(R.string.simpler), modifier = Modifier.padding(start = 2.dp))
                }
                TextButton(
                    onClick = {
                        val next = (panel.difficulty.stepIndex + 1).coerceAtMost(DifficultyLevel.entries.lastIndex)
                        onDifficultyChange(DifficultyLevel.entries[next])
                    },
                    enabled = panel.difficulty.stepIndex < DifficultyLevel.entries.lastIndex && !panel.isStreaming
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(stringResource(R.string.deeper), modifier = Modifier.padding(start = 2.dp))
                }
            }

            var sliderPos by remember(panel.difficulty) { mutableStateOf(panel.difficulty.stepIndex.toFloat()) }
            Slider(
                value = sliderPos,
                onValueChange = { sliderPos = it },
                onValueChangeFinished = {
                    val idx = sliderPos.roundToInt().coerceIn(0, DifficultyLevel.entries.lastIndex)
                    val target = DifficultyLevel.entries[idx]
                    if (target != panel.difficulty) onDifficultyChange(target)
                },
                valueRange = 0f..4f,
                steps = 3,
                enabled = !panel.isStreaming
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    ResponseLength.SHORT to R.string.length_short,
                    ResponseLength.MEDIUM to R.string.length_medium,
                    ResponseLength.DETAILED to R.string.length_detailed
                ).forEach { (len, labelRes) ->
                    FilterChip(
                        selected = panel.responseLength == len,
                        onClick = { if (!panel.isStreaming) onLengthChange(len) },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))

            if (panel.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = panel.errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (panel.responseMarkdown.isNotBlank()) {
                AiRichContentView(
                    markdown = panel.responseMarkdown,
                    isStreaming = panel.isStreaming,
                    themeToken = themeToken,
                    fontSizePx = fontSizePx
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider()

        // Action footer: Copy, Share, Pin Note, Save Flashcards
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            AssistChip(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("AI Response", panel.responseMarkdown))
                    Toast.makeText(context, context.getString(R.string.copied_to_clipboard), Toast.LENGTH_SHORT).show()
                },
                leadingIcon = { Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp)) },
                label = { Text(stringResource(R.string.copy)) },
                enabled = panel.responseMarkdown.isNotBlank()
            )
            AssistChip(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, panel.responseMarkdown)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, null))
                },
                leadingIcon = { Icon(Icons.Default.Share, null, Modifier.size(16.dp)) },
                label = { Text(stringResource(R.string.share)) },
                enabled = panel.responseMarkdown.isNotBlank()
            )
            AssistChip(
                onClick = {
                    onPinNote()
                    Toast.makeText(context, context.getString(R.string.pinned_to_page, panel.pageNumber), Toast.LENGTH_SHORT).show()
                },
                leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, Modifier.size(16.dp)) },
                label = { Text(stringResource(R.string.pin_as_note)) },
                enabled = panel.responseMarkdown.isNotBlank() && !panel.isStreaming
            )
            AssistChip(
                onClick = {
                    scope.launch {
                        val count = onSaveFlashcards()
                        val msg = if (count > 0) {
                            context.getString(R.string.saved_flashcards_count, count)
                        } else {
                            context.getString(R.string.no_flashcards_found)
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                leadingIcon = { Icon(Icons.Default.Style, null, Modifier.size(16.dp)) },
                label = { Text(stringResource(R.string.save_flashcards)) },
                enabled = panel.responseMarkdown.isNotBlank() && !panel.isStreaming
            )
        }

        // Quick follow-up chips
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                R.string.chip_simpler,
                R.string.chip_example,
                R.string.chip_diagram,
                R.string.chip_quiz
            ).forEach { chipRes ->
                val chipText = stringResource(chipRes)
                AssistChip(
                    onClick = { if (!panel.isStreaming) onSendFollowUp(chipText) },
                    label = { Text(chipText, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = followUpInput,
                onValueChange = { followUpInput = it },
                placeholder = { Text(stringResource(R.string.ask_followup_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val q = followUpInput
                    followUpInput = ""
                    onSendFollowUp(q)
                },
                enabled = followUpInput.isNotBlank() && !panel.isStreaming
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.send))
            }
        }
    }
}
