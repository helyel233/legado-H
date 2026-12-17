package io.legado.app.ui.book.read.config

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.text.format.Formatter
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream

class ReaderAssetPreviewActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var titleText by mutableStateOf("")
    private var infoText by mutableStateOf("")
    private var htmlContent by mutableStateOf<String?>(null)
    private var previewWebView: WebView? = null

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        titleText = getString(R.string.reader_assets_preview)
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val palette = rememberAppManagementPalette()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.settings.page)
                ) {
                    AppComposeTopBar(
                        title = titleText,
                        palette = palette,
                        onBack = ::finish,
                        wallpaperVisible = false
                    )
                    if (infoText.isNotEmpty()) {
                        Text(
                            text = infoText,
                            color = palette.settings.secondaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                    AndroidView(
                        factory = { ctx ->
                            createPreviewWebView(ctx).also { previewWebView = it }
                        },
                        update = { webView ->
                            val html = htmlContent
                            if (html != null && webView.tag != html) {
                                webView.tag = html
                                webView.loadDataWithBaseURL(
                                    "https://reader-assets-preview.epub.local/",
                                    html,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .navigationBarsPadding()
                    )
                }
            }
        }
        lifecycleScope.launch {
            try {
                val asset = withContext(Dispatchers.IO) {
                    val id = intent.getStringExtra("assetId").orEmpty()
                    ReaderAssets.store.find(id)?.also { ReaderAssets.store.verifiedBytes(id) }
                        ?: error(getString(R.string.reader_assets_missing))
                }
                titleText = asset.name
                infoText = listOf(
                    asset.extension.uppercase(),
                    Formatter.formatFileSize(this@ReaderAssetPreviewActivity, asset.size),
                    if (asset.kind == "image") "${asset.width} × ${asset.height}" else getString(R.string.reader_assets_fonts)
                ).joinToString(" · ")
                val doc = Document.createShell("")
                doc.head().appendElement("meta").attr("name", "viewport").attr("content", "width=device-width,initial-scale=1")
                val family = ReaderAssetReferences.fontFamily(asset.id)
                val background = "#%06x".format(themeCardColorOrDefault() and 0xffffff)
                val foreground = "#%06x".format(primaryTextColor and 0xffffff)
                doc.head().appendElement("style").appendText(
                    "html,body{margin:0;min-height:100%;box-sizing:border-box;}body{padding:24px;background:$background;color:$foreground;}" +
                        "img{display:block;max-width:100%;max-height:80vh;margin:auto;object-fit:contain;}" +
                        ReaderAssetReferences.fontCss(family) + "p{font-family:'$family',serif;font-size:24px;line-height:1.8;white-space:pre-wrap;}"
                )
                if (asset.kind == "image") {
                    doc.body().appendElement("img").attr("src", ReaderAssetReferences.url(asset.id)).attr("alt", asset.name)
                } else {
                    doc.body().appendElement("p").text(getString(R.string.reader_assets_font_sample))
                }
                htmlContent = doc.outerHtml()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
                finish()
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createPreviewWebView(context: Context): WebView {
        return WebView(context).apply {
            ViewCompat.setImportantForAutofill(
                this,
                View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            )
            settings.apply {
                javaScriptEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkLoads = true
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                    val resource = if (request.method == "GET" || request.method == "HEAD") runCatching {
                        ReaderAssets.resource(request.url.toString(), request.method == "HEAD")
                    }.getOrNull() else null
                    return resource?.let {
                        WebResourceResponse(it.mimeType, it.encoding, it.statusCode, it.reasonPhrase, it.headers, it.stream)
                    } ?: WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(byteArrayOf()))
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            }
        }
    }

    override fun onDestroy() {
        previewWebView?.let { webView ->
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
        previewWebView = null
        super.onDestroy()
    }
}
