package io.legado.app.ui.book.toc

import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookIllustration
import io.legado.app.data.entities.Bookmark
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.isEpub
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isLocalTxt
import io.legado.app.help.book.simulatedTotalChapterNum
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.exoplayer.ExoPlayerHelper
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.illustration.IllustrationHelp
import io.legado.app.help.illustration.imageSrcsFromJson
import io.legado.app.model.ImageProvider
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.model.localBook.epubcore.facade.EpubChapterMetadata
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementMoreActionButton
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.appSettingPanelBackground
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.rememberHasUsableBgImage
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.utils.toastOnUi
import io.legado.app.ui.book.read.epub.EpubTocNavigationPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class TocPage {
    Chapters,
    Bookmarks,
    Illustrations
}

@Composable
fun TocComposeScreen(
    bookUrl: String,
    contentRefreshTick: Int,
    cacheRefreshTick: Int,
    viewModel: TocViewModel,
    onBack: () -> Unit,
    onBookLoaded: (Book) -> Unit,
    onOpenChapter: (Book, List<BookChapter>, BookChapter) -> Unit,
    onEditBookmark: (Bookmark, Int) -> Unit,
    onShowTocRule: (Book?) -> Unit,
    onUpdateToc: (Book) -> Unit,
    onExportBookmark: () -> Unit,
    onExportBookmarkMd: () -> Unit,
    onShowLog: () -> Unit
) {
    LegadoComposeTheme {
        val context = LocalContext.current
        val palette = rememberAppManagementPalette()
        // 章节/书签行与底部跳转条背后都是壁纸；有背景图且非墨水屏才接壁纸域玻璃，
        // 其余情况保持原有的行衬底与不透明浮块。
        val wallpaperVisible = rememberHasUsableBgImage() && !AppConfig.isEInkMode
        val glassSignature = rememberGlassConfigSignature()
        var selectedPage by remember { mutableStateOf(TocPage.Chapters) }
        var searchQuery by remember { mutableStateOf("") }
        var refreshTick by remember { mutableIntStateOf(0) }
        // 字数仅是显示开关(值已在解析时入库到 chapter.wordCount)，用 Compose 状态即时切换，
        // 避免像替换/翻转那样触发整页 DB 重查 + 全量标题重建。
        var countWords by remember { mutableStateOf(AppConfig.tocCountWords) }
        var bookLoaded by remember { mutableStateOf(false) }
        var chaptersLoaded by remember { mutableStateOf(false) }
        var bookmarksLoaded by remember { mutableStateOf(false) }
        var chapterList by remember { mutableStateOf<List<BookChapter>>(emptyList()) }
        var visibleChapters by remember { mutableStateOf<List<BookChapter>>(emptyList()) }
        var bookmarks by remember { mutableStateOf<List<Bookmark>>(emptyList()) }
        var illustrations by remember { mutableStateOf<List<BookIllustration>>(emptyList()) }
        var illustrationsLoaded by remember { mutableStateOf(false) }
        // 0 为列表模式，>0 为宫格列数
        var illustrationGridSpan by remember { mutableIntStateOf(0) }
        var titleContext by remember { mutableStateOf<TocTitleContext?>(null) }
        var chapterTitleMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
        var cacheFileNames by remember { mutableStateOf<Set<String>?>(null) }
        var chapterCacheMap by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
        var collapsedVolumeIndexes by remember { mutableStateOf<Set<Int>>(emptySet()) }
        val chapterListState = rememberLazyListState()
        val bookmarkListState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        // 卷标题吸顶后会盖住其下章节，定位当前章时上移一个标题高度，让当前章露在标题下方。
        val volumeHeaderOffsetPx = with(LocalDensity.current) { -42.dp.roundToPx() }
        val hasVolumes by remember { derivedStateOf { chapterList.any { it.isVolume } } }
        val exportText = stringResource(R.string.export)
        val exportMdText = stringResource(R.string.export_md)
        val logText = stringResource(R.string.log)
        val chapterActionLabels = TocChapterActionLabels(
            txtTocRule = stringResource(R.string.txt_toc_rule),
            splitLongChapter = stringResource(R.string.split_long_chapter),
            reverseToc = stringResource(R.string.reverse_toc),
            useReplace = stringResource(R.string.use_replace),
            loadWordCount = stringResource(R.string.load_word_count),
            log = logText
        )

        val book by produceState<Book?>(initialValue = null, bookUrl, refreshTick, contentRefreshTick) {
            bookLoaded = false
            value = withContext(Dispatchers.IO) {
                bookUrl.takeIf { it.isNotBlank() }?.let { appDb.bookDao.getBook(it) }
            }
            bookLoaded = true
        }

        LaunchedEffect(book) {
            book?.let(onBookLoaded)
        }

        LaunchedEffect(book, refreshTick, contentRefreshTick) {
            val currentBook = book
            titleContext = if (currentBook == null) {
                null
            } else {
                withContext(Dispatchers.IO) {
                    TocTitleContext(
                        replaceRules = ContentProcessor.get(
                            currentBook.name,
                            currentBook.origin
                        ).getTitleReplaceRules(),
                        useReplace = AppConfig.tocUiUseReplace && currentBook.getUseReplaceRule(),
                        replaceBook = currentBook.toReplaceBook()
                    )
                }
            }
        }

        LaunchedEffect(book, searchQuery, refreshTick, contentRefreshTick) {
            val currentBook = book ?: return@LaunchedEffect
            if (searchQuery.isNotBlank()) {
                delay(180)
            }
            chaptersLoaded = false
            val end = currentBook.simulatedTotalChapterNum() - 1
            val chapters = withContext(Dispatchers.IO) {
                if (searchQuery.isBlank()) {
                    appDb.bookChapterDao.getChapterList(currentBook.bookUrl, 0, end)
                } else {
                    appDb.bookChapterDao.search(currentBook.bookUrl, searchQuery, 0, end)
                }
            }
            val (collapsedIndexes, nextVisibleChapters, nextHasVolumes) = withContext(Dispatchers.Default) {
                val nextCollapsedIndexes = if (searchQuery.isBlank()) {
                    collapsedVolumeIndexesFor(
                        chapters = chapters,
                        durChapterIndex = currentBook.durChapterIndex
                    )
                } else {
                    collapsedVolumeIndexes
                }
                Triple(
                    nextCollapsedIndexes,
                    visibleChapters(chapters, searchQuery, nextCollapsedIndexes),
                    chapters.any { it.isVolume }
                )
            }
            if (searchQuery.isBlank()) {
                chapterList = chapters
                collapsedVolumeIndexes = collapsedIndexes
            }
            visibleChapters = nextVisibleChapters
            chaptersLoaded = true
            if (
                selectedPage == TocPage.Chapters &&
                nextVisibleChapters.isNotEmpty() &&
                !chapterListState.isScrollInProgress
            ) {
                if (searchQuery.isBlank()) {
                    val pos = visiblePositionOf(nextVisibleChapters, currentBook.durChapterIndex)
                    chapterListState.scrollToItem(
                        pos.coerceIn(0, nextVisibleChapters.lastIndex),
                        if (nextHasVolumes) volumeHeaderOffsetPx else 0
                    )
                } else {
                    chapterListState.scrollToItem(0)
                }
            }
        }

        LaunchedEffect(book, cacheRefreshTick) {
            val currentBook = book ?: return@LaunchedEffect
            cacheFileNames = null
            cacheFileNames = withContext(Dispatchers.IO) { BookHelp.getChapterFiles(currentBook) }
        }

        LaunchedEffect(book, visibleChapters, cacheFileNames, cacheRefreshTick) {
            val currentBook = book ?: return@LaunchedEffect
            val visibleSnapshot = visibleChapters
            val cacheSnapshot = cacheFileNames ?: return@LaunchedEffect
            if (visibleSnapshot.isEmpty()) {
                chapterCacheMap = emptyMap()
                return@LaunchedEffect
            }
            chapterCacheMap = withContext(Dispatchers.IO) {
                visibleSnapshot.associate { chapter ->
                    chapter.primaryStr() to isChapterCached(currentBook, chapter, cacheSnapshot)
                }
            }
        }

        LaunchedEffect(visibleChapters, titleContext) {
            val visibleSnapshot = visibleChapters
            val titleSnapshot = titleContext
            if (visibleSnapshot.isEmpty() || titleSnapshot == null) {
                chapterTitleMap = emptyMap()
                return@LaunchedEffect
            }
            chapterTitleMap = withContext(Dispatchers.Default) {
                visibleSnapshot.associate { chapter ->
                    chapter.primaryStr() to chapter.getDisplayTitle(
                        replaceRules = titleSnapshot.replaceRules,
                        useReplace = titleSnapshot.useReplace,
                        replaceBook = titleSnapshot.replaceBook
                    )
                }
            }
        }

        LaunchedEffect(book, searchQuery, selectedPage, refreshTick, contentRefreshTick) {
            val currentBook = book ?: return@LaunchedEffect
            if (selectedPage != TocPage.Bookmarks) return@LaunchedEffect
            if (searchQuery.isNotBlank()) {
                delay(180)
            }
            bookmarksLoaded = false
            val result = withContext(Dispatchers.IO) {
                if (searchQuery.isBlank()) {
                    appDb.bookmarkDao.getByBook(currentBook.name, currentBook.author)
                } else {
                    appDb.bookmarkDao.search(currentBook.name, currentBook.author, searchQuery)
                }
            }
            bookmarks = result
            bookmarksLoaded = true
            if (bookmarks.isNotEmpty()) {
                val pos = if (searchQuery.isBlank()) {
                    bookmarks.indexOfLast { it.chapterIndex < currentBook.durChapterIndex }
                        .coerceAtLeast(0)
                } else {
                    0
                }
                bookmarkListState.scrollToItem(pos.coerceIn(0, bookmarks.lastIndex))
            }
        }

        LaunchedEffect(bookUrl, selectedPage) {
            if (selectedPage != TocPage.Illustrations) return@LaunchedEffect
            illustrationsLoaded = false
            appDb.bookIllustrationDao.flowByBook(bookUrl).collect {
                illustrations = it
                illustrationsLoaded = true
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
        ) {
            TocTopBar(
                selectedPage = selectedPage,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onBack = onBack,
                onSelectPage = { selectedPage = it },
                glassSignature = if (wallpaperVisible) glassSignature else null,
                chapterActions = {
                    buildChapterActions(
                        book = book,
                        labels = chapterActionLabels,
                        onShowTocRule = { onShowTocRule(book) },
                        onReverseToc = {
                            viewModel.reverseToc {
                                refreshTick++
                                (context as? android.app.Activity)?.setResult(
                                    android.app.Activity.RESULT_OK,
                                    android.content.Intent()
                                        .putExtra("index", it.durChapterIndex)
                                        .putExtra("chapterPos", 0)
                                )
                                scope.launch {
                                    chapterListState.scrollToItem(
                                        visiblePositionOf(visibleChapters, it.durChapterIndex),
                                        if (hasVolumes) volumeHeaderOffsetPx else 0
                                    )
                                }
                            }
                        },
                        onToggleUseReplace = { refreshTick++ },
                        onToggleWordCount = { countWords = AppConfig.tocCountWords },
                        onToggleSplitLongChapter = { targetBook ->
                            targetBook.setSplitLongChapter(!targetBook.getSplitLongChapter())
                            onUpdateToc(targetBook)
                            refreshTick++
                        },
                        onShowLog = onShowLog
                    )
                },
                bookmarkActions = {
                    listOf(
                        AppManagementMenuAction(text = exportText, onClick = onExportBookmark),
                        AppManagementMenuAction(text = exportMdText, onClick = onExportBookmarkMd),
                        AppManagementMenuAction(text = logText, onClick = onShowLog)
                    )
                },
                illustrationActions = {
                    listOf(
                        AppManagementMenuAction(
                            text = stringResource(
                                if (illustrationGridSpan == 0) R.string.illustration_grid_mode
                                else R.string.illustration_list_mode
                            ),
                            onClick = {
                                illustrationGridSpan = if (illustrationGridSpan == 0) 2 else 0
                            }
                        )
                    )
                }
            )

            Box(modifier = Modifier.weight(1f)) {
                when (selectedPage) {
                    TocPage.Chapters -> {
                        when {
                            visibleChapters.isNotEmpty() -> {
                                TocChapterList(
                                    book = book,
                                    chapters = visibleChapters,
                                    chapterTitleMap = chapterTitleMap,
                                    collapsedVolumeIndexes = collapsedVolumeIndexes,
                                    chapterCacheMap = chapterCacheMap,
                                    countWords = countWords,
                                    hasVolumes = hasVolumes,
                                    glassSignature = glassSignature,
                                    listState = chapterListState,
                                    onToggleVolume = { chapter ->
                                        if (!chapter.isVolume || searchQuery.isNotBlank()) return@TocChapterList
                                        val nextCollapsedVolumeIndexes = if (chapter.index in collapsedVolumeIndexes) {
                                            collapsedVolumeIndexes - chapter.index
                                        } else {
                                            collapsedVolumeIndexes + chapter.index
                                        }
                                        collapsedVolumeIndexes = nextCollapsedVolumeIndexes
                                        scope.launch {
                                            visibleChapters = withContext(Dispatchers.Default) {
                                                visibleChapters(
                                                    chapterList,
                                                    searchQuery,
                                                    nextCollapsedVolumeIndexes
                                                )
                                            }
                                        }
                                    },
                                    onOpenChapter = { chapter ->
                                        book?.let { onOpenChapter(it, chapterList, chapter) }
                                    }
                                )
                            }
                            bookLoaded && book == null -> TocEmptyState(
                                text = stringResource(R.string.empty),
                                glassSignature = glassSignature
                            )
                            chaptersLoaded -> TocEmptyState(
                                text = stringResource(R.string.empty),
                                glassSignature = glassSignature
                            )
                            else -> Box(modifier = Modifier.fillMaxSize())
                        }
                    }

                    TocPage.Bookmarks -> {
                        when {
                            bookmarks.isNotEmpty() -> {
                                TocBookmarkList(
                                    bookmarks = bookmarks,
                                    listState = bookmarkListState,
                                    glassSignature = glassSignature,
                                    onClick = { bookmark ->
                                        (context as? android.app.Activity)?.run {
                                            setResult(
                                                android.app.Activity.RESULT_OK,
                                                android.content.Intent()
                                                    .putExtra("index", bookmark.chapterIndex)
                                                    .putExtra("chapterPos", bookmark.chapterPos)
                                            )
                                            finish()
                                        }
                                    },
                                    onLongClick = onEditBookmark
                                )
                            }
                            bookLoaded && book == null -> TocEmptyState(
                                text = stringResource(R.string.empty),
                                glassSignature = glassSignature
                            )
                            bookmarksLoaded -> TocEmptyState(
                                text = stringResource(R.string.empty),
                                glassSignature = glassSignature
                            )
                            else -> Box(modifier = Modifier.fillMaxSize())
                        }
                    }

                    TocPage.Illustrations -> {
                        when {
                            illustrations.isNotEmpty() -> {
                                TocIllustrationList(
                                    book = book,
                                    illustrations = illustrations,
                                    gridSpan = illustrationGridSpan,
                                    onClick = { record ->
                                        (context as? android.app.Activity)?.run {
                                            setResult(
                                                android.app.Activity.RESULT_OK,
                                                android.content.Intent()
                                                    .putExtra("index", record.chapterIndex)
                                                    .putExtra(
                                                        "chapterPos",
                                                        if (record.anchorType == BookIllustration.ANCHOR_CHAPTER_END)
                                                            Int.MAX_VALUE
                                                        else record.anchorPos
                                                    )
                                            )
                                            finish()
                                        }
                                    },
                                    onLongClick = { record ->
                                        val srcs = record.imageSrcsFromJson()
                                        (context as? android.app.Activity)?.run {
                                            val activity = this
                                            showComposeChoiceListDialog(
                                                title = record.chapterName.ifBlank {
                                                    getString(R.string.menu_illustration)
                                                },
                                                labels = listOf(
                                                    getString(R.string.illustration_save_to_album),
                                                    getString(R.string.illustration_save_all),
                                                    getString(R.string.illustration_delete)
                                                )
                                            ) { which ->
                                                when (which) {
                                                    0 -> scope.launch(Dispatchers.IO) {
                                                        val currentBook = book ?: return@launch
                                                        val src = srcs.firstOrNull() ?: return@launch
                                                        if (IllustrationHelp.saveToAlbum(activity, currentBook, src)) {
                                                            activity.toastOnUi(R.string.illustration_saved_to_album)
                                                        } else {
                                                            activity.toastOnUi(R.string.illustration_save_failed)
                                                        }
                                                    }
                                                    1 -> scope.launch(Dispatchers.IO) {
                                                        val currentBook = book ?: return@launch
                                                        var saved = 0
                                                        srcs.forEach { src ->
                                                            if (IllustrationHelp.saveToAlbum(activity, currentBook, src)) saved++
                                                        }
                                                        if (saved > 0) {
                                                            activity.toastOnUi(R.string.illustration_saved_to_album)
                                                        } else {
                                                            activity.toastOnUi(R.string.illustration_save_failed)
                                                        }
                                                    }
                                                    2 -> scope.launch(Dispatchers.IO) {
                                                        val currentBook = book ?: return@launch
                                                        appDb.bookIllustrationDao.delete(record)
                                                        IllustrationHelp.deleteImages(currentBook, srcs)
                                                        activity.toastOnUi(R.string.illustration_deleted)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                            bookLoaded && book == null -> TocEmptyState(
                                text = stringResource(R.string.empty),
                                glassSignature = glassSignature
                            )
                            illustrationsLoaded -> TocEmptyState(
                                text = stringResource(R.string.illustration_empty),
                                glassSignature = glassSignature
                            )
                            else -> Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }

            if (selectedPage == TocPage.Chapters) {
                TocBottomBar(
                    book = book,
                    glassSignature = if (wallpaperVisible) glassSignature else null,
                    onCurrentClick = {
                        book?.let {
                            scope.launch {
                                chapterListState.scrollToItem(
                                    visiblePositionOf(visibleChapters, it.durChapterIndex),
                                    if (hasVolumes) volumeHeaderOffsetPx else 0
                                )
                            }
                        }
                    },
                    onTopClick = {
                        scope.launch { chapterListState.scrollToItem(0) }
                    },
                    onBottomClick = {
                        scope.launch {
                            if (visibleChapters.isNotEmpty()) {
                                chapterListState.scrollToItem(visibleChapters.lastIndex)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TocEmptyState(text: String, glassSignature: String?) {
    val palette = rememberAppManagementPalette()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        TocGlassSurface(
            palette = palette,
            glassSignature = glassSignature,
            cornerRadiusPx = palette.settings.panelRadiusPx,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            insidePadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            contentAlignment = Alignment.CenterStart,
            contentModifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = text,
                color = palette.settings.secondaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = palette.settings.bodyFontFamily,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TocTopBar(
    selectedPage: TocPage,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onSelectPage: (TocPage) -> Unit,
    glassSignature: String?,
    chapterActions: @Composable () -> List<AppManagementMenuAction>,
    bookmarkActions: @Composable () -> List<AppManagementMenuAction>,
    illustrationActions: @Composable () -> List<AppManagementMenuAction>
) {
    val palette = rememberAppManagementPalette()
    val moreActions = when (selectedPage) {
        TocPage.Bookmarks -> bookmarkActions()
        TocPage.Illustrations -> illustrationActions()
        else -> chapterActions()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppManagementIconAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = stringResource(R.string.back),
                tint = palette.settings.primaryText,
                onClick = onBack
            )
            Text(
                text = stringResource(
                    when (selectedPage) {
                        TocPage.Bookmarks -> R.string.bookmark
                        TocPage.Illustrations -> R.string.menu_illustration
                        else -> R.string.chapter_list
                    }
                ),
                color = palette.settings.primaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = palette.settings.titleFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            )
            AppManagementMoreActionButton(
                actionsProvider = { moreActions },
                palette = palette,
                contentDescription = stringResource(R.string.more_menu)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (selectedPage != TocPage.Illustrations) {
            TocSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                glassSignature = glassSignature
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        TocTabs(
            selectedPage = selectedPage,
            onSelectPage = onSelectPage,
            glassSignature = glassSignature,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TocSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    glassSignature: String?
) {
    val palette = rememberAppManagementPalette()
    val shape = RoundedCornerShape(12.dp)
    val radiusPx = with(LocalDensity.current) { 12.dp.toPx() }
    val fieldContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = null,
                    tint = palette.settings.secondaryText,
                    modifier = Modifier.size(18.dp)
                )
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = palette.settings.primaryText,
                        fontSize = 14.sp,
                        fontFamily = palette.settings.bodyFontFamily
                    ),
                    cursorBrush = SolidColor(palette.settings.accent),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    decorationBox = { inner ->
                        if (query.isBlank()) {
                            Text(
                                text = stringResource(R.string.search),
                                color = palette.settings.secondaryText,
                                fontSize = 14.sp,
                                fontFamily = palette.settings.bodyFontFamily
                            )
                        }
                        inner()
                    }
                )
            }
        }
    }
    if (glassSignature != null) {
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = radiusPx,
            configSignature = glassSignature,
            modifier = Modifier.fillMaxWidth(),
            fallback = Modifier.clip(shape).background(Color(palette.settings.row)),
            // 页面内输入框：不置 true 的话 solid 档 / 无背景图时会被判为可用，画成底栏色不透明壳，
            // 把上面 row 色的 fallback 顶掉（requireWallpaperHost = false 只判采样域与设备）。
            requireWallpaperHost = true
        ) {
            fieldContent()
        }
    } else {
        Box(Modifier.fillMaxWidth().clip(shape).background(Color(palette.settings.row))) {
            fieldContent()
        }
    }
}

@Composable
private fun TocTabs(
    selectedPage: TocPage,
    onSelectPage: (TocPage) -> Unit,
    glassSignature: String?,
    modifier: Modifier = Modifier
) {
    val palette = rememberAppManagementPalette()
    val shape = RoundedCornerShape(12.dp)
    val radiusPx = with(LocalDensity.current) { 12.dp.toPx() }
    val tabsRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            TocTabButton(
                text = stringResource(R.string.chapter_list),
                selected = selectedPage == TocPage.Chapters,
                onClick = { onSelectPage(TocPage.Chapters) },
                modifier = Modifier.weight(1f)
            )
            TocTabButton(
                text = stringResource(R.string.bookmark),
                selected = selectedPage == TocPage.Bookmarks,
                onClick = { onSelectPage(TocPage.Bookmarks) },
                modifier = Modifier.weight(1f)
            )
            TocTabButton(
                text = stringResource(R.string.menu_illustration),
                selected = selectedPage == TocPage.Illustrations,
                onClick = { onSelectPage(TocPage.Illustrations) },
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (glassSignature != null) {
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = radiusPx,
            configSignature = glassSignature,
            modifier = modifier,
            fallback = Modifier.clip(shape).background(Color(palette.settings.row)),
            // 同上：页签条是页面内表面，solid 档 / 无背景图时必须回退到 row 色而不是底栏色壳。
            requireWallpaperHost = true
        ) {
            tabsRow()
        }
    } else {
        Box(modifier.clip(shape).background(Color(palette.settings.row))) {
            tabsRow()
        }
    }
}

@Composable
private fun TocTabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberAppManagementPalette()
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (selected) palette.settings.accent.copy(alpha = 0.16f) else Color.Transparent
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) palette.settings.accent else palette.settings.primaryText,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontFamily = palette.settings.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TocChapterList(
    book: Book?,
    chapters: List<BookChapter>,
    chapterTitleMap: Map<String, String>,
    collapsedVolumeIndexes: Set<Int>,
    chapterCacheMap: Map<String, Boolean>,
    countWords: Boolean,
    hasVolumes: Boolean,
    glassSignature: String?,
    listState: LazyListState,
    onToggleVolume: (BookChapter) -> Unit,
    onOpenChapter: (BookChapter) -> Unit
) {
    val palette = rememberAppManagementPalette()
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            // 卷仍作为 lazy item 发射，保持索引与 visibleChapters 一一对应，滚动定位逻辑无需改动。
            chapters.forEach { chapter ->
                val key = "${chapter.bookUrl}|${chapter.index}|${chapter.url}"
                if (chapter.isVolume) {
                    stickyHeader(key = key, contentType = "volume") {
                        val canOpenChapter = EpubTocNavigationPolicy.canOpenParent(
                            isEpub = book?.isEpub == true,
                            isVolume = chapter.isVolume,
                            chapterUrl = chapter.url
                        )
                        TocVolumeHeaderRow(
                            palette = palette,
                            title = chapterTitleMap[chapter.primaryStr()] ?: chapter.title,
                            collapsed = collapsedVolumeIndexes.contains(chapter.index),
                            onClick = if (canOpenChapter) {
                                { onOpenChapter(chapter) }
                            } else {
                                { onToggleVolume(chapter) }
                            },
                            onToggle = if (canOpenChapter) {
                                { onToggleVolume(chapter) }
                            } else {
                                null
                            }
                        )
                    }
                } else {
                    item(key = key, contentType = "chapter") {
                        TocChapterRow(
                            palette = palette,
                            book = book,
                            chapter = chapter,
                            title = chapterTitleMap[chapter.primaryStr()] ?: chapter.title,
                            cached = chapterCacheMap[chapter.primaryStr()] ?: true,
                            countWords = countWords,
                            indented = hasVolumes,
                            glassSignature = glassSignature,
                            onClick = { onOpenChapter(chapter) }
                        )
                    }
                }
            }
        }
        ComposeLazyListFastScroller(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun TocVolumeHeaderRow(
    palette: AppManagementPalette,
    title: String,
    collapsed: Boolean,
    onClick: () -> Unit,
    onToggle: (() -> Unit)?
) {
    val occludingBackground = remember(palette.settings.page, palette.settings.row) {
        if (palette.settings.page.alpha < 0.98f) {
            Color(palette.settings.row)
        } else {
            palette.settings.page.copy(alpha = 1f)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 吸顶标题必须不透明，否则下方章节会从标题后透出；先铺不透明 page 底再叠强调色薄染。
            .zIndex(1f)
            .background(occludingBackground)
            .background(palette.settings.accent.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .size(width = 3.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.settings.accent)
        )
        Text(
            text = title,
            color = palette.settings.primaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = palette.settings.titleFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onToggle == null) {
            Icon(
                painter = painterResource(
                    id = if (collapsed) R.drawable.ic_expand_more else R.drawable.ic_expand_less
                ),
                contentDescription = null,
                tint = palette.settings.secondaryText,
                modifier = Modifier.size(20.dp)
            )
        } else {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    painter = painterResource(
                        id = if (collapsed) R.drawable.ic_expand_more else R.drawable.ic_expand_less
                    ),
                    contentDescription = stringResource(if (collapsed) R.string.expand else R.string.collapse),
                    tint = palette.settings.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun TocChapterRow(
    palette: AppManagementPalette,
    book: Book?,
    chapter: BookChapter,
    title: String,
    cached: Boolean,
    countWords: Boolean,
    indented: Boolean,
    glassSignature: String?,
    onClick: () -> Unit
) {
    val isCurrent = book?.durChapterIndex == chapter.index
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    // 自定义背景图下章节行原本全透明，文字直接压图难分辨：背景图模式时先铺半透明行底
    // （row 已按界面不透明度调透明度），当前章/按压高亮再叠加其上。
    // 玻璃可用时这层行底交给壁纸域玻璃（与目录浮块同一管线），无背景图/墨水屏时仍是原行底。
    val context = LocalContext.current
    val hasBgImage = remember(context, palette.settings.themeSignature) {
        ThemeConfig.hasUsableBgImage(context)
    }
    val fallbackBackground = if (hasBgImage) Color(palette.settings.row) else Color.Transparent
    val rowBackground = when {
        isCurrent -> palette.settings.accent.copy(alpha = 0.14f)
        pressed -> Color(palette.settings.rowPressed)
        else -> Color.Transparent
    }
    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .background(rowBackground)
                .padding(
                    start = if (indented) 22.dp else 14.dp,
                    end = 12.dp,
                    top = 11.dp,
                    bottom = 11.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (chapter.isVip && !chapter.isPay) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_lock_outline),
                    contentDescription = null,
                    tint = palette.settings.secondaryText,
                    modifier = Modifier
                        .size(18.dp)
                        .padding(end = 4.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (isCurrent) palette.settings.accent else palette.settings.primaryText,
                    fontSize = 14.sp,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    fontFamily = palette.settings.bodyFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    chapter.tag?.takeIf { it.isNotBlank() },
                    chapter.wordCount?.takeIf { countWords && it.isNotBlank() }
                ).joinToString("  ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = palette.settings.secondaryText,
                        fontSize = 12.sp,
                        fontFamily = palette.settings.bodyFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            // 每章显示缓存状态：已缓存打勾、未缓存显示云朵
            Icon(
                painter = painterResource(
                    id = if (cached) R.drawable.ic_check else R.drawable.ic_outline_cloud_24
                ),
                contentDescription = null,
                tint = if (isCurrent) palette.settings.accent else palette.settings.secondaryText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
    if (glassSignature != null) {
        // 章节行无缝相连（无外边距），圆角取 0：每行各自采样同一张壁纸，
        // 视觉上等价于整片玻璃，同时保持原有行几何与吸顶卷标题不变。
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = 0f,
            configSignature = glassSignature,
            requireWallpaperHost = true,
            modifier = Modifier.fillMaxWidth(),
            fallback = Modifier.background(fallbackBackground)
        ) {
            rowContent()
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth().background(fallbackBackground)) {
            rowContent()
        }
    }
}

@Composable
private fun TocBookmarkList(
    bookmarks: List<Bookmark>,
    glassSignature: String?,
    listState: LazyListState,
    onClick: (Bookmark) -> Unit,
    onLongClick: (Bookmark, Int) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = AppLayoutTokens.pageContentPadding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.CardGap)
        ) {
            itemsIndexed(
                items = bookmarks,
                key = { _, bookmark -> bookmark.time }
            ) { index, bookmark ->
                TocBookmarkRow(
                    bookmark = bookmark,
                    glassSignature = glassSignature,
                    onClick = { onClick(bookmark) },
                    onLongClick = { onLongClick(bookmark, index) }
                )
            }
        }
        ComposeLazyListFastScroller(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun TocBookmarkRow(
    bookmark: Bookmark,
    glassSignature: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = rememberAppManagementPalette()
    AppManagementCard(
        palette = palette,
        insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        drawPanelImage = true,
        glassSurface = glassSignature != null,
        glassSignature = glassSignature,
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Text(
            text = bookmark.chapterName,
            color = palette.settings.primaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = palette.settings.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (bookmark.bookText.isNotBlank()) {
            Text(
                text = bookmark.bookText,
                color = palette.settings.primaryText,
                fontSize = 13.sp,
                fontFamily = palette.settings.bodyFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (bookmark.content.isNotBlank()) {
            Text(
                text = bookmark.content,
                color = palette.settings.secondaryText,
                fontSize = 12.sp,
                fontFamily = palette.settings.bodyFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun TocBottomBar(
    book: Book?,
    glassSignature: String?,
    onCurrentClick: () -> Unit,
    onTopClick: () -> Unit,
    onBottomClick: () -> Unit
) {
    val palette = rememberAppManagementPalette()
    val bottomScope = (LocalLegadoTokens.current ?: rememberResolvedThemeTokens()).bottomBar
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TocGlassSurface(
            palette = palette,
            glassSignature = glassSignature,
            cornerRadiusPx = bottomScope.panelRadiusPx,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            insidePadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
            contentModifier = Modifier.fillMaxWidth(),
            onClick = onCurrentClick
        ) {
            Text(
                text = book?.let { "${it.durChapterTitle}(${it.durChapterIndex + 1}/${it.simulatedTotalChapterNum()})" }
                    ?: stringResource(R.string.chapter_list),
                color = palette.settings.primaryText,
                fontSize = 12.sp,
                fontFamily = palette.settings.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
        }
        TocBottomIconButton(
            iconRes = R.drawable.ic_arrow_drop_up,
            contentDescription = stringResource(R.string.go_to_top),
            palette = palette,
            glassSignature = glassSignature,
            onClick = onTopClick
        )
        TocBottomIconButton(
            iconRes = R.drawable.ic_arrow_drop_down,
            contentDescription = stringResource(R.string.go_to_bottom),
            palette = palette,
            glassSignature = glassSignature,
            onClick = onBottomClick
        )
    }
}

@Composable
private fun TocBottomIconButton(
    iconRes: Int,
    contentDescription: String,
    palette: AppManagementPalette,
    glassSignature: String?,
    onClick: () -> Unit
) {
    val radiusDp = palette.miuix.actionRadius ?: 12.dp
    TocGlassSurface(
        palette = palette,
        glassSignature = glassSignature,
        cornerRadiusPx = with(LocalDensity.current) { radiusDp.toPx() },
        modifier = Modifier.padding(start = 8.dp),
        insidePadding = PaddingValues(9.dp),
        minSize = 42.dp,
        onClick = onClick
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = palette.settings.primaryText,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * 目录页里浮在壁纸上的圆角面（底部跳转条浮块 / 空状态卡）。
 *
 * [glassSignature] 非空时用壁纸域玻璃做底：静止态完全交给玻璃层，按压态只叠一层
 * 主题行色保留触摸反馈；[glassSignature] 为空（无背景图 / 墨水屏）或玻璃不可用时，
 * 回退到原来的不透明面板背景——两条路径的外观与改造前逐点一致。
 */
@Composable
private fun TocGlassSurface(
    palette: AppManagementPalette,
    glassSignature: String?,
    cornerRadiusPx: Float,
    modifier: Modifier = Modifier,
    insidePadding: PaddingValues,
    contentAlignment: Alignment = Alignment.Center,
    contentModifier: Modifier = Modifier,
    minSize: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(with(LocalDensity.current) { cornerRadiusPx.toDp() })
    val panelImage = remember(context, cornerRadiusPx, palette.settings.themeSignature) {
        UiCorner.panelImageDrawable(context, cornerRadiusPx)
    }
    val panelBackground = Modifier.appSettingPanelBackground(
        normalColor = if (pressed) palette.settings.rowPressed else palette.settings.row,
        panelImage = panelImage,
        borderColor = palette.settings.border,
        radiusPx = cornerRadiusPx
    )
    val chipContent: @Composable BoxScope.() -> Unit = {
        Box(
            modifier = contentModifier
                .then(if (minSize > 0.dp) Modifier.defaultMinSize(minSize, minSize) else Modifier)
                .clip(shape)
                .then(
                    if (glassSignature != null) {
                        Modifier.background(
                            if (pressed) Color(palette.settings.rowPressed) else Color.Transparent
                        )
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(insidePadding),
            contentAlignment = contentAlignment,
            content = content
        )
    }
    if (glassSignature != null) {
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = cornerRadiusPx,
            configSignature = glassSignature,
            // 空态卡等调用方可能传未按 wallpaperVisible 过滤的签名，这里再要一份
            // 壁纸可见性口径兜底；底栏 / 图标按钮调用处已 gate，判定结果一致。
            requireWallpaperHost = true,
            modifier = modifier,
            fallback = panelBackground
        ) {
            chipContent()
        }
    } else {
        Box(modifier = modifier.then(panelBackground)) {
            chipContent()
        }
    }
}

@Composable
private fun buildChapterActions(
    book: Book?,
    labels: TocChapterActionLabels,
    onShowTocRule: () -> Unit,
    onReverseToc: () -> Unit,
    onToggleUseReplace: () -> Unit,
    onToggleWordCount: () -> Unit,
    onToggleSplitLongChapter: (Book) -> Unit,
    onShowLog: () -> Unit
): List<AppManagementMenuAction> {
    val actions = arrayListOf<AppManagementMenuAction>()
    if (book?.isLocalTxt == true) {
        actions.add(AppManagementMenuAction(text = labels.txtTocRule, onClick = onShowTocRule))
        actions.add(
            AppManagementMenuAction(
                text = labels.splitLongChapter,
                checked = book.getSplitLongChapter(),
                onClick = { onToggleSplitLongChapter(book) }
            )
        )
    }
    actions.add(AppManagementMenuAction(text = labels.reverseToc, onClick = onReverseToc))
    actions.add(
        AppManagementMenuAction(
            text = labels.useReplace,
            checked = AppConfig.tocUiUseReplace,
            onClick = {
                AppConfig.tocUiUseReplace = !AppConfig.tocUiUseReplace
                onToggleUseReplace()
            }
        )
    )
    actions.add(
        AppManagementMenuAction(
            text = labels.loadWordCount,
            checked = AppConfig.tocCountWords,
            onClick = {
                AppConfig.tocCountWords = !AppConfig.tocCountWords
                onToggleWordCount()
            }
        )
    )
    actions.add(AppManagementMenuAction(text = labels.log, onClick = onShowLog))
    return actions
}

private data class TocChapterActionLabels(
    val txtTocRule: String,
    val splitLongChapter: String,
    val reverseToc: String,
    val useReplace: String,
    val loadWordCount: String,
    val log: String
)

private data class TocTitleContext(
    val replaceRules: List<io.legado.app.data.entities.ReplaceRule>,
    val useReplace: Boolean,
    val replaceBook: io.legado.app.data.entities.ReplaceBook?
)

private fun collapsedVolumeIndexesFor(
    chapters: List<BookChapter>,
    durChapterIndex: Int
): Set<Int> {
    var currentVolumeIndex: Int? = null
    val volumeIndexes = linkedSetOf<Int>()
    chapters.forEach { chapter ->
        if (!chapter.isVolume) return@forEach
        volumeIndexes.add(chapter.index)
        if (chapter.index <= durChapterIndex && chapter.index > (currentVolumeIndex ?: Int.MIN_VALUE)) {
            currentVolumeIndex = chapter.index
        }
    }
    currentVolumeIndex?.let(volumeIndexes::remove)
    return volumeIndexes
}

private fun visibleChapters(
    chapters: List<BookChapter>,
    searchKey: String,
    collapsedVolumeIndexes: Set<Int>
): List<BookChapter> {
    val tocChapters = chapters.filterNot(EpubChapterMetadata::isHiddenFromToc)
    if (searchKey.isNotBlank() || collapsedVolumeIndexes.isEmpty()) return tocChapters
    val visible = arrayListOf<BookChapter>()
    var hideUntilNextVolume = false
    tocChapters.forEach { chapter ->
        if (chapter.isVolume) {
            visible.add(chapter)
            hideUntilNextVolume = collapsedVolumeIndexes.contains(chapter.index)
        } else if (!hideUntilNextVolume) {
            visible.add(chapter)
        }
    }
    return visible
}

private fun visiblePositionOf(chapters: List<BookChapter>, chapterIndex: Int): Int {
    val exact = chapters.indexOfFirst { it.index == chapterIndex }
    if (exact >= 0) return exact
    return chapters.indexOfLast { it.index < chapterIndex }.coerceAtLeast(0)
}

private fun isChapterCached(
    book: Book?,
    chapter: BookChapter,
    cacheFileNames: Set<String>
): Boolean {
    if (book == null) return false
    return book.isLocal ||
            chapter.isVolume ||
            if (book.isAudio) {
                ExoPlayerHelper.isMediaCached(chapter.resourceUrl)
            } else {
                BookHelp.getChapterCacheFileNames(book, chapter).any(cacheFileNames::contains)
            }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TocIllustrationList(
    book: Book?,
    illustrations: List<BookIllustration>,
    gridSpan: Int,
    onClick: (BookIllustration) -> Unit,
    onLongClick: (BookIllustration) -> Unit
) {
    if (gridSpan > 0) {
        LazyVerticalGrid(
            state = rememberLazyGridState(),
            columns = GridCells.Fixed(gridSpan),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(illustrations, key = { it.id }) { record ->
                TocIllustrationImage(
                    book = book,
                    record = record,
                    onClick = { onClick(record) },
                    onLongClick = { onLongClick(record) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                )
            }
        }
    } else {
        val palette = rememberAppManagementPalette()
        val context = LocalContext.current
        val hasBgImage = remember(context, palette.settings.themeSignature) {
            ThemeConfig.hasUsableBgImage(context)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            itemsIndexed(
                items = illustrations,
                key = { _, record -> record.id }
            ) { _, record ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (hasBgImage) Color(palette.settings.row) else Color.Transparent)
                        .combinedClickable(
                            onClick = { onClick(record) },
                            onLongClick = { onLongClick(record) }
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TocIllustrationImage(
                        book = book,
                        record = record,
                        onClick = null,
                        onLongClick = null,
                        modifier = Modifier.size(56.dp)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp)
                    ) {
                        Text(
                            text = record.chapterName.ifBlank {
                                stringResource(R.string.menu_illustration)
                            },
                            color = palette.settings.primaryText,
                            fontSize = 15.sp,
                            fontFamily = palette.settings.bodyFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (record.note.isNotBlank()) {
                            Text(
                                text = record.note,
                                color = palette.settings.secondaryText,
                                fontSize = 12.sp,
                                fontFamily = palette.settings.bodyFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TocIllustrationImage(
    book: Book?,
    record: BookIllustration,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = rememberAppManagementPalette()
    val context = LocalContext.current
    var bitmap by remember(record.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(book?.bookUrl, record.id, record.imageSrcs) {
        bitmap = withContext(Dispatchers.IO) {
            val currentBook = book ?: return@withContext null
            val src = record.imageSrcsFromJson().firstOrNull()
                ?: return@withContext null
            try {
                if (src.startsWith(IllustrationHelp.SRC_PREFIX)) {
                    val file = IllustrationHelp.getImageFile(currentBook, src)
                    ImageLoader.loadBitmap(context, file.absolutePath).submit().get()
                } else {
                    ImageLoader.loadBitmap(context, src).submit().get()
                }
            } catch (e: Exception) {
                ImageProvider.loadingBitmap
            }
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(palette.settings.row))
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = { onClick?.invoke() },
                        onLongClick = { onLongClick?.invoke() }
                    )
                } else {
                    Modifier
                }
            )
    ) {
        bitmap?.asImageBitmap()?.let { image ->
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
