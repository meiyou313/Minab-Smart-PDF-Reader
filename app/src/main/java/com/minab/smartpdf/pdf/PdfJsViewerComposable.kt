package com.minab.smartpdf.pdf

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.util.Base64
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.minab.smartpdf.core.AppBugLogger
import com.minab.smartpdf.domain.model.PdfColorFilter
import com.minab.smartpdf.domain.model.PdfHighlight
import com.minab.smartpdf.domain.model.PdfOutlineItem
import com.minab.smartpdf.domain.model.PdfScrollMode
import com.minab.smartpdf.domain.model.PdfZoomMode
import com.minab.smartpdf.domain.model.TextSelectionPayload
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream

class PdfJsController(
    private val json: Json
) : PdfEngine {

    private val _events = MutableSharedFlow<PdfEvent>(extraBufferCapacity = 32)
    override val events: SharedFlow<PdfEvent> = _events.asSharedFlow()

    internal var webView: WebView? = null
    internal var isPageReady = false
    internal var hasDocumentLoaded = false
    internal var activeDocumentUri: Uri? = null
    private var pendingLoadScript: String? = null

    fun loadDocument(
        initialPage: Int,
        initialZoom: Float,
        scrollMode: PdfScrollMode,
        colorFilter: PdfColorFilter
    ) {
        hasDocumentLoaded = false
        val script = "window.MinabPdf && window.MinabPdf.load(" +
            "'https://appassets.androidplatform.net/pdf/current.pdf', " +
            "$initialPage, $initialZoom, '${scrollMode.name}', '${colorFilter.name}');"
        if (isPageReady) {
            eval(script)
        } else {
            pendingLoadScript = script
        }
    }

    internal fun onHtmlReady() {
        isPageReady = true
        pendingLoadScript?.let {
            eval(it)
            pendingLoadScript = null
        }
    }

    internal fun notifyViewportResized() {
        if (isPageReady) {
            eval("window.MinabPdf?.onResize();")
        }
    }

    override fun goToPage(pageNumber: Int) = eval("window.MinabPdf?.goToPage($pageNumber);")
    override fun nextPage() = eval("window.MinabPdf?.nextPage();")
    override fun previousPage() = eval("window.MinabPdf?.previousPage();")
    override fun zoomIn() = eval("window.MinabPdf?.zoomBy(1.18);")
    override fun zoomOut() = eval("window.MinabPdf?.zoomBy(0.85);")
    override fun setZoomMode(mode: PdfZoomMode) = eval("window.MinabPdf?.setZoomMode('${mode.name}');")
    override fun rotateClockwise() = eval("window.MinabPdf?.rotateClockwise();")
    override fun setScrollMode(mode: PdfScrollMode) = eval("window.MinabPdf?.setScrollMode('${mode.name}');")
    override fun setColorFilter(filter: PdfColorFilter) = eval("window.MinabPdf?.setColorFilter('${filter.name}');")

    override fun search(query: String) {
        val escaped = json.encodeToString(query)
        eval("window.MinabPdf?.search($escaped);")
    }

    override fun nextSearchMatch() = eval("window.MinabPdf?.nextMatch();")
    override fun previousSearchMatch() = eval("window.MinabPdf?.prevMatch();")
    override fun clearSearch() = eval("window.MinabPdf?.clearSearch();")
    override fun clearSelection() = eval("window.MinabPdf?.clearSelection();")

    override fun applyHighlights(highlights: List<PdfHighlight>) {
        val payload = json.encodeToString(
            highlights.map { mapOf("page" to it.pageNumber.toString(), "text" to it.selectedText, "color" to it.colorHex) }
        )
        eval("window.MinabPdf?.applyHighlights($payload);")
    }

    fun captureVisibleBitmap(): Bitmap? {
        val wv = webView ?: return null
        if (wv.width <= 0 || wv.height <= 0) return null
        val bitmap = Bitmap.createBitmap(wv.width, wv.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        wv.draw(canvas)
        return bitmap
    }

    fun cropAndEncodeBase64(
        leftRatio: Float,
        topRatio: Float,
        rightRatio: Float,
        bottomRatio: Float
    ): String? {
        val full = captureVisibleBitmap() ?: return null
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

    private fun eval(js: String) {
        val wv = webView ?: return
        wv.post { wv.evaluateJavascript(js, null) }
    }

    @Suppress("unused")
    inner class Bridge {
        @JavascriptInterface
        fun onLog(level: String, message: String) {
            when (level.uppercase()) {
                "ERROR" -> AppBugLogger.e("PDFJS", message)
                "WARN" -> AppBugLogger.w("PDFJS", message)
                else -> AppBugLogger.i("PDFJS", message)
            }
        }

        @JavascriptInterface
        fun onViewerReady() {
            webView?.post { onHtmlReady() }
        }

        @JavascriptInterface
        fun onDocumentLoaded(pageCount: Int, title: String) {
            hasDocumentLoaded = true
            _events.tryEmit(PdfEvent.DocumentLoaded(pageCount, title))
        }

        @JavascriptInterface
        fun onPageChanged(pageNumber: Int, zoom: Float) {
            _events.tryEmit(PdfEvent.PageChanged(pageNumber, zoom))
        }

        @JavascriptInterface
        fun onTextSelected(payloadJson: String) {
            runCatching {
                json.decodeFromString<TextSelectionPayload>(payloadJson)
            }.onSuccess { payload ->
                if (payload.selectedText.isNotBlank()) {
                    _events.tryEmit(PdfEvent.TextSelected(payload))
                }
            }
        }

        @JavascriptInterface
        fun onSelectionCleared() {
            _events.tryEmit(PdfEvent.SelectionCleared)
        }

        @JavascriptInterface
        fun onOutlineLoaded(outlineJson: String) {
            val items = runCatching { json.decodeFromString<List<PdfOutlineItem>>(outlineJson) }
                .getOrDefault(emptyList())
            _events.tryEmit(PdfEvent.OutlineLoaded(items))
        }

        @JavascriptInterface
        fun onSearchResult(current: Int, total: Int) {
            _events.tryEmit(PdfEvent.SearchResult(current, total))
        }

        @JavascriptInterface
        fun onViewerTapped() {
            _events.tryEmit(PdfEvent.ViewerTapped)
        }

        @JavascriptInterface
        fun onLoadError(message: String) {
            _events.tryEmit(PdfEvent.LoadError(message))
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PdfJsViewerComposable(
    documentUri: Uri,
    controller: PdfJsController,
    initialPage: Int,
    initialZoom: Float,
    scrollMode: PdfScrollMode,
    colorFilter: PdfColorFilter,
    modifier: Modifier = Modifier
) {
    DisposableEffect(documentUri) {
        controller.activeDocumentUri = documentUri
        controller.loadDocument(initialPage, initialZoom, scrollMode, colorFilter)
        onDispose { }
    }

    AndroidView(
        modifier = modifier,
        update = {
            controller.activeDocumentUri = documentUri
        },
        factory = { context ->
            val assetLoader = WebViewAssetLoader.Builder()
                .setDomain("appassets.androidplatform.net")
                .addPathHandler("/assets/", MimeFixedAssetsPathHandler(context))
                .build()

            var loggedSize = false

            val webView = object : WebView(context) {
                override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
                    super.onSizeChanged(w, h, oldw, oldh)
                    if (w > 0 && h > 0) {
                        if (!loggedSize) {
                            loggedSize = true
                            AppBugLogger.i("WEBVIEW", "WebView size: ${w}x${h}")
                        }
                        if (oldw == 0 || oldh == 0) {
                            controller.notifyViewportResized()
                        }
                    }
                }

                override fun startActionMode(callback: ActionMode.Callback?): ActionMode? {
                    return super.startActionMode(suppressSystemCopyMenu(callback))
                }

                override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? {
                    return super.startActionMode(suppressSystemCopyMenu(callback), type)
                }

                private fun suppressSystemCopyMenu(cb: ActionMode.Callback?): ActionMode.Callback? {
                    if (cb == null) return null
                    return object : ActionMode.Callback2() {
                        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                            menu?.clear()
                            return true
                        }
                        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                            menu?.clear()
                            return false
                        }
                        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean = false
                        override fun onDestroyActionMode(mode: ActionMode?) {
                            cb.onDestroyActionMode(mode)
                        }
                    }
                }
            }.apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#ECEEF2"))
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = false
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                settings.useWideViewPort = false
                settings.loadWithOverviewMode = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

                addJavascriptInterface(controller.Bridge(), "MinabPdfBridge")
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        if (consoleMessage != null &&
                            consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR &&
                            !controller.hasDocumentLoaded
                        ) {
                            controller.Bridge().onLoadError(consoleMessage.message() ?: "Viewer script error")
                        }
                        return super.onConsoleMessage(consoleMessage)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest
                    ): WebResourceResponse? {
                        val url = request.url
                        if (url.host != "appassets.androidplatform.net") {
                            return WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), "".byteInputStream())
                        }
                        if (url.path == "/pdf/current.pdf") {
                            val activeUri = controller.activeDocumentUri ?: documentUri
                            return ContentUriPdfStreamHandler.handle(
                                context = context,
                                uri = activeUri,
                                method = request.method,
                                requestHeaders = request.requestHeaders
                            )
                        }
                        return assetLoader.shouldInterceptRequest(url)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest
                    ): Boolean = request.url.host != "appassets.androidplatform.net"

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true && !controller.hasDocumentLoaded) {
                            controller.Bridge().onLoadError(error?.description?.toString() ?: "Failed to load viewer")
                        }
                    }
                }
                controller.activeDocumentUri = documentUri
                controller.webView = this
                AppBugLogger.i(
                    "WEBVIEW",
                    "Opening PDF viewer",
                    "uri=${documentUri.scheme}://${documentUri.authority} | webView=${AppBugLogger.resolveWebViewVersion(context)}"
                )
                loadUrl("https://appassets.androidplatform.net/assets/pdfjs/viewer.html")
            }

            FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                addView(webView)
            }
        }
    )
}
