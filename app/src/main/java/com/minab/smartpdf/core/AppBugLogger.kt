package com.minab.smartpdf.core

import android.content.Context
import android.os.Build
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class BugLogLevel { INFO, WARN, ERROR }

data class BugLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMs: Long = System.currentTimeMillis(),
    val level: BugLogLevel = BugLogLevel.INFO,
    val category: String = "APP",
    val title: String = "",
    val details: String = ""
)

object AppBugLogger {

    private const val MAX_ENTRIES = 500
    private const val LOG_FILE_NAME = "minab_bug_logs.json"

    private val lock = Any()
    private val _entries = MutableStateFlow<List<BugLogEntry>>(emptyList())
    val entries: StateFlow<List<BugLogEntry>> = _entries.asStateFlow()

    @Volatile
    private var logFile: File? = null

    @Volatile
    private var crashHandlerInstalled = false

    fun init(context: Context) {
        synchronized(lock) {
            if (logFile == null) {
                logFile = File(context.filesDir, LOG_FILE_NAME)
            }
            _entries.value = readFromFileLocked(logFile)
        }
    }

    fun installCrashHandler(context: Context) {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                init(appContext)
                e(
                    category = "CRASH",
                    title = "Uncaught exception on ${thread.name}",
                    details = throwable.stackTraceToString().take(4000)
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun i(category: String, title: String, details: String = "") =
        log(BugLogLevel.INFO, category, title, details)

    fun w(category: String, title: String, details: String = "") =
        log(BugLogLevel.WARN, category, title, details)

    fun e(category: String, title: String, details: String = "") =
        log(BugLogLevel.ERROR, category, title, details)

    fun log(level: BugLogLevel, category: String, title: String, details: String = "") {
        val entry = BugLogEntry(
            level = level,
            category = category.uppercase(Locale.US),
            title = redactSecrets(title),
            details = redactSecrets(details)
        )
        synchronized(lock) {
            val updated = (listOf(entry) + _entries.value).take(MAX_ENTRIES)
            _entries.value = updated
            logFile?.let { writeAtomicLocked(it, updated) }
        }
    }

    fun clear() {
        synchronized(lock) {
            _entries.value = emptyList()
            logFile?.let { writeAtomicLocked(it, emptyList()) }
        }
    }

    fun redactSecrets(raw: String): String {
        if (raw.isBlank()) return raw
        return raw
            .replace(Regex("""AIza[0-9A-Za-z\-_]{20,}"""), "AIza***REDACTED***")
            .replace(Regex("""sk-(?:ant-|proj-|or-)?[0-9A-Za-z\-_]{16,}"""), "sk-***REDACTED***")
            .replace(Regex("""(?i)Bearer\s+[0-9A-Za-z\-_.]{12,}"""), "Bearer ***REDACTED***")
    }

    fun formatAsTextReport(
        appVersion: String,
        webViewVersion: String = "unknown",
        list: List<BugLogEntry> = _entries.value
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        return buildString {
            appendLine("=== Minab Smart PDF Reader Diagnostic Log ===")
            appendLine("App Version : $appVersion")
            appendLine("Android API : ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE ?: "?"})")
            appendLine("Device      : ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("WebView     : $webViewVersion")
            appendLine("Entries     : ${list.size}")
            appendLine("=============================================")
            appendLine()
            list.reversed().forEach { entry ->
                val ts = fmt.format(Date(entry.timestampMs))
                appendLine("[$ts] [${entry.level.name}] [${entry.category}] ${entry.title}")
                if (entry.details.isNotBlank()) {
                    entry.details.lines().forEach { line ->
                        appendLine("    $line")
                    }
                }
            }
        }
    }

    fun resolveWebViewVersion(context: Context): String = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WebView.getCurrentWebViewPackage()?.let { "${it.packageName} ${it.versionName}" } ?: "unknown"
        } else {
            "system"
        }
    }.getOrDefault("unknown")

    private fun readFromFileLocked(file: File?): List<BugLogEntry> {
        if (file == null || !file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val level = runCatching { BugLogLevel.valueOf(o.optString("level", "INFO")) }
                        .getOrDefault(BugLogLevel.INFO)
                    add(
                        BugLogEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            timestampMs = o.optLong("timestampMs", 0L),
                            level = level,
                            category = o.optString("category", "APP"),
                            title = o.optString("title", ""),
                            details = o.optString("details", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeAtomicLocked(file: File, entries: List<BugLogEntry>) {
        runCatching {
            val arr = JSONArray()
            for (e in entries) {
                val obj = JSONObject().apply {
                    put("id", e.id)
                    put("timestampMs", e.timestampMs)
                    put("level", e.level.name)
                    put("category", e.category)
                    put("title", e.title)
                    put("details", e.details)
                }
                arr.put(obj)
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(arr.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }
}
