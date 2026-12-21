package io.legado.app.ui.dict

import android.os.Build
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.textclassifier.TextClassifier
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import io.legado.app.R
import io.legado.app.data.entities.DictRule
import io.legado.app.help.GlideImageGetter
import io.legado.app.help.TextViewTagHandler
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.utils.setHtml
import io.legado.app.utils.setMarkdown
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.glide.GlideImagesPlugin
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.legado.app.ui.widget.compose.AppStrokeTokens

/**
 * 词典
 */
class DictDialog() : ComposeDialogFragment() {

    constructor(word: String) : this() {
        arguments = Bundle().apply {
            putString("word", word)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private val viewModel by viewModels<DictViewModel>()
    private var word: String? = null
    private var rules by mutableStateOf<List<DictRule>>(emptyList())
    private var selectedIndex by mutableIntStateOf(0)
    private var isLoading by mutableStateOf(false)
    private var tvDictRef: TextView? = null
    private var pendingRender: Pair<DictRule, String>? = null
    private var glideImageGetter: GlideImageGetter? = null

    private fun resolveImgAvailableWidth(textView: TextView): Int {
        val measured = textView.width - textView.paddingLeft - textView.paddingRight
        if (measured > 0) return measured
        return (requireContext().resources.displayMetrics.widthPixels * 0.82f)
            .toInt()
            .coerceAtLeast(1)
    }

    private fun obtainImageGetter(textView: TextView): GlideImageGetter {
        glideImageGetter?.let { return it }
        return GlideImageGetter(
            requireContext(),
            textView,
            this@DictDialog.lifecycle,
            resolveImgAvailableWidth(textView)
        ).also { glideImageGetter = it }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val displayWord = arguments?.getString("word").orEmpty()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    AppDialogFrame(
                        title = displayWord,
                        scrollContent = false,
                        content = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (rules.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rules.forEachIndexed { index, rule ->
                                            val selected = index == selectedIndex
                                            Surface(
                                                onClick = { selectDict(index) },
                                                modifier = Modifier.heightIn(min = 40.dp),
                                                shape = RoundedCornerShape(style.actionRadius),
                                                color = if (selected) style.accent.copy(alpha = 0.14f) else style.fieldSurface,
                                                border = BorderStroke(
                                                    AppStrokeTokens.Standard,
                                                    if (selected) style.accent else style.stroke
                                                )
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = rule.name,
                                                        color = if (selected) style.accent else style.secondaryText,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 440.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        AndroidView(
                                            factory = { ctx ->
                                                TextView(ctx).apply {
                                                    movementMethod = LinkMovementMethod()
                                                    setTextColor(style.primaryText.toArgb())
                                                    typeface = ctx.uiTypeface()
                                                    textSize = 14f
                                                    tvDictRef = this
                                                    pendingRender?.let { (rule, result) ->
                                                        pendingRender = null
                                                        renderDictResult(this, rule, result)
                                                    }
                                                }
                                            },
                                            update = { tv ->
                                                tv.setTextColor(style.primaryText.toArgb())
                                                tvDictRef = tv
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (isLoading) {
                                        io.legado.app.ui.widget.compose.ListLoadingIndicator(
                                            accentColor = style.accent,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.close),
                                palette = palette,
                                primary = true,
                                cornerRadius = style.actionRadius,
                                onClick = { dismissAllowingStateLoss() }
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        word = arguments?.getString("word")
        if (word.isNullOrEmpty()) {
            toastOnUi(R.string.cannot_empty)
            dismissAllowingStateLoss()
            return
        }
        viewModel.initData { loadedRules ->
            rules = loadedRules
            if (loadedRules.isNotEmpty()) {
                selectDict(0)
            }
        }
    }

    private fun selectDict(index: Int) {
        val dictRule = rules.getOrNull(index) ?: return
        val queryWord = word ?: return
        selectedIndex = index
        isLoading = true
        viewModel.dict(dictRule, queryWord) { result ->
            isLoading = false
            val textView = tvDictRef
            if (textView == null) {
                pendingRender = dictRule to result
            } else {
                renderDictResult(textView, dictRule, result)
            }
        }
    }

    private fun renderDictResult(
        textView: TextView,
        dictRule: DictRule,
        result: String
    ) {
        val contentTrimS = result.trimStart()
        if (contentTrimS.startsWith("<md>")) {
            val lastIndex = contentTrimS.lastIndexOf("<")
            if (lastIndex < 4) {
                textView.text = contentTrimS
                return
            }
            val mark = contentTrimS.substring(4, lastIndex)
            val availableWidth = resolveImgAvailableWidth(textView)
            viewLifecycleOwner.lifecycleScope.launch {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    textView.setTextClassifier(TextClassifier.NO_OP)
                }
                val markwon: Markwon
                val markdown = withContext(IO) {
                    markwon = Markwon.builder(requireContext())
                        .usePlugin(
                            GlideImagesPlugin.create(
                                Glide.with(requireContext())
                                    .applyDefaultRequestOptions(
                                        RequestOptions()
                                            .override(availableWidth)
                                            .encodeQuality(88)
                                    )
                            )
                        )
                        .usePlugin(HtmlPlugin.create())
                        .usePlugin(TablePlugin.create(requireContext()))
                        .build()
                    markwon.toMarkdown(mark)
                }
                textView.setMarkdown(
                    markwon,
                    markdown,
                    imgOnLongClickListener = { source ->
                        showDialogFragment(PhotoDialog(source))
                    }
                )
            }
            return
        }
        val textViewTagHandler = TextViewTagHandler(object : TextViewTagHandler.OnButtonClickListener {
            override fun onButtonClick(name: String, click: String) {
                viewModel.onButtonClick(dictRule, "button $name", click)
            }
        })
        textView.setHtml(
            result,
            obtainImageGetter(textView),
            textViewTagHandler,
            imgOnLongClickListener = { source ->
                showDialogFragment(PhotoDialog(source))
            },
            imgOnClickListener = { click ->
                viewModel.onButtonClick(dictRule, "image", click)
            }
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        tvDictRef = null
        glideImageGetter?.clear()
        glideImageGetter = null
    }
}
