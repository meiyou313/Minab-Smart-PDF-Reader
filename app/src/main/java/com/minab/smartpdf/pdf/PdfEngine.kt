package com.minab.smartpdf.pdf

import com.minab.smartpdf.domain.model.PdfColorFilter
import com.minab.smartpdf.domain.model.PdfHighlight
import com.minab.smartpdf.domain.model.PdfOutlineItem
import com.minab.smartpdf.domain.model.PdfScrollMode
import com.minab.smartpdf.domain.model.PdfZoomMode
import com.minab.smartpdf.domain.model.TextSelectionPayload
import kotlinx.coroutines.flow.SharedFlow

sealed class PdfEvent {
    data class DocumentLoaded(val pageCount: Int, val title: String) : PdfEvent()
    data class PageChanged(val pageNumber: Int, val zoom: Float) : PdfEvent()
    data class TextSelected(val payload: TextSelectionPayload) : PdfEvent()
    data object SelectionCleared : PdfEvent()
    data class OutlineLoaded(val items: List<PdfOutlineItem>) : PdfEvent()
    data class SearchResult(val currentMatch: Int, val totalMatches: Int) : PdfEvent()
    data object ViewerTapped : PdfEvent()
    data class LoadError(val message: String) : PdfEvent()
}

interface PdfEngine {
    val events: SharedFlow<PdfEvent>
    fun goToPage(pageNumber: Int)
    fun nextPage()
    fun previousPage()
    fun zoomIn()
    fun zoomOut()
    fun setZoomMode(mode: PdfZoomMode)
    fun rotateClockwise()
    fun setScrollMode(mode: PdfScrollMode)
    fun setColorFilter(filter: PdfColorFilter)
    fun search(query: String)
    fun nextSearchMatch()
    fun previousSearchMatch()
    fun clearSearch()
    fun clearSelection()
    fun applyHighlights(highlights: List<PdfHighlight>)
}
