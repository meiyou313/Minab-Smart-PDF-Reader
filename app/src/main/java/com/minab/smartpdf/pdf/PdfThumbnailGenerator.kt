package com.minab.smartpdf.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class PdfMetadata(
    val title: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val thumbnailPath: String?
)

class PdfThumbnailGenerator(private val context: Context) {

    suspend fun extractMetadataAndThumbnail(uri: Uri): PdfMetadata = withContext(Dispatchers.IO) {
        var displayName = "Document.pdf"
        var sizeBytes = 0L

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }

        val cleanTitle = displayName.removeSuffix(".pdf").removeSuffix(".PDF")
        var pageCount = 0
        var thumbPath: String? = null

        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                if (sizeBytes <= 0L) sizeBytes = pfd.statSize.coerceAtLeast(0L)
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                    if (pageCount > 0) {
                        renderer.openPage(0).use { page ->
                            val targetW = 360
                            val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                            val targetH = (targetW * ratio).toInt().coerceIn(200, 640)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val dir = File(context.cacheDir, "pdf_thumbs").apply { mkdirs() }
                            val file = File(dir, "${sha1(uri.toString())}.png")
                            FileOutputStream(file).use { out ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
                            }
                            bmp.recycle()
                            thumbPath = file.absolutePath
                        }
                    }
                }
            }
        }

        PdfMetadata(
            title = cleanTitle,
            fileSizeBytes = sizeBytes,
            pageCount = pageCount,
            thumbnailPath = thumbPath
        )
    }

    private fun sha1(text: String): String =
        MessageDigest.getInstance("SHA-1")
            .digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
