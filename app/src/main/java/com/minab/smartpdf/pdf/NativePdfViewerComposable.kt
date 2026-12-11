package com.minab.smartpdf.pdf

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.minab.smartpdf.core.AppBugLogger
import com.minab.smartpdf.domain.model.PdfColorFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class NativePdfController {
    internal var jumpToPageHandler: ((Int) -> Unit)? = null
    internal var captureViewBitmap: (() -> Bitmap?)? = null

    fun goToPage(pageNumber: Int) {
        jumpToPageHandler?.invoke(pageNumber)
    }

    fun cropAndEncodeBase64(
        leftRatio: Float,
        topRatio: Float,
        rightRatio: Float,
        bottomRatio: Float
    ): String? {
        val full = captureViewBitmap?.invoke() ?: return null
        return try {
            val l = (leftRatio.coerceIn(0f, 1f) * full.width).toInt()
            val t = (topRatio.coerceIn(0f, 1f) * full.height).toInt()
            val r = (rightRatio.coerceIn(0f, 1f) * full.width).toInt()
            val b = (bottomRatio.coerceIn(0f, 1f) * full.height).toInt()
            val w = (r - l).coerceAtLeast(32).coerceAtMost(full.width - l)
            val h = (b - t).coerceAtLeast(32).coerceAtMost(full.height - t)
            val cropped = Bitmap.createBitmap(full, l, t, w, h)
            val out = ByteArrayOutputStream()
            cropped.compress(Bitmap.CompressFormat.JPEG, 88, out)
            cropped.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } finally {
            full.recycle()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NativePdfViewerComposable(
    documentUri: Uri,
    controller: NativePdfController,
    initialPage: Int,
    colorFilter: PdfColorFilter,
    onLoaded: (pageCount: Int) -> Unit,
    onPageChanged: (pageNumber: Int) -> Unit,
    onTapped: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (initialPage - 1).coerceAtLeast(0))

    var pageCount by remember { mutableIntStateOf(0) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    val renderMutex = remember { Mutex() }
    var zoomScale by remember { mutableFloatStateOf(1f) }

    val bitmapCache = remember {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(16 * 1024)
        object : LruCache<Int, Bitmap>(maxKb) {
            override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    controller.jumpToPageHandler = { target ->
        if (pageCount > 0) {
            scope.launch {
                listState.scrollToItem((target - 1).coerceIn(0, pageCount - 1))
            }
        }
    }
    controller.captureViewBitmap = {
        runCatching {
            val bmp = Bitmap.createBitmap(hostView.width.coerceAtLeast(1), hostView.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            hostView.draw(c)
            bmp
        }.getOrNull()
    }

    DisposableEffect(documentUri) {
        val job = scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val fd = context.contentResolver.openFileDescriptor(documentUri, "r")
                        ?: throw IllegalStateException("Cannot open PDF file descriptor")
                    val pdf = PdfRenderer(fd)
                    pfd = fd
                    renderer = pdf
                    pageCount = pdf.pageCount
                    AppBugLogger.i("NATIVE_PDF", "Opened native PdfRenderer", "pages=${pdf.pageCount}")
                    withContext(Dispatchers.Main) {
                        onLoaded(pdf.pageCount)
                    }
                }
            }.onFailure { err ->
                AppBugLogger.e("NATIVE_PDF", "Failed to open native PdfRenderer", err.message ?: "")
                onError(err.message ?: "Failed to open PDF")
            }
        }
        onDispose {
            job.cancel()
            bitmapCache.evictAll()
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            renderer = null
            pfd = null
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex + 1 }
            .distinctUntilChanged()
            .collect { page ->
                if (pageCount > 0) onPageChanged(page.coerceIn(1, pageCount))
            }
    }

    val composeFilter = remember(colorFilter) { composeColorFilter(colorFilter) }
    val bgColor = when (colorFilter) {
        PdfColorFilter.SMART_DARK -> Color(0xFF0E1014)
        PdfColorFilter.SEPIA -> Color(0xFFE9DFD0)
        PdfColorFilter.HIGH_CONTRAST -> Color.Black
        PdfColorFilter.NORMAL -> Color(0xFFECEEF2)
    }

    val transformState = rememberTransformableState { zoomChange, _, _ ->
        zoomScale = (zoomScale * zoomChange).coerceIn(1f, 3.2f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { zoomScale = if (zoomScale > 1.2f) 1f else 1.8f },
                    onTap = { onTapped() }
                )
            }
            .transformable(state = transformState, canPan = { zoomScale > 1.05f })
    ) {
        if (pageCount > 0 && renderer != null) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 68.dp, bottom = 88.dp, start = 8.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                    }
            ) {
                items(count = pageCount, key = { it }) { index ->
                    val pageIndex = index
                    var pageBitmap by remember(documentUri, pageIndex) {
                        mutableStateOf(bitmapCache.get(pageIndex))
                    }
                    var aspectRatio by remember(documentUri, pageIndex) {
                        mutableFloatStateOf(0.707f)
                    }

                    LaunchedEffect(documentUri, pageIndex, renderer) {
                        if (pageBitmap == null) {
                            val r = renderer ?: return@LaunchedEffect
                            val rendered = withContext(Dispatchers.IO) {
                                renderMutex.withLock {
                                    bitmapCache.get(pageIndex)?.let { cached ->
                                        aspectRatio = cached.width.toFloat() / cached.height.coerceAtLeast(1)
                                        return@withLock cached
                                    }
                                    runCatching {
                                        r.openPage(pageIndex).use { page ->
                                            val targetW = 1240
                                            val ratio = page.height.toFloat() / page.width.coerceAtLeast(1)
                                            val targetH = (targetW * ratio).toInt().coerceIn(200, 3200)
                                            aspectRatio = page.width.toFloat() / page.height.coerceAtLeast(1)
                                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                                            bmp.eraseColor(AndroidColor.WHITE)
                                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                            bitmapCache.put(pageIndex, bmp)
                                            bmp
                                        }
                                    }.getOrNull()
                                }
                            }
                            pageBitmap = rendered
                        }
                    }

                    Surface(
                        shadowElevation = 2.dp,
                        shape = RoundedCornerShape(4.dp),
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio)
                            .clip(RoundedCornerShape(4.dp))
                    ) {
                        val bmp = pageBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Page ${pageIndex + 1}",
                                contentScale = ContentScale.FillWidth,
                                colorFilter = composeFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun composeColorFilter(filter: PdfColorFilter): ColorFilter? = when (filter) {
    PdfColorFilter.NORMAL -> null
    PdfColorFilter.SMART_DARK -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -0.9f, 0f, 0f, 0f, 240f,
                0f, -0.9f, 0f, 0f, 240f,
                0f, 0f, -0.9f, 0f, 245f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    PdfColorFilter.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.96f, 0f, 0f, 0f, 10f,
                0f, 0.90f, 0f, 0f, 4f,
                0f, 0f, 0.78f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    PdfColorFilter.HIGH_CONTRAST -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -1.2f, 0f, 0f, 0f, 255f,
                0f, -1.2f, 0f, 0f, 255f,
                0f, 0f, -1.2f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}
