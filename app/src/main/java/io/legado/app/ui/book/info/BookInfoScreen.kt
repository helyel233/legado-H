package io.legado.app.ui.book.info

import android.content.res.Configuration
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.webkit.WebView
import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.rememberNestedScrollInteropConnection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.book.BookCloudEntryMode
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookInfoComponentType
import io.legado.app.help.config.pkg.WallpaperScaleMode
import io.legado.app.help.config.pkg.WallpaperTransform
import io.legado.app.help.config.pkg.buildWallpaperMatrix
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.model.BookCover
import io.legado.app.ui.book.info.compose.BookInfoActions as ComposeRouteActions
import io.legado.app.ui.book.info.compose.BookInfoComposeStyle
import io.legado.app.ui.book.info.compose.BookInfoIntroContent
import io.legado.app.ui.book.info.compose.BookInfoPreviewImage
import io.legado.app.ui.book.info.compose.BookInfoUiState as ComposeRouteUiState
import io.legado.app.ui.book.info.compose.bookInfoComposeCardAlpha
import io.legado.app.ui.book.info.compose.bookInfoComposeStyle
import io.legado.app.ui.book.info.compose.loadCoverThemeColor
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppRuleTabRow
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.releaseComposeImage
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.CenterCropBitmapDrawable
import io.legado.app.utils.getPrefString

/** 经典（动态组件）书籍详情页全部交互回调。 */
@Immutable
internal data class BookInfoScreenActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onEditBookInfo: () -> Unit = {},
    val onCustomButton: () -> Unit = {},
    val onCloudEntryMode: () -> Unit = {},
    val onUpload: () -> Unit = {},
    val onBookAutoTask: () -> Unit = {},
    val onLogin: () -> Unit = {},
    val onToTop: () -> Unit = {},
    val onSetSourceVariable: () -> Unit = {},
    val onSetBookVariable: () -> Unit = {},
    val onCopyBookUrl: () -> Unit = {},
    val onCopyTocUrl: () -> Unit = {},
    val onAllowUpdateToggle: () -> Unit = {},
    val onSplitLongChapterToggle: () -> Unit = {},
    val onDeleteAlertToggle: () -> Unit = {},
    val onClearCache: () -> Unit = {},
    val onExportNotes: () -> Unit = {},
    val onShowLog: () -> Unit = {},
    val onChangeCover: () -> Unit = {},
    val onPreviewCover: () -> Unit = {},
    val onNameClick: () -> Unit = {},
    val onNameLongClick: () -> Unit = {},
    val onAuthorClick: () -> Unit = {},
    val onAuthorLongClick: () -> Unit = {},
    val onKindClick: (String) -> Unit = {},
    val onKindLongClick: (String) -> Unit = {},
    val onChangeGroup: () -> Unit = {},
    val onEditSource: () -> Unit = {},
    val onChangeSource: () -> Unit = {},
    val onOpenToc: () -> Unit = {},
    val onOpenChapter: (Int) -> Unit = {},
    val onToggleVolume: (Int) -> Unit = {},
    val onCatalogQueryChange: (String) -> Unit = {},
    val onOpenAiGallery: () -> Unit = {},
    val onShelfClick: () -> Unit = {},
    val onReadClick: () -> Unit = {},
    val onSetupWebIntro: (WebView) -> Unit = {},
    val onIntroButtonClick: (String, String) -> Unit = { _, _ -> },
    val onIntroImageClick: (String) -> Unit = {},
    val onIntroImageLongClick: (String) -> Unit = {},
    val onRefreshEnabledChanged: (Boolean) -> Unit = {},
)

@Composable
internal fun BookInfoScreen(
    state: BookInfoUiState,
    actions: BookInfoScreenActions,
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
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val layoutMode = BookInfoLayoutPolicy.layoutMode(isLandscape)
    val nestedScrollInterop = rememberNestedScrollInteropConnection()
    val portraitScrollState = rememberScrollState()
    val leftScrollState = rememberScrollState()
    val rightScrollState = rememberScrollState()
    val catalogListState = rememberLazyListState()
    val refreshAtTop by remember(layoutMode, state.hasCatalogComponent) {
        derivedStateOf {
            val pageAtTop = when (layoutMode) {
                BookInfoLayoutMode.PORTRAIT_SINGLE_COLUMN -> portraitScrollState.value == 0
                BookInfoLayoutMode.LANDSCAPE_TWO_COLUMN ->
                    leftScrollState.value == 0 && rightScrollState.value == 0
            }
            val catalogAtTop = !state.hasCatalogComponent ||
                (catalogListState.firstVisibleItemIndex == 0 &&
                    catalogListState.firstVisibleItemScrollOffset == 0)
            pageAtTop && catalogAtTop
        }
    }
    LaunchedEffect(refreshAtTop) {
        actions.onRefreshEnabledChanged(refreshAtTop)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollInterop)
    ) {
        BookInfoScreenBackdrop(
            style = style,
            night = night,
            glassSignature = glassSignature,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            BookInfoTopBar(state = state, actions = actions)

            when (layoutMode) {
                BookInfoLayoutMode.PORTRAIT_SINGLE_COLUMN -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(portraitScrollState)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        state.visibleComponents.forEach { type ->
                            BookInfoDynamicComponent(
                                type = type,
                                state = state,
                                style = style,
                                isLandscape = false,
                                catalogListState = catalogListState,
                                actions = actions
                            )
                        }
                    }
                    BookInfoBottomActionBar(
                        inBookshelf = state.inBookshelf,
                        style = style,
                        actions = actions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                BookInfoLayoutMode.LANDSCAPE_TWO_COLUMN -> {
                    val (leftTypes, rightTypes) = remember(state.visibleComponents) {
                        BookInfoLayoutPolicy.splitLandscapeComponents(state.visibleComponents)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(leftScrollState),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                leftTypes.forEach { type ->
                                    BookInfoDynamicComponent(
                                        type = type,
                                        state = state,
                                        style = style,
                                        isLandscape = true,
                                        catalogListState = catalogListState,
                                        actions = actions
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            BookInfoBottomActionBar(
                                inBookshelf = state.inBookshelf,
                                style = style,
                                actions = actions,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalScroll(rightScrollState),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rightTypes.forEach { type ->
                                BookInfoDynamicComponent(
                                    type = type,
                                    state = state,
                                    style = style,
                                    isLandscape = true,
                                    catalogListState = catalogListState,
                                    actions = actions
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookInfoScreenBackdrop(
    style: BookInfoComposeStyle,
    night: Boolean,
    glassSignature: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(modifier = modifier.background(Color(context.backgroundColor))) {
        if (AppConfig.isEInkMode) return
        val backdropPath = remember(context, night, glassSignature) {
            BookInfoBackdropSurface.bookInfoBackdropImagePath(context)
        }
        if (backdropPath.isNullOrBlank()) return
        val transform = remember(context, night, glassSignature) {
            val hasDedicatedBg = !context.getPrefString(
                if (night) PreferKey.bookInfoBgImageN else PreferKey.bookInfoBgImage
            ).isNullOrBlank()
            val transformKey = if (hasDedicatedBg) {
                if (night) PreferKey.bookInfoBgTransformN else PreferKey.bookInfoBgTransform
            } else {
                if (night) PreferKey.bgImageTransformN else PreferKey.bgImageTransform
            }
            WallpaperTransform.decode(context.getPrefString(transformKey))
                ?.takeUnless { it.isDefault }
        }
        val bgSignature = "$backdropPath|${transform?.encode().orEmpty()}"
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
            },
            update = { imageView ->
                if (imageView.tag == bgSignature) return@AndroidView
                imageView.tag = bgSignature
                imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                BookCover.loadBlur(context, backdropPath, false, null)
                    .dontAnimate()
                    .listener(object : RequestListener<Drawable> {
                        override fun onLoadFailed(
                            e: GlideException?,
                            model: Any?,
                            target: Target<Drawable>,
                            isFirstResource: Boolean,
                        ): Boolean = false

                        override fun onResourceReady(
                            resource: Drawable,
                            model: Any,
                            target: Target<Drawable>?,
                            dataSource: DataSource,
                            isFirstResource: Boolean,
                        ): Boolean {
                            val activeTransform = transform ?: return false
                            imageView.post {
                                if (imageView.tag != bgSignature || !imageView.isAttachedToWindow) return@post
                                if (activeTransform.mode == WallpaperScaleMode.TILE) {
                                    val tileBitmap = (resource as? BitmapDrawable)?.bitmap
                                    if (tileBitmap != null && !tileBitmap.isRecycled) {
                                        imageView.scaleType = ImageView.ScaleType.FIT_XY
                                        imageView.setImageDrawable(
                                            CenterCropBitmapDrawable(
                                                context.resources,
                                                tileBitmap,
                                                activeTransform
                                            )
                                        )
                                    }
                                } else {
                                    imageView.scaleType = ImageView.ScaleType.MATRIX
                                    val drawable = imageView.drawable ?: resource
                                    val dw = drawable.intrinsicWidth.takeIf { it > 0 } ?: return@post
                                    val dh = drawable.intrinsicHeight.takeIf { it > 0 } ?: return@post
                                    val vw = imageView.width.takeIf { it > 0 } ?: return@post
                                    val vh = imageView.height.takeIf { it > 0 } ?: return@post
                                    imageView.imageMatrix = buildWallpaperMatrix(
                                        srcWidth = dw.toFloat(),
                                        srcHeight = dh.toFloat(),
                                        dstWidth = vw.toFloat(),
                                        dstHeight = vh.toFloat(),
                                        transform = activeTransform
                                    )
                                }
                            }
                            return false
                        }
                    })
                    .into(imageView)
            },
            onRelease = { it.releaseComposeImage() }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(style.colors.scrim.copy(alpha = 0.25f))
        )
    }
}

@Composable
private fun BookInfoTopBar(
    state: BookInfoUiState,
    actions: BookInfoScreenActions,
) {
    val matrix = state.actionMatrix
    val cloudEntryLabel = stringResource(
        when (state.cloudEntryMode) {
            BookCloudEntryMode.CACHE_PACKAGE -> R.string.book_cloud_cache_package_mode
            BookCloudEntryMode.LIBRARY_CHAPTER -> R.string.book_cloud_library_chapter_mode
        }
    )
    val shareLabel = stringResource(R.string.share)
    val uploadLabel = stringResource(R.string.upload_to_remote)
    val autoTaskLabel = stringResource(R.string.auto_task_book_update)
    val loginLabel = stringResource(R.string.login)
    val toTopLabel = stringResource(R.string.to_top)
    val sourceVarLabel = stringResource(R.string.set_source_variable)
    val bookVarLabel = stringResource(R.string.set_book_variable)
    val copyBookUrlLabel = stringResource(R.string.copy_book_url)
    val copyTocUrlLabel = stringResource(R.string.copy_toc_url)
    val allowUpdateLabel = stringResource(R.string.allow_update)
    val splitLongLabel = stringResource(R.string.split_long_chapter)
    val deleteAlertLabel = stringResource(R.string.delete_alert)
    val clearCacheLabel = stringResource(R.string.clear_cache)
    val exportNotesLabel = stringResource(R.string.note_export)
    val logLabel = stringResource(R.string.log)

    val topActions = buildList {
        if (matrix.showCustomButton) {
            add(
                AppManagementAction(
                    text = stringResource(R.string.custom_button),
                    iconRes = R.drawable.ic_custom,
                    onClick = actions.onCustomButton
                )
            )
        }
        if (matrix.showEditMenu) {
            add(
                AppManagementAction(
                    text = stringResource(R.string.edit),
                    iconRes = R.drawable.ic_edit,
                    onClick = actions.onEditBookInfo
                )
            )
        }
        add(
            AppManagementAction(
                text = stringResource(R.string.refresh),
                iconRes = R.drawable.ic_refresh_black_24dp,
                onClick = actions.onRefresh
            )
        )
        add(
            AppManagementAction(
                text = stringResource(R.string.more_menu),
                iconRes = R.drawable.ic_more_vert,
                menuActions = {
                    buildList {
                        add(AppManagementMenuAction(cloudEntryLabel, onClick = actions.onCloudEntryMode))
                        add(AppManagementMenuAction(shareLabel, onClick = actions.onShare))
                        if (matrix.showUploadMenu) {
                            add(AppManagementMenuAction(uploadLabel, onClick = actions.onUpload))
                        }
                        if (matrix.showAutoTaskMenu) {
                            add(AppManagementMenuAction(autoTaskLabel, onClick = actions.onBookAutoTask))
                        }
                        if (matrix.showLoginMenu) {
                            add(AppManagementMenuAction(loginLabel, onClick = actions.onLogin))
                        }
                        add(AppManagementMenuAction(toTopLabel, onClick = actions.onToTop))
                        if (matrix.showSourceVariableMenu) {
                            add(AppManagementMenuAction(sourceVarLabel, onClick = actions.onSetSourceVariable))
                        }
                        if (matrix.showBookVariableMenu) {
                            add(AppManagementMenuAction(bookVarLabel, onClick = actions.onSetBookVariable))
                        }
                        add(AppManagementMenuAction(copyBookUrlLabel, onClick = actions.onCopyBookUrl))
                        add(AppManagementMenuAction(copyTocUrlLabel, onClick = actions.onCopyTocUrl))
                        if (matrix.showAllowUpdateMenu) {
                            add(
                                AppManagementMenuAction(
                                    text = allowUpdateLabel,
                                    checked = state.canUpdate,
                                    onClick = actions.onAllowUpdateToggle
                                )
                            )
                        }
                        if (matrix.showSplitLongChapterMenu) {
                            add(
                                AppManagementMenuAction(
                                    text = splitLongLabel,
                                    checked = state.splitLongChapter,
                                    onClick = actions.onSplitLongChapterToggle
                                )
                            )
                        }
                        add(
                            AppManagementMenuAction(
                                text = deleteAlertLabel,
                                checked = state.deleteAlert,
                                onClick = actions.onDeleteAlertToggle
                            )
                        )
                        add(AppManagementMenuAction(clearCacheLabel, onClick = actions.onClearCache))
                        add(AppManagementMenuAction(exportNotesLabel, onClick = actions.onExportNotes))
                        add(AppManagementMenuAction(logLabel, onClick = actions.onShowLog))
                    }
                }
            )
        )
    }

    AppComposeTopBar(
        title = stringResource(R.string.book_info),
        onBack = actions.onBack,
        actions = topActions,
        wallpaperVisible = false
    )
}

@Composable
private fun BookInfoDynamicComponent(
    type: BookInfoComponentType,
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    isLandscape: Boolean,
    catalogListState: LazyListState,
    actions: BookInfoScreenActions,
) {
    when (type) {
        BookInfoComponentType.HEADER -> BookInfoHeaderCard(state, style, actions)
        BookInfoComponentType.META -> BookInfoMetaCard(state, style, actions)
        BookInfoComponentType.DETAIL -> BookInfoDetailCard(state, style, actions)
        BookInfoComponentType.CATALOG -> BookInfoCatalogCard(state, style, isLandscape, catalogListState, actions)
        BookInfoComponentType.AI_IMAGES -> BookInfoAiImagesCard(state, style, actions)
        BookInfoComponentType.ACTIONS -> Unit
    }
}

@Composable
private fun bookCardColor(style: BookInfoComposeStyle, opaqueAlpha: Float = 0.92f): Color {
    val alpha = bookInfoComposeCardAlpha(
        glassEnabled = style.colors.glassEnabled,
        clearEnabled = style.colors.clearEnabled,
        opaqueAlpha = opaqueAlpha
    )
    return style.colors.surface.copy(alpha = alpha)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookInfoHeaderCard(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    actions: BookInfoScreenActions,
) {
    val hasOutline = style.colors.glassStroke != Color.Transparent
    val downloadingLabel = stringResource(R.string.downloading)
    val latestDisplay = BookInfoLayoutPolicy.formatLatestDisplay(
        latestChapterTitle = state.latestChapterTitle,
        isWebFile = state.isWebFile,
        downloadingLabel = downloadingLabel
    )
    LegadoMiuixCard(
        modifier = Modifier.fillMaxWidth(),
        color = bookCardColor(style),
        contentColor = style.colors.primaryText,
        cornerRadius = style.metrics.panelRadius,
        insidePadding = PaddingValues(14.dp),
        outline = hasOutline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            BookCoverImage(
                path = state.coverPath,
                name = state.name,
                author = state.author,
                sourceOrigin = state.sourceUrl,
                style = CoverImageView.CoverStyle.DETAIL,
                fillBounds = true,
                modifier = Modifier
                    .width(104.dp)
                    .height(140.dp)
                    .clip(RoundedCornerShape(style.metrics.panelRadius))
                    .combinedClickable(
                        onClick = actions.onChangeCover,
                        onLongClick = actions.onPreviewCover
                    )
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = state.name.ifBlank { stringResource(R.string.book_name) },
                    color = style.colors.primaryText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.combinedClickable(
                        onClick = actions.onNameClick,
                        onLongClick = actions.onNameLongClick
                    )
                )
                Text(
                    text = stringResource(R.string.author_show, state.author.ifBlank { stringResource(R.string.author) }),
                    color = style.colors.secondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.combinedClickable(
                        onClick = actions.onAuthorClick,
                        onLongClick = actions.onAuthorLongClick
                    )
                )
                IconMetaLine(
                    iconRes = R.drawable.ic_book_last,
                    text = stringResource(R.string.lasted_show, latestDisplay),
                    color = style.colors.secondaryText
                )
                if (state.readTimeText.isNotBlank()) {
                    IconMetaLine(
                        iconRes = R.drawable.ic_timer_black_24dp,
                        text = state.readTimeText,
                        color = style.colors.secondaryText
                    )
                }
                if (state.kinds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.kinds.forEach { kind ->
                            Text(
                                text = kind,
                                color = style.colors.accent,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .background(style.colors.accent.copy(alpha = 0.14f))
                                    .combinedClickable(
                                        onClick = { actions.onKindClick(kind) },
                                        onLongClick = { actions.onKindLongClick(kind) }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconMetaLine(iconRes: Int, text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BookInfoMetaCard(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    actions: BookInfoScreenActions,
) {
    val hasOutline = style.colors.glassStroke != Color.Transparent
    val matrix = state.actionMatrix
    val localLabel = stringResource(R.string.local_book)
    val originDisplay = BookInfoLayoutPolicy.formatOriginDisplay(
        originName = state.originName,
        isLocal = state.isLocal,
        localLabel = localLabel
    )
    LegadoMiuixCard(
        modifier = Modifier.fillMaxWidth(),
        color = bookCardColor(style),
        contentColor = style.colors.primaryText,
        cornerRadius = style.metrics.panelRadius,
        insidePadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        outline = hasOutline
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MetaActionRow(
                iconRes = R.drawable.ic_groups,
                label = state.groupText,
                actionText = stringResource(R.string.change_group),
                style = style,
                onAction = actions.onChangeGroup
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(style.colors.secondaryText.copy(alpha = 0.16f))
            )
            MetaActionRow(
                iconRes = R.drawable.ic_exchange,
                label = stringResource(R.string.origin_show, originDisplay),
                actionText = if (matrix.showChangeSource) {
                    stringResource(R.string.change_book_source_action)
                } else null,
                style = style,
                onLabelClick = if (matrix.canEditSource) actions.onEditSource else null,
                onAction = actions.onChangeSource
            )
            if (!state.hasCatalogComponent && !state.isWebFile) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(style.colors.secondaryText.copy(alpha = 0.16f))
                )
                MetaActionRow(
                    iconRes = R.drawable.ic_folder_open,
                    label = state.tocText,
                    actionText = stringResource(R.string.view_toc),
                    style = style,
                    onLabelClick = actions.onOpenToc,
                    onAction = actions.onOpenToc
                )
            }
        }
    }
}

@Composable
private fun MetaActionRow(
    iconRes: Int,
    label: String,
    actionText: String?,
    style: BookInfoComposeStyle,
    onLabelClick: (() -> Unit)? = null,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = style.colors.secondaryText,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            color = style.colors.secondaryText,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .then(if (onLabelClick != null) Modifier.clickable(onClick = onLabelClick) else Modifier)
        )
        if (!actionText.isNullOrBlank()) {
            Text(
                text = actionText,
                color = style.colors.actionText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(style.colors.accent)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun BookInfoDetailCard(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    actions: BookInfoScreenActions,
) {
    val hasOutline = style.colors.glassStroke != Color.Transparent
    var selectedTab by rememberSaveable(state.bookUrl) { mutableIntStateOf(0) }
    var introExpanded by rememberSaveable(state.bookUrl) { mutableStateOf(false) }
    var webIntroExpandPages by rememberSaveable(state.bookUrl) { mutableIntStateOf(1) }

    val routeState = remember(state.bookUrl, state.sourceUrl) {
        ComposeRouteUiState(bookUrl = state.bookUrl, sourceUrl = state.sourceUrl)
    }
    val routeActions = remember(actions) {
        ComposeRouteActions(
            onSetupWebIntro = actions.onSetupWebIntro,
            onRefreshEnabledChanged = actions.onRefreshEnabledChanged,
            onIntroButtonClick = actions.onIntroButtonClick,
            onIntroImageClick = actions.onIntroImageClick,
            onIntroImageLongClick = actions.onIntroImageLongClick,
        )
    }
    val showTabs = !state.hasCatalogComponent
    val activeTab = if (showTabs) selectedTab else 0
    LaunchedEffect(showTabs) {
        if (!showTabs && selectedTab != 0) {
            selectedTab = 0
        }
    }

    LegadoMiuixCard(
        modifier = Modifier.fillMaxWidth(),
        color = bookCardColor(style),
        contentColor = style.colors.primaryText,
        cornerRadius = style.metrics.panelRadius,
        insidePadding = PaddingValues(14.dp),
        outline = hasOutline
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showTabs) {
                AppRuleTabRow(
                    tabs = listOf(
                        stringResource(R.string.book_info_tab_intro),
                        stringResource(R.string.book_info_tab_toc),
                    ),
                    selectedIndex = activeTab,
                    onSelected = { selectedTab = it }
                )
            } else {
                Text(
                    text = stringResource(R.string.book_info_tab_intro),
                    color = style.colors.primaryText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (activeTab == 0) {
                val rawIntro = state.intro.trim()
                when {
                    rawIntro.isBlank() -> {
                        Text(
                            text = if (state.loading) stringResource(R.string.loading) else "—",
                            color = style.colors.secondaryText,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    rawIntro.startsWith("<useweb>", ignoreCase = true) ||
                        rawIntro.startsWith("<md>", ignoreCase = true) ||
                        BookInfoLayoutPolicy.shouldRenderAsHtmlIntro(rawIntro) -> {
                        val richIntro = if (
                            rawIntro.startsWith("<useweb>", ignoreCase = true) ||
                            rawIntro.startsWith("<usehtml>", ignoreCase = true) ||
                            rawIntro.startsWith("<md>", ignoreCase = true)
                        ) {
                            rawIntro
                        } else {
                            "<usehtml>$rawIntro</usehtml>"
                        }
                        BookInfoIntroContent(
                            rawIntro = richIntro,
                            state = routeState,
                            actions = routeActions,
                            style = style,
                            webIntroExpandPages = webIntroExpandPages
                        )
                        if (rawIntro.startsWith("<useweb>", ignoreCase = true)) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                Text(
                                    text = stringResource(R.string.expand),
                                    color = style.colors.accent,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable { webIntroExpandPages += 1 }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    else -> {
                        val needsCollapse = rawIntro.length > 220 || rawIntro.count { it == '\n' } > 6
                        val displayedIntro = if (!needsCollapse || introExpanded) {
                            rawIntro
                        } else {
                            rawIntro.take(220) + "…"
                        }
                        SelectionContainer {
                            Text(
                                text = displayedIntro,
                                color = style.colors.primaryText,
                                style = MaterialTheme.typography.labelMedium,
                                lineHeight = 20.sp
                            )
                        }
                        if (needsCollapse) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                Text(
                                    text = stringResource(
                                        if (introExpanded) R.string.collapse else R.string.expand
                                    ),
                                    color = style.colors.accent,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable { introExpanded = !introExpanded }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                val preview = remember(
                    state.chapters,
                    state.collapsedVolumeIndexes,
                    state.currentChapterIndex
                ) {
                    val baseChapters = BookInfoLayoutPolicy.filterCatalogChapters(
                        chapters = state.chapters,
                        query = "",
                        collapsedVolumeIndexes = state.collapsedVolumeIndexes
                    )
                    BookInfoLayoutPolicy.buildTocPreviewWindow(
                        chapters = baseChapters,
                        currentChapterIndex = state.currentChapterIndex
                    )
                }
                if (preview.isEmpty()) {
                    Text(
                        text = if (state.loading) stringResource(R.string.loading) else stringResource(R.string.chapter_list_empty),
                        color = style.colors.secondaryText,
                        style = MaterialTheme.typography.labelMedium
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        preview.forEach { row ->
                            CatalogRowItem(
                                row = row,
                                style = style,
                                onToggleVolume = actions.onToggleVolume,
                                onOpenChapter = actions.onOpenChapter
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.view_toc),
                        color = style.colors.accent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClick = actions.onOpenToc)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BookInfoCatalogCard(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    isLandscape: Boolean,
    listState: LazyListState,
    actions: BookInfoScreenActions,
) {
    val hasOutline = style.colors.glassStroke != Color.Transparent
    val palette = rememberAppManagementPalette()
    val filtered = remember(state.chapters, state.catalogQuery, state.collapsedVolumeIndexes) {
        state.filteredChapters
    }
    var lastScrolledBookUrl by remember { mutableStateOf("") }

    LaunchedEffect(state.bookUrl, filtered.size, state.currentChapterIndex) {
        if (state.catalogQuery.isBlank() &&
            state.currentChapterIndex >= 0 &&
            state.bookUrl.isNotBlank() &&
            lastScrolledBookUrl != state.bookUrl &&
            filtered.isNotEmpty()
        ) {
            val pos = filtered.indexOfFirst { !it.isVolume && it.index == state.currentChapterIndex }
            if (pos >= 0) {
                lastScrolledBookUrl = state.bookUrl
                listState.scrollToItem(pos)
            }
        }
    }

    val indicatorText = if (state.totalLogicalChapters <= 0) {
        stringResource(R.string.catalog_page_indicator_empty)
    } else {
        stringResource(R.string.catalog_page_indicator, filtered.size, state.totalLogicalChapters)
    }

    LegadoMiuixCard(
        modifier = Modifier.fillMaxWidth(),
        color = bookCardColor(style),
        contentColor = style.colors.primaryText,
        cornerRadius = style.metrics.panelRadius,
        insidePadding = PaddingValues(14.dp),
        outline = hasOutline
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.book_info_tab_toc),
                    color = style.colors.primaryText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = indicatorText,
                    color = style.colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(R.string.view_toc),
                    color = style.colors.accent,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = actions.onOpenToc)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            AppSearchField(
                query = state.catalogQuery,
                onQueryChange = actions.onCatalogQueryChange,
                hint = stringResource(R.string.search),
                palette = palette,
                containerColor = style.colors.surfaceVariant.copy(
                    alpha = bookInfoComposeCardAlpha(style.colors.glassEnabled, style.colors.clearEnabled, 0.85f)
                ),
                outline = hasOutline
            )

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.loading && state.chapters.isEmpty()) {
                        io.legado.app.ui.widget.compose.ListLoadingIndicator(accentColor = style.colors.accent)
                    } else {
                        Text(
                            text = stringResource(R.string.chapter_list_empty),
                            color = style.colors.secondaryText,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (isLandscape) 420.dp else 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filtered, key = { "${it.index}:${it.isVolume}" }) { row ->
                        CatalogRowItem(
                            row = row,
                            style = style,
                            onToggleVolume = actions.onToggleVolume,
                            onOpenChapter = actions.onOpenChapter
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogRowItem(
    row: BookInfoCatalogRowUi,
    style: BookInfoComposeStyle,
    onToggleVolume: (Int) -> Unit,
    onOpenChapter: (Int) -> Unit,
) {
    val bgModifier = if (row.isVolume) {
        Modifier
            .clip(MaterialTheme.shapes.small)
            .background(style.colors.surfaceVariant.copy(alpha = 0.55f))
    } else {
        Modifier.clip(MaterialTheme.shapes.small)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(bgModifier)
            .clickable {
                if (row.isVolume) onToggleVolume(row.index) else onOpenChapter(row.index)
            }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (row.isVolume) {
            Icon(
                painter = painterResource(
                    if (row.isCollapsed) R.drawable.ic_expand_more else R.drawable.ic_expand_less
                ),
                contentDescription = null,
                tint = style.colors.secondaryText,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = row.title,
            color = if (row.isCurrent) style.colors.accent else style.colors.primaryText,
            style = if (row.isCurrent) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
            fontWeight = if (row.isVolume || row.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (row.metaText.isNotBlank()) {
            Text(
                text = row.metaText,
                color = style.colors.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BookInfoAiImagesCard(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    actions: BookInfoScreenActions,
) {
    val hasOutline = style.colors.glassStroke != Color.Transparent
    LegadoMiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = actions.onOpenAiGallery),
        color = bookCardColor(style),
        contentColor = style.colors.primaryText,
        cornerRadius = style.metrics.panelRadius,
        insidePadding = PaddingValues(14.dp),
        outline = hasOutline
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.book_info_component_ai_images),
                    color = style.colors.primaryText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (state.aiImageCount > 0) {
                    Text(
                        text = state.aiImageCount.toString(),
                        color = style.colors.accent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (state.aiImagePaths.isEmpty()) {
                Text(
                    text = stringResource(R.string.book_info_component_ai_images_hint),
                    color = style.colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.aiImagePaths, key = { it }) { path ->
                        BookInfoPreviewImage(
                            path = path,
                            style = style,
                            modifier = Modifier
                                .width(72.dp)
                                .height(96.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = actions.onOpenAiGallery)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookInfoBottomActionBar(
    inBookshelf: Boolean,
    style: BookInfoComposeStyle,
    actions: BookInfoScreenActions,
    modifier: Modifier = Modifier,
) {
    val hasOutline = style.colors.glassStroke != Color.Transparent
    val secondaryBg = bookCardColor(style, opaqueAlpha = 0.94f)
    val accentBg = style.colors.accent.copy(
        alpha = bookInfoComposeCardAlpha(
            glassEnabled = style.colors.glassEnabled,
            clearEnabled = style.colors.clearEnabled,
            opaqueAlpha = 1f
        )
    )
    io.legado.app.ui.widget.compose.AppBottomActionBar(
        modifier = modifier, glassSignature = null, includeNavigationBarsPadding = false,
        showTopDivider = false, containerColor = Color.Transparent,
        horizontalPadding = 0.dp, verticalPadding = 0.dp,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BottomPillButton(
            text = stringResource(
                if (inBookshelf) R.string.remove_from_bookshelf else R.string.add_to_bookshelf
            ),
            bgColor = secondaryBg,
            textColor = style.colors.primaryText,
            cornerRadius = style.metrics.actionRadius,
            outline = hasOutline,
            onClick = actions.onShelfClick,
            modifier = Modifier.weight(1f)
        )
        BottomPillButton(
            text = stringResource(R.string.view_toc),
            bgColor = secondaryBg,
            textColor = style.colors.primaryText,
            cornerRadius = style.metrics.actionRadius,
            outline = hasOutline,
            onClick = actions.onOpenToc,
            modifier = Modifier.weight(1f)
        )
        BottomPillButton(
            text = stringResource(R.string.reading),
            bgColor = accentBg,
            textColor = style.colors.actionText,
            cornerRadius = style.metrics.actionRadius,
            outline = hasOutline,
            onClick = actions.onReadClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun BottomPillButton(
    text: String,
    bgColor: Color,
    textColor: Color,
    cornerRadius: androidx.compose.ui.unit.Dp,
    outline: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LegadoMiuixCard(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        color = bgColor,
        contentColor = textColor,
        cornerRadius = cornerRadius,
        insidePadding = PaddingValues(horizontal = 8.dp),
        outline = outline
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = textColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
