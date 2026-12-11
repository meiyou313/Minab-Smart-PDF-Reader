package com.minab.smartpdf.ui.screens.reader

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minab.smartpdf.R
import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiActionCategory
import com.minab.smartpdf.domain.model.PdfColorFilter
import com.minab.smartpdf.domain.model.PdfRenderEngine
import com.minab.smartpdf.domain.model.PdfScrollMode
import com.minab.smartpdf.domain.model.PdfZoomMode
import com.minab.smartpdf.pdf.NativePdfViewerComposable
import com.minab.smartpdf.pdf.PdfJsViewerComposable
import com.minab.smartpdf.pdf.RegionSnipOverlay
import com.minab.smartpdf.ui.components.actionIcon
import com.minab.smartpdf.ui.components.localizedLabel
import com.minab.smartpdf.ui.components.localizedTitle
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onOpenLogs: () -> Unit = {},
    volumeKeyEvents: SharedFlow<Int>? = null,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val activity = context as? Activity

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showDrawerSheet by remember { mutableStateOf(false) }
    var showDisplaySheet by remember { mutableStateOf(false) }
    var showJumpPageDialog by remember { mutableStateOf(false) }
    var showAllActionsSheet by remember { mutableStateOf(false) }
    var pendingSnipCoords by remember { mutableStateOf<List<Float>?>(null) }

    // Keep screen on & brightness sync
    DisposableEffect(state.keepScreenOn, state.brightness) {
        val window = activity?.window
        if (window != null) {
            if (state.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            val lp = window.attributes
            lp.screenBrightness = state.brightness
            window.attributes = lp
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Volume key paging
    LaunchedEffect(volumeKeyEvents, state.settings.volumeKeysPaging) {
        volumeKeyEvents?.collect { dir ->
            if (state.settings.volumeKeysPaging) {
                if (dir > 0) viewModel.pdfController.previousPage()
                else viewModel.pdfController.nextPage()
            }
        }
    }

    val isCurrentBookmarked = state.bookmarks.any { it.pageNumber == state.currentPage }
    val pinnedActions = state.actions.filter { it.isPinned }.take(3)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTabletWide = maxWidth >= 840.dp

        Scaffold { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    if (state.renderEngine == PdfRenderEngine.NATIVE_FAST) {
                        NativePdfViewerComposable(
                            documentUri = Uri.parse(state.documentUri),
                            controller = viewModel.nativeController,
                            initialPage = state.currentPage,
                            colorFilter = state.colorFilter,
                            onLoaded = viewModel::onNativeLoaded,
                            onPageChanged = viewModel::onNativePageChanged,
                            onTapped = viewModel::toggleBars,
                            onError = viewModel::onNativeError,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PdfJsViewerComposable(
                            documentUri = Uri.parse(state.documentUri),
                            controller = viewModel.pdfController,
                            initialPage = state.currentPage,
                            initialZoom = state.currentZoom,
                            scrollMode = state.scrollMode,
                            colorFilter = state.colorFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (state.isLoading && state.loadError == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    state.loadError?.let { errMsg ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                tonalElevation = 4.dp,
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = errMsg,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = viewModel::retryLoad) {
                                            Text(stringResource(R.string.retry))
                                        }
                                        OutlinedButton(onClick = onOpenLogs) {
                                            Text(stringResource(R.string.bug_logs_title))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.isSnipMode) {
                        RegionSnipOverlay(
                            onConfirmRegion = { l, t, r, b ->
                                pendingSnipCoords = listOf(l, t, r, b)
                                showAllActionsSheet = true
                            },
                            onCancel = { viewModel.setSnipMode(false) }
                        )
                    }

                    // Top App Bar (Immersive animated visibility)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.showBars && !state.isSnipMode,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Column {
                            TopAppBar(
                                navigationIcon = {
                                    IconButton(onClick = onBack) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                                    }
                                },
                                title = {
                                    Column(modifier = Modifier.clickable { showJumpPageDialog = true }) {
                                        Text(
                                            text = state.documentTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${state.currentPage} / ${state.pageCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(onClick = { viewModel.setSnipMode(true) }) {
                                        Icon(Icons.Default.Crop, contentDescription = stringResource(R.string.snip_region))
                                    }
                                    IconButton(onClick = { showSearchBar = !showSearchBar }) {
                                        Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search))
                                    }
                                    IconButton(onClick = { showDrawerSheet = true }) {
                                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.toc_outline))
                                    }
                                    IconButton(onClick = { showDisplaySheet = true }) {
                                        Icon(Icons.Default.Tune, contentDescription = stringResource(R.string.reader_display))
                                    }
                                }
                            )

                            if (showSearchBar) {
                                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = {
                                                searchQuery = it
                                                viewModel.pdfController.search(it)
                                            },
                                            placeholder = { Text(stringResource(R.string.search_in_pdf)) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (state.searchMatchTotal > 0) {
                                            Text(
                                                "${state.searchMatchCurrent}/${state.searchMatchTotal}",
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 6.dp)
                                            )
                                        }
                                        IconButton(onClick = { viewModel.pdfController.previousSearchMatch() }) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null)
                                        }
                                        IconButton(onClick = { viewModel.pdfController.nextSearchMatch() }) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                                        }
                                        IconButton(onClick = {
                                            showSearchBar = false
                                            searchQuery = ""
                                            viewModel.pdfController.clearSearch()
                                        }) {
                                            Icon(Icons.Default.Close, null)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating Pill Selection Toolbar (Copy, Highlight, 3 pinned AI actions, More)
                    val sel = state.selection
                    androidx.compose.animation.AnimatedVisibility(
                        visible = sel != null && !state.isSnipMode,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 84.dp, start = 12.dp, end = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            tonalElevation = 8.dp,
                            shadowElevation = 8.dp,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            FlowRow(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AssistChip(
                                    onClick = {
                                        if (state.settings.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("PDF", sel?.selectedText.orEmpty()))
                                        Toast.makeText(context, context.getString(R.string.copied_to_clipboard), Toast.LENGTH_SHORT).show()
                                        viewModel.pdfController.clearSelection()
                                    },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp)) },
                                    label = { Text(stringResource(R.string.copy)) }
                                )
                                AssistChip(
                                    onClick = {
                                        if (state.settings.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.saveCurrentHighlight()
                                    },
                                    leadingIcon = { Icon(Icons.Default.BorderColor, null, Modifier.size(16.dp)) },
                                    label = { Text(stringResource(R.string.highlight)) }
                                )
                                pinnedActions.forEach { action ->
                                    AssistChip(
                                        onClick = {
                                            if (state.settings.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.triggerActionOnSelection(action)
                                        },
                                        leadingIcon = { Icon(actionIcon(action.iconName), null, Modifier.size(16.dp)) },
                                        label = { Text(action.localizedTitle(state.settings.appLanguage)) }
                                    )
                                }
                                AssistChip(
                                    onClick = {
                                        pendingSnipCoords = null
                                        showAllActionsSheet = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp)) },
                                    label = { Text(stringResource(R.string.more)) }
                                )
                            }
                        }
                    }

                    // Bottom Scrubber Bar
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.showBars && !state.isSnipMode,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Surface(
                            tonalElevation = 4.dp,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                IconButton(onClick = viewModel::toggleCurrentPageBookmark) {
                                    Icon(
                                        if (isCurrentBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = stringResource(R.string.bookmarks)
                                    )
                                }
                                var sliderPos by remember(state.currentPage) {
                                    mutableStateOf(state.currentPage.toFloat())
                                }
                                Slider(
                                    value = sliderPos.coerceIn(1f, state.pageCount.coerceAtLeast(2).toFloat()),
                                    onValueChange = { sliderPos = it },
                                    onValueChangeFinished = {
                                        viewModel.goToPageAnyEngine(sliderPos.toInt())
                                    },
                                    enabled = state.pageCount > 1,
                                    valueRange = 1f..state.pageCount.coerceAtLeast(2).toFloat(),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { showJumpPageDialog = true }) {
                                    Text("${state.currentPage}/${state.pageCount}")
                                }
                            }
                        }
                    }
                }

                // Tablet Split Side Panel for AI Result
                if (isTabletWide && state.aiPanel.isVisible) {
                    Surface(
                        tonalElevation = 3.dp,
                        modifier = Modifier
                            .width(420.dp)
                            .fillMaxHeight()
                    ) {
                        AiResultPanelContent(
                            panel = state.aiPanel,
                            providers = state.providers,
                            settings = state.settings,
                            onDismiss = viewModel::dismissAiPanel,
                            onStop = viewModel::stopGeneration,
                            onRegenerate = viewModel::regenerateCurrent,
                            onDifficultyChange = viewModel::changeDifficultyAndRegenerate,
                            onLengthChange = viewModel::changeLengthAndRegenerate,
                            onSwitchProviderModel = viewModel::switchProviderAndRegenerate,
                            onSendFollowUp = viewModel::sendFollowUp,
                            onPinNote = viewModel::pinResponseAsNote,
                            onSaveFlashcards = viewModel::saveFlashcardsFromResponse,
                            onAcceptPrivacy = viewModel::acceptPrivacyAndRunPending
                        )
                    }
                }
            }
        }

        // Phone BottomSheet for AI Result
        if (!isTabletWide && state.aiPanel.isVisible) {
            ModalBottomSheet(
                onDismissRequest = viewModel::dismissAiPanel,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
            ) {
                AiResultPanelContent(
                    panel = state.aiPanel,
                    providers = state.providers,
                    settings = state.settings,
                    onDismiss = viewModel::dismissAiPanel,
                    onStop = viewModel::stopGeneration,
                    onRegenerate = viewModel::regenerateCurrent,
                    onDifficultyChange = viewModel::changeDifficultyAndRegenerate,
                    onLengthChange = viewModel::changeLengthAndRegenerate,
                    onSwitchProviderModel = viewModel::switchProviderAndRegenerate,
                    onSendFollowUp = viewModel::sendFollowUp,
                    onPinNote = viewModel::pinResponseAsNote,
                    onSaveFlashcards = viewModel::saveFlashcardsFromResponse,
                    onAcceptPrivacy = viewModel::acceptPrivacyAndRunPending
                )
            }
        }
    }

    // All AI Actions Picker BottomSheet
    if (showAllActionsSheet) {
        AllActionsSheet(
            actions = state.actions,
            language = state.settings.appLanguage,
            onSelectAction = { action ->
                showAllActionsSheet = false
                val snip = pendingSnipCoords
                pendingSnipCoords = null
                if (snip != null && snip.size == 4) {
                    viewModel.triggerActionOnSnippedRegion(snip[0], snip[1], snip[2], snip[3], action)
                } else {
                    viewModel.triggerActionOnSelection(action)
                }
            },
            onDismiss = {
                showAllActionsSheet = false
                pendingSnipCoords = null
            }
        )
    }

    // TOC, Bookmarks & Notes Sheet
    if (showDrawerSheet) {
        ReaderStructureSheet(
            state = state,
            onGoToPage = { page ->
                showDrawerSheet = false
                viewModel.goToPageAnyEngine(page)
            },
            onDismiss = { showDrawerSheet = false }
        )
    }

    // Display & Reader Controls Sheet
    if (showDisplaySheet) {
        ReaderDisplaySheet(
            state = state,
            onRenderEngine = viewModel::setRenderEngine,
            onScrollMode = viewModel::setScrollMode,
            onColorFilter = viewModel::setColorFilter,
            onZoomMode = { viewModel.pdfController.setZoomMode(it) },
            onRotate = { viewModel.pdfController.rotateClockwise() },
            onBrightness = viewModel::setBrightness,
            onKeepScreenOn = viewModel::setKeepScreenOn,
            onDismiss = { showDisplaySheet = false }
        )
    }

    // Jump to page dialog
    if (showJumpPageDialog) {
        var pageText by remember { mutableStateOf(state.currentPage.toString()) }
        AlertDialog(
            onDismissRequest = { showJumpPageDialog = false },
            title = { Text(stringResource(R.string.jump_to_page)) },
            text = {
                OutlinedTextField(
                    value = pageText,
                    onValueChange = { pageText = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.page_number_hint, state.pageCount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = pageText.toIntOrNull()?.coerceIn(1, state.pageCount)
                    if (target != null) viewModel.goToPageAnyEngine(target)
                    showJumpPageDialog = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showJumpPageDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AllActionsSheet(
    actions: List<AiAction>,
    language: com.minab.smartpdf.domain.model.AppLanguage,
    onSelectAction: (AiAction) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.all_ai_actions),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_actions)) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.height(420.dp)
            ) {
                AiActionCategory.entries.forEach { category ->
                    val itemsInCat = actions.filter {
                        it.category == category &&
                            (query.isBlank() || it.localizedTitle(language).contains(query, ignoreCase = true))
                    }
                    if (itemsInCat.isNotEmpty()) {
                        item(key = category.name) {
                            Text(
                                text = category.localizedLabel(language),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsInCat.forEach { action ->
                                    AssistChip(
                                        onClick = { onSelectAction(action) },
                                        leadingIcon = { Icon(actionIcon(action.iconName), null, Modifier.size(18.dp)) },
                                        label = { Text(action.localizedTitle(language)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderStructureSheet(
    state: ReaderUiState,
    onGoToPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.toc_outline)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.bookmarks)) })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(stringResource(R.string.notes_highlights)) })
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (tab) {
                    0 -> if (state.outline.isEmpty()) {
                        item { Text(stringResource(R.string.no_outline), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(state.outline) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onGoToPage(item.pageNumber) }
                                    .padding(start = (item.level * 14).dp, top = 8.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.title, modifier = Modifier.weight(1f), maxLines = 2)
                                Text("p.${item.pageNumber}", color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider()
                        }
                    }
                    1 -> if (state.bookmarks.isEmpty()) {
                        item { Text(stringResource(R.string.no_bookmarks), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(state.bookmarks) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onGoToPage(bm.pageNumber) }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(bm.label)
                                Text("p.${bm.pageNumber}", color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider()
                        }
                    }
                    2 -> if (state.highlights.isEmpty() && state.aiNotes.isEmpty()) {
                        item { Text(stringResource(R.string.no_notes), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(state.aiNotes) { note ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onGoToPage(note.pageNumber) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("${note.actionTitle} • p.${note.pageNumber}", fontWeight = FontWeight.SemiBold)
                                    if (note.quotedText.isNotBlank()) {
                                        Text(note.quotedText, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(note.aiResponseMarkdown, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        items(state.highlights) { h ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onGoToPage(h.pageNumber) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Highlight • p.${h.pageNumber}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(h.selectedText, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReaderDisplaySheet(
    state: ReaderUiState,
    onRenderEngine: (PdfRenderEngine) -> Unit,
    onScrollMode: (PdfScrollMode) -> Unit,
    onColorFilter: (PdfColorFilter) -> Unit,
    onZoomMode: (PdfZoomMode) -> Unit,
    onRotate: () -> Unit,
    onBrightness: (Float) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.reader_display), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Text(stringResource(R.string.render_engine), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.renderEngine == PdfRenderEngine.SMART_PDFJS,
                    onClick = { onRenderEngine(PdfRenderEngine.SMART_PDFJS) },
                    label = { Text(stringResource(R.string.engine_smart_pdfjs)) }
                )
                FilterChip(
                    selected = state.renderEngine == PdfRenderEngine.NATIVE_FAST,
                    onClick = { onRenderEngine(PdfRenderEngine.NATIVE_FAST) },
                    label = { Text(stringResource(R.string.engine_native_fast)) }
                )
            }

            Text(stringResource(R.string.scroll_mode), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PdfScrollMode.VERTICAL to R.string.scroll_vertical,
                    PdfScrollMode.HORIZONTAL to R.string.scroll_horizontal,
                    PdfScrollMode.SINGLE_PAGE to R.string.scroll_single
                ).forEach { (mode, res) ->
                    FilterChip(selected = state.scrollMode == mode, onClick = { onScrollMode(mode) }, label = { Text(stringResource(res)) })
                }
            }

            Text(stringResource(R.string.color_filter), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PdfColorFilter.NORMAL to R.string.filter_normal,
                    PdfColorFilter.SMART_DARK to R.string.filter_smart_dark,
                    PdfColorFilter.SEPIA to R.string.filter_sepia,
                    PdfColorFilter.HIGH_CONTRAST to R.string.filter_high_contrast
                ).forEach { (f, res) ->
                    FilterChip(selected = state.colorFilter == f, onClick = { onColorFilter(f) }, label = { Text(stringResource(res)) })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { onZoomMode(PdfZoomMode.FIT_WIDTH) },
                    leadingIcon = { Icon(Icons.Default.FitScreen, null, Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.fit_width)) }
                )
                AssistChip(
                    onClick = { onZoomMode(PdfZoomMode.FIT_PAGE) },
                    leadingIcon = { Icon(Icons.Default.FitScreen, null, Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.fit_page)) }
                )
                AssistChip(
                    onClick = onRotate,
                    leadingIcon = { Icon(Icons.Default.RotateRight, null, Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.rotate)) }
                )
            }

            Text(stringResource(R.string.brightness), style = MaterialTheme.typography.labelLarge)
            Slider(
                value = if (state.brightness < 0f) 0.5f else state.brightness,
                onValueChange = onBrightness,
                valueRange = 0.08f..1.0f
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.keep_screen_on), modifier = Modifier.weight(1f))
                Switch(checked = state.keepScreenOn, onCheckedChange = onKeepScreenOn)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
