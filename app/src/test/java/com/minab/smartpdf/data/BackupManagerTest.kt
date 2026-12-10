package com.minab.smartpdf.data

import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiProviderType
import com.minab.smartpdf.domain.model.AppLanguage
import com.minab.smartpdf.domain.model.AppSettings
import com.minab.smartpdf.domain.model.PdfAiNote
import com.minab.smartpdf.domain.model.PdfHighlight
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val manager = BackupManager(json)

    @Test
    fun exportBackup_stripsApiKeysByDefaultAndRoundTrips() {
        val settings = AppSettings(appLanguage = AppLanguage.FA, aiOutputLanguage = AppLanguage.EN)
        val providers = listOf(
            AiProviderConfig(
                id = "gemini-default",
                displayName = "Gemini",
                type = AiProviderType.GEMINI,
                baseUrl = "https://generativelanguage.googleapis.com",
                encryptedKeys = listOf("ENC_V1:secret_payload"),
                selectedModel = "gemini-2.5-flash"
            )
        )
        val actions = DefaultAiActions.defaultActions().take(2)

        val raw = manager.exportBackupJson(settings, providers, actions, stripApiKeys = true)
        assertFalse(raw.contains("secret_payload"))

        val parsed = manager.parseBackupJson(raw)
        assertEquals(AppLanguage.FA, parsed.settings.appLanguage)
        assertEquals(AppLanguage.EN, parsed.settings.aiOutputLanguage)
        assertTrue(parsed.providers.first().encryptedKeys.isEmpty())
        assertEquals(2, parsed.actions.size)
    }

    @Test
    fun exportBookNotesMarkdown_formatsHighlightsAndAiNotes() {
        val md = manager.exportBookNotesMarkdown(
            bookTitle = "Deep Learning",
            highlights = listOf(PdfHighlight(1, "u", 5, "Backpropagation computes gradients.", "#FACC15", "[]", 0L)),
            notes = listOf(PdfAiNote(1, "u", 5, "Chain rule", "Quick Explain", "Multiply local derivatives.", "Gemini", "gemini-2.5-flash", 0L))
        )
        assertTrue(md.contains("# Deep Learning"))
        assertTrue(md.contains("Page 5"))
        assertTrue(md.contains("Backpropagation computes gradients."))
        assertTrue(md.contains("Multiply local derivatives."))
    }
}
