package com.minab.smartpdf.ui.components

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.minab.smartpdf.R
import com.minab.smartpdf.core.MathExpressionEvaluator
import com.minab.smartpdf.pdf.MimeFixedAssetsPathHandler
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.Locale

private val mathPlotRegex = Regex("```mathplot\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)

/**
 * Replaces ```mathplot JSON blocks with ```chartjs JSON blocks whose (x, y) coordinates
 * are evaluated deterministically in Kotlin using MathExpressionEvaluator.
 */
fun preprocessMathPlotBlocks(markdown: String): String {
    if (!markdown.contains("```mathplot", ignoreCase = true)) return markdown
    return mathPlotRegex.replace(markdown) { match ->
        val rawJson = match.groupValues[1].trim()
        val chartJson = runCatching {
            val obj = Json.parseToJsonElement(rawJson).jsonObject
            val expr = obj["expression"]?.jsonPrimitive?.content ?: "x"
            val xMin = obj["xMin"]?.jsonPrimitive?.doubleOrNull ?: -10.0
            val xMax = obj["xMax"]?.jsonPrimitive?.doubleOrNull ?: 10.0
            val label = obj["label"]?.jsonPrimitive?.content ?: "y = $expr"
            val points = MathExpressionEvaluator.sampleFunction(expr, xMin, xMax, steps = 120)

            buildJsonObject {
                put("type", "line")
                put("data", buildJsonObject {
                    put("labels", buildJsonArray {
                        points.forEach { add(kotlinx.serialization.json.JsonPrimitive(String.format(Locale.US, "%.2f", it.x))) }
                    })
                    put("datasets", buildJsonArray {
                        add(buildJsonObject {
                            put("label", label)
                            put("borderColor", "#4f46e5")
                            put("borderWidth", 2)
                            put("pointRadius", 0)
                            put("tension", 0.15)
                            put("data", buildJsonArray {
                                points.forEach { p ->
                                    if (p.y == null) add(kotlinx.serialization.json.JsonNull)
                                    else add(kotlinx.serialization.json.JsonPrimitive(p.y))
                                }
                            })
                        })
                    })
                })
                put("options", buildJsonObject {
                    put("responsive", true)
                    put("scales", buildJsonObject {
                        put("x", buildJsonObject { put("ticks", buildJsonObject { put("maxTicksLimit", 8) }) })
                    })
                })
            }.toString()
        }.getOrNull()

        if (chartJson != null) "```chartjs\n$chartJson\n```" else match.value
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AiRichContentView(
    markdown: String,
    isStreaming: Boolean,
    themeToken: String,
    fontSizePx: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val json = remember { Json }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isReady by remember { mutableStateOf(false) }
    var contentHeightPx by remember { mutableIntStateOf(300) }

    val processedMarkdown = remember(markdown, isStreaming) {
        if (isStreaming) markdown else preprocessMathPlotBlocks(markdown)
    }

    LaunchedEffect(isReady, processedMarkdown, isStreaming, themeToken, fontSizePx) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isReady) return@LaunchedEffect
        val escapedMd = json.encodeToString(processedMarkdown)
        wv.evaluateJavascript(
            "window.MinabRenderer?.setTheme('$themeToken', $fontSizePx);" +
                "window.MinabRenderer?.updateMarkdown($escapedMd, $isStreaming);",
            null
        )
    }

    val heightDp = with(density) { contentHeightPx.coerceIn(140, 6000).toDp() }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp),
        factory = { ctx ->
            val assetLoader = WebViewAssetLoader.Builder()
                .setDomain("appassets.androidplatform.net")
                .addPathHandler("/assets/", MimeFixedAssetsPathHandler(ctx))
                .build()

            WebView(ctx).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                isVerticalScrollBarEnabled = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)

                val bridge = object {
                    @JavascriptInterface
                    fun onContentHeightChanged(heightCssPx: Int) {
                        post {
                            val scaled = (heightCssPx * ctx.resources.displayMetrics.density).toInt()
                            contentHeightPx = scaled.coerceAtLeast(160)
                        }
                    }

                    @JavascriptInterface
                    fun onSavePng(dataUrl: String) {
                        post { saveBase64PngToGallery(ctx, dataUrl) }
                    }
                }
                addJavascriptInterface(bridge, "MinabRendererBridge")

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest
                    ): WebResourceResponse? {
                        val url = request.url
                        if (url.host != "appassets.androidplatform.net") {
                            return WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), "".byteInputStream())
                        }
                        return assetLoader.shouldInterceptRequest(url)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest
                    ): Boolean = request.url.host != "appassets.androidplatform.net"

                    override fun onPageFinished(view: WebView?, url: String?) {
                        isReady = true
                    }
                }
                webViewRef = this
                loadUrl("https://appassets.androidplatform.net/assets/renderer/renderer.html")
            }
        }
    )
}

private fun saveBase64PngToGallery(context: Context, dataUrl: String) {
    runCatching {
        val base64Part = dataUrl.substringAfter("base64,", "")
        if (base64Part.isBlank()) return
        val bytes = Base64.decode(base64Part, Base64.DEFAULT)
        val fileName = "Minab_Chart_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MinabSmartPDF")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        Toast.makeText(context, context.getString(R.string.saved_to_gallery), Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, context.getString(R.string.save_failed), Toast.LENGTH_SHORT).show()
    }
}
