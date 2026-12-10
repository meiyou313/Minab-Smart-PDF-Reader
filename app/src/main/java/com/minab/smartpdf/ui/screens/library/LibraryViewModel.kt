package com.minab.smartpdf.ui.screens.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minab.smartpdf.ai.AiOrchestrator
import com.minab.smartpdf.data.BackupManager
import com.minab.smartpdf.data.local.AiNoteDao
import com.minab.smartpdf.data.local.DocumentDao
import com.minab.smartpdf.data.local.HighlightDao
import com.minab.smartpdf.data.local.PdfDocumentEntity
import com.minab.smartpdf.data.local.SettingsDataStore
import com.minab.smartpdf.domain.model.AppSettings
import com.minab.smartpdf.domain.model.PdfDocument
import com.minab.smartpdf.domain.model.ThemeMode
import com.minab.smartpdf.pdf.PdfThumbnailGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryFilter { ALL, RECENT, FAVORITES }

data class LibraryUiState(
    val documents: List<PdfDocument> = emptyList(),
    val folders: List<String> = emptyList(),
    val selectedFolder: String? = null,
    val filter: LibraryFilter = LibraryFilter.ALL,
    val searchQuery: String = "",
    val isGridView: Boolean = true,
    val settings: AppSettings = AppSettings()
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentDao: DocumentDao,
    private val highlightDao: HighlightDao,
    private val aiNoteDao: AiNoteDao,
    private val thumbnailGenerator: PdfThumbnailGenerator,
    private val backupManager: BackupManager,
    private val aiOrchestrator: AiOrchestrator,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val filterFlow = MutableStateFlow(LibraryFilter.ALL)
    private val folderFlow = MutableStateFlow<String?>(null)
    private val queryFlow = MutableStateFlow("")
    private val gridFlow = MutableStateFlow(true)

    init {
        viewModelScope.launch { aiOrchestrator.ensureSeeded() }
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        documentDao.observeAll(),
        filterFlow,
        folderFlow,
        queryFlow,
        gridFlow,
        settingsDataStore.settingsFlow
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val allDocs = (arr[0] as List<PdfDocumentEntity>).map { it.toDomain() }
        val filter = arr[1] as LibraryFilter
        val folder = arr[2] as String?
        val query = arr[3] as String
        val isGrid = arr[4] as Boolean
        val settings = arr[5] as AppSettings

        val folders = allDocs.map { it.folderName }.filter { it.isNotBlank() }.distinct().sorted()

        val filtered = allDocs.filter { doc ->
            val matchFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.RECENT -> doc.lastOpenedAt > 0
                LibraryFilter.FAVORITES -> doc.isFavorite
            }
            val matchFolder = folder == null || doc.folderName == folder
            val matchQuery = query.isBlank() || doc.title.contains(query, ignoreCase = true)
            matchFilter && matchFolder && matchQuery
        }.let { list ->
            if (filter == LibraryFilter.RECENT) list.take(12) else list
        }

        LibraryUiState(
            documents = filtered,
            folders = folders,
            selectedFolder = folder,
            filter = filter,
            searchQuery = query,
            isGridView = isGrid,
            settings = settings
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    fun setFilter(filter: LibraryFilter) { filterFlow.value = filter }
    fun setSelectedFolder(folder: String?) { folderFlow.value = folder }
    fun setSearchQuery(q: String) { queryFlow.value = q }
    fun toggleGridView() { gridFlow.value = !gridFlow.value }

    fun toggleDarkLightMode(currentlyDark: Boolean) {
        viewModelScope.launch {
            val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
            settingsDataStore.update { it.copy(themeMode = next) }
        }
    }

    fun importAndOpenPdf(uri: Uri, onReadyToOpen: (String) -> Unit) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        viewModelScope.launch {
            val uriStr = uri.toString()
            val existing = documentDao.getByUri(uriStr)
            if (existing != null) {
                documentDao.updateProgress(uriStr, existing.lastPage, existing.lastZoom, System.currentTimeMillis())
                onReadyToOpen(uriStr)
                return@launch
            }
            val meta = thumbnailGenerator.extractMetadataAndThumbnail(uri)
            documentDao.upsert(
                PdfDocumentEntity(
                    uriString = uriStr,
                    title = meta.title,
                    fileSizeBytes = meta.fileSizeBytes,
                    pageCount = meta.pageCount,
                    lastPage = 1,
                    lastZoom = 1.0f,
                    lastOpenedAt = System.currentTimeMillis(),
                    folderName = "",
                    isFavorite = false,
                    thumbnailPath = meta.thumbnailPath
                )
            )
            onReadyToOpen(uriStr)
        }
    }

    fun toggleFavorite(doc: PdfDocument) {
        viewModelScope.launch { documentDao.setFavorite(doc.uriString, !doc.isFavorite) }
    }

    fun renameDocument(uri: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch { documentDao.rename(uri, newTitle.trim()) }
    }

    fun setFolder(uri: String, folder: String) {
        viewModelScope.launch { documentDao.setFolder(uri, folder.trim()) }
    }

    fun deleteDocument(uri: String) {
        viewModelScope.launch { documentDao.deleteByUri(uri) }
    }

    suspend fun buildNotesMarkdown(doc: PdfDocument): String {
        val highlights = highlightDao.getForDocument(doc.uriString).map { it.toDomain() }
        val notes = aiNoteDao.getForDocument(doc.uriString).map { it.toDomain() }
        return backupManager.exportBookNotesMarkdown(doc.title, highlights, notes)
    }
}
