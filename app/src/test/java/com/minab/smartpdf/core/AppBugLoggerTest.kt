package com.minab.smartpdf.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBugLoggerTest {

    @Test
    fun redactSecrets_masksApiKeysAndBearerTokens() {
        val raw = "Failed call with AIzaSyAbCdEfGhIjKlMnOpQrStUvWxYz123456 and sk-proj-1234567890abcdef123456 and Bearer my_secret_jwt_token_value"
        val clean = AppBugLogger.redactSecrets(raw)
        assertFalse(clean.contains("AIzaSyAbCd"))
        assertFalse(clean.contains("1234567890abcdef"))
        assertFalse(clean.contains("my_secret_jwt_token_value"))
        assertTrue(clean.contains("REDACTED"))
    }

    @Test
    fun formatAsTextReport_includesHeaderAndEntries() {
        val entries = listOf(
            BugLogEntry(
                timestampMs = 1_700_000_000_000L,
                level = BugLogLevel.ERROR,
                category = "PDF",
                title = "Worker init failed",
                details = "line 1\nline 2"
            )
        )
        val report = AppBugLogger.formatAsTextReport("0.1.2-beta", "WebView 120", entries)
        assertTrue(report.contains("Minab Smart PDF Reader Diagnostic Log"))
        assertTrue(report.contains("0.1.2-beta"))
        assertTrue(report.contains("[ERROR] [PDF] Worker init failed"))
        assertTrue(report.contains("    line 1"))
    }
}
