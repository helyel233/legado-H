package io.legado.app.ui.main.librarysearch

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.glassPageBackgroundColor
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.imageBgTextShadow
import io.legado.app.ui.widget.compose.rememberHasUsableBgImage
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.AppStrokeTokens

/**
 * 全库搜索：跨书检索已缓存章节正文（FTS4 索引）。
 */
class LibrarySearchActivity :
    VMBaseActivity<ViewBinding, LibrarySearchViewModel>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<LibrarySearchViewModel>()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppComposeTopBar(
                        title = stringResource(R.string.library_search),
                        onBack = ::finish
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        LibrarySearchScreen(viewModel)
                    }
                }
            }
        }
    }

}

@Composable
private fun LibrarySearchScreen(viewModel: LibrarySearchViewModel) {
    val style = rememberAppDialogStyle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    val indexedCount by viewModel.indexedCount.collectAsStateWithLifecycle()
    val rebuilding by viewModel.rebuilding.collectAsStateWithLifecycle()
    val rebuildProgress by viewModel.rebuildProgress.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // 壁纸模式下页面根背景必须透明（BaseActivity 已把根布局背景置空），否则输入框玻璃
    // 采样的是被页面盖住的壁纸；无背景图 / 墨水屏时保持原 surface，观感与之前一致。
    val wallpaperVisible = rememberHasUsableBgImage() && !AppConfig.isEInkMode
    val glassSignature = rememberGlassConfigSignature()
    val actionRadiusPx = with(LocalDensity.current) { style.actionRadius.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glassPageBackgroundColor(style.surface, wallpaperVisible))
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassPanel(
                domain = GlassSamplingDomain.WALLPAPER,
                cornerRadiusPx = actionRadiusPx,
                configSignature = glassSignature,
                modifier = Modifier.weight(1f),
                fallback = Modifier.background(
                    style.fieldSurface,
                    RoundedCornerShape(style.actionRadius)
                ),
                // 本页顶栏是布局里的 title_bar，这个输入框属页面内表面（圆角 = actionRadius，
                // 回退是 fieldSurface）。不置 true 的话 solid 档 / 无背景图时只判采样域与设备会
                // 判为可用，画出底栏色不透明壳，把 fieldSurface 的 fallback 顶掉。
                requireWallpaperHost = true
            ) {
                AppSearchField(
                    query = query,
                    onQueryChange = { viewModel.updateQuery(it) },
                    modifier = Modifier.fillMaxWidth(),
                    hint = stringResource(R.string.library_search_hint),
                    containerColor = Color.Transparent,
                    outline = false
                )
            }
            if (searching || rebuilding) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(24.dp),
                    strokeWidth = 2.dp,
                    color = style.accent
                )
            } else {
                Text(
                    text = "↻",
                    color = style.accent,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier
                        .clickable { viewModel.rebuildIndex() }
                        .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
                )
            }
        }
        if (rebuilding) {
            Text(
                text = rebuildProgress,
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall.copy(shadow = imageBgTextShadow(style.secondaryText)),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        } else if (rebuildProgress.isNotBlank()) {
            Text(
                text = rebuildProgress,
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall.copy(shadow = imageBgTextShadow(style.secondaryText)),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        when {
            query.isBlank() -> {
                EmptyHint(
                    text = stringResource(R.string.library_search_index_count, indexedCount),
                    style = style
                )
            }
            items.isEmpty() && !searching -> {
                EmptyHint(
                    text = stringResource(R.string.library_search_empty),
                    style = style
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(items, key = { "${it.bookUrl}#${it.chapterIndex}" }) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.getBookUrlProgress(item) { bookUrl ->
                                        context.startActivity(
                                            Intent(context, ReadBookActivity::class.java)
                                                .putExtra("bookUrl", bookUrl)
                                        )
                                    }
                                }
                                .background(style.fieldSurface, RoundedCornerShape(style.actionRadius))
                                // 结果行原本只有 fieldSurface 实底、无边界，浅色主题下同族近色难辨；
                                // 补一条主题包「边框线色」的 1dp 描边，与卡片/弹窗同一口径。
                                .border(
                                    width = AppStrokeTokens.Standard,
                                    color = Color(UiCorner.borderLineColor(context)),
                                    shape = RoundedCornerShape(style.actionRadius)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            if (item.showHeader) {
                                Text(
                                    text = buildString {
                                        append(item.bookName)
                                        if (item.author.isNotBlank()) {
                                            append(" · ")
                                            append(item.author)
                                        }
                                    },
                                    color = style.accent,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = item.chapterTitle,
                                color = style.secondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            HighlightSnippet(item.snippetText, style)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String, style: io.legado.app.ui.widget.compose.AppDialogStyle) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))
        Text(
            text = text,
            color = style.secondaryText,
            style = MaterialTheme.typography.bodyMedium.copy(shadow = imageBgTextShadow(style.secondaryText))
        )
    }
}

/**
 * 解析 snippet() 返回的 ⟦ ⟧ 标记，命中片段高亮。
 */
@Composable
private fun HighlightSnippet(snippetText: String, style: io.legado.app.ui.widget.compose.AppDialogStyle) {
    val annotated = buildAnnotatedString {
        var highlight = false
        var buffer = StringBuilder()
        fun flush() {
            if (buffer.isNotEmpty()) {
                withStyle(
                    SpanStyle(
                        color = if (highlight) style.accent else style.primaryText,
                        fontWeight = if (highlight) FontWeight.Bold else null
                    )
                ) { append(buffer.toString()) }
                buffer = StringBuilder()
            }
        }
        snippetText.forEach { ch ->
            when (ch) {
                '⟦' -> {
                    flush()
                    highlight = true
                }
                '⟧' -> {
                    flush()
                    highlight = false
                }
                else -> buffer.append(ch)
            }
        }
        flush()
    }
    Text(text = annotated, style = MaterialTheme.typography.labelMedium, lineHeight = 19.sp)
}
