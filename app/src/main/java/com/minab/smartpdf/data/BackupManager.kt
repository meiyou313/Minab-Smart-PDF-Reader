package com.minab.smartpdf.data

import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AppSettings
import com.minab.smartpdf.domain.model.PdfAiNote
import com.minab.smartpdf.domain.model.PdfHighlight
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val settings: AppSettings,
    val providers: List<AiProviderConfig>,
    val actions: List<AiAction>
)

class BackupManager(private val json: Json) {

    fun exportBackupJson(
        settings: AppSettings,
        providers: List<AiProviderConfig>,
        actions: List<AiAction>,
        stripApiKeys: Boolean = true
    ): String {
        val safeProviders = if (stripApiKeys) {
            providers.map { it.copy(encryptedKeys = emptyList()) }
        } else {
            providers
        }
        val payload = BackupPayload(
            settings = settings,
            providers = safeProviders,
            actions = actions
        )
        return json.encodeToString(payload)
    }

    fun parseBackupJson(rawJson: String): BackupPayload =
        json.decodeFromString<BackupPayload>(rawJson)

    fun exportBookNotesMarkdown(
        bookTitle: String,
        highlights: List<PdfHighlight>,
        notes: List<PdfAiNote>
    ): String = buildString {
        append("# ").append(bookTitle.ifBlank { "PDF Study Notes" }).append("\n\n")
        if (highlights.isNotEmpty()) {
            append("## Highlights\n\n")
            highlights.sortedBy { it.pageNumber }.forEach { h ->
                append("- **Page ").append(h.pageNumber).append(":** ")
                    .append(h.selectedText.trim()).append("\n")
            }
            append("\n")
        }
        if (notes.isNotEmpty()) {
            append("## AI Study Notes\n\n")
            notes.sortedBy { it.pageNumber }.forEach { n ->
                append("### Page ").append(n.pageNumber).append(" — ")
                    .append(n.actionTitle).append("\n")
                if (n.quotedText.isNotBlank()) {
                    append("> ").append(n.quotedText.trim().replace("\n", "\n> ")).append("\n\n")
                }
                append(n.aiResponseMarkdown.trim()).append("\n\n")
                append("*Model: ").append(n.providerName).append(" / ").append(n.modelId).append("*\n\n---\n\n")
            }
        }
        if (highlights.isEmpty() && notes.isEmpty()) {
            append("_No highlights or AI notes saved for this document yet._\n")
        }
    }
}
