package com.minab.smartpdf.pdf

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import java.io.FileInputStream
import java.io.InputStream

class MimeFixedAssetsPathHandler(
    private val context: Context
) : WebViewAssetLoader.PathHandler {

    override fun handle(path: String): WebResourceResponse? {
        val cleanPath = path.trimStart('/')
        return runCatching {
            val stream = context.assets.open(cleanPath)
            val mimeType = guessMimeType(cleanPath)
            val headers = mapOf(
                "Access-Control-Allow-Origin" to "*",
                "Cache-Control" to "no-cache"
            )
            WebResourceResponse(mimeType, "UTF-8", 200, "OK", headers, stream)
        }.getOrNull()
    }

    private fun guessMimeType(path: String): String = when {
        path.endsWith(".js", true) || path.endsWith(".mjs", true) -> "application/javascript"
        path.endsWith(".css", true) -> "text/css"
        path.endsWith(".html", true) -> "text/html"
        path.endsWith(".woff2", true) -> "font/woff2"
        path.endsWith(".woff", true) -> "font/woff"
        path.endsWith(".ttf", true) -> "font/ttf"
        path.endsWith(".svg", true) -> "image/svg+xml"
        path.endsWith(".png", true) -> "image/png"
        path.endsWith(".json", true) -> "application/json"
        else -> "application/octet-stream"
    }
}

object ContentUriPdfStreamHandler {

    fun handle(
        context: Context,
        uri: Uri,
        method: String = "GET",
        requestHeaders: Map<String, String> = emptyMap()
    ): WebResourceResponse {
        return try {
            val afd = context.contentResolver.openAssetFileDescriptor(uri, "r")
            if (afd == null) {
                val fallbackStream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot open PDF URI: $uri")
                val headers = baseHeaders(totalSize = -1L)
                if (method.equals("HEAD", ignoreCase = true)) {
                    fallbackStream.close()
                    return WebResourceResponse("application/pdf", null, 200, "OK", headers, "".byteInputStream())
                }
                return WebResourceResponse("application/pdf", null, 200, "OK", headers, fallbackStream)
            }

            val totalSize = afd.length.takeIf { it > 0L }
                ?: afd.parcelFileDescriptor.statSize.takeIf { it > 0L }
                ?: -1L

            if (method.equals("HEAD", ignoreCase = true)) {
                afd.close()
                return WebResourceResponse(
                    "application/pdf",
                    null,
                    200,
                    "OK",
                    baseHeaders(totalSize),
                    "".byteInputStream()
                )
            }

            val rangeHeader = requestHeaders.entries
                .firstOrNull { it.key.equals("Range", ignoreCase = true) }
                ?.value

            if (totalSize > 0L && rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                val rangeSpec = rangeHeader.removePrefix("bytes=").substringBefore(",")
                val parts = rangeSpec.split("-")
                val start = (parts.getOrNull(0)?.toLongOrNull() ?: 0L).coerceIn(0L, totalSize - 1)
                val rawEnd = parts.getOrNull(1)?.toLongOrNull()
                val end = (rawEnd ?: (totalSize - 1)).coerceIn(start, totalSize - 1)
                val length = (end - start + 1).coerceAtLeast(0L)

                val seekResult = runCatching {
                    val fis = FileInputStream(afd.fileDescriptor)
                    fis.channel.position(afd.startOffset.coerceAtLeast(0L) + start)
                    BoundedAssetStream(fis, afd, length)
                }

                if (seekResult.isSuccess) {
                    val headers = mapOf(
                        "Accept-Ranges" to "bytes",
                        "Content-Range" to "bytes $start-$end/$totalSize",
                        "Content-Length" to length.toString(),
                        "Access-Control-Allow-Origin" to "*",
                        "Access-Control-Expose-Headers" to "Accept-Ranges, Content-Range, Content-Length"
                    )
                    return WebResourceResponse("application/pdf", null, 206, "Partial Content", headers, seekResult.getOrThrow())
                } else {
                    // Non-seekable provider (e.g. cloud pipe): fall back cleanly to 200 full stream
                    runCatching { afd.close() }
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Cannot open fallback PDF stream")
                    return WebResourceResponse("application/pdf", null, 200, "OK", baseHeaders(totalSize), stream)
                }
            }

            val stream = afd.createInputStream()
            WebResourceResponse("application/pdf", null, 200, "OK", baseHeaders(totalSize), stream)
        } catch (e: Exception) {
            val empty = "".byteInputStream()
            WebResourceResponse("text/plain", "UTF-8", 404, e.message ?: "Not Found", emptyMap(), empty)
        }
    }

    private fun baseHeaders(totalSize: Long): Map<String, String> = buildMap {
        put("Accept-Ranges", "bytes")
        put("Access-Control-Allow-Origin", "*")
        put("Access-Control-Expose-Headers", "Accept-Ranges, Content-Range, Content-Length")
        if (totalSize > 0L) put("Content-Length", totalSize.toString())
    }

    private class BoundedAssetStream(
        private val delegate: FileInputStream,
        private val closeableAfd: AutoCloseable,
        private var remaining: Long
    ) : InputStream() {
        override fun read(): Int {
            if (remaining <= 0) return -1
            val b = delegate.read()
            if (b >= 0) remaining--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            val count = delegate.read(b, off, toRead)
            if (count > 0) remaining -= count
            return count
        }

        override fun close() {
            runCatching { delegate.close() }
            runCatching { closeableAfd.close() }
        }
    }
}
