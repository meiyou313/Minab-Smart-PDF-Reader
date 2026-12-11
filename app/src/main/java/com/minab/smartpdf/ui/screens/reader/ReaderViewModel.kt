package com.minab.smartpdf.ui.screens.reader

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minab.smartpdf.ai.AiOrchestrator
import com.minab.smartpdf.core.PromptTemplateEngine
import com.minab.smartpdf.core.UriRouteCodec
import com.minab.smartpdf.data.FlashcardScheduler
import com.minab.smartpdf.data.local.AiActionDao
import com.minab.smartpdf.data.local.AiNoteDao
import com.minab.smartpdf.data.local.AiProviderDao
import com.minab.smartpdf.data.local.BookmarkDao
import com.minab.smartpdf.data.local.DocumentDao
import com.minab.smartpdf.data.local.FlashcardDao
import com.minab.smartpdf.data.local.HighlightDao
import com.minab.smartpdf.data.local.PdfAiNoteEntity
import com.minab.smartpdf.data.local.PdfBookmarkEntity
import com.minab.smartpdf.data.local.PdfDocumentEntity
import com.minab.smartpdf.data.local.PdfHighlightEntity
import com.minab.smartpdf.data.local.SettingsDataStore
import com.minab.smartpdf.data.local.toEntity
import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiChatMessage
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiRequest
import com.minab.smartpdf.domain.model.AiStreamEvent
import com.minab.smartpdf.domain.model.AppSettings
import com.minab.smartpdf.domain.model.ContextScope
import com.minab.smartpdf.domain.model.DifficultyLevel
import com.minab.smartpdf.domain.model.PdfAiNote
import com.minab.smartpdf.domain.model.PdfBookmark
import com.minab.smartpdf.domain.model.PdfColorFilter
import com.minab.smartpdf.domain.model.PdfHighlight
import com.minab.smartpdf.domain.model.PdfOutlineItem
import com.minab.smartpdf.domain.model.PdfRenderEngine
import com.minab.smartpdf.domain.model.PdfScrollMode
import com.minab.smartpdf.domain.model.ResponseLength
import com.minab.smartpdf.domain.model.TextSelectionPayload
import com.minab.smartpdf.pdf.NativePdfController
import com.minab.smartpdf.pdf.PdfEvent
import com.minab.smartpdf.pdf.PdfJsController
import com.minab.smartpdf.ui.components.localizedTitle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

data class AiPanelState(
    val isVisible: Boolean = false,
    val selectedText: String = "",
    val surroundingContext: String = "",
    val snippedImageBase64: String? = null,
    val pageNumber: Int = 1,
    val activeAction: AiAction? = null,
    val activeProvider: AiProviderConfig? = null,
    val activeModelId: String = "",
    val difficulty: DifficultyLevel = DifficultyLevel.MEDIUM,
    val responseLength: ResponseLength = ResponseLength.MEDIUM,
    val responseMarkdown: String = "",
    val isStreaming: Boolean = false,
    val errorMessage: String? = null,
    val chatMessages: List<AiChatMessage> = emptyList(),
    val showPrivacyDialog: Boolean = false,
    val pendingAction: AiAction? = null
)

data class ReaderUiState(
    val documentUri: String = "",
    val documentTitle: String = "",
    val currentPage: Int = 1,
    val pageCount: Int = 1,
    val currentZoom: Float = 1.0f,
    val showBars: Boolean = true,
    val scrollMode: PdfScrollMode = PdfScrollMode.VERTICAL,
    val colorFilter: PdfColorFilter = PdfColorFilter.NORMAL,
    val renderEngine: PdfRenderEngine = PdfRenderEngine.SMART_PDFJS,
    val keepScreenOn: Boolean = true,
    val brightness: Float = -1f,
    val isSnipMode: Boolean = false,
    val selection: TextSelectionPayload? = null,
    val outline: List<PdfOutlineItem> = emptyList(),
    val bookmarks: List<PdfBookmark> = emptyList(),
    val highlights: List<PdfHighlight> = emptyList(),
    val aiNotes: List<PdfAiNote> = emptyList(),
    val searchMatchCurrent: Int = 0,
    val searchMatchTotal: Int = 0,
    val actions: List<AiAction> = emptyList(),
    val providers: List<AiProviderConfig> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val aiPanel: AiPanelState = AiPanelState(),
    val isLoading: Boolean = true,
    val loadError: String? = null
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documentDao: DocumentDao,
    private val bookmarkDao: BookmarkDao,
    private val highlightDao: HighlightDao,
    private val aiNoteDao: AiNoteDao,
    private val flashcardDao: FlashcardDao,
    private val providerDao: AiProviderDao,
    private val actionDao: AiActionDao,
    private val settingsDataStore: SettingsDataStore,
    private val aiOrchestrator: AiOrchestrator,
    private val json: Json
) : ViewModel() {

    val encodedUri: String = savedStateHandle.get<String>("uri") ?: ""
    val decodedUri: String = UriRouteCodec.decode(encodedUri)
    val pdfController = PdfJsController(json)
    val nativeController = NativePdfController()

    private val localState = MutableStateFlow(ReaderUiState(documentUri = decodedUri))
    private val aiPanelState = MutableStateFlow(AiPanelState())
    private var activeAiJob: Job? = null
    private var savedResumePage: Int = 1

    val uiState: StateFlow<ReaderUiState> = combine(
        localState,
        aiPanelState,
        bookmarkDao.observeForDocument(decodedUri),
        highlightDao.observeForDocument(decodedUri),
        aiNoteDao.observeForDocument(decodedUri),
        actionDao.observeAll(),
        providerDao.observeAll(),
        settingsDataStore.settingsFlow
    ) { arr ->
        val base = arr[0] as ReaderUiState
        val panel = arr[1] as AiPanelState
        @Suppress("UNCHECKED_CAST")
        val bookmarks = (arr[2] as List<PdfBookmarkEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val highlights = (arr[3] as List<PdfHighlightEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val notes = (arr[4] as List<PdfAiNoteEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val actions = (arr[5] as List<com.minab.smartpdf.data.local.AiActionEntity>)
            .map { it.toDomain() }
            .filter { it.isEnabled }
        @Suppress("UNCHECKED_CAST")
        val providers = (arr[6] as List<com.minab.smartpdf.data.local.AiProviderEntity>)
            .map { it.toDomain(json) }
            .filter { it.isEnabled }
        val settings = arr[7] as AppSettings

        base.copy(
            bookmarks = bookmarks,
            highlights = highlights,
            aiNotes = notes,
            actions = actions,
            providers = providers,
            settings = settings,
            aiPanel = panel
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderUiState(documentUri = decodedUri))

    init {
        viewModelScope.launch {
            aiOrchestrator.ensureSeeded()
            val s = settingsDataStore.getSnapshot()
            val doc = documentDao.getByUri(decodedUri)
            savedResumePage = (doc?.lastPage ?: 1).coerceAtLeast(1)
            localState.update {
                it.copy(
                    documentTitle = doc?.title ?: "PDF",
                    currentPage = doc?.lastPage ?: 1,
                    pageCount = (doc?.pageCount ?: 1).coerceAtLeast(1),
                    currentZoom = doc?.lastZoom ?: 1.0f,
                    scrollMode = s.defaultScrollMode,
                    colorFilter = s.defaultColorFilter,
                    renderEngine = s.defaultRenderEngine,
                    keepScreenOn = s.keepScreenOn,
                    brightness = s.readerBrightness
                )
            }
            aiPanelState.update {
                it.copy(
                    difficulty = s.defaultDifficulty,
                    responseLength = s.defaultResponseLength
                )
            }
        }
        observePdfEvents()
    }

    private fun observePdfEvents() {
        viewModelScope.launch {
            pdfController.events.collect { event ->
                when (event) {
                    is PdfEvent.DocumentLoaded -> {
                        val existing = documentDao.getByUri(decodedUri)
                        val title = existing?.title?.ifBlank { event.title } ?: event.title.ifBlank { "PDF" }
                        if (existing == null) {
                            documentDao.upsert(
                                PdfDocumentEntity(
                                    uriString = decodedUri,
                                    title = title,
                                    fileSizeBytes = 0L,
                                    pageCount = event.pageCount,
                                    lastPage = 1,
                                    lastZoom = 1.0f,
                                    lastOpenedAt = System.currentTimeMillis(),
                                    folderName = "",
                                    isFavorite = false,
                                    thumbnailPath = null
                                )
                            )
                        } else {
                            documentDao.upsert(existing.copy(pageCount = event.pageCount, title = title))
                        }
                        localState.update { it.copy(pageCount = event.pageCount, documentTitle = title, isLoading = false, loadError = null) }
                        if (savedResumePage in 2..event.pageCount) {
                            pdfController.goToPage(savedResumePage)
                        }
                        pdfController.setScrollMode(localState.value.scrollMode)
                        pdfController.setColorFilter(localState.value.colorFilter)
                    }
                    is PdfEvent.PageChanged -> {
                        localState.update { it.copy(currentPage = event.pageNumber, currentZoom = event.zoom) }
                        documentDao.updateProgress(decodedUri, event.pageNumber, event.zoom, System.currentTimeMillis())
                    }
                    is PdfEvent.TextSelected -> {
                        localState.update { it.copy(selection = event.payload) }
                    }
                    PdfEvent.SelectionCleared -> {
                        localState.update { it.copy(selection = null) }
                    }
                    is PdfEvent.OutlineLoaded -> {
                        localState.update { it.copy(outline = event.items) }
                    }
                    is PdfEvent.SearchResult -> {
                        localState.update { it.copy(searchMatchCurrent = event.currentMatch, searchMatchTotal = event.totalMatches) }
                    }
                    PdfEvent.ViewerTapped -> {
                        localState.update { it.copy(showBars = !it.showBars) }
                    }
                    is PdfEvent.LoadError -> {
                        localState.update { it.copy(isLoading = false, loadError = event.message) }
                    }
                }
            }
        }
    }

    fun toggleBars() = localState.update { it.copy(showBars = !it.showBars) }
    fun setSnipMode(enabled: Boolean) = localState.update { it.copy(isSnipMode = enabled, selection = null) }

    fun retryLoad() {
        val cur = localState.value
        localState.update { it.copy(isLoading = true, loadError = null) }
        pdfController.loadDocument(
            initialPage = cur.currentPage,
            initialZoom = cur.currentZoom,
            scrollMode = cur.scrollMode,
            colorFilter = cur.colorFilter
        )
    }

    fun setScrollMode(mode: PdfScrollMode) {
        localState.update { it.copy(scrollMode = mode) }
        pdfController.setScrollMode(mode)
    }

    fun setColorFilter(filter: PdfColorFilter) {
        localState.update { it.copy(colorFilter = filter) }
        pdfController.setColorFilter(filter)
    }

    fun setRenderEngine(engine: PdfRenderEngine) {
        localState.update { it.copy(renderEngine = engine, isLoading = true, loadError = null) }
        viewModelScope.launch {
            settingsDataStore.update { it.copy(defaultRenderEngine = engine) }
        }
    }

    fun onNativeLoaded(pageCount: Int) {
        localState.update { it.copy(pageCount = pageCount.coerceAtLeast(1), isLoading = false, loadError = null) }
    }

    fun onNativePageChanged(pageNumber: Int) {
        localState.update { it.copy(currentPage = pageNumber) }
        viewModelScope.launch {
            documentDao.updateProgress(decodedUri, pageNumber, localState.value.currentZoom, System.currentTimeMillis())
        }
    }

    fun onNativeError(message: String) {
        localState.update { it.copy(isLoading = false, loadError = message) }
    }

    fun goToPageAnyEngine(pageNumber: Int) {
        if (localState.value.renderEngine == PdfRenderEngine.NATIVE_FAST) {
            nativeController.goToPage(pageNumber)
        } else {
            pdfController.goToPage(pageNumber)
        }
    }

    fun setBrightness(value: Float) = localState.update { it.copy(brightness = value) }
    fun setKeepScreenOn(enabled: Boolean) = localState.update { it.copy(keepScreenOn = enabled) }

    fun toggleCurrentPageBookmark() {
        val page = localState.value.currentPage
        val existing = uiState.value.bookmarks.firstOrNull { it.pageNumber == page }
        viewModelScope.launch {
            if (existing != null) {
                bookmarkDao.deleteByPage(decodedUri, page)
            } else {
                bookmarkDao.insert(
                    PdfBookmarkEntity(
                        documentUri = decodedUri,
                        pageNumber = page,
                        label = "Page $page",
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun saveCurrentHighlight() {
        val sel = localState.value.selection ?: return
        viewModelScope.launch {
            highlightDao.insert(
                PdfHighlightEntity(
                    documentUri = decodedUri,
                    pageNumber = sel.pageNumber,
                    selectedText = sel.selectedText,
                    colorHex = "#FACC15",
                    rectsJson = sel.rectsJson,
                    createdAt = System.currentTimeMillis()
                )
            )
            pdfController.clearSelection()
            localState.update { it.copy(selection = null) }
        }
    }

    fun triggerActionOnSelection(action: AiAction) {
        val sel = localState.value.selection ?: return
        val settings = uiState.value.settings
        if (!settings.hasAcceptedExternalAiDisclosure) {
            aiPanelState.update {
                it.copy(
                    isVisible = true,
                    selectedText = sel.selectedText,
                    surroundingContext = sel.surroundingContext,
                    snippedImageBase64 = null,
                    pageNumber = sel.pageNumber,
                    showPrivacyDialog = true,
                    pendingAction = action
                )
            }
            return
        }
        executeAction(
            action = action,
            selectedText = sel.selectedText,
            contextText = sel.surroundingContext,
            imageBase64 = null,
            pageNumber = sel.pageNumber
        )
    }

    fun triggerActionOnSnippedRegion(
        leftRatio: Float,
        topRatio: Float,
        rightRatio: Float,
        bottomRatio: Float,
        action: AiAction
    ) {
        val base64 = if (localState.value.renderEngine == PdfRenderEngine.NATIVE_FAST) {
            nativeController.cropAndEncodeBase64(leftRatio, topRatio, rightRatio, bottomRatio)
        } else {
            pdfController.cropAndEncodeBase64(leftRatio, topRatio, rightRatio, bottomRatio)
        }
        localState.update { it.copy(isSnipMode = false) }
        if (base64 == null) return

        val settings = uiState.value.settings
        val page = localState.value.currentPage
        if (!settings.hasAcceptedExternalAiDisclosure) {
            aiPanelState.update {
                it.copy(
                    isVisible = true,
                    selectedText = "",
                    surroundingContext = "",
                    snippedImageBase64 = base64,
                    pageNumber = page,
                    showPrivacyDialog = true,
                    pendingAction = action
                )
            }
            return
        }
        executeAction(
            action = action,
            selectedText = "",
            contextText = "",
            imageBase64 = base64,
            pageNumber = page
        )
    }

    fun acceptPrivacyAndRunPending() {
        val panel = aiPanelState.value
        val pending = panel.pendingAction
        viewModelScope.launch {
            settingsDataStore.update { it.copy(hasAcceptedExternalAiDisclosure = true) }
        }
        aiPanelState.update { it.copy(showPrivacyDialog = false, pendingAction = null) }
        if (pending != null) {
            executeAction(
                action = pending,
                selectedText = panel.selectedText,
                contextText = panel.surroundingContext,
                imageBase64 = panel.snippedImageBase64,
                pageNumber = panel.pageNumber
            )
        }
    }

    fun dismissAiPanel() {
        activeAiJob?.cancel()
        aiPanelState.update { it.copy(isVisible = false, isStreaming = false, showPrivacyDialog = false) }
    }

    fun stopGeneration() {
        activeAiJob?.cancel()
        aiPanelState.update { it.copy(isStreaming = false) }
    }

    fun changeDifficultyAndRegenerate(newDifficulty: DifficultyLevel) {
        val panel = aiPanelState.value
        val action = panel.activeAction ?: return
        aiPanelState.update { it.copy(difficulty = newDifficulty) }
        executeAction(
            action = action,
            selectedText = panel.selectedText,
            contextText = panel.surroundingContext,
            imageBase64 = panel.snippedImageBase64,
            pageNumber = panel.pageNumber,
            bypassCache = true
        )
    }

    fun changeLengthAndRegenerate(newLength: ResponseLength) {
        val panel = aiPanelState.value
        val action = panel.activeAction ?: return
        aiPanelState.update { it.copy(responseLength = newLength) }
        executeAction(
            action = action,
            selectedText = panel.selectedText,
            contextText = panel.surroundingContext,
            imageBase64 = panel.snippedImageBase64,
            pageNumber = panel.pageNumber,
            bypassCache = true
        )
    }

    fun switchProviderAndRegenerate(provider: AiProviderConfig, modelId: String) {
        val panel = aiPanelState.value
        val action = panel.activeAction ?: return
        aiPanelState.update { it.copy(activeProvider = provider, activeModelId = modelId) }
        executeAction(
            action = action,
            selectedText = panel.selectedText,
            contextText = panel.surroundingContext,
            imageBase64 = panel.snippedImageBase64,
            pageNumber = panel.pageNumber,
            providerOverride = provider,
            modelOverride = modelId,
            bypassCache = true
        )
    }

    fun regenerateCurrent() {
        val panel = aiPanelState.value
        val action = panel.activeAction ?: return
        executeAction(
            action = action,
            selectedText = panel.selectedText,
            contextText = panel.surroundingContext,
            imageBase64 = panel.snippedImageBase64,
            pageNumber = panel.pageNumber,
            providerOverride = panel.activeProvider,
            modelOverride = panel.activeModelId.ifBlank { null },
            bypassCache = true
        )
    }

    private fun executeAction(
        action: AiAction,
        selectedText: String,
        contextText: String,
        imageBase64: String?,
        pageNumber: Int,
        providerOverride: AiProviderConfig? = null,
        modelOverride: String? = null,
        bypassCache: Boolean = false
    ) {
        activeAiJob?.cancel()
        val settings = uiState.value.settings
        val panel = aiPanelState.value
        val providers = uiState.value.providers
        val chosenProvider = providerOverride
            ?: action.preferredProviderId?.let { id -> providers.firstOrNull { it.id == id } }
            ?: providers.firstOrNull { it.isDefault }
            ?: providers.firstOrNull()
        val chosenModel = modelOverride
            ?: action.preferredModelId?.takeIf { it.isNotBlank() }
            ?: chosenProvider?.selectedModel.orEmpty()

        val effectiveContext = when (settings.contextScope) {
            ContextScope.SELECTION_ONLY -> ""
            ContextScope.SURROUNDING_PARAGRAPH -> contextText
            ContextScope.FULL_PAGE -> contextText
        }

        val userPrompt = PromptTemplateEngine.renderPrompt(
            template = action.promptTemplate,
            selection = selectedText,
            context = effectiveContext,
            targetLanguage = settings.aiOutputLanguage,
            difficulty = panel.difficulty,
            length = panel.responseLength,
            pageNumber = pageNumber,
            bookTitle = localState.value.documentTitle
        )
        val systemInstruction = PromptTemplateEngine.buildSystemInstruction(
            outputLanguage = settings.aiOutputLanguage,
            difficulty = panel.difficulty,
            length = panel.responseLength
        )

        val initialMessages = listOf(
            AiChatMessage(role = "user", text = userPrompt, imageBase64 = imageBase64)
        )

        aiPanelState.update {
            it.copy(
                isVisible = true,
                selectedText = selectedText,
                surroundingContext = contextText,
                snippedImageBase64 = imageBase64,
                pageNumber = pageNumber,
                activeAction = action,
                activeProvider = chosenProvider,
                activeModelId = chosenModel,
                responseMarkdown = "",
                isStreaming = true,
                errorMessage = null,
                chatMessages = initialMessages
            )
        }

        val req = AiRequest(
            systemInstruction = systemInstruction,
            messages = initialMessages,
            modelId = chosenModel,
            temperature = chosenProvider?.temperature ?: 0.4f,
            maxOutputTokens = chosenProvider?.maxOutputTokens ?: 2048
        )

        activeAiJob = viewModelScope.launch {
            val acc = StringBuilder()
            aiOrchestrator.runStreaming(action, chosenProvider, chosenModel, req, bypassCache).collect { ev ->
                when (ev) {
                    is AiStreamEvent.Delta -> {
                        acc.append(ev.text)
                        aiPanelState.update { it.copy(responseMarkdown = acc.toString(), isStreaming = true) }
                    }
                    is AiStreamEvent.Completed -> {
                        val finalText = ev.fullText.ifBlank { acc.toString() }
                        aiPanelState.update {
                            it.copy(
                                responseMarkdown = finalText,
                                isStreaming = false,
                                chatMessages = initialMessages + AiChatMessage("assistant", finalText)
                            )
                        }
                    }
                    is AiStreamEvent.Error -> {
                        aiPanelState.update { it.copy(isStreaming = false, errorMessage = ev.message) }
                    }
                    is AiStreamEvent.Usage -> Unit
                }
            }
        }
    }

    fun sendFollowUp(question: String) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        val panel = aiPanelState.value
        val settings = uiState.value.settings
        val provider = panel.activeProvider ?: uiState.value.providers.firstOrNull() ?: return
        val modelId = panel.activeModelId.ifBlank { provider.selectedModel }

        activeAiJob?.cancel()
        val history = panel.chatMessages + AiChatMessage(role = "user", text = clean)
        val systemInstruction = PromptTemplateEngine.buildSystemInstruction(
            outputLanguage = settings.aiOutputLanguage,
            difficulty = panel.difficulty,
            length = panel.responseLength
        )

        val basePrefix = if (panel.responseMarkdown.isBlank()) "" else "${panel.responseMarkdown}\n\n---\n\n**You:** $clean\n\n"
        aiPanelState.update {
            it.copy(
                responseMarkdown = basePrefix,
                isStreaming = true,
                errorMessage = null,
                chatMessages = history
            )
        }

        val req = AiRequest(
            systemInstruction = systemInstruction,
            messages = history,
            modelId = modelId,
            temperature = provider.temperature,
            maxOutputTokens = provider.maxOutputTokens
        )

        activeAiJob = viewModelScope.launch {
            val replyAcc = StringBuilder()
            aiOrchestrator.runStreaming(null, provider, modelId, req, bypassCache = true).collect { ev ->
                when (ev) {
                    is AiStreamEvent.Delta -> {
                        replyAcc.append(ev.text)
                        aiPanelState.update { it.copy(responseMarkdown = basePrefix + replyAcc.toString(), isStreaming = true) }
                    }
                    is AiStreamEvent.Completed -> {
                        val reply = ev.fullText.ifBlank { replyAcc.toString() }
                        aiPanelState.update {
                            it.copy(
                                responseMarkdown = basePrefix + reply,
                                isStreaming = false,
                                chatMessages = history + AiChatMessage("assistant", reply)
                            )
                        }
                    }
                    is AiStreamEvent.Error -> {
                        aiPanelState.update { it.copy(isStreaming = false, errorMessage = ev.message) }
                    }
                    is AiStreamEvent.Usage -> Unit
                }
            }
        }
    }

    fun pinResponseAsNote() {
        val panel = aiPanelState.value
        if (panel.responseMarkdown.isBlank()) return
        val lang = uiState.value.settings.appLanguage
        val actionTitle = panel.activeAction?.localizedTitle(lang) ?: "AI Note"
        viewModelScope.launch {
            aiNoteDao.insert(
                PdfAiNoteEntity(
                    documentUri = decodedUri,
                    pageNumber = panel.pageNumber,
                    quotedText = panel.selectedText,
                    actionTitle = actionTitle,
                    aiResponseMarkdown = panel.responseMarkdown,
                    providerName = panel.activeProvider?.displayName ?: "AI",
                    modelId = panel.activeModelId,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun saveFlashcardsFromResponse(): Int {
        val panel = aiPanelState.value
        val cards = FlashcardScheduler.extractCardsFromMarkdown(
            markdown = panel.responseMarkdown,
            documentUri = decodedUri,
            deckName = localState.value.documentTitle,
            pageNumber = panel.pageNumber
        )
        if (cards.isNotEmpty()) {
            flashcardDao.insertAll(cards.map { it.toEntity() })
        }
        return cards.size
    }
}
