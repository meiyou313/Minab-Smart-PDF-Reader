package com.minab.smartpdf.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class PdfScrollMode {
    VERTICAL,
    HORIZONTAL,
    SINGLE_PAGE
}

@Serializable
enum class PdfColorFilter {
    NORMAL,
    SMART_DARK,
    SEPIA,
    HIGH_CONTRAST
}

@Serializable
enum class PdfZoomMode {
    FIT_WIDTH,
    FIT_PAGE
}

@Serializable
enum class PdfRenderEngine {
    SMART_PDFJS,
    NATIVE_FAST
}

data class PdfDocument(
    val uriString: String,
    val title: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val lastPage: Int,
    val lastZoom: Float,
    val lastOpenedAt: Long,
    val folderName: String,
    val isFavorite: Boolean,
    val thumbnailPath: String?
)

data class PdfBookmark(
    val id: Long = 0,
    val documentUri: String,
    val pageNumber: Int,
    val label: String,
    val createdAt: Long
)

data class PdfHighlight(
    val id: Long = 0,
    val documentUri: String,
    val pageNumber: Int,
    val selectedText: String,
    val colorHex: String,
    val rectsJson: String,
    val createdAt: Long
)

data class PdfAiNote(
    val id: Long = 0,
    val documentUri: String,
    val pageNumber: Int,
    val quotedText: String,
    val actionTitle: String,
    val aiResponseMarkdown: String,
    val providerName: String,
    val modelId: String,
    val createdAt: Long
)

@Serializable
data class PdfOutlineItem(
    val title: String,
    val pageNumber: Int,
    val level: Int = 0
)

@Serializable
data class TextSelectionPayload(
    val selectedText: String,
    val surroundingContext: String = "",
    val pageNumber: Int = 1,
    val leftRatio: Float = 0.5f,
    val topRatio: Float = 0.5f,
    val bottomRatio: Float = 0.5f,
    val rectsJson: String = "[]"
)
