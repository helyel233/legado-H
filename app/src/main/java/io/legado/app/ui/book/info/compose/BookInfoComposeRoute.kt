package io.legado.app.ui.book.info.compose

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.LruCache
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.ui.widget.compose.AppBottomSheetFrame
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppElevationTokens
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppMotionTokens
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.releaseComposeImage
import androidx.compose.ui.zIndex
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookInfoQuickActionConfig
import io.legado.app.help.config.BookInfoQuickActionItem
import io.legado.app.help.config.BookInfoQuickActionType
import io.legado.app.help.book.BookCloudEntryMode
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.composeActionRadius
import io.legado.app.lib.theme.composePanelRadius
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.UiCorner
import io.legado.app.ui.association.OnLineImportActivity
import io.legado.app.ui.book.info.BookInfoUseWebHost
import io.legado.app.ui.book.info.BookInfoTocPhase
import io.legado.app.ui.book.info.BookInfoWebIntroDocument
import io.legado.app.ui.book.info.BookInfoWebIntroHeightScheduler
import io.legado.app.ui.book.info.BookInfoWebIntroLifecycle
import io.legado.app.ui.book.info.createBookInfoMarkwon
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.help.GlideImageGetter
import io.legado.app.help.TextViewTagHandler
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.openUrl
import io.legado.app.utils.setHtml
import io.legado.app.utils.setMarkdown
import com.bumptech.glide.Glide
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import splitties.init.appCtx
import io.legado.app.ui.widget.compose.AppStrokeTokens

@Immutable
data class BookInfoChapterUi(
    val index: Int,
    val title: String,
    val isVolume: Boolean = false
)

@Immutable
data class BookInfoUiState(
    val bookUrl: String = "",
    val sourceUrl: String = "",
    val name: String = "",
    val author: String = "",
    val originName: String = "",
    val latestChapterTitle: String = "",
    val readTimeText: String = "",
    val coverPath: String? = null,
    val intro: String = "",
    val kinds: List<String> = emptyList(),
    val customTags: List<String> = emptyList(),
    val groupText: String = "",
    val tocText: String = "",
    val tocLoadPhase: BookInfoTocPhase = BookInfoTocPhase.NOT_LOADED,
    val chapterCount: Int = 0,
    val chapterPreview: List<BookInfoChapterUi> = emptyList(),
    val currentChapterIndex: Int = -1,
    val currentChapterTitle: String = "",
    val currentChapterPreview: List<BookInfoChapterUi> = emptyList(),
    val aiImageCount: Int = 0,
    val aiImagePaths: List<String> = emptyList(),
    val inBookshelf: Boolean = false,
    val hasCustomButton: Boolean = false,
    val hasSourceLogin: Boolean = false,
    val hasBookSource: Boolean = false,
    val canUpdate: Boolean = true,
    val cloudEntryMode: BookCloudEntryMode = BookCloudEntryMode.CACHE_PACKAGE,
    val isLocalTxt: Boolean = false,
    val charset: String = "",
    val loading: Boolean = false
) {
    val canScheduleUpdate: Boolean get() = inBookshelf && hasBookSource
}

@Immutable
data class BookInfoActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRefreshToc: () -> Unit = {},
    val onRead: () -> Unit = {},
    val onShelf: () -> Unit = {},
    val onChangeCover: () -> Unit = {},
    val onPreviewCover: () -> Unit = {},
    val onAuthorClick: () -> Unit = {},
    val onAuthorLongClick: () -> Unit = {},
    val onNameClick: () -> Unit = {},
    val onNameLongClick: () -> Unit = {},
    val onEditBookInfo: () -> Unit = {},
    val onChangeSource: () -> Unit = {},
    val onEditSource: () -> Unit = {},
    val onChangeGroup: () -> Unit = {},
    val onOpenToc: () -> Unit = {},
    val onOpenChapter: (BookInfoChapterUi) -> Unit = {},
    val onOpenAiGallery: () -> Unit = {},
    val onCustomButton: () -> Unit = {},
    val onLogin: () -> Unit = {},
    val onCloudBackup: () -> Unit = {},
    val onOpenLibraryContainer: () -> Unit = {},
    val onBookAutoTask: () -> Unit = {},
    val onAllowUpdateChanged: (Boolean) -> Unit = {},
    val onSetSourceVariable: () -> Unit = {},
    val onSetBookVariable: () -> Unit = {},
    val onCopyBookUrl: () -> Unit = {},
    val onCopyTocUrl: () -> Unit = {},
    val onClearCache: () -> Unit = {},
    val onChangeCharset: (String) -> Unit = {},
    val onSetupWebIntro: (WebView) -> Unit = {},
    val onRefreshEnabledChanged: (Boolean) -> Unit = {},
    val onQuickActionsChanged: () -> Unit = {},
    val onIntroButtonClick: (String, String) -> Unit = { _, _ -> },
    val onIntroImageClick: (String) -> Unit = {},
    val onIntroImageLongClick: (String) -> Unit = {}
)

@Immutable
data class BookInfoComposeColors(
    val background: Color,
    val contentBackground: Color,
    val contentTop: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val accentContainer: Color,
    val metricTop: Color,
    val metricBottom: Color,
    val metricText: Color,
    val metricSecondaryText: Color,
    val metricHighlight: Color,
    val actionText: Color,
    val scrim: Color,
    /** 玻璃档是否给卡面让 alpha + 描边（[bookInfoComposeGlassAllowed]，只认档位）。 */
    val glassEnabled: Boolean = false,
    /** 透明无玻璃档（CLEAR）：与 CLASSIC 路径同口径走 CLEAR_SURFACE_ALPHA + 描边。 */
    val clearEnabled: Boolean = false,
    /** 玻璃描边色（glass_stroke）；非玻璃档透明，逐值等价接入前。 */
    val glassStroke: Color = Color.Transparent
)

@Immutable
data class BookInfoComposeMetrics(
    val panelRadius: Dp,
    val actionRadius: Dp
)

@Immutable
data class BookInfoComposeStyle(
    val colors: BookInfoComposeColors,
    val metrics: BookInfoComposeMetrics
)

private enum class BookInfoMetricPreviewType {
    Source,
    Toc,
    Gallery
}

private data class BookInfoMetricPreview(
    val type: BookInfoMetricPreviewType,
    val anchorBounds: Rect
)

@Stable
fun bookInfoComposeStyle(context: Context, coverColor: Int? = null): BookInfoComposeStyle {
    val night = AppConfig.isNightTheme
    val coverAccent = coverColor ?: context.accentColor
    val accent = if (night) {
        coverAccent.coverTone(saturation = 0.58f, value = 0.72f)
    } else {
        coverAccent.coverTone(saturation = 0.50f, value = 0.62f)
    }
    val pageBackground = if (night) {
        coverAccent.coverTone(saturation = 0.34f, value = 0.09f)
    } else {
        coverAccent.coverTone(saturation = 0.24f, value = 0.86f)
    }
    val contentBackground = if (night) {
        coverAccent.coverTone(saturation = 0.30f, value = 0.13f)
    } else {
        coverAccent.coverTone(saturation = 0.30f, value = 0.82f)
    }
    val contentTop = if (night) {
        coverAccent.coverTone(saturation = 0.42f, value = 0.20f)
    } else {
        coverAccent.coverTone(saturation = 0.38f, value = 0.68f)
    }
    val surface = if (night) {
        coverAccent.coverTone(saturation = 0.26f, value = 0.18f)
    } else {
        coverAccent.coverTone(saturation = 0.20f, value = 0.86f)
    }
    val variant = if (night) {
        coverAccent.coverTone(saturation = 0.28f, value = 0.22f)
    } else {
        coverAccent.coverTone(saturation = 0.26f, value = 0.76f)
    }
    val accentContainer = if (night) {
        coverAccent.coverTone(saturation = 0.38f, value = 0.24f)
    } else {
        coverAccent.coverTone(saturation = 0.32f, value = 0.72f)
    }
    val metricTop = if (night) {
        coverAccent.coverTone(saturation = 0.34f, value = 0.24f)
    } else {
        coverAccent.coverTone(saturation = 0.30f, value = 0.80f)
    }
    val metricBottom = if (night) {
        coverAccent.coverTone(saturation = 0.30f, value = 0.18f)
    } else {
        coverAccent.coverTone(saturation = 0.36f, value = 0.68f)
    }
    val actionText = if (ColorUtils.isColorLight(accent)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    val scrim = if (night) {
        coverAccent.coverTone(saturation = 0.52f, value = 0.07f)
    } else {
        coverAccent.coverTone(saturation = 0.44f, value = 0.18f)
    }
    val primaryText = context.primaryTextColor
    val secondaryText = context.secondaryTextColor
    // 第四轮：Compose 详情页此前从未接玻璃。与 CLASSIC 路径 / 阅读弹窗统一口径——
    // 只认玻璃档（不含「有背景图」门），solid / 墨水屏 / 低内存时逐值回到实底。
    val glassEnabled = bookInfoComposeGlassAllowed(
        glassEnabled = GlassSurface.wallpaperGlassEnabled(context)
    )
    val clearEnabled = GlassSurface.dialogClearAllowed(context)
    val glassStroke = if (bookInfoComposeCardStroke(glassEnabled, clearEnabled)) {
        Color(UiCorner.borderLineColor(context))
    } else {
        Color.Transparent
    }
    return BookInfoComposeStyle(
        colors = BookInfoComposeColors(
            background = Color(pageBackground),
            contentBackground = Color(contentBackground),
            contentTop = Color(contentTop),
            surface = Color(surface),
            surfaceVariant = Color(variant),
            primaryText = Color(primaryText),
            secondaryText = Color(secondaryText),
            accent = Color(accent),
            accentContainer = Color(accentContainer),
            metricTop = Color(metricTop),
            metricBottom = Color(metricBottom),
            metricText = Color(primaryText),
            metricSecondaryText = Color(secondaryText),
            metricHighlight = Color(if (night) 0x3dffffff else 0x80ffffff),
            actionText = Color(actionText),
            scrim = Color(scrim),
            glassEnabled = glassEnabled,
            clearEnabled = clearEnabled,
            glassStroke = glassStroke
        ),
        metrics = BookInfoComposeMetrics(
            panelRadius = context.composePanelRadius(),
            actionRadius = context.composeActionRadius()
        )
    )
}

private fun Int.coverTone(saturation: Float, value: Float): Int {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(this, hsv)
    hsv[1] = saturation.coerceIn(0f, 1f)
    hsv[2] = value.coerceIn(0f, 1f)
    return android.graphics.Color.HSVToColor(hsv)
}

@Composable
fun BookInfoComposeRoute(
    state: BookInfoUiState,
    actions: BookInfoActions,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var coverColor by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.coverPath) {
        coverColor = loadCoverThemeColor(context, state.coverPath)
    }
    val configuration = LocalConfiguration.current
    val night = AppConfig.isNightTheme
    val glassSignature = rememberGlassConfigSignature()
    val style = remember(context, coverColor, configuration, night, glassSignature) {
        bookInfoComposeStyle(context, coverColor)
    }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showQuickActionEditor by remember { mutableStateOf(false) }
    var showCloudEntrySelector by remember { mutableStateOf(false) }
    var showCharsetSelector by remember { mutableStateOf(false) }
    var quickActionConfigVersion by remember { mutableStateOf(0) }
    var metricPreview by remember { mutableStateOf<BookInfoMetricPreview?>(null) }
    var metricPreviewVisible by remember { mutableStateOf(false) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val pageScrollState = rememberScrollState()
    val refreshAtTop by remember {
        derivedStateOf { pageScrollState.value == 0 }
    }
    LaunchedEffect(refreshAtTop) {
        actions.onRefreshEnabledChanged(refreshAtTop)
    }
    val hasWebIntro = state.intro.startsWith("<useweb>", ignoreCase = true)
    var webIntroExpandPages by remember(state.bookUrl, state.intro) { mutableStateOf(2) }
    val shouldExpandWebIntro by remember(hasWebIntro) {
        derivedStateOf {
            hasWebIntro &&
                pageScrollState.maxValue > 0 &&
                pageScrollState.value >= pageScrollState.maxValue - 96
        }
    }
    LaunchedEffect(shouldExpandWebIntro) {
        if (shouldExpandWebIntro && webIntroExpandPages < 36) {
            webIntroExpandPages += 2
        }
    }
    LaunchedEffect(metricPreviewVisible, metricPreview) {
        if (!metricPreviewVisible && metricPreview != null) {
            delay(190)
            if (!metricPreviewVisible) {
                metricPreview = null
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it }
            .background(
                Brush.verticalGradient(
                    0f to style.colors.contentTop,
                    0.34f to style.colors.contentBackground,
                    1f to style.colors.background
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(pageScrollState),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 548.dp)
            ) {
                BookInfoCoverBackdrop(
                    coverPath = state.coverPath,
                    style = style,
                    scrollState = pageScrollState,
                    modifier = Modifier.matchParentSize()
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .statusBarsPadding()
                        .padding(top = 72.dp)
                        .padding(horizontal = AppLayoutTokens.DetailHorizontal)
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    BookInfoPosterHero(state, actions, style)
                    BookInfoStatusStrip(
                        state = state,
                        actions = actions,
                        style = style,
                        configVersion = quickActionConfigVersion,
                        onSelectCloudEntry = { showCloudEntrySelector = true },
                        onPreviewStart = {
                            metricPreview = it
                            metricPreviewVisible = true
                        },
                        onPreviewEnd = {
                            metricPreviewVisible = false
                        }
                    )
                }
            }
            BookInfoContentPanel(style = style) {
                BookInfoIntroPanel(
                    intro = state.intro,
                    state = state,
                    actions = actions,
                    style = style,
                    webIntroExpandPages = webIntroExpandPages
                )
            }
            val bottomSpacerHeight = if (bottomBarHeightPx > 0) {
                with(density) { bottomBarHeightPx.toDp() } + 12.dp
            } else {
                116.dp
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bottomSpacerHeight)
                    .background(style.colors.contentBackground)
            )
        }
        BookInfoBottomActions(
            state = state,
            actions = actions,
            style = style,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .onSizeChanged { bottomBarHeightPx = it.height }
        )
        BookInfoTopGradient(
            style = style,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        )
        BookInfoFloatingTopBar(
            style = style,
            onBack = actions.onBack,
            onMore = { showMoreMenu = true },
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        )
        if (state.loading) {
            io.legado.app.ui.widget.compose.ListLoadingIndicator(
                accentColor = style.colors.accent,
                size = io.legado.app.ui.widget.compose.AppLoadingSize.Small,
                modifier = Modifier
                    .statusBarsPadding()
                    .align(Alignment.TopEnd)
                    .padding(top = 58.dp, end = 24.dp)
            )
        }
        if (showMoreMenu) {
            BookInfoMoreActionSheet(
                state = state,
                style = style,
                actions = actions,
                onEditQuickActions = {
                    showMoreMenu = false
                    showQuickActionEditor = true
                },
                onSelectCharset = {
                    showMoreMenu = false
                    showCharsetSelector = true
                },
                onDismiss = { showMoreMenu = false }
            )
        }
        if (showQuickActionEditor) {
            BookInfoQuickActionEditDialog(
                state = state,
                style = style,
                onDismiss = { showQuickActionEditor = false },
                onSaved = {
                    quickActionConfigVersion += 1
                    actions.onQuickActionsChanged()
                }
            )
        }
        if (showCloudEntrySelector) {
            BookInfoCloudEntrySelectorDialog(
                state = state,
                style = style,
                actions = actions,
                onDismiss = { showCloudEntrySelector = false }
            )
        }
        if (showCharsetSelector) {
            BookInfoCharsetSelectorDialog(
                state = state,
                style = style,
                onSelect = { charset ->
                    showCharsetSelector = false
                    actions.onChangeCharset(charset)
                },
                onDismiss = { showCharsetSelector = false }
            )
        }
        metricPreview?.let { preview ->
            BookInfoMetricPreviewOverlay(
                preview = preview,
                state = state,
                style = style,
                rootSize = rootSize,
                visible = metricPreviewVisible,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(4f)
            )
        }
    }
}

@Composable
private fun BookInfoStatusStrip(
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    configVersion: Int,
    onSelectCloudEntry: () -> Unit,
    onPreviewStart: (BookInfoMetricPreview) -> Unit,
    onPreviewEnd: () -> Unit
) {
    val configuredItems = remember(configVersion) {
        BookInfoQuickActionConfig.load()
    }
    val configuredActions = mutableListOf<BookInfoQuickActionUi>()
    configuredItems.forEach { item ->
        item.toQuickActionUi(
            state = state,
            actions = actions,
            onSelectCloudEntry = onSelectCloudEntry
        )?.let(configuredActions::add)
    }
    val quickActions = configuredActions.takeIf { it.isNotEmpty() }
        ?: defaultBookInfoQuickActions(state, actions, onSelectCloudEntry)
    val pages = remember(quickActions) { quickActions.chunked(3) }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pages[page].forEach { quickAction ->
                    BookInfoMetricBox(
                        label = quickAction.label,
                        value = quickAction.value,
                        suffix = quickAction.suffix,
                        modifier = Modifier.weight(1f),
                        style = style,
                        onLongPressStart = { bounds ->
                            quickAction.previewType?.let {
                                onPreviewStart(BookInfoMetricPreview(it, bounds))
                            }
                        },
                        onPressEnd = onPreviewEnd,
                        onClick = quickAction.onClick
                    )
                }
                repeat(3 - pages[page].size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        if (pages.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                pages.indices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .size(if (index == pagerState.currentPage) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == pagerState.currentPage) {
                                    style.colors.accent
                                } else {
                                    style.colors.metricSecondaryText.copy(alpha = 0.42f)
                                }
                            )
                    )
                }
            }
        }
    }
}

private data class BookInfoQuickActionUi(
    val label: String,
    val value: String,
    val suffix: String = "",
    val previewType: BookInfoMetricPreviewType? = null,
    val onClick: () -> Unit
)

@Composable
private fun BookInfoQuickActionItem.toQuickActionUi(
    state: BookInfoUiState,
    actions: BookInfoActions,
    onSelectCloudEntry: () -> Unit
): BookInfoQuickActionUi? {
    if (!enabled) return null
    return when (type) {
        BookInfoQuickActionType.SOURCE -> BookInfoQuickActionUi(
            label = alias.ifBlank { appCtx.getString(R.string.book_source) },
            value = state.originName.cleanBookInfoValue(),
            previewType = BookInfoMetricPreviewType.Source,
            onClick = actions.onChangeSource
        )
        BookInfoQuickActionType.TOC -> BookInfoQuickActionUi(
            label = alias.ifBlank { appCtx.getString(R.string.chapter_list) },
            value = if (state.chapterCount > 0) "${state.chapterCount}" else stringResource(R.string.view_toc),
            suffix = if (state.chapterCount > 0) appCtx.getString(R.string.chapter) else "",
            previewType = BookInfoMetricPreviewType.Toc,
            onClick = actions.onOpenToc
        )
        BookInfoQuickActionType.GALLERY -> BookInfoQuickActionUi(
            label = alias.ifBlank { appCtx.getString(R.string.gallery) },
            value = if (state.aiImageCount > 0) "${state.aiImageCount}" else stringResource(R.string.ai_image_gallery_empty),
            previewType = BookInfoMetricPreviewType.Gallery,
            onClick = actions.onOpenAiGallery
        )
        BookInfoQuickActionType.GROUP -> BookInfoQuickActionUi(
            label = alias.ifBlank { stringResource(R.string.group) },
            value = state.groupText.cleanBookInfoValue().ifBlank { stringResource(R.string.no_group) },
            onClick = actions.onChangeGroup
        )
        BookInfoQuickActionType.CLOUD -> BookInfoQuickActionUi(
            label = alias.ifBlank { stringResource(R.string.book_cloud_entry_mode) },
            value = when (state.cloudEntryMode) {
                BookCloudEntryMode.CACHE_PACKAGE -> stringResource(R.string.book_cloud_cache_package_mode)
                BookCloudEntryMode.LIBRARY_CHAPTER -> stringResource(R.string.book_cloud_library_chapter_mode)
            },
            onClick = onSelectCloudEntry
        )
        BookInfoQuickActionType.CUSTOM_BUTTON -> {
            if (!state.hasCustomButton) return null
            val customAlias = BookInfoQuickActionConfig.customButtonAlias(state.sourceUrl)
            BookInfoQuickActionUi(
                label = stringResource(R.string.custom_button),
                value = customAlias.ifBlank { alias.ifBlank { stringResource(R.string.custom_button) } },
                onClick = actions.onCustomButton
            )
        }
        BookInfoQuickActionType.EDIT_INFO -> BookInfoQuickActionUi(
            label = alias.ifBlank { stringResource(R.string.edit) },
            value = stringResource(R.string.book_info_edit),
            onClick = actions.onEditBookInfo
        )
        BookInfoQuickActionType.SHELF -> BookInfoQuickActionUi(
            label = alias.ifBlank { stringResource(R.string.bookshelf) },
            value = if (state.inBookshelf) {
                stringResource(R.string.remove_from_bookshelf)
            } else {
                stringResource(R.string.add_to_bookshelf)
            },
            onClick = actions.onShelf
        )
        BookInfoQuickActionType.READ -> BookInfoQuickActionUi(
            label = alias.ifBlank { stringResource(R.string.reading) },
            value = stringResource(R.string.reading),
            onClick = actions.onRead
        )
    }
}

@Composable
private fun defaultBookInfoQuickActions(
    state: BookInfoUiState,
    actions: BookInfoActions,
    onSelectCloudEntry: () -> Unit
): List<BookInfoQuickActionUi> {
    return listOfNotNull(
        BookInfoQuickActionItem(BookInfoQuickActionType.SOURCE).toQuickActionUi(state, actions, onSelectCloudEntry),
        BookInfoQuickActionItem(BookInfoQuickActionType.TOC).toQuickActionUi(state, actions, onSelectCloudEntry),
        BookInfoQuickActionItem(BookInfoQuickActionType.GALLERY).toQuickActionUi(state, actions, onSelectCloudEntry)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookInfoMetricBox(
    label: String,
    value: String,
    suffix: String = "",
    modifier: Modifier = Modifier,
    style: BookInfoComposeStyle,
    onLongPressStart: (Rect) -> Unit,
    onPressEnd: () -> Unit,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(style.metrics.actionRadius)
    var bounds by remember { mutableStateOf<Rect?>(null) }
    Box(
        modifier = modifier
            .heightIn(min = 72.dp)
            .shadow(AppElevationTokens.Subtle, shape, clip = false)
            .clip(shape)
            // 第四轮：Compose 详情页状态条玻璃面。alpha 让位 + 1dp 描边，非玻璃档逐值不变。
            .background(
                style.colors.metricTop.copy(
                    alpha = bookInfoComposeCardAlpha(
                        glassEnabled = style.colors.glassEnabled,
                        clearEnabled = style.colors.clearEnabled,
                        opaqueAlpha = 0.96f,
                        clearAlpha = GlassMaterialPreset.CLEAR_SURFACE_ALPHA
                    )
                )
            )
            .then(
                if (bookInfoComposeCardStroke(style.colors.glassEnabled, style.colors.clearEnabled)) {
                    Modifier.border(AppStrokeTokens.Standard, style.colors.glassStroke, shape)
                } else {
                    Modifier
                }
            )
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .pointerInput(onClick, onLongPressStart, onPressEnd) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { bounds?.let(onLongPressStart) },
                    onPress = {
                        try {
                            awaitRelease()
                        } finally {
                            onPressEnd()
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = value,
                    color = style.colors.metricText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (suffix.isNotBlank()) {
                    Text(
                        text = suffix,
                        color = style.colors.metricSecondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = label,
                color = style.colors.metricSecondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun BookInfoMetricPreviewOverlay(
    preview: BookInfoMetricPreview,
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    rootSize: IntSize,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (rootSize.width <= 0 || rootSize.height <= 0) return
    val density = LocalDensity.current
    val visibleState = remember(preview) {
        MutableTransitionState(false).apply { targetState = true }
    }
    LaunchedEffect(visible) {
        visibleState.targetState = visible
    }
    val transition = updateTransition(visibleState, label = "bookInfoMetricPreview")
    val preferredHeight = when (preview.type) {
        BookInfoMetricPreviewType.Source -> 188.dp
        BookInfoMetricPreviewType.Toc -> 318.dp
        BookInfoMetricPreviewType.Gallery -> 238.dp
    }
    val paddingPx = with(density) { 16.dp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val rootWidthPx = rootSize.width.toFloat()
    val rootHeightPx = rootSize.height.toFloat()
    val availableWidthPx = (rootWidthPx - paddingPx * 2)
        .coerceAtLeast(with(density) { 180.dp.toPx() })
    val availableHeightPx = (rootHeightPx - paddingPx * 2)
        .coerceAtLeast(with(density) { 120.dp.toPx() })
    val preferredHeightPx = with(density) { preferredHeight.toPx() }
        .coerceAtMost(availableHeightPx)
    val popupWidthPx = availableWidthPx
        .coerceAtMost(with(density) { 340.dp.toPx() })
    val anchor = preview.anchorBounds
    val maxY = (rootHeightPx - preferredHeightPx - paddingPx).coerceAtLeast(paddingPx)
    val aboveY = anchor.top - preferredHeightPx - gapPx
    val belowY = anchor.bottom + gapPx
    val shouldPlaceAbove = aboveY >= paddingPx || rootHeightPx - belowY < preferredHeightPx
    val rawY = if (shouldPlaceAbove && aboveY >= paddingPx) aboveY else belowY
    val y = rawY.coerceIn(paddingPx, maxY)
    val maxX = (rootWidthPx - popupWidthPx - paddingPx).coerceAtLeast(paddingPx)
    val x = (anchor.center.x - popupWidthPx / 2f).coerceIn(paddingPx, maxX)
    val animatedX by transition.animateFloat(
        transitionSpec = { AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs, disabled = AppConfig.isEInkMode) },
        label = "metricPreviewX"
    ) { shown -> if (shown) x else anchor.left }
    val animatedY by transition.animateFloat(
        transitionSpec = { AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs, disabled = AppConfig.isEInkMode) },
        label = "metricPreviewY"
    ) { shown -> if (shown) y else anchor.top }
    val animatedWidth by transition.animateFloat(
        transitionSpec = { AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs, disabled = AppConfig.isEInkMode) },
        label = "metricPreviewWidth"
    ) { shown -> if (shown) popupWidthPx else anchor.width }
    val animatedHeight by transition.animateFloat(
        transitionSpec = { AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs, disabled = AppConfig.isEInkMode) },
        label = "metricPreviewHeight"
    ) { shown -> if (shown) preferredHeightPx else anchor.height }
    val contentAlpha by transition.animateFloat(
        transitionSpec = { AppMotionTokens.tweenSpec(AppMotionTokens.FastMs, disabled = AppConfig.isEInkMode) },
        label = "metricPreviewAlpha"
    ) { shown -> if (shown) 1f else 0f }
    val previewProgress by transition.animateFloat(
        transitionSpec = { AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs, disabled = AppConfig.isEInkMode) },
        label = "metricPreviewProgress"
    ) { shown -> if (shown) 1f else 0f }
    Box(modifier = modifier) {
        BookInfoMetricPreviewCard(
            preview = preview,
            state = state,
            style = style,
            contentAlpha = contentAlpha,
            contentReady = visible && previewProgress > 0.96f,
            modifier = Modifier
                .offset { IntOffset(animatedX.roundToInt(), animatedY.roundToInt()) }
                .width(with(density) { animatedWidth.toDp() })
                .height(with(density) { animatedHeight.toDp() })
        )
    }
}

@Composable
private fun BookInfoMetricPreviewCard(
    preview: BookInfoMetricPreview,
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    contentAlpha: Float,
    contentReady: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(style.metrics.panelRadius)
    Box(
        modifier = modifier
            .shadow(AppElevationTokens.Overlay, shape, clip = false)
            .clip(shape)
            // 第四轮：Compose 详情页浮动卡玻璃面。alpha 让位 + 1dp 描边，非玻璃档逐值不变。
            .background(
                style.colors.surface.copy(
                    alpha = bookInfoComposeCardAlpha(
                        glassEnabled = style.colors.glassEnabled,
                        clearEnabled = style.colors.clearEnabled,
                        opaqueAlpha = 0.97f,
                        clearAlpha = GlassMaterialPreset.CLEAR_SURFACE_ALPHA
                    )
                )
            )
            .then(
                if (bookInfoComposeCardStroke(style.colors.glassEnabled, style.colors.clearEnabled)) {
                    Modifier.border(AppStrokeTokens.Standard, style.colors.glassStroke, shape)
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .graphicsLayer { alpha = contentAlpha }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (preview.type) {
                BookInfoMetricPreviewType.Source -> BookInfoSourcePreview(state, style)
                BookInfoMetricPreviewType.Toc -> BookInfoTocMetricPreview(state, style)
                BookInfoMetricPreviewType.Gallery -> {
                    BookInfoGalleryMetricPreview(state, style, contentReady)
                }
            }
        }
    }
}

@Composable
private fun BookInfoSourcePreview(
    state: BookInfoUiState,
    style: BookInfoComposeStyle
) {
    BookInfoPreviewTitle(appCtx.getString(R.string.ui_book_source_details), style)
    BookInfoPreviewLine(appCtx.getString(R.string.book_source), state.originName.cleanBookInfoValue(), style)
    BookInfoPreviewLine(appCtx.getString(R.string.book_name), state.name, style)
    BookInfoPreviewLine(appCtx.getString(R.string.author), state.author, style)
}

@Composable
private fun BookInfoTocMetricPreview(
    state: BookInfoUiState,
    style: BookInfoComposeStyle
) {
    BookInfoPreviewTitle(appCtx.getString(R.string.ui_book_contents_preview), style)
    val currentTitle = state.currentChapterTitle.ifBlank { state.tocText.cleanBookInfoValue() }
    if (currentTitle.isNotBlank()) {
        BookInfoPreviewLine(appCtx.getString(R.string.default_version), currentTitle, style)
    }
    val chapters = state.currentChapterPreview.ifEmpty { state.chapterPreview.take(8) }
    if (chapters.isEmpty()) {
        Text(
            text = stringResource(state.tocLoadPhase.emptyMessageRes),
            color = style.colors.secondaryText,
            style = MaterialTheme.typography.labelMedium
        )
    } else {
        chapters.forEach { chapter ->
            val selected = chapter.index == state.currentChapterIndex
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${chapter.index + 1}",
                    color = if (selected) style.colors.accent else style.colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
                Text(
                    text = chapter.title,
                    color = if (selected) style.colors.primaryText else style.colors.secondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BookInfoGalleryMetricPreview(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    contentReady: Boolean
) {
    BookInfoPreviewTitle(appCtx.getString(R.string.ui_book_gallery_preview), style)
    if (state.aiImagePaths.isEmpty()) {
        Text(
            text = stringResource(R.string.ai_image_gallery_empty),
            color = style.colors.secondaryText,
            style = MaterialTheme.typography.labelMedium
        )
    } else {
        Text(
            text = appCtx.getString(R.string.ui_book_images, state.aiImageCount),
            color = style.colors.secondaryText,
            style = MaterialTheme.typography.bodySmall
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.aiImagePaths.take(3).forEach { path ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(0.78f)
                        .clip(RoundedCornerShape(style.metrics.actionRadius))
                        .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
                ) {
                    if (contentReady) {
                        BookInfoPreviewImage(
                            path = path,
                            style = style,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookInfoPreviewTitle(
    text: String,
    style: BookInfoComposeStyle
) {
    Text(
        text = text,
        color = style.colors.primaryText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun BookInfoPreviewLine(
    label: String,
    value: String,
    style: BookInfoComposeStyle
) {
    if (value.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            color = style.colors.accent,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = style.colors.primaryText,
            style = MaterialTheme.typography.labelMedium,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun BookInfoMoreActionSheet(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    actions: BookInfoActions,
    onEditQuickActions: () -> Unit,
    onSelectCharset: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var showCloudOptions by remember { mutableStateOf(false) }
    AppBottomSheetFrame(
        onDismissRequest = onDismiss,
        title = stringResource(if (showCloudOptions) R.string.book_cloud_entry_mode else R.string.more),
        useDialogWindow = true,
        contentPadding = PaddingValues(horizontal = AppLayoutTokens.DetailHorizontal, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showCloudOptions) {
                BookInfoToggleActionItem(
                    text = stringResource(R.string.book_cloud_cache_package_mode),
                    checked = state.cloudEntryMode == BookCloudEntryMode.CACHE_PACKAGE,
                    style = style
                ) {
                    onDismiss()
                    actions.onCloudBackup()
                }
                BookInfoToggleActionItem(
                    text = stringResource(R.string.book_cloud_library_chapter_mode),
                    checked = state.cloudEntryMode == BookCloudEntryMode.LIBRARY_CHAPTER,
                    style = style
                ) {
                    onDismiss()
                    actions.onOpenLibraryContainer()
                }
                BookInfoMoreActionItem(stringResource(R.string.back), style) {
                    showCloudOptions = false
                }
            } else {
                if (state.hasSourceLogin) {
                    BookInfoMoreActionItem(stringResource(R.string.login), style) {
                        onDismiss()
                        actions.onLogin()
                    }
                }
                BookInfoMoreActionItem(stringResource(R.string.book_cloud_entry_mode), style) {
                    showCloudOptions = true
                }
                if (state.canScheduleUpdate) {
                    BookInfoMoreActionItem(stringResource(R.string.auto_task_book_update), style) {
                        onDismiss()
                        actions.onBookAutoTask()
                    }
                }
                BookInfoMoreActionItem(stringResource(R.string.book_info_quick_action_edit), style) {
                    onEditQuickActions()
                }
                if (state.hasBookSource) {
                    BookInfoToggleActionItem(
                        text = stringResource(R.string.allow_update),
                        checked = state.canUpdate,
                        style = style
                    ) {
                        actions.onAllowUpdateChanged(!state.canUpdate)
                    }
                }
                BookInfoMoreActionItem(stringResource(R.string.group_select), style) {
                    onDismiss()
                    actions.onChangeGroup()
                }
                BookInfoMoreActionItem(stringResource(R.string.book_info_edit), style) {
                    onDismiss()
                    actions.onEditBookInfo()
                }
                BookInfoMoreActionItem(stringResource(R.string.copy_book_url), style) {
                    onDismiss()
                    actions.onCopyBookUrl()
                }
                BookInfoMoreActionItem(stringResource(R.string.copy_toc_url), style) {
                    onDismiss()
                    actions.onCopyTocUrl()
                }
                BookInfoMoreActionItem(stringResource(R.string.set_source_variable), style) {
                    onDismiss()
                    actions.onSetSourceVariable()
                }
                BookInfoMoreActionItem(stringResource(R.string.set_book_variable), style) {
                    onDismiss()
                    actions.onSetBookVariable()
                }
                BookInfoMoreActionItem(
                    text = stringResource(R.string.clear_cache),
                    style = style,
                    danger = true
                ) {
                    onDismiss()
                    actions.onClearCache()
                }
                if (state.isLocalTxt) {
                    //本地 txt 自动探测编码不可靠（GBK/UTF-8 混排等），给手动切换入口
                    BookInfoMoreActionItem(
                        text = if (state.charset.isBlank()) {
                            appCtx.getString(R.string.ui_book_switch_encoding)
                        } else {
                            appCtx.getString(R.string.ui_book_switch_encoding_2, state.charset)
                        },
                        style = style
                    ) {
                        onDismiss()
                        onSelectCharset()
                    }
                }
                if (state.hasCustomButton) {
                    BookInfoMoreActionItem(stringResource(R.string.custom_button), style) {
                        onDismiss()
                        actions.onCustomButton()
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BookInfoMoreActionItem(
    text: String,
    style: BookInfoComposeStyle,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Text(
        text = text,
        color = if (danger) MaterialTheme.colorScheme.error else style.colors.primaryText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    )
}

@Composable
private fun BookInfoToggleActionItem(
    text: String,
    checked: Boolean,
    style: BookInfoComposeStyle,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = style.colors.primaryText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .then(
                    if (checked) {
                        Modifier.background(style.colors.accent)
                    } else {
                        Modifier.background(style.colors.secondaryText.copy(alpha = 0.22f))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.94f))
                )
            }
        }
    }
}

@Composable
private fun BookInfoCloudEntrySelectorDialog(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    actions: BookInfoActions,
    onDismiss: () -> Unit
) {
    BookInfoCenterDialog(onDismiss = onDismiss, style = style) {
        Text(
            text = stringResource(R.string.book_cloud_entry_mode),
            color = style.colors.primaryText,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        BookInfoCloudEntryModeRow(
            title = stringResource(R.string.book_cloud_cache_package_mode),
            summary = appCtx.getString(R.string.ui_book_upload_download_cloud_backup_packages),
            checked = state.cloudEntryMode == BookCloudEntryMode.CACHE_PACKAGE,
            style = style
        ) {
            onDismiss()
            actions.onCloudBackup()
        }
        BookInfoCloudEntryModeRow(
            title = stringResource(R.string.book_cloud_library_chapter_mode),
            summary = appCtx.getString(R.string.ui_book_show_cloud_button_reading_page),
            checked = state.cloudEntryMode == BookCloudEntryMode.LIBRARY_CHAPTER,
            style = style
        ) {
            onDismiss()
            actions.onOpenLibraryContainer()
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            LegadoMiuixActionButton(text = stringResource(R.string.cancel), palette = rememberAppDialogStyle().toMiuixPalette(), minWidth = 0.dp, onClick = onDismiss)
        }
    }
}

/** 本地 txt 编码切换弹窗：候选与阅读菜单保持一致（AppConst.charsets） */
@Composable
private fun BookInfoCharsetSelectorDialog(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BookInfoCenterDialog(onDismiss = onDismiss, style = style) {
        Text(
            text = appCtx.getString(R.string.ui_book_switch_encoding),
            color = style.colors.primaryText,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = appCtx.getString(R.string.ui_book_auto_detection_can_be_wrong),
            color = style.colors.secondaryText,
            style = MaterialTheme.typography.bodySmall
        )
        AppConst.charsets.forEach { charset ->
            BookInfoCloudEntryModeRow(
                title = charset,
                summary = "",
                checked = state.charset.equals(charset, ignoreCase = true),
                style = style
            ) {
                onSelect(charset)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            LegadoMiuixActionButton(text = stringResource(R.string.cancel), palette = rememberAppDialogStyle().toMiuixPalette(), minWidth = 0.dp, onClick = onDismiss)
        }
    }
}

@Composable
private fun BookInfoCloudEntryModeRow(
    title: String,
    summary: String,
    checked: Boolean,
    style: BookInfoComposeStyle,
    onClick: () -> Unit
) {    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                color = if (checked) style.colors.accent else style.colors.primaryText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = summary,
                color = style.colors.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 17.sp
            )
        }
        if (checked) {
            Text(
                text = "✓",
                color = style.colors.accent,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun BookInfoCenterDialog(
    onDismiss: () -> Unit,
    style: BookInfoComposeStyle,
    content: @Composable ColumnScope.() -> Unit
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp
    AppDialogFrame(
        onDismissRequest = onDismiss,
        size = AppDialogSize.Confirm,
        modifier = Modifier
            .widthIn(max = 520.dp)
            .heightIn(max = maxHeight),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun BookInfoQuickActionEditDialog(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var draft by remember { mutableStateOf(BookInfoQuickActionConfig.load()) }
    var customAlias by remember(state.sourceUrl) {
        mutableStateOf(BookInfoQuickActionConfig.customButtonAlias(state.sourceUrl))
    }
    BookInfoCenterDialog(onDismiss = onDismiss, style = style) {
        Text(
            text = stringResource(R.string.book_info_quick_action_edit),
            color = style.colors.primaryText,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        draft.forEachIndexed { index, item ->
            BookInfoQuickActionEditRow(
                item = item,
                index = index,
                total = draft.size,
                state = state,
                customAlias = customAlias,
                style = style,
                onToggle = {
                    draft = draft.toMutableList().also { list ->
                        list[index] = item.copy(enabled = !item.enabled)
                    }
                },
                onAliasChange = { alias ->
                    if (item.type == BookInfoQuickActionType.CUSTOM_BUTTON) {
                        customAlias = alias
                    } else {
                        draft = draft.toMutableList().also { list ->
                            list[index] = item.copy(alias = alias)
                        }
                    }
                },
                onMoveUp = {
                    if (index > 0) {
                        draft = draft.toMutableList().also { list ->
                            val moved = list.removeAt(index)
                            list.add(index - 1, moved)
                        }
                    }
                },
                onMoveDown = {
                    if (index < draft.lastIndex) {
                        draft = draft.toMutableList().also { list ->
                            val moved = list.removeAt(index)
                            list.add(index + 1, moved)
                        }
                    }
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val actionPalette = rememberAppDialogStyle().toMiuixPalette()
            LegadoMiuixActionButton(text = stringResource(R.string.reset), palette = actionPalette, minWidth = 0.dp, onClick = { draft = BookInfoQuickActionConfig.defaults(); customAlias = "" })
            Spacer(modifier = Modifier.weight(1f))
            LegadoMiuixActionButton(text = stringResource(R.string.cancel), palette = actionPalette, minWidth = 0.dp, onClick = onDismiss)
            LegadoMiuixActionButton(text = stringResource(R.string.action_save), palette = actionPalette, primary = true, minWidth = 0.dp, onClick = { BookInfoQuickActionConfig.save(draft); BookInfoQuickActionConfig.saveCustomButtonAlias(state.sourceUrl, customAlias); onSaved(); onDismiss() })
        }
    }
}

@Composable
private fun BookInfoQuickActionEditRow(
    item: BookInfoQuickActionItem,
    index: Int,
    total: Int,
    state: BookInfoUiState,
    customAlias: String,
    style: BookInfoComposeStyle,
    onToggle: () -> Unit,
    onAliasChange: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val aliasValue = if (item.type == BookInfoQuickActionType.CUSTOM_BUTTON) customAlias else item.alias
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(style.colors.surfaceVariant.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            io.legado.app.ui.widget.compose.LegadoMiuixCheckbox(
                checked = item.enabled,
                onCheckedChange = { onToggle() },
                palette = io.legado.app.ui.widget.compose.rememberAppDialogStyle().toMiuixPalette().copy(
                    accent = style.colors.accent,
                    secondaryText = style.colors.secondaryText
                )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.type.editorTitle(),
                    color = style.colors.primaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                if (item.type == BookInfoQuickActionType.CUSTOM_BUTTON && state.sourceUrl.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.book_info_quick_action_source_alias_hint),
                        color = style.colors.secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val movePalette = rememberAppDialogStyle().toMiuixPalette()
            LegadoMiuixActionButton(text = stringResource(R.string.move_up), palette = movePalette, enabled = index > 0, minWidth = 0.dp, onClick = onMoveUp)
            LegadoMiuixActionButton(text = stringResource(R.string.move_down), palette = movePalette, enabled = index < total - 1, minWidth = 0.dp, onClick = onMoveDown)
        }
        AppDialogTextField(
            value = aliasValue,
            onValueChange = onAliasChange,
            singleLine = true,
            label = stringResource(R.string.book_info_quick_action_alias),
            placeholder = item.type.defaultAliasPlaceholder(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BookInfoQuickActionType.editorTitle(): String {
    return when (this) {
        BookInfoQuickActionType.SOURCE -> appCtx.getString(R.string.book_source)
        BookInfoQuickActionType.TOC -> appCtx.getString(R.string.chapter_list)
        BookInfoQuickActionType.GALLERY -> appCtx.getString(R.string.gallery)
        BookInfoQuickActionType.GROUP -> stringResource(R.string.group)
        BookInfoQuickActionType.CLOUD -> stringResource(R.string.book_cloud_entry_mode)
        BookInfoQuickActionType.CUSTOM_BUTTON -> stringResource(R.string.custom_button)
        BookInfoQuickActionType.EDIT_INFO -> stringResource(R.string.book_info_edit)
        BookInfoQuickActionType.SHELF -> stringResource(R.string.bookshelf)
        BookInfoQuickActionType.READ -> stringResource(R.string.reading)
    }
}

@Composable
private fun BookInfoQuickActionType.defaultAliasPlaceholder(): String {
    return when (this) {
        BookInfoQuickActionType.SOURCE -> appCtx.getString(R.string.book_source)
        BookInfoQuickActionType.TOC -> appCtx.getString(R.string.chapter_list)
        BookInfoQuickActionType.GALLERY -> appCtx.getString(R.string.gallery)
        BookInfoQuickActionType.GROUP -> stringResource(R.string.group)
        BookInfoQuickActionType.CLOUD -> stringResource(R.string.book_cloud_entry_mode)
        BookInfoQuickActionType.CUSTOM_BUTTON -> stringResource(R.string.custom_button)
        BookInfoQuickActionType.EDIT_INFO -> stringResource(R.string.book_info_edit)
        BookInfoQuickActionType.SHELF -> stringResource(R.string.bookshelf)
        BookInfoQuickActionType.READ -> stringResource(R.string.reading)
    }
}

@Composable
private fun BookInfoFloatingTopBar(
    style: BookInfoComposeStyle,
    onBack: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BookInfoTopIcon(
            iconRes = R.drawable.ic_back,
            contentDescription = stringResource(R.string.back),
            style = style,
            onClick = onBack
        )
        Spacer(modifier = Modifier.weight(1f))
        BookInfoTopIcon(
            iconRes = R.drawable.ic_more_vert,
            contentDescription = stringResource(R.string.more),
            style = style,
            onClick = onMore
        )
    }
}

@Composable
private fun BookInfoTopGradient(
    style: BookInfoComposeStyle,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(132.dp)
            .background(
                Brush.verticalGradient(
                    0f to style.colors.scrim.copy(alpha = 0.38f),
                    0.58f to style.colors.scrim.copy(alpha = 0.10f),
                    1f to Color.Transparent
                )
            )
    )
}

@Composable
private fun BookInfoTopIcon(
    iconRes: Int,
    contentDescription: String,
    style: BookInfoComposeStyle,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(style.colors.scrim.copy(alpha = 0.30f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun BookInfoCoverBackdrop(
    coverPath: String?,
    style: BookInfoComposeStyle,
    scrollState: ScrollState,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val blurEffects = remember(density) {
        List(41) { step ->
            if (step == 0) null else {
                val radius = step * 0.25f * density
                BlurEffect(radius, radius, TileMode.Decal)
            }
        }
    }
    Box(modifier = modifier.background(style.colors.contentTop)) {
        BookInfoBackdropImage(
            path = coverPath,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = scrollState.value * 0.22f
                    scaleX = 1.06f
                    scaleY = 1.06f
                }
                .graphicsLayer {
                    val blurStep = (scrollState.value / 72f * 4f).roundToInt().coerceIn(0, 40)
                    renderEffect = blurEffects[blurStep]
                    clip = true
                }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = (0.15f + scrollState.value / 1800f).coerceIn(0.15f, 0.34f)
                    drawRect(style.colors.scrim.copy(alpha = alpha))
                }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to style.colors.scrim.copy(alpha = 0.22f),
                        0.36f to style.colors.scrim.copy(alpha = 0.04f),
                        0.70f to style.colors.contentTop.copy(alpha = 0.62f),
                        0.90f to style.colors.contentTop.copy(alpha = 0.90f),
                        1f to style.colors.contentTop
                    )
                )
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun BookInfoPosterHero(
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 232.dp)
            .padding(top = 22.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        BookCoverImage(
            path = state.coverPath,
            name = state.name,
            author = state.author,
            sourceOrigin = null,
            modifier = Modifier
                .width(126.dp)
                .aspectRatio(0.75f)
                .combinedClickable(
                    onClick = actions.onChangeCover,
                    onLongClick = actions.onPreviewCover
                ),
            style = CoverImageView.CoverStyle.DETAIL,
            fillBounds = true
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = state.name.ifBlank { stringResource(R.string.book_name) },
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.combinedClickable(
                    onClick = actions.onNameClick,
                    onLongClick = actions.onNameLongClick
                )
            )
            Text(
                text = state.author.ifBlank { stringResource(R.string.author) },
                color = Color.White.copy(alpha = 0.82f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.combinedClickable(
                    onClick = actions.onAuthorClick,
                    onLongClick = actions.onAuthorLongClick
                )
            )
            if (state.latestChapterTitle.isNotBlank()) {
                Text(
                    text = state.latestChapterTitle,
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.readTimeText.isNotBlank()) {
                Text(
                    text = state.readTimeText,
                    color = Color.White.copy(alpha = 0.68f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val tags = remember(state.kinds, state.customTags) {
                (state.kinds + state.customTags)
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .distinctBy { it.lowercase(Locale.ROOT) }
            }
            if (tags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tags.forEach { tag ->
                        BookInfoPosterChip(tag, style)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookInfoPosterChip(
    text: String,
    style: BookInfoComposeStyle
) {
    io.legado.app.ui.widget.compose.AppStatusBadge(
        text = text,
        backgroundColor = style.colors.scrim.copy(alpha = 0.64f),
        contentColor = Color.White
    )
}

@Composable
private fun BookInfoContentPanel(
    style: BookInfoComposeStyle,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to style.colors.contentTop,
                    0.24f to style.colors.contentBackground,
                    1f to style.colors.contentBackground
                )
            )
            .padding(top = 10.dp)
    ) {
        content()
    }
}

@Composable
private fun BookInfoIntroPanel(
    intro: String,
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    webIntroExpandPages: Int
) {
    val displayIntro = intro.ifBlank { stringResource(R.string.intro_show_null) }
    val isWebIntro = intro.startsWith("<useweb>", ignoreCase = true)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isWebIntro) 0.dp else AppLayoutTokens.DetailHorizontal,
                end = if (isWebIntro) 0.dp else AppLayoutTokens.DetailHorizontal,
                bottom = 12.dp
            ),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        if (isWebIntro) {
            BookInfoIntroContent(
                rawIntro = intro,
                state = state,
                actions = actions,
                style = style,
                webIntroExpandPages = webIntroExpandPages
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(style.metrics.panelRadius))
                    .background(style.colors.surface.copy(alpha = 0.28f))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                BookInfoIntroContent(
                    rawIntro = displayIntro,
                    state = state,
                    actions = actions,
                    style = style,
                    webIntroExpandPages = webIntroExpandPages
                )
            }
        }
    }
}

@Composable
private fun BookInfoBottomActions(
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to style.colors.contentBackground.copy(alpha = 0.90f),
                    1f to style.colors.contentBackground
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = AppLayoutTokens.DetailHorizontal, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookInfoActionButton(
                text = if (state.inBookshelf) {
                    stringResource(R.string.remove_from_bookshelf)
                } else {
                    stringResource(R.string.add_to_bookshelf)
                },
                primary = false,
                style = style,
                onClick = actions.onShelf,
                modifier = Modifier.weight(1f)
            )
            BookInfoActionButton(
                text = stringResource(R.string.reading),
                primary = true,
                style = style,
                onClick = actions.onRead,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BookInfoActionButton(
    text: String,
    primary: Boolean,
    style: BookInfoComposeStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = if (primary) style.colors.accent else style.colors.accentContainer
    val textColor = if (primary) style.colors.actionText else style.colors.primaryText
    Box(
        modifier = modifier
            .heightIn(min = AppLayoutTokens.ControlHeightProminent)
            .shadow(if (primary) AppElevationTokens.Floating else AppElevationTokens.Card, RoundedCornerShape(style.metrics.actionRadius), clip = false)
            .clip(RoundedCornerShape(style.metrics.actionRadius))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun BookInfoBackdropImage(
    path: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier.background(Color.Transparent),
        factory = {
            ImageView(it).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        update = { imageView ->
            val target = path?.takeIf { it.isNotBlank() }
            val tag = target ?: R.drawable.image_cover_default
            if (imageView.tag != tag) {
                imageView.tag = tag
                if (target == null) {
                    ImageLoader.load(context, R.drawable.image_cover_default)
                        .centerCrop()
                        .into(imageView)
                } else {
                    val request = ImageLoader.load(context, target)
                        .error(R.drawable.image_cover_default)
                    val currentDrawable = imageView.drawable
                    if (currentDrawable != null) {
                        request.placeholder(currentDrawable)
                    } else {
                        request.placeholder(R.drawable.image_cover_default)
                    }
                    request.centerCrop().into(imageView)
                }
            }
        },
        onRelease = { it.releaseComposeImage() }
    )
}

@Composable
internal fun BookInfoPreviewImage(
    path: String?,
    style: BookInfoComposeStyle,
    modifier: Modifier = Modifier
) {
    BookCoverImage(
        path = path,
        name = null,
        author = null,
        sourceOrigin = null,
        modifier = modifier,
        style = CoverImageView.CoverStyle.PREVIEW,
        fillBounds = true
    )
}

@Composable
private fun BookInfoRichIntro(
    rawIntro: String,
    sourceUrl: String,
    actions: BookInfoActions,
    style: BookInfoComposeStyle
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentActions by rememberUpdatedState(actions)
    var contentWidth by remember { mutableStateOf(0) }
    val fallbackImageWidth = remember(context) {
        (context.resources.displayMetrics.widthPixels - 36.dpToPx()).coerceAtLeast(1)
    }
    val imageMaxWidth = contentWidth.takeIf { it > 0 } ?: fallbackImageWidth
    val markwon = if (rawIntro.startsWith("<md>", ignoreCase = true)) {
        remember(context, sourceUrl, imageMaxWidth) {
            createBookInfoMarkwon(context, sourceUrl, imageMaxWidth)
        }
    } else null
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                if (contentWidth != size.width) contentWidth = size.width
            },
        factory = {
            TextView(it).apply {
                includeFontPadding = true
                textSize = 13.5f
                setLineSpacing(4f, 1f)
                setTextIsSelectable(true)
            }
        },
        update = { textView ->
            textView.setTextColor(style.colors.primaryText.toArgb())
            val availableWidth = (contentWidth.takeIf { it > 0 } ?: textView.width)
                .minus(textView.paddingLeft + textView.paddingRight)
                .coerceAtLeast(1)
            val oldTag = textView.getTag(R.id.book_info_rich_intro_image_getter)
                as? BookInfoRichIntroTag
            val imageGetter = if (
                oldTag?.sourceUrl == sourceUrl && oldTag.width == availableWidth
            ) {
                oldTag.imageGetter
            } else {
                oldTag?.imageGetter?.clear()
                GlideImageGetter(
                    context = textView.context,
                    textView = textView,
                    lifecycle = lifecycle,
                    availableWidth = availableWidth,
                    sourceOrigin = sourceUrl
                )
            }
            if (oldTag == null ||
                oldTag.rawIntro != rawIntro ||
                oldTag.sourceUrl != sourceUrl ||
                oldTag.width != availableWidth
            ) {
                when {
                    rawIntro.startsWith("<md>", ignoreCase = true) -> {
                        val renderer = checkNotNull(markwon)
                        val markdown = renderer.toMarkdown(rawIntro.extractWrappedIntro(4))
                        textView.setMarkdown(
                            renderer,
                            markdown,
                            imgOnLongClickListener = { source ->
                                currentActions.onIntroImageLongClick(source)
                            },
                            imgOnClickListener = { click ->
                                currentActions.onIntroImageClick(click)
                            }
                        )
                    }

                    rawIntro.startsWith("<usehtml>", ignoreCase = true) -> {
                        val tagHandler = TextViewTagHandler(
                            object : TextViewTagHandler.OnButtonClickListener {
                                override fun onButtonClick(name: String, click: String) {
                                    currentActions.onIntroButtonClick(name, click)
                                }
                            }
                        )
                        textView.setHtml(
                            rawIntro.extractWrappedIntro(9),
                            imageGetter,
                            tagHandler,
                            imgOnLongClickListener = { source ->
                                currentActions.onIntroImageLongClick(source)
                            },
                            imgOnClickListener = { click ->
                                currentActions.onIntroImageClick(click)
                            }
                        )
                    }

                    else -> {
                        textView.movementMethod = null
                        textView.setTextIsSelectable(true)
                        textView.text = rawIntro
                    }
                }
            }
            textView.setTag(
                R.id.book_info_rich_intro_image_getter,
                BookInfoRichIntroTag(rawIntro, sourceUrl, availableWidth, imageGetter)
            )
        },
        onRelease = { textView ->
            (textView.getTag(R.id.book_info_rich_intro_image_getter) as? BookInfoRichIntroTag)
                ?.imageGetter
                ?.clear()
            textView.setTag(R.id.book_info_rich_intro_image_getter, null)
        }
    )
}

private data class BookInfoRichIntroTag(
    val rawIntro: String,
    val sourceUrl: String,
    val width: Int,
    val imageGetter: GlideImageGetter
)

@Composable
internal fun BookInfoIntroContent(
    rawIntro: String,
    state: BookInfoUiState,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    webIntroExpandPages: Int
) {
    if (rawIntro.startsWith("<useweb>", ignoreCase = true)) {
        BookInfoWebIntro(
            rawIntro = rawIntro,
            bookUrl = state.bookUrl,
            sourceUrl = state.sourceUrl,
            actions = actions,
            style = style,
            expandPages = webIntroExpandPages
        )
    } else {
        BookInfoRichIntro(rawIntro, state.sourceUrl, actions, style)
    }
}

@Composable
@SuppressLint("SetJavaScriptEnabled")
private fun BookInfoWebIntro(
    rawIntro: String,
    bookUrl: String,
    sourceUrl: String,
    actions: BookInfoActions,
    style: BookInfoComposeStyle,
    expandPages: Int
) {
    val context = LocalContext.current
    val currentActions by rememberUpdatedState(actions)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val pageHeight = configuration.screenHeightDp.dp.coerceAtLeast(520.dp)
    val html = remember(rawIntro) { rawIntro.extractWrappedIntro(8) }
    val baseUrl = remember(bookUrl) {
        bookUrl
            .takeIf { it.startsWith("http", ignoreCase = true) }
            ?.substringBefore(",")
    }
    val textColor = style.colors.primaryText.toCssHex()
    val themeCss = remember(style) {
        bookInfoUseWebThemeCss(style)
    }
    val content = remember(bookUrl, sourceUrl, baseUrl, html) {
        BookInfoWebIntroDocument.Content(bookUrl, sourceUrl, baseUrl, html)
    }
    val theme = remember(textColor, themeCss) { BookInfoWebIntroDocument.Theme(textColor, themeCss) }
    var contentHeightPx by remember(content) { mutableStateOf(0) }
    val webHeight = remember(contentHeightPx, expandPages, density, pageHeight) {
        if (contentHeightPx > 0) {
            val contentHeight = with(density) { contentHeightPx.toDp() }
            val requestedHeight = pageHeight * expandPages.coerceAtLeast(1).toFloat()
            if (contentHeight < requestedHeight) {
                contentHeight.coerceAtLeast(1.dp)
            } else {
                requestedHeight
            }
        } else {
            pageHeight
        }
    }
    val loadToken = remember(context) { AtomicLong(0L) }
    val webContainer = remember(context) {
        FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }
    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                domStorageEnabled = true
                loadsImagesAutomatically = true
                blockNetworkImage = false
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(true)
                mediaPlaybackRequiresUserGesture = false
                allowContentAccess = false
                builtInZoomControls = false
                displayZoomControls = false
                textZoom = 100
            }
            BookInfoUseWebHost.configure(this)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isLongClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
    }
    val isTokenActive = remember(loadToken) {
        { token: Long -> token > 0L && loadToken.get() == token }
    }
    val onContentHeight by rememberUpdatedState<(Long, Int) -> Unit> { token, heightPx ->
        if (isTokenActive(token) && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            kotlin.math.abs(heightPx - contentHeightPx) > 8
        ) {
            contentHeightPx = heightPx
        }
    }
    val heightScheduler = remember(webView, loadToken) {
        BookInfoWebIntroHeightScheduler(
            postDelayed = { task, delay -> webView.postDelayed(task, delay) },
            removeCallbacks = { task -> webView.removeCallbacks(task) },
            isTokenActive = isTokenActive,
            measure = { token ->
                if (webView.handler != null && webView.isAttachedToWindow) {
                    measureBookInfoWebIntroHeight(webView, token, isTokenActive) { activeToken, height ->
                        onContentHeight(activeToken, height)
                    }
                }
            }
        )
    }
    val document = remember(webView, heightScheduler) {
        BookInfoWebIntroDocument(
            webView = webView,
            onNewDocument = {
                heightScheduler.cancel()
                loadToken.incrementAndGet().also {
                    heightScheduler.request(it, longArrayOf(300L, 900L))
                }
            },
            isTokenActive = isTokenActive,
            onThemeApplied = { heightScheduler.request(it, longArrayOf(0L, 360L)) }
        )
    }
    val webLifecycle = remember(webView, webContainer, heightScheduler) {
        BookInfoWebIntroLifecycle(webView, webContainer, heightScheduler) { loadToken.get() }
    }
    DisposableEffect(lifecycle, webLifecycle) {
        webLifecycle.setResumed(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        lifecycle.addObserver(webLifecycle)
        onDispose {
            lifecycle.removeObserver(webLifecycle)
            webLifecycle.setResumed(false)
        }
    }
    val webClient = remember(context, heightScheduler, document) {
        BookInfoIntroWebViewClient(context, { loadToken.get() }, isTokenActive) { token ->
            document.onPageFinished(token)
            heightScheduler.request(token, longArrayOf(0L, 360L, 1200L))
        }
    }
    DisposableEffect(webContainer, webView, heightScheduler, webLifecycle) {
        onDispose {
            webLifecycle.setResumed(false)
            heightScheduler.cancel()
            loadToken.set(Long.MIN_VALUE)
            BookInfoUseWebHost.clearPopups(webContainer)
            webView.webChromeClient = null
            webView.webViewClient = WebViewClient()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webContainer.removeAllViews()
            webView.stopLoading()
            webView.destroy()
        }
    }
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(webHeight),
        factory = {
            webContainer.apply {
                (parent as? ViewGroup)?.removeView(this)
                if (webView.parent !== this) {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    addView(
                        webView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
                webView.webViewClient = webClient
                webView.setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
                        heightScheduler.request(loadToken.get(), longArrayOf(120L, 360L, 720L))
                    }
                    false
                }
                currentActions.onSetupWebIntro(webView)
                BookInfoUseWebHost.attachPopupSupport(
                    container = this,
                    webView = webView,
                    configurePopupWebView = { currentActions.onSetupWebIntro(it) },
                    initiallyResumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                )
            }
        },
        update = { container ->
            if (webView.parent !== container) {
                (webView.parent as? ViewGroup)?.removeView(webView)
                container.addView(
                    webView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
            currentActions.onSetupWebIntro(webView)
            document.update(content, theme)
        }
    )
}

private class BookInfoIntroWebViewClient(
    private val context: Context,
    private val currentToken: () -> Long,
    private val isTokenActive: (Long) -> Boolean,
    private val onPageReady: (Long) -> Unit
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?
    ): Boolean {
        val uri = request?.url ?: return true
        return when (uri.scheme) {
            "http", "https" -> false
            "legado", "yuedu" -> {
                context.startActivity(Intent(context, OnLineImportActivity::class.java).apply {
                    data = uri
                })
                true
            }

            else -> {
                context.openUrl(uri)
                true
            }
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        val token = currentToken()
        if (isTokenActive(token)) {
            BookInfoUseWebHost.injectBridge(view)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        view ?: return
        val token = currentToken()
        if (!isTokenActive(token)) return
        BookInfoUseWebHost.injectBridge(view)
        onPageReady(token)
    }
}

private fun measureBookInfoWebIntroHeight(
    webView: WebView,
    token: Long,
    isTokenActive: (Long) -> Boolean,
    onContentHeight: (Long, Int) -> Unit
) {
    if (!isTokenActive(token)) return
    runCatching {
        webView.evaluateJavascript(
            """
                (function() {
                  var body = document.body;
                  var doc = document.documentElement;
                  var contentBottom = 0;
                  if (body) {
                    Array.prototype.forEach.call(body.children || [], function(el) {
                      var style = window.getComputedStyle ? window.getComputedStyle(el) : null;
                      if (style && (style.display === 'none' || style.visibility === 'hidden')) return;
                      var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                      if (!rect) return;
                      contentBottom = Math.max(contentBottom, rect.bottom + window.pageYOffset);
                    });
                  }
                  var documentHeight = Math.max(
                    body ? body.scrollHeight || 0 : 0,
                    body ? body.offsetHeight || 0 : 0,
                    doc ? doc.clientHeight || 0 : 0,
                    doc ? doc.scrollHeight || 0 : 0,
                    doc ? doc.offsetHeight || 0 : 0
                  );
                  return contentBottom > 1 ? contentBottom : documentHeight;
                })();
            """.trimIndent()
        ) { result ->
            if (!isTokenActive(token)) return@evaluateJavascript
            val cssHeight = result
                ?.trim()
                ?.trim('"')
                ?.toFloatOrNull()
                ?: 0f
            val density = webView.resources.displayMetrics.density
            val jsHeightPx = (cssHeight * density).roundToInt()
            val fallbackHeightPx = (webView.contentHeight * density).roundToInt()
            val heightPx = when {
                jsHeightPx > 1 -> jsHeightPx
                fallbackHeightPx > 1 -> fallbackHeightPx
                else -> return@evaluateJavascript
            }
            onContentHeight(token, heightPx)
        }
    }
}

private fun Color.toCssHex(): String {
    return "#%06X".format(0xFFFFFF and toArgb())
}

private fun Color.toCssRgba(alpha: Float = this.alpha): String {
    val color = copy(alpha = alpha.coerceIn(0f, 1f)).toArgb()
    val red = android.graphics.Color.red(color)
    val green = android.graphics.Color.green(color)
    val blue = android.graphics.Color.blue(color)
    val finalAlpha = android.graphics.Color.alpha(color) / 255f
    return "rgba($red,$green,$blue,${String.format(Locale.US, "%.3f", finalAlpha)})"
}

private fun bookInfoUseWebThemeCss(style: BookInfoComposeStyle): String {
    val night = AppConfig.isNightTheme
    val pageBackground = "transparent"
    val cardBackground = style.colors.surface.copy(alpha = if (night) 0.92f else 0.86f).toCssRgba()
    val subtleBackground = style.colors.surfaceVariant.copy(alpha = if (night) 0.82f else 0.72f).toCssRgba()
    val primaryText = style.colors.primaryText.toCssHex()
    val secondaryText = style.colors.secondaryText.toCssHex()
    val mutedText = style.colors.secondaryText.copy(alpha = if (night) 0.78f else 0.86f).toCssRgba()
    val border = style.colors.accentContainer.copy(alpha = if (night) 0.42f else 0.48f).toCssRgba()
    val divider = style.colors.accentContainer.copy(alpha = if (night) 0.28f else 0.34f).toCssRgba()
    val accent = style.colors.accent.toCssHex()
    val accentSoft = style.colors.accent.copy(alpha = if (night) 0.18f else 0.14f).toCssRgba()
    val cardShadow = if (night) {
        "0 14px 30px rgba(0,0,0,0.22)"
    } else {
        "0 10px 24px rgba(40,48,64,0.10)"
    }
    val hoverShadow = if (night) {
        "0 18px 36px rgba(0,0,0,0.28)"
    } else {
        "0 14px 30px rgba(40,48,64,0.14)"
    }
    val scheme = if (night) "dark" else "light"
    return """
        :root, body {
          color-scheme: $scheme !important;
          --bg-body: $pageBackground !important;
          --bg-soft: $subtleBackground !important;
          --card-bg: $cardBackground !important;
          --text-primary: $primaryText !important;
          --text-secondary: $secondaryText !important;
          --text-muted: $mutedText !important;
          --border-light: $border !important;
          --border-divider: $divider !important;
          --accent: $accent !important;
          --accent-soft: $accentSoft !important;
          --shadow-sm: $cardShadow !important;
          --shadow-md: $hoverShadow !important;
        }
        html, body {
          background: transparent !important;
        }
    """.trimIndent()
}

private val coverThemeColorCache = LruCache<String, Int>(64)

internal fun peekCachedCoverThemeColor(coverPath: String?): Int? {
    if (coverPath.isNullOrBlank()) return null
    return coverThemeColorCache.get(coverPath)
}

internal suspend fun loadCoverThemeColor(
    context: Context,
    coverPath: String?,
    sourceOrigin: String? = null,
    loadOnlyWifi: Boolean = AppConfig.loadCoverOnlyWifi
): Int? {
    if (coverPath.isNullOrBlank()) return null
    coverThemeColorCache.get(coverPath)?.let { return it }
    return withContext(Dispatchers.IO) {
        runCatching {
            val request = ImageLoader.loadBitmap(context, coverPath)
                .set(OkHttpModelLoader.loadOnlyWifiOption, loadOnlyWifi)
                .let { builder ->
                    if (sourceOrigin != null) {
                        builder.set(OkHttpModelLoader.sourceOriginOption, sourceOrigin)
                    } else {
                        builder
                    }
                }
            val target = request.submit(48, 72)
            try {
                runInterruptible { target.get() }.extractThemeColor()?.also { color ->
                    coverThemeColorCache.put(coverPath, color)
                }
            } finally {
                Glide.with(context).clear(target)
            }
        }.getOrElse {
            if (it is CancellationException) throw it
            null
        }
    }
}

private fun Bitmap.extractThemeColor(): Int? {
    if (width <= 0 || height <= 0) return null
    var red = 0L
    var green = 0L
    var blue = 0L
    var weightSum = 0L
    val stepX = (width / 12).coerceAtLeast(1)
    val stepY = (height / 16).coerceAtLeast(1)
    val centerLeft = width * 0.18f
    val centerRight = width * 0.82f
    val centerTop = height * 0.12f
    val centerBottom = height * 0.88f
    var y = 0
    while (y < height) {
        var x = 0
        while (x < width) {
            val pixel = getPixel(x, y)
            val alpha = android.graphics.Color.alpha(pixel)
            val r = android.graphics.Color.red(pixel)
            val g = android.graphics.Color.green(pixel)
            val b = android.graphics.Color.blue(pixel)
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val brightness = (r + g + b) / 3
            val chroma = max - min
            if (alpha > 180 && brightness in 34..232 && chroma > 12) {
                val centerWeight = if (
                    x in centerLeft.toInt()..centerRight.toInt() &&
                    y in centerTop.toInt()..centerBottom.toInt()
                ) 3L else 1L
                val colorWeight = centerWeight * (1L + chroma / 36L)
                red += r * colorWeight
                green += g * colorWeight
                blue += b * colorWeight
                weightSum += colorWeight
            }
            x += stepX
        }
        y += stepY
    }
    if (weightSum <= 0L) return null
    val avg = android.graphics.Color.rgb(
        (red / weightSum).toInt().coerceIn(0, 255),
        (green / weightSum).toInt().coerceIn(0, 255),
        (blue / weightSum).toInt().coerceIn(0, 255)
    )
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(avg, hsv)
    hsv[1] = hsv[1].coerceAtLeast(0.28f).coerceAtMost(0.72f)
    hsv[2] = hsv[2].coerceIn(0.34f, 0.76f)
    return android.graphics.Color.HSVToColor(hsv)
}

private fun String.cleanBookInfoValue(): String {
    return substringAfter("：")
        .substringAfter(":")
        .trim()
        .ifBlank { this }
}

private fun String.extractWrappedIntro(prefixLength: Int): String {
    val body = substring(prefixLength.coerceAtMost(length))
    val trimmed = body.trimEnd()
    val closingTag = when {
        startsWith("<usehtml>", ignoreCase = true) -> "</usehtml>"
        startsWith("<useweb>", ignoreCase = true) -> "</useweb>"
        startsWith("<md>", ignoreCase = true) -> "</md>"
        else -> null
    }
    return when {
        closingTag != null && trimmed.endsWith(closingTag, ignoreCase = true) ->
            trimmed.dropLast(closingTag.length)
        trimmed.endsWith("<") -> trimmed.dropLast(1)
        else -> body
    }
}
