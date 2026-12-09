package io.legado.app.ui.book.read.config

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.google.gson.Gson
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.help.book.highlight.HighlightDocument
import io.legado.app.help.book.highlight.HighlightMatcher
import io.legado.app.help.book.highlight.HighlightRule
import io.legado.app.help.book.highlight.HighlightRules
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Document
import splitties.init.appCtx
import java.io.ByteArrayInputStream

class HighlightRuleEditActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var rule by mutableStateOf(HighlightRule())
    private var nameText by mutableStateOf("")
    private var groupText by mutableStateOf("")
    private var keywordText by mutableStateOf("")
    private var cssText by mutableStateOf("")
    private var sampleText by mutableStateOf("")
    private var enabledState by mutableStateOf(false)
    private var globalState by mutableStateOf(false)
    private var regexState by mutableStateOf(false)
    private var multilineState by mutableStateOf(false)
    private var titleOnlyState by mutableStateOf(false)
    private var styledState by mutableStateOf(false)
    private var fontButtonText by mutableStateOf("")
    private var imageButtonText by mutableStateOf("")
    private var loaded by mutableStateOf(false)
    private var saving by mutableStateOf(false)
    private var selectingAsset by mutableStateOf(false)
    private var previewHtml by mutableStateOf<String?>(null)
    private var previewHtmlVersion by mutableIntStateOf(0)
    private var previewWebView: WebView? = null
    private var previewJob: Job? = null
    private var assetLabelJob: Job? = null
    private var pendingFont: String? = null
    private var pendingImage: String? = null

    private val canEdit get() = loaded && !saving && !selectingAsset
    private val editingId get() = intent.getStringExtra("id")
    private val types = listOf("textColor", "background", "underline", "doubleLine", "wavyLine", "strikethrough")
    private val typeLabels = listOf(
        "文字上色",
        appCtx.getString(R.string.ui_book_background_color),
        appCtx.getString(R.string.ui_book_underline),
        appCtx.getString(R.string.ui_book_double_underline),
        appCtx.getString(R.string.ui_book_wavy_line),
        appCtx.getString(R.string.ui_book_strikethrough)
    )
    private val colors = listOf("accent", "red", "orange", "yellow", "green", "teal", "blue", "purple", "pink", "brown", "gray")
    private val colorLabels = listOf(
        "阅读强调色",
        appCtx.getString(R.string.ui_book_red),
        appCtx.getString(R.string.ui_book_orange),
        appCtx.getString(R.string.ui_book_yellow),
        appCtx.getString(R.string.ui_book_green),
        appCtx.getString(R.string.ui_book_cyan),
        appCtx.getString(R.string.ui_book_blue),
        appCtx.getString(R.string.ui_book_purple),
        appCtx.getString(R.string.ui_book_pink),
        appCtx.getString(R.string.ui_book_brown),
        appCtx.getString(R.string.ui_book_gray)
    )

    private val fontPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            pendingFont = result.data?.getStringExtra("assetId")
            applyAssetSelection()
        }
    }
    private val imagePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            pendingImage = result.data?.getStringExtra("assetId")
            applyAssetSelection()
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        if (pendingFont == null) pendingFont = savedInstanceState?.getString("pendingFont")
        if (pendingImage == null) pendingImage = savedInstanceState?.getString("pendingImage")
        fontButtonText = getString(R.string.reader_assets_font_label)
        imageButtonText = getString(R.string.reader_assets_background_label)

        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                DisposableEffect(Unit) {
                    onDispose { destroyPreviewWebView() }
                }

                val editable = canEdit
                val typeLabel = typeLabels.getOrNull(types.indexOf(rule.styleType)) ?: rule.styleType
                val colorLabel = colorLabels.getOrNull(colors.indexOf(rule.styleColorType)) ?: rule.styleColorType
                val typeText = getString(R.string.highlight_rule_option_label, getString(R.string.highlight_rule_type), typeLabel)
                val colorText = getString(R.string.highlight_rule_option_label, getString(R.string.highlight_rule_color), colorLabel)

                AppManagementScaffold(
                    title = getString(R.string.highlight_rule_edit),
                    selectedCount = 0,
                    totalCount = 0,
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.action_save),
                            iconRes = R.drawable.ic_save,
                            onClick = ::save
                        ),
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOf(
                                    AppManagementMenuAction(
                                        text = getString(R.string.highlight_rule_preview),
                                        enabled = editable,
                                        onClick = { preview() }
                                    )
                                )
                            }
                        )
                    ),
                    onBack = ::finish
                ) { palette ->
                    val toggles = listOf(
                        Triple(getString(R.string.enable), enabledState) { v: Boolean -> enabledState = v },
                        Triple(getString(R.string.highlight_rule_global), globalState) { v: Boolean -> globalState = v },
                        Triple(getString(R.string.highlight_rule_regex), regexState) { v: Boolean -> regexState = v },
                        Triple(getString(R.string.highlight_rule_multiline), multilineState) { v: Boolean -> multilineState = v },
                        Triple(getString(R.string.highlight_rule_title), titleOnlyState) { v: Boolean -> titleOnlyState = v },
                        Triple(getString(R.string.highlight_rule_styled), styledState) { v: Boolean -> styledState = v }
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppDialogTextField(
                            value = nameText,
                            onValueChange = { nameText = it.take(512) },
                            label = getString(R.string.name),
                            singleLine = true,
                            enabled = editable
                        )
                        AppDialogTextField(
                            value = groupText,
                            onValueChange = { groupText = it.take(512) },
                            label = getString(R.string.highlight_rule_group),
                            singleLine = true,
                            enabled = editable
                        )
                        AppDialogTextField(
                            value = keywordText,
                            onValueChange = { keywordText = it.take(16384) },
                            label = getString(R.string.highlight_rule_keyword),
                            minLines = 2,
                            maxLines = 6,
                            enabled = editable
                        )
                        toggles.forEach { (label, checked, onCheckedChange) ->
                            AppManagementCard(
                                palette = palette,
                                enabled = editable,
                                onClick = { onCheckedChange(!checked) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        color = palette.settings.primaryText,
                                        fontSize = 14.sp,
                                        fontFamily = palette.settings.bodyFontFamily,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    LegadoMiuixSwitch(
                                        checked = checked,
                                        onCheckedChange = onCheckedChange,
                                        palette = palette.miuix,
                                        enabled = editable
                                    )
                                }
                            }
                        }
                        LegadoMiuixActionButton(
                            text = typeText,
                            palette = palette.miuix,
                            enabled = editable,
                            onClick = {
                                if (canEdit) {
                                    showComposeChoiceListDialog(getString(R.string.highlight_rule_type), typeLabels) {
                                        rule = rule.copy(styleType = types[it])
                                        updateAssetLabels()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        LegadoMiuixActionButton(
                            text = colorText,
                            palette = palette.miuix,
                            enabled = editable,
                            onClick = {
                                if (canEdit) {
                                    showComposeChoiceListDialog(getString(R.string.highlight_rule_color), colorLabels) {
                                        rule = rule.copy(styleColorType = colors[it])
                                        updateAssetLabels()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        LegadoMiuixActionButton(
                            text = fontButtonText,
                            palette = palette.miuix,
                            enabled = editable,
                            onClick = {
                                if (canEdit) {
                                    fontPicker.launch(
                                        Intent(this@HighlightRuleEditActivity, ReaderAssetManageActivity::class.java)
                                            .putExtra("pickKind", "font")
                                            .putExtra("selectedId", ReaderAssetReferences.selectedFont(cssText))
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        LegadoMiuixActionButton(
                            text = imageButtonText,
                            palette = palette.miuix,
                            enabled = editable,
                            onClick = {
                                if (canEdit) {
                                    imagePicker.launch(
                                        Intent(this@HighlightRuleEditActivity, ReaderAssetManageActivity::class.java)
                                            .putExtra("pickKind", "image")
                                            .putExtra("selectedId", rule.asset)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        AppDialogTextField(
                            value = cssText,
                            onValueChange = {
                                cssText = it.take(32768)
                                if (loaded) updateAssetLabels()
                            },
                            label = getString(R.string.highlight_rule_css),
                            minLines = 4,
                            maxLines = 14,
                            enabled = editable
                        )
                        AppDialogTextField(
                            value = sampleText,
                            onValueChange = { sampleText = it.take(4096) },
                            label = getString(R.string.highlight_rule_sample),
                            minLines = 2,
                            maxLines = 5,
                            enabled = editable
                        )
                        LegadoMiuixActionButton(
                            text = getString(R.string.highlight_rule_preview),
                            palette = palette.miuix,
                            primary = true,
                            enabled = editable,
                            onClick = { preview() },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
                                        }
                                        settings.apply {
                                            javaScriptEnabled = false
                                            allowFileAccess = false
                                            allowContentAccess = false
                                            blockNetworkLoads = true
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldInterceptRequest(
                                                view: WebView,
                                                request: WebResourceRequest
                                            ): WebResourceResponse {
                                                val resource = runCatching {
                                                    if (request.method != "GET" && request.method != "HEAD") null
                                                    else if (request.url.host == "highlight-preview.epub.local")
                                                        HighlightRules.resource(
                                                            request.url.path.orEmpty().removePrefix("/"),
                                                            request.method == "HEAD"
                                                        )
                                                    else ReaderAssets.resource(
                                                        request.url.toString(),
                                                        request.method == "HEAD"
                                                    )
                                                }.getOrNull()
                                                return resource?.let {
                                                    WebResourceResponse(
                                                        it.mimeType,
                                                        it.encoding,
                                                        it.statusCode,
                                                        it.reasonPhrase,
                                                        it.headers,
                                                        it.stream
                                                    )
                                                } ?: WebResourceResponse(
                                                    "text/plain",
                                                    "UTF-8",
                                                    ByteArrayInputStream(byteArrayOf())
                                                )
                                            }
                                        }
                                        previewWebView = this
                                    }
                                },
                                update = { wv ->
                                    val html = previewHtml
                                    val version = previewHtmlVersion
                                    if (html != null && wv.tag != version) {
                                        wv.tag = version
                                        wv.loadDataWithBaseURL(
                                            "https://highlight-preview.epub.local/",
                                            html,
                                            "text/html",
                                            "UTF-8",
                                            null
                                        )
                                    }
                                },
                                onRelease = { wv ->
                                    if (previewWebView === wv) {
                                        destroyPreviewWebView()
                                    } else {
                                        wv.stopLoading()
                                        (wv.parent as? ViewGroup)?.removeView(wv)
                                        wv.destroy()
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        lifecycleScope.launch {
            try {
                val saved = savedInstanceState?.getString("draft")
                rule = if (saved != null) {
                    Gson().fromJson(saved, HighlightRule::class.java)
                } else {
                    val id = editingId
                    if (id == null) HighlightRule() else withContext(Dispatchers.IO) {
                        HighlightRules.store.all().find { it.id == id }
                            ?: error("此高亮规则已被删除，请返回管理页刷新")
                    }
                }
                nameText = rule.name
                groupText = rule.groupName
                keywordText = rule.keyword
                cssText = rule.styleCssText
                enabledState = rule.enabled
                globalState = rule.global
                regexState = rule.isRegex
                multilineState = rule.isMultiline
                titleOnlyState = rule.titleOnly
                styledState = rule.applyToStyledBooks
                sampleText = savedInstanceState?.getString("sample")
                    ?: getString(R.string.highlight_rule_sample_text)
                loaded = true
                updateAssetLabels()
                applyAssetSelection()
                preview(showError = false)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            }
        }
    }

    private fun updateAssetLabels() {
        assetLabelJob?.cancel()
        val css = cssText
        val fontId = ReaderAssetReferences.selectedFont(css)
        val imageId = rule.asset
        assetLabelJob = lifecycleScope.launch {
            val names = withContext(Dispatchers.IO) {
                runCatching {
                    fontId?.let { ReaderAssets.store.find(it)?.name } to
                        imageId?.let { ReaderAssets.store.find(it)?.name }
                }.getOrDefault(null to null)
            }
            val font = names.first ?: when {
                fontId != null -> getString(R.string.reader_assets_missing)
                Regex("(?i)font-family\\s*:").containsMatchIn(css) && !css.contains("reeden-font:", true) ->
                    appCtx.getString(R.string.ui_book_custom_css_font)
                else -> getString(R.string.reader_assets_follow_font)
            }
            fontButtonText = getString(
                R.string.reader_assets_picker_label,
                getString(R.string.reader_assets_font_label),
                font
            )
            imageButtonText = getString(
                R.string.reader_assets_picker_label,
                getString(R.string.reader_assets_background_label),
                names.second ?: if (imageId == null) {
                    getString(R.string.reader_assets_no_image)
                } else {
                    appCtx.getString(R.string.ui_book_original_rule_background)
                }
            )
        }
    }

    private fun applyAssetSelection() {
        if (!canEdit) return
        pendingFont?.let { id ->
            pendingFont = null
            cssText = ReaderAssetReferences.withFont(cssText, id.ifEmpty { null })
            updateAssetLabels()
            preview(showError = false)
        }
        pendingImage?.let { id ->
            selectingAsset = true
            lifecycleScope.launch {
                try {
                    val asset = withContext(Dispatchers.IO) {
                        if (id.isEmpty()) null else ReaderAssets.store.find(id)?.takeIf { it.kind == "image" }
                            ?: error(getString(R.string.reader_assets_missing))
                    }
                    rule = rule.copy(asset = asset?.id, imageWidth = asset?.width ?: 0, imageHeight = asset?.height ?: 0)
                    pendingImage = null
                    updateAssetLabels()
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    toastOnUi(error.localizedMessage)
                } finally {
                    selectingAsset = false
                    if (!isDestroyed) preview(showError = false)
                }
            }
        }
    }

    private fun draft(): HighlightRule {
        return rule.copy(
            name = nameText.trim(),
            groupName = groupText.trim(),
            keyword = keywordText,
            styleCssText = cssText,
            styleMode = if (cssText.isBlank()) "" else "advanced",
            enabled = enabledState,
            global = globalState,
            bookUrl = if (globalState) null else rule.bookUrl ?: intent.getStringExtra("bookUrl"),
            isRegex = regexState,
            isMultiline = multilineState,
            titleOnly = titleOnlyState,
            applyToStyledBooks = styledState
        )
    }

    private fun save() {
        if (!canEdit) return
        val value = draft()
        val invalid = HighlightMatcher.validationError(value)
        if (value.enabled && invalid != null) {
            toastOnUi(invalid)
            return
        }
        if (!value.global && value.bookUrl == null) {
            toastOnUi(R.string.highlight_rule_bind_hint)
            return
        }
        val warnings = value.importWarning.split("；").filter { it.startsWith("背景图片未导入") } +
            listOfNotNull(
                invalid?.let { appCtx.getString(R.string.misc_invalid_expression) + it },
                if (value.styleCssText.contains("reeden-font:", true)) {
                    appCtx.getString(R.string.ui_book_no_reeden_font_attached_using)
                } else {
                    null
                }
            )
        saving = true
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val updated = value.copy(importWarning = warnings.joinToString("；"))
                    val id = editingId
                    if (id == null) HighlightRules.store.put(updated)
                    else HighlightRules.store.update(id) { updated }
                }
                setResult(RESULT_OK)
                finish()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            } finally {
                saving = false
            }
        }
    }

    private fun preview(showError: Boolean = true) {
        if (!canEdit) return
        previewJob?.cancel()
        val value = draft().copy(enabled = true)
        HighlightMatcher.validationError(value)?.let {
            if (showError) toastOnUi(it)
            return
        }
        val palette = HighlightRules.palette()
        val alignment = if (ReadBookConfig.textFullJustify) "justify" else "start"
        val title = getString(R.string.highlight_rule_sample_title)
        val sample = sampleText
        previewJob = lifecycleScope.launch {
            try {
                val html = withContext(Dispatchers.Default) {
                    val document = Document.createShell("")
                    document.head().appendElement("meta").attr("charset", "UTF-8")
                    document.head().appendElement("meta").attr("name", "viewport")
                        .attr("content", "width=device-width,initial-scale=1")
                    document.head().appendElement("style").appendText(
                        "body{--legado-highlight-room-left:20px;--legado-highlight-room-right:20px;" +
                            "font:18px/1.8 serif;padding:12px;overflow-wrap:break-word;text-align:$alignment;" +
                            "color:${palette.text};background:${palette.background}}h2{font-size:1.15em}p{margin:.8em 0}"
                    )
                    document.body().appendElement("h2").text(title)
                    sample.lineSequence().forEach { document.body().appendElement("p").text(it) }
                    HighlightDocument.apply(document.outerHtml(), listOf(value), palette) {
                        "https://highlight-preview.epub.local/highlight-asset/" + it
                    }
                }
                previewHtml = html
                previewHtmlVersion++
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (showError) toastOnUi(error.localizedMessage)
            }
        }
    }

    private fun destroyPreviewWebView() {
        val wv = previewWebView ?: return
        previewWebView = null
        wv.stopLoading()
        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.destroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        pendingFont?.let { outState.putString("pendingFont", it) }
        pendingImage?.let { outState.putString("pendingImage", it) }
        if (loaded) {
            outState.putString("draft", Gson().toJson(draft()))
            outState.putString("sample", sampleText)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        previewJob?.cancel()
        destroyPreviewWebView()
        super.onDestroy()
    }
}
