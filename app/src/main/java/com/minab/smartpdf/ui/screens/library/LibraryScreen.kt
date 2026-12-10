package com.minab.smartpdf.ui.screens.library

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minab.smartpdf.R
import com.minab.smartpdf.domain.model.PdfDocument
import com.minab.smartpdf.domain.model.ThemeMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpenDocument: (String) -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showSearch by remember { mutableStateOf(false) }
    var docForRename by remember { mutableStateOf<PdfDocument?>(null) }
    var docForFolder by remember { mutableStateOf<PdfDocument?>(null) }
    var pendingMarkdownExport by remember { mutableStateOf<String?>(null) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importAndOpenPdf(uri, onOpenDocument)
        }
    }

    val exportMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        val content = pendingMarkdownExport
        pendingMarkdownExport = null
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (showSearch) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::setSearchQuery,
                            placeholder = { Text(stringResource(R.string.search_documents)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.library_title),
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    val isDarkNow = when (state.settings.themeMode) {
                        ThemeMode.DARK, ThemeMode.AMOLED -> true
                        ThemeMode.LIGHT, ThemeMode.SEPIA -> false
                        ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    }
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) viewModel.setSearchQuery("")
                    }) {
                        Icon(if (showSearch) Icons.Default.Close else Icons.Default.Search, contentDescription = stringResource(R.string.search))
                    }
                    IconButton(onClick = { viewModel.toggleDarkLightMode(isDarkNow) }) {
                        Icon(
                            if (isDarkNow) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = stringResource(R.string.theme_mode)
                        )
                    }
                    IconButton(onClick = onOpenFlashcards) {
                        Icon(Icons.Default.Style, contentDescription = stringResource(R.string.flashcards))
                    }
                    IconButton(onClick = onOpenProviders) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = stringResource(R.string.ai_providers))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.open_pdf)) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = viewModel::toggleGridView,
                        leadingIcon = {
                            Icon(
                                if (state.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (state.isGridView) stringResource(R.string.view_list) else stringResource(R.string.view_grid)) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter == LibraryFilter.ALL && state.selectedFolder == null,
                        onClick = {
                            viewModel.setFilter(LibraryFilter.ALL)
                            viewModel.setSelectedFolder(null)
                        },
                        label = { Text(stringResource(R.string.filter_all)) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter == LibraryFilter.RECENT,
                        onClick = { viewModel.setFilter(LibraryFilter.RECENT) },
                        label = { Text(stringResource(R.string.filter_recent)) }
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter == LibraryFilter.FAVORITES,
                        onClick = { viewModel.setFilter(LibraryFilter.FAVORITES) },
                        label = { Text(stringResource(R.string.filter_favorites)) }
                    )
                }
                items(state.folders) { folder ->
                    FilterChip(
                        selected = state.selectedFolder == folder,
                        onClick = {
                            viewModel.setSelectedFolder(if (state.selectedFolder == folder) null else folder)
                        },
                        leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(folder) }
                    )
                }
            }

            if (state.documents.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.empty_library_title),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.empty_library_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (state.isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.documents, key = { it.uriString }) { doc ->
                        PdfGridCard(
                            doc = doc,
                            onClick = { onOpenDocument(doc.uriString) },
                            onToggleFav = { viewModel.toggleFavorite(doc) },
                            onRename = { docForRename = doc },
                            onFolder = { docForFolder = doc },
                            onExportNotes = {
                                scope.launch {
                                    pendingMarkdownExport = viewModel.buildNotesMarkdown(doc)
                                    exportMdLauncher.launch("${doc.title}_notes.md")
                                }
                            },
                            onDelete = { viewModel.deleteDocument(doc.uriString) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.documents, key = { it.uriString }) { doc ->
                        PdfListRow(
                            doc = doc,
                            onClick = { onOpenDocument(doc.uriString) },
                            onToggleFav = { viewModel.toggleFavorite(doc) },
                            onRename = { docForRename = doc },
                            onFolder = { docForFolder = doc },
                            onExportNotes = {
                                scope.launch {
                                    pendingMarkdownExport = viewModel.buildNotesMarkdown(doc)
                                    exportMdLauncher.launch("${doc.title}_notes.md")
                                }
                            },
                            onDelete = { viewModel.deleteDocument(doc.uriString) }
                        )
                    }
                }
            }
        }
    }

    docForRename?.let { target ->
        var text by remember(target) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { docForRename = null },
            title = { Text(stringResource(R.string.rename_document)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameDocument(target.uriString, text)
                    docForRename = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { docForRename = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    docForFolder?.let { target ->
        var folder by remember(target) { mutableStateOf(target.folderName) }
        AlertDialog(
            onDismissRequest = { docForFolder = null },
            title = { Text(stringResource(R.string.move_to_folder)) },
            text = {
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    placeholder = { Text(stringResource(R.string.folder_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setFolder(target.uriString, folder)
                    docForFolder = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { docForFolder = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun PdfThumbnailBox(thumbnailPath: String?, modifier: Modifier = Modifier) {
    val bmp = remember(thumbnailPath) {
        thumbnailPath?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

@Composable
private fun PdfGridCard(
    doc: PdfDocument,
    onClick: () -> Unit,
    onToggleFav: () -> Unit,
    onRename: () -> Unit,
    onFolder: () -> Unit,
    onExportNotes: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val progress = if (doc.pageCount > 0) (doc.lastPage.toFloat() / doc.pageCount).coerceIn(0f, 1f) else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box {
                PdfThumbnailBox(
                    thumbnailPath = doc.thumbnailPath,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.75f)
                )
                IconButton(
                    onClick = onToggleFav,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(
                        if (doc.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (doc.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = null)
                    }
                    DocumentMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onRename = onRename,
                        onFolder = onFolder,
                        onExportNotes = onExportNotes,
                        onDelete = onDelete
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.page_progress, doc.lastPage, doc.pageCount.coerceAtLeast(1)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun PdfListRow(
    doc: PdfDocument,
    onClick: () -> Unit,
    onToggleFav: () -> Unit,
    onRename: () -> Unit,
    onFolder: () -> Unit,
    onExportNotes: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val progress = if (doc.pageCount > 0) (doc.lastPage.toFloat() / doc.pageCount).coerceIn(0f, 1f) else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PdfThumbnailBox(
                thumbnailPath = doc.thumbnailPath,
                modifier = Modifier.size(width = 52.dp, height = 70.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.page_progress, doc.lastPage, doc.pageCount.coerceAtLeast(1)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
            IconButton(onClick = onToggleFav) {
                Icon(
                    if (doc.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = null,
                    tint = if (doc.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = null)
                }
                DocumentMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    onRename = onRename,
                    onFolder = onFolder,
                    onExportNotes = onExportNotes,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun DocumentMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onFolder: () -> Unit,
    onExportNotes: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.rename_document)) },
            leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
            onClick = { onDismiss(); onRename() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.move_to_folder)) },
            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null) },
            onClick = { onDismiss(); onFolder() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.export_notes_md)) },
            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
            onClick = { onDismiss(); onExportNotes() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.delete)) },
            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}
