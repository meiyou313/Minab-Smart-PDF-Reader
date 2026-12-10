package com.minab.smartpdf.core

import com.minab.smartpdf.ai.ProxyOkHttpFactory
import com.minab.smartpdf.domain.model.ProxyConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val apkDownloadUrl: String?,
    val releasePageUrl: String,
    val isPrerelease: Boolean,
    val publishedAt: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

class UpdateChecker(
    private val okHttpFactory: ProxyOkHttpFactory
) {
    companion object {
        const val RELEASES_API_URL =
            "https://api.github.com/repos/meiyou313/Minab-Smart-PDF-Reader/releases?per_page=8"
        const val RELEASES_PAGE_URL =
            "https://github.com/meiyou313/Minab-Smart-PDF-Reader/releases"

        fun isNewerVersion(latestRaw: String, currentRaw: String): Boolean {
            val latest = parseVersion(latestRaw)
            val current = parseVersion(currentRaw)
            val maxLen = maxOf(latest.nums.size, current.nums.size)
            for (i in 0 until maxLen) {
                val l = latest.nums.getOrElse(i) { 0 }
                val c = current.nums.getOrElse(i) { 0 }
                if (l != c) return l > c
            }
            // Equal base numbers: stable > prerelease (e.g. 0.2.0 > 0.2.0-beta)
            if (latest.prerelease.isEmpty() && current.prerelease.isNotEmpty()) return true
            if (latest.prerelease.isNotEmpty() && current.prerelease.isEmpty()) return false
            if (latest.prerelease.isNotEmpty() && current.prerelease.isNotEmpty()) {
                return latest.prerelease > current.prerelease
            }
            return false
        }

        private data class ParsedVersion(val nums: List<Int>, val prerelease: String)

        private fun parseVersion(raw: String): ParsedVersion {
            val trimmed = raw.trim().removePrefix("v").removePrefix("V")
            val basePart = trimmed.substringBefore("-").substringBefore("+")
            val prePart = if (trimmed.contains("-")) {
                trimmed.substringAfter("-").substringBefore("+").lowercase()
            } else ""
            val nums = if (basePart.isBlank()) listOf(0) else {
                basePart.split(".").map { seg -> seg.filter(Char::isDigit).toIntOrNull() ?: 0 }
            }
            return ParsedVersion(nums, prePart)
        }

        fun parseReleasesJson(jsonText: String): ReleaseInfo? {
            if (jsonText.isBlank()) return null
            return runCatching {
                val arr = Json.parseToJsonElement(jsonText).jsonArray
                val candidates = arr.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    if (obj["draft"]?.jsonPrimitive?.booleanOrNull == true) return@mapNotNull null
                    val tag = obj["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
                    if (tag.isEmpty()) return@mapNotNull null
                    val assets = obj["assets"]?.jsonArray
                    val apkUrl = assets?.firstOrNull { a ->
                        a.jsonObject["name"]?.jsonPrimitive?.content?.endsWith(".apk", ignoreCase = true) == true
                    }?.jsonObject?.get("browser_download_url")?.jsonPrimitive?.content

                    ReleaseInfo(
                        tagName = tag,
                        versionName = tag.removePrefix("v").removePrefix("V"),
                        title = obj["name"]?.jsonPrimitive?.content?.ifBlank { "Minab Smart PDF Reader $tag" }
                            ?: "Minab Smart PDF Reader $tag",
                        notes = obj["body"]?.jsonPrimitive?.content?.trim().orEmpty(),
                        apkDownloadUrl = apkUrl,
                        releasePageUrl = obj["html_url"]?.jsonPrimitive?.content ?: RELEASES_PAGE_URL,
                        isPrerelease = obj["prerelease"]?.jsonPrimitive?.booleanOrNull ?: false,
                        publishedAt = obj["published_at"]?.jsonPrimitive?.content.orEmpty()
                    )
                }
                candidates.maxWithOrNull { a, b ->
                    when {
                        a.tagName == b.tagName -> 0
                        isNewerVersion(a.tagName, b.tagName) -> 1
                        else -> -1
                    }
                }
            }.getOrNull()
        }
    }

    suspend fun checkForUpdate(
        currentVersion: String,
        proxyConfig: ProxyConfig
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val client = okHttpFactory.create(proxyConfig)
            val req = Request.Builder()
                .url(RELEASES_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MinabSmartPdfReader/$currentVersion")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("GitHub API HTTP ${resp.code}")
                }
                val latest = parseReleasesJson(body)
                    ?: throw IllegalStateException("No releases found")
                if (isNewerVersion(latest.tagName, currentVersion)) {
                    AppBugLogger.i("UPDATE", "Update available: ${latest.tagName}")
                    UpdateCheckResult.UpdateAvailable(latest)
                } else {
                    AppBugLogger.i("UPDATE", "App is up to date ($currentVersion)")
                    UpdateCheckResult.UpToDate(currentVersion, latest.tagName)
                }
            }
        }.getOrElse { err ->
            val msg = err.message ?: "Update check failed"
            AppBugLogger.w("UPDATE", "Update check failed", msg)
            UpdateCheckResult.Error(msg)
        }
    }
}
