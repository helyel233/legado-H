package io.legado.app.ui.book.info

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.BookType
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.AppWebDav
import io.legado.app.help.CoverDisplayResolver
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.book.BookCloudEntryMode
import io.legado.app.help.book.BookCloudEntryModeStore
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.getRemoteUrl
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.isImage
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isLocalTxt
import io.legado.app.help.book.isVideo
import io.legado.app.help.book.isWebFile
import io.legado.app.help.book.removeType
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookInfoComponentConfig
import io.legado.app.help.config.BookInfoComponentType
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.exoplayer.ExoPlayerHelper
import io.legado.app.help.export.BookmarkMarkdownExporter
import io.legado.app.lib.dialogs.AndroidAlertBuilder
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.SourceCallBack
import io.legado.app.model.localBook.epubcore.facade.EpubChapterMetadata
import io.legado.app.model.remote.RemoteBookWebDav
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.autoTask.showBookAutoTaskDialog
import io.legado.app.ui.book.audio.AudioPlayActivity
import io.legado.app.ui.book.cache.CacheBookItem
import io.legado.app.ui.book.cache.CacheManageViewModel
import io.legado.app.ui.book.cache.CacheSyncStrategy
import io.legado.app.ui.book.cache.hasRemoteCache
import io.legado.app.ui.book.changecover.ChangeCoverDialog
import io.legado.app.ui.book.changesource.ChangeBookSourceDialog
import io.legado.app.ui.book.group.GroupSelectDialog
import io.legado.app.ui.book.info.edit.BookInfoEditActivity
import io.legado.app.ui.book.manga.ReadMangaActivity
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.read.ReadBookActivity.Companion.RESULT_DELETED
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.toc.TocActivityResult
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.glass.BackdropCropGravity
import io.legado.app.ui.glass.ContentBackdropHost
import io.legado.app.ui.glass.captureRawViewBackdrop
import io.legado.app.ui.glass.captureViewBackdrop
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.main.ai.AiImageGalleryActivity
import io.legado.app.ui.video.VideoPlayerActivity
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.ui.widget.dialog.VariableDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.ConvertUtils
import io.legado.app.utils.FileDoc
import io.legado.app.utils.GSON
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.dpToPx
import io.legado.app.utils.longToastOnUi
import io.legado.app.utils.observeEvent
import io.legado.app.utils.openFileUri
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.Default
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import io.legado.app.utils.DateFormatPool
import java.util.Date
import java.util.Locale

class BookInfoActivity :
    VMBaseActivity<ViewBinding, BookInfoViewModel>(
        fullScreen = true,
        imageBg = false,
        showOpenMenuIcon = false
    ),
    GroupSelectDialog.CallBack,
    ChangeBookSourceDialog.CallBack,
    ChangeCoverDialog.CallBack,
    VariableDialog.Callback,
    ContentBackdropHost {

    private lateinit var composeView: ComposeView
    private lateinit var refreshLayout: SwipeRefreshLayout
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        refreshLayout = SwipeRefreshLayout(this).apply {
            setColorSchemeColors(accentColor)
            addView(
                composeView,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        object : ViewBinding {
            override fun getRoot(): View = refreshLayout
        }
    }

    /** 本页背景是满屏书籍封面而非壁纸：弹窗走内容域毛玻璃或主题实底。 */
    override val showsWallpaperBehindContent: Boolean get() = false

    override fun captureContentBackdrop(gravity: BackdropCropGravity, targetWidth: Int, targetHeight: Int, blurRadius: Int): Bitmap? =
        captureViewBackdrop(composeView, gravity, targetWidth, targetHeight, blurRadius)

    override fun captureRawContentBackdrop(gravity: BackdropCropGravity, targetWidth: Int, targetHeight: Int): Bitmap? =
        captureRawViewBackdrop(composeView, gravity, targetWidth, targetHeight)

    override fun contentGlassTintBaseColor(): Int = bottomBackground

    override val viewModel by viewModels<BookInfoViewModel>()
    private val cacheManageViewModel by viewModels<CacheManageViewModel>()

    private val waitDialog by lazy { WaitDialog(this) }
    private val book get() = viewModel.getBook(false)

    private var chapterChanged = false
    private var pendingTocJump = false
    private var uiState by mutableStateOf(
        BookInfoUiState(
            loading = true,
            components = BookInfoComponentConfig.load()
        )
    )
    private var readTimeText = ""
    private var groupText = ""
    private var kindsList: List<String> = emptyList()
    private var kindsBookUrl: String? = null
    private var aiImageCount = 0
    private var aiImagePaths: List<String> = emptyList()
    private var lastStableIntroBookUrl: String? = null
    private var lastStableIntro = ""
    private var catalogQuery = ""
    private val collapsedCatalogVolumeIndexes = linkedSetOf<Int>()
    private val catalogCacheFileNames = hashSetOf<String>()
    private var catalogCacheBookUrl: String? = null
    private var catalogRows: List<BookInfoCatalogRowUi> = emptyList()
    private var catalogRowsJob: Job? = null
    private val galleryLoader by lazy { BookInfoGalleryLoader(lifecycleScope) }
    private var readTimeJob: Job? = null
    private var kindsJob: Job? = null

    private val tocActivityResult = registerForActivityResult(TocActivityResult()) {
        it?.let { result ->
            lifecycleScope.launch {
                val targetBook = viewModel.getBook(false) ?: return@launch
                withContext(IO) {
                    targetBook.durChapterIndex = result[0] as Int
                    targetBook.durChapterPos = result[1] as Int
                    chapterChanged = result[2] as Boolean
                    targetBook.durVolumeIndex = result[3] as Int
                    targetBook.chapterInVolumeIndex = result[4] as Int
                    appDb.bookDao.update(targetBook)
                }
                startReadActivity(targetBook)
            }
        } ?: run {
            if (!viewModel.inBookshelf) {
                viewModel.delBook()
            }
        }
    }

    private val localBookTreeSelect = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { treeUri ->
            AppConfig.defaultBookTreeUri = treeUri.toString()
        }
    }

    private val exportNotesResult = registerForActivityResult(HandleFileContract()) {}

    private val readBookResult = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.upBook(intent)
        when (it.resultCode) {
            RESULT_OK -> {
                viewModel.inBookshelf = true
                updateUiState()
            }

            RESULT_DELETED -> {
                setResult(RESULT_OK)
                finish()
            }
        }
    }

    private val infoEditResult = registerForActivityResult(
        StartActivityContract(BookInfoEditActivity::class.java)
    ) {
        if (it.resultCode == RESULT_OK) {
            viewModel.upEditBook()
            updateUiState()
        }
    }

    private val editSourceResult = registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
        if (it.resultCode == RESULT_CANCELED) return@registerForActivityResult
        book?.let { currentBook ->
            lifecycleScope.launch {
                viewModel.bookSource = withContext(IO) { appDb.bookSourceDao.getBookSource(currentBook.origin) }
                    ?.also { source -> viewModel.hasCustomBtn = source.customButton }
                viewModel.refreshBook(currentBook)
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        refreshLayout.setOnRefreshListener {
            refreshBook()
        }
        uiState = buildInitialUiStateFromIntent()
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                val actions = remember { buildScreenActions() }
                BookInfoScreen(
                    state = uiState,
                    actions = actions
                )
            }
        }
        viewModel.bookData.observe(this) { currentBook ->
            showBook(currentBook)
        }
        viewModel.chapterListData.observe(this) { chapters ->
            viewModel.getBook(false)?.let { currentBook ->
                rebuildCatalogRows(currentBook, chapters.orEmpty())
            }
            updateUiState()
            maybeOpenPendingTocJump()
        }
        viewModel.tocLoadStateData.observe(this) {
            updateUiState()
            maybeOpenPendingTocJump()
        }
        viewModel.waitDialogData.observe(this) {
            upWaitDialogStatus(it)
        }
        viewModel.initData(intent)
    }

    override fun onResume() {
        super.onResume()
        val components = BookInfoComponentConfig.load()
        val hasCatalog = BookInfoComponentType.CATALOG in BookInfoLayoutPolicy.visibleComponents(components)
        uiState = uiState.copy(
            components = components,
            catalogQuery = if (hasCatalog) uiState.catalogQuery else ""
        )
        viewModel.getBook(false)?.let {
            updateAiImages(it, forceRefresh = true)
            refreshCatalogCacheState(it, force = true)
        }
    }

    override fun onStop() {
        // 离开页面后不再兑现「查看目录」的等待跳转，避免返回详情页时弹跳
        pendingTocJump = false
        super.onStop()
    }

    override fun observeLiveBus() {
        viewModel.actionLive.observe(this) {
            when (it) {
                "selectBooksDir" -> localBookTreeSelect.launch {
                    title = getString(R.string.select_book_folder)
                }
            }
        }
        observeEvent<Boolean>(EventBus.REFRESH_BOOK_INFO) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                refreshBook()
            }
        }
        observeEvent<Boolean>(EventBus.REFRESH_BOOK_TOC) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                refreshToc()
            }
        }
    }

    private fun buildScreenActions(): BookInfoScreenActions {
        return BookInfoScreenActions(
            onBack = ::finish,
            onRefresh = ::refreshBook,
            onShare = ::shareBook,
            onEditBookInfo = {
                viewModel.getBook()?.let { targetBook ->
                    infoEditResult.launch {
                        putExtra("bookUrl", targetBook.bookUrl)
                    }
                }
            },
            onCustomButton = ::callSourceCustomButton,
            onCloudEntryMode = ::showBookCloudEntryModeSelector,
            onUpload = ::confirmUploadBook,
            onBookAutoTask = {
                viewModel.getBook(false)?.let { targetBook ->
                    showBookAutoTaskDialog(targetBook) {
                        updateUiState()
                    }
                }
            },
            onLogin = ::openSourceLogin,
            onToTop = { viewModel.topBook() },
            onSetSourceVariable = ::setSourceVariable,
            onSetBookVariable = ::setBookVariable,
            onCopyBookUrl = ::copyBookUrl,
            onCopyTocUrl = ::copyTocUrl,
            onAllowUpdateToggle = ::toggleAllowUpdate,
            onSplitLongChapterToggle = ::toggleSplitLongChapter,
            onDeleteAlertToggle = ::toggleDeleteAlert,
            onClearCache = ::clearBookCache,
            onExportNotes = ::exportNotes,
            onShowLog = { showDialogFragment<AppLogDialog>() },
            onChangeCover = {
                viewModel.getBook()?.let { targetBook ->
                    showDialogFragment(ChangeCoverDialog(targetBook.name, targetBook.author))
                }
            },
            onPreviewCover = {
                viewModel.getBook()?.getDisplayCover()?.let { path ->
                    showDialogFragment(PhotoDialog(path, isBook = true))
                }
            },
            onNameClick = { handleBookNameClick(longClick = false) },
            onNameLongClick = { handleBookNameClick(longClick = true) },
            onAuthorClick = { handleAuthorClick(longClick = false) },
            onAuthorLongClick = { handleAuthorClick(longClick = true) },
            onKindClick = { kind -> handleKindClick(kind, longClick = false) },
            onKindLongClick = { kind -> handleKindClick(kind, longClick = true) },
            onChangeGroup = {
                viewModel.getBook()?.let { targetBook ->
                    showDialogFragment(GroupSelectDialog(targetBook.group))
                }
            },
            onEditSource = {
                viewModel.getBook()?.let { targetBook ->
                    if (targetBook.isLocal) return@let
                    lifecycleScope.launch {
                        if (!withContext(IO) { appDb.bookSourceDao.has(targetBook.origin) }) {
                            toastOnUi(R.string.error_no_source)
                        } else {
                            editSourceResult.launch { putExtra("sourceUrl", targetBook.origin) }
                        }
                    }
                }
            },
            onChangeSource = {
                viewModel.getBook()?.let { targetBook ->
                    showDialogFragment(ChangeBookSourceDialog(targetBook.name, targetBook.author))
                }
            },
            onOpenToc = ::openChapterListSafely,
            onOpenChapter = { chapterIndex ->
                viewModel.chapterListData.value
                    ?.firstOrNull { it.index == chapterIndex }
                    ?.takeIf { !it.isVolume }
                    ?.let(::openChapterDirect)
            },
            onToggleVolume = ::toggleCatalogVolume,
            onCatalogQueryChange = { nextQuery ->
                catalogQuery = nextQuery
                uiState = uiState.copy(catalogQuery = nextQuery)
            },
            onOpenAiGallery = ::openBookAiImageGallery,
            onShelfClick = ::handleShelfClick,
            onReadClick = ::handleReadClick,
            onSetupWebIntro = { webView ->
                BookInfoUseWebHost.bindSource(webView, viewModel.bookSource)
            },
            onIntroButtonClick = { name, click ->
                viewModel.onButtonClick(this@BookInfoActivity, "info button $name", click)
            },
            onIntroImageClick = { click ->
                viewModel.onButtonClick(this@BookInfoActivity, "info image", click)
            },
            onIntroImageLongClick = { source ->
                showDialogFragment(PhotoDialog(source, viewModel.bookSource?.bookSourceUrl))
            },
            onRefreshEnabledChanged = { enabled ->
                if (::refreshLayout.isInitialized) {
                    refreshLayout.isEnabled = enabled
                }
            }
        )
    }

    private fun shareBook() {
        viewModel.getBook()?.let { targetBook ->
            val bookJson = GSON.toJson(targetBook)
            val shareStr = "${targetBook.bookUrl}#$bookJson"
            SourceCallBack.callBackBtn(
                this,
                SourceCallBack.CLICK_SHARE_BOOK,
                viewModel.bookSource,
                targetBook,
                null,
                result = shareStr
            ) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(Intent.EXTRA_TEXT, shareStr)
                    type = "text/plain"
                }
                startActivity(Intent.createChooser(shareIntent, targetBook.name))
            }
        }
    }

    private fun confirmUploadBook() {
        val targetBook = viewModel.getBook() ?: return
        targetBook.getRemoteUrl()?.let {
            showComposeConfirmDialog(
                title = getString(R.string.draw),
                message = getString(R.string.sure_upload),
                onPositive = { upLoadBook(targetBook) }
            )
        } ?: upLoadBook(targetBook)
    }

    private fun openSourceLogin() {
        viewModel.bookSource
            ?.takeIf { !it.loginUrl.isNullOrBlank() }
            ?.let { source ->
                startActivity<SourceLoginActivity> {
                    putExtra("type", "bookSource")
                    putExtra("key", source.bookSourceUrl)
                    putExtra("bookUrl", book?.bookUrl)
                }
            }
    }

    private fun copyBookUrl() {
        viewModel.getBook()?.let { targetBook ->
            SourceCallBack.callBackBtn(
                this,
                SourceCallBack.CLICK_COPY_BOOK_URL,
                viewModel.bookSource,
                targetBook,
                null,
                result = targetBook.bookUrl
            ) {
                sendToClip(targetBook.bookUrl)
            }
        }
    }

    private fun copyTocUrl() {
        viewModel.getBook()?.let { targetBook ->
            SourceCallBack.callBackBtn(
                this,
                SourceCallBack.CLICK_COPY_TOC_URL,
                viewModel.bookSource,
                targetBook,
                null,
                result = targetBook.tocUrl
            ) {
                sendToClip(targetBook.tocUrl)
            }
        }
    }

    private fun toggleAllowUpdate() {
        viewModel.getBook()?.let { targetBook ->
            targetBook.canUpdate = !targetBook.canUpdate
            if (!targetBook.canUpdate) {
                targetBook.removeType(BookType.updateError)
            }
            if (viewModel.inBookshelf) {
                viewModel.saveBook(targetBook) {
                    updateUiState()
                }
            } else {
                updateUiState()
            }
        }
    }

    private fun toggleSplitLongChapter() {
        val targetBook = viewModel.getBook() ?: return
        val next = !targetBook.getSplitLongChapter()
        targetBook.setSplitLongChapter(next)
        if (!next) {
            longToastOnUi(R.string.need_more_time_load_content)
        }
        uiState = uiState.copy(loading = true, splitLongChapter = next)
        viewModel.loadBookInfo(targetBook, false)
    }

    private fun toggleDeleteAlert() {
        val next = !LocalConfig.bookInfoDeleteAlert
        LocalConfig.bookInfoDeleteAlert = next
        uiState = uiState.copy(deleteAlert = next)
    }

    private fun clearBookCache() {
        viewModel.getBook()?.let { targetBook ->
            SourceCallBack.callBackBtn(
                this,
                SourceCallBack.CLICK_CLEAR_CACHE,
                viewModel.bookSource,
                targetBook,
                null
            ) {
                viewModel.clearCache(targetBook) {
                    refreshCatalogCacheState(targetBook, force = true)
                }
            }
        }
    }

    private fun handleBookNameClick(longClick: Boolean) {
        viewModel.getBook(false)?.let { targetBook ->
            val event = if (longClick) SourceCallBack.LONG_CLICK_BOOK_NAME else SourceCallBack.CLICK_BOOK_NAME
            SourceCallBack.callBackBtn(
                this,
                event,
                viewModel.bookSource,
                targetBook,
                null,
                result = targetBook.name
            ) {
                SearchActivity.start(this, targetBook.name)
            }
        }
    }

    private fun handleAuthorClick(longClick: Boolean) {
        viewModel.getBook(false)?.let { targetBook ->
            val event = if (longClick) SourceCallBack.LONG_CLICK_AUTHOR else SourceCallBack.CLICK_AUTHOR
            SourceCallBack.callBackBtn(
                this,
                event,
                viewModel.bookSource,
                targetBook,
                null,
                result = targetBook.author
            ) {
                SearchActivity.start(this, targetBook.author)
            }
        }
    }

    private fun handleKindClick(kind: String, longClick: Boolean) {
        val targetBook = viewModel.getBook(false) ?: return
        val source = viewModel.bookSource ?: return
        val event = if (longClick) SourceCallBack.LONG_CLICK_BOOK_LABEL else SourceCallBack.CLICK_BOOK_LABEL
        SourceCallBack.callBackBtn(
            this,
            event,
            source,
            targetBook,
            null,
            result = kind
        ) {
            if (!longClick) {
                SearchActivity.start(this, source, kind)
            }
        }
    }

    private fun handleShelfClick() {
        viewModel.getBook()?.let { targetBook ->
            if (viewModel.inBookshelf) {
                deleteBook()
            } else if (targetBook.isWebFile) {
                showWebFileDownloadAlert()
            } else {
                viewModel.addToBookshelf {
                    updateUiState()
                }
            }
        }
    }

    private fun handleReadClick() {
        viewModel.getBook()?.let { targetBook ->
            if (targetBook.isWebFile) {
                showWebFileDownloadAlert {
                    readBook(it)
                }
            } else {
                readBook(targetBook)
            }
        }
    }

    private fun showBook(targetBook: Book) {
        if (catalogCacheBookUrl != targetBook.bookUrl) {
            catalogQuery = ""
            collapsedCatalogVolumeIndexes.clear()
            catalogRows = emptyList()
            catalogRowsJob?.cancel()
        }
        refreshCatalogCacheState(targetBook)
        rebuildCatalogRows(targetBook, viewModel.chapterListData.value.orEmpty())
        updateUiState()
        updateReadTime(targetBook)
        updateGroup(targetBook)
        updateKinds(targetBook)
        updateAiImages(targetBook)
    }

    private fun updateUiState() {
        val safeBook = viewModel.getBook(false)
        if (safeBook == null) {
            if (::refreshLayout.isInitialized) {
                refreshLayout.isRefreshing = false
            }
            uiState = if (uiState.name.isBlank() && uiState.bookUrl.isBlank()) {
                buildInitialUiStateFromIntent()
            } else {
                uiState.copy(loading = true)
            }
            return
        }
        val chapterList = viewModel.chapterListData.value.orEmpty()
        val tocPhase = viewModel.tocLoadPhase(safeBook.bookUrl)
        val tocText = when {
            safeBook.isWebFile -> getString(R.string.toc_s, getString(R.string.downloading))
            chapterList.isEmpty() -> getString(R.string.toc_s, getString(tocPhase.emptyMessageRes))
            else -> getString(R.string.toc_s, safeBook.durChapterTitle)
        }
        val displayedKinds = if (kindsBookUrl == safeBook.bookUrl && kindsList.isNotEmpty()) {
            kindsList
        } else {
            safeBook.getKindList()
        }
        val intro = resolveStableIntro(safeBook)
        val coverPath = resolveStableCoverPath(CoverDisplayResolver.resolve(safeBook).path)
        uiState = BookInfoUiState(
            bookUrl = safeBook.bookUrl,
            sourceUrl = safeBook.origin,
            name = safeBook.name,
            author = safeBook.getRealAuthor(),
            originName = safeBook.originName,
            latestChapterTitle = safeBook.latestChapterTitle.orEmpty(),
            readTimeText = readTimeText,
            coverPath = coverPath,
            intro = intro,
            kinds = displayedKinds,
            groupText = groupText,
            tocText = tocText,
            loading = tocPhase.isLoading,
            isLocal = safeBook.isLocal,
            isLocalTxt = safeBook.isLocalTxt,
            isWebFile = safeBook.isWebFile,
            isAudio = safeBook.isAudio,
            isImage = safeBook.isImage,
            isVideo = safeBook.isVideo,
            chapters = catalogRows,
            totalLogicalChapters = catalogRows.size,
            currentChapterIndex = safeBook.durChapterIndex,
            catalogQuery = catalogQuery,
            collapsedVolumeIndexes = collapsedCatalogVolumeIndexes.toSet(),
            tocLoadPhase = tocPhase,
            aiImageCount = aiImageCount,
            aiImagePaths = aiImagePaths,
            inBookshelf = viewModel.inBookshelf,
            canUpdate = safeBook.canUpdate,
            splitLongChapter = safeBook.getSplitLongChapter(),
            deleteAlert = LocalConfig.bookInfoDeleteAlert,
            hasCustomButton = viewModel.hasCustomBtn,
            hasSourceLogin = !viewModel.bookSource?.loginUrl.isNullOrBlank(),
            hasBookSource = viewModel.bookSource != null,
            cloudEntryMode = BookCloudEntryModeStore.get(safeBook.bookUrl),
            components = BookInfoComponentConfig.load(),
        )
        if (::refreshLayout.isInitialized && !tocPhase.isLoading) {
            refreshLayout.isRefreshing = false
        }
    }

    private fun rebuildCatalogRows(targetBook: Book, chapterList: List<BookChapter>) {
        val bookUrl = targetBook.bookUrl
        val durChapterIndex = targetBook.durChapterIndex
        val isLocal = targetBook.isLocal
        val isAudio = targetBook.isAudio
        val cacheFiles = catalogCacheFileNames.toHashSet()
        val countWords = AppConfig.tocCountWords
        val cachedLabel = getString(R.string.cache_manage_cached)
        val notCachedLabel = getString(R.string.cache_manage_not_cached)
        catalogRowsJob?.cancel()
        if (chapterList.isEmpty()) {
            catalogRows = emptyList()
            uiState = uiState.copy(chapters = emptyList(), totalLogicalChapters = 0)
            return
        }
        catalogRowsJob = lifecycleScope.launch {
            val rows = withContext(Default) {
                chapterList
                    .asSequence()
                    .filterNot(EpubChapterMetadata::isHiddenFromToc)
                    .map { chapter ->
                        val selected = !chapter.isVolume && chapter.index == durChapterIndex
                        val cached = isLocal ||
                            chapter.isVolume ||
                            if (isAudio) {
                                ExoPlayerHelper.isMediaCached(chapter.resourceUrl)
                            } else {
                                BookHelp.getChapterCacheFileNames(targetBook, chapter)
                                    .any(cacheFiles::contains)
                            }
                        val metaParts = buildList {
                            chapter.tag?.takeIf { it.isNotBlank() }?.let(::add)
                            if (countWords && !chapter.isVolume) {
                                chapter.wordCount?.takeIf { it.isNotBlank() }?.let(::add)
                            }
                            if (!chapter.isVolume) {
                                add(if (cached) cachedLabel else notCachedLabel)
                            }
                        }
                        BookInfoCatalogRowUi(
                            index = chapter.index,
                            title = chapter.title,
                            isVolume = chapter.isVolume,
                            isCurrent = selected,
                            isCached = cached,
                            isCollapsed = false,
                            metaText = metaParts.joinToString("  ")
                        )
                    }
                    .toList()
            }
            if (book?.bookUrl != bookUrl) return@launch
            catalogRows = rows
            uiState = uiState.copy(chapters = rows, totalLogicalChapters = rows.size)
        }
    }

    private fun buildInitialUiStateFromIntent(): BookInfoUiState {
        val name = intent.getStringExtra("name").orEmpty()
        val author = intent.getStringExtra("author").orEmpty()
        val bookUrl = intent.getStringExtra("bookUrl").orEmpty()
        val origin = intent.getStringExtra("origin").orEmpty()
        val originName = intent.getStringExtra("originName").orEmpty()
        val coverUrl = intent.getStringExtra("coverUrl").orEmpty()
        val components = BookInfoComponentConfig.load()
        if (name.isBlank() && author.isBlank() && bookUrl.isBlank() && coverUrl.isBlank()) {
            return BookInfoUiState(
                loading = true,
                components = components
            )
        }
        val coverPath = resolveInitialCoverPathFromIntent(
            name = name,
            author = author,
            bookUrl = bookUrl,
            origin = origin,
            originName = originName,
            coverUrl = coverUrl
        )
        return BookInfoUiState(
            bookUrl = bookUrl,
            sourceUrl = origin,
            name = name,
            author = author,
            originName = originName,
            coverPath = coverPath,
            tocText = getString(R.string.toc_s, getString(R.string.loading)),
            hasBookSource = origin.isNotBlank(),
            deleteAlert = LocalConfig.bookInfoDeleteAlert,
            components = components,
            loading = true
        )
    }

    private fun resolveInitialCoverPathFromIntent(
        name: String,
        author: String,
        bookUrl: String,
        origin: String,
        originName: String,
        coverUrl: String
    ): String? {
        val rawCover = coverUrl.takeIf { it.isNotBlank() }
        if (name.isBlank() && author.isBlank() && bookUrl.isBlank()) {
            return rawCover
        }
        return CoverDisplayResolver.resolve(
            Book(
                bookUrl = bookUrl,
                origin = origin,
                originName = originName,
                name = name,
                author = author,
                coverUrl = rawCover
            )
        ).path ?: rawCover
    }

    private fun resolveStableCoverPath(nextPath: String?): String? {
        val next = nextPath?.takeIf { it.isNotBlank() }
        val current = uiState.coverPath?.takeIf { it.isNotBlank() }
        return next ?: current
    }

    private fun resolveStableIntro(targetBook: Book): String {
        val intro = targetBook.getDisplayIntro().orEmpty()
        if (intro.isNotBlank()) {
            lastStableIntroBookUrl = targetBook.bookUrl
            lastStableIntro = intro
            return intro
        }
        return if (lastStableIntroBookUrl == targetBook.bookUrl && lastStableIntro.isNotBlank()) {
            lastStableIntro
        } else {
            intro
        }
    }

    private fun updateReadTime(targetBook: Book) {
        val bookUrl = targetBook.bookUrl
        val bookName = targetBook.name
        readTimeJob?.cancel()
        readTimeJob = lifecycleScope.launch {
            val readTime = withContext(IO) {
                appDb.readRecordDao.getReadTime(bookName) ?: 0L
            }
            if (book?.let { it.bookUrl == bookUrl && it.name == bookName } == true) {
                readTimeText = "${getString(R.string.reading_time_tag)} ${formatReadDuration(readTime)}"
                uiState = uiState.copy(readTimeText = readTimeText)
            }
        }
    }

    private fun updateKinds(targetBook: Book) {
        val bookUrl = targetBook.bookUrl
        kindsBookUrl = bookUrl
        kindsJob?.cancel()
        kindsJob = lifecycleScope.launch {
            var kinds = targetBook.getKindList()
            if (targetBook.isLocal) {
                withContext(IO) {
                    val size = FileDoc.fromFile(bookUrl).size
                    if (size > 0) {
                        kinds = kinds.toMutableList()
                        kinds.add(ConvertUtils.formatFileSize(size))
                    }
                }
            }
            if (book?.bookUrl == bookUrl) {
                kindsList = kinds
                uiState = uiState.copy(kinds = kinds)
            }
        }
    }

    private fun updateGroup(targetBook: Book) {
        val bookUrl = targetBook.bookUrl
        val groupId = targetBook.group
        val isLocal = targetBook.isLocal
        viewModel.loadGroup(groupId) {
            val currentBook = book ?: return@loadGroup
            if (currentBook.bookUrl != bookUrl || currentBook.group != groupId) return@loadGroup
            groupText = if (it.isNullOrEmpty()) {
                if (isLocal) {
                    getString(R.string.group_s, getString(R.string.local_no_group))
                } else {
                    getString(R.string.group_s, getString(R.string.no_group))
                }
            } else {
                getString(R.string.group_s, it)
            }
            uiState = uiState.copy(groupText = groupText)
        }
    }

    private fun updateAiImages(targetBook: Book, forceRefresh: Boolean = false) {
        val bookUrl = targetBook.bookUrl
        val key = AiImageGalleryManager.buildBookKey(targetBook.name, targetBook.author)
        galleryLoader.load(key, forceRefresh) { preview ->
            val currentBook = book ?: return@load
            if (currentBook.bookUrl != bookUrl ||
                AiImageGalleryManager.buildBookKey(currentBook.name, currentBook.author) != key
            ) return@load
            aiImageCount = preview.count
            aiImagePaths = preview.images.map { it.localPath }
            uiState = uiState.copy(aiImageCount = aiImageCount, aiImagePaths = aiImagePaths)
        }
    }

    private fun refreshCatalogCacheState(targetBook: Book, force: Boolean = false) {
        if (!force && catalogCacheBookUrl == targetBook.bookUrl) return
        catalogCacheBookUrl = targetBook.bookUrl
        catalogCacheFileNames.clear()
        lifecycleScope.launch {
            val fileNames = withContext(IO) {
                runCatching { BookHelp.getChapterFiles(targetBook) }.getOrDefault(hashSetOf())
            }
            if (catalogCacheBookUrl != targetBook.bookUrl) return@launch
            catalogCacheFileNames.clear()
            catalogCacheFileNames.addAll(fileNames)
            rebuildCatalogRows(targetBook, viewModel.chapterListData.value.orEmpty())
        }
    }

    private fun toggleCatalogVolume(volumeIndex: Int) {
        if (!collapsedCatalogVolumeIndexes.add(volumeIndex)) {
            collapsedCatalogVolumeIndexes.remove(volumeIndex)
        }
        uiState = uiState.copy(collapsedVolumeIndexes = collapsedCatalogVolumeIndexes.toSet())
    }

    private fun formatReadDuration(millis: Long): String {
        val days = millis / (1000 * 60 * 60 * 24)
        val hours = millis % (1000 * 60 * 60 * 24) / (1000 * 60 * 60)
        val minutes = millis % (1000 * 60 * 60) / (1000 * 60)
        val seconds = millis % (1000 * 60) / 1000
        val d = if (days > 0) getString(R.string.duration_day, days) else ""
        val h = if (hours > 0) getString(R.string.duration_hour, hours) else ""
        val m = if (minutes > 0) getString(R.string.duration_minute, minutes) else ""
        val s = if (seconds > 0 && days == 0L && hours == 0L) {
            getString(R.string.duration_second, seconds)
        } else {
            ""
        }
        return "$d$h$m$s".ifBlank { getString(R.string.duration_zero) }
    }

    private fun refreshBook() {
        val targetBook = book
        if (targetBook == null) {
            if (::refreshLayout.isInitialized) {
                refreshLayout.isRefreshing = false
            }
            return
        }
        if (::refreshLayout.isInitialized) {
            refreshLayout.isRefreshing = true
        }
        uiState = uiState.copy(loading = true)
        viewModel.refreshBook(targetBook)
    }

    private fun refreshToc() {
        val targetBook = book ?: return
        uiState = uiState.copy(loading = true)
        viewModel.loadChapter(targetBook, true, isFromBookInfo = true)
    }

    private fun openBookAiImageGallery() {
        val targetBook = book ?: return
        val key = AiImageGalleryManager.buildBookKey(targetBook.name, targetBook.author)
        startActivity(Intent(this, AiImageGalleryActivity::class.java).apply {
            putExtra(AiImageGalleryActivity.EXTRA_BOOK_KEY, key)
            putExtra(AiImageGalleryActivity.EXTRA_TITLE, getString(R.string.book_info_component_ai_images))
        })
    }

    private fun exportNotes() {
        val targetBook = viewModel.getBook() ?: return
        lifecycleScope.launch {
            val data = withContext(IO) {
                runCatching { BookmarkMarkdownExporter.export(targetBook) }.getOrNull()
            }
            if (data == null) {
                toastOnUi(R.string.note_export_empty)
                return@launch
            }
            val date = DateFormatPool.format("yyyyMMdd", Date(), Locale.US)
            exportNotesResult.launch {
                mode = HandleFileContract.EXPORT
                fileData = HandleFileContract.FileData(
                    "${targetBook.name}_notes_$date.md",
                    data,
                    "text/markdown"
                )
            }
        }
    }

    private fun showBookCloudEntryModeSelector() {
        val targetBook = viewModel.getBook() ?: return
        val current = BookCloudEntryModeStore.get(targetBook.bookUrl)
        val modes = BookCloudEntryMode.entries
        val labels = modes.map { mode ->
            when (mode) {
                BookCloudEntryMode.CACHE_PACKAGE -> getString(R.string.book_cloud_cache_package_mode)
                BookCloudEntryMode.LIBRARY_CHAPTER -> getString(R.string.book_cloud_library_chapter_mode)
            }
        }
        showComposeChoiceListDialog(
            title = getString(R.string.book_cloud_entry_mode),
            labels = labels,
            selectedIndex = modes.indexOf(current).coerceAtLeast(0)
        ) { index ->
            val mode = modes.getOrNull(index) ?: return@showComposeChoiceListDialog
            if (mode != current) {
                BookCloudEntryModeStore.set(targetBook.bookUrl, mode)
                uiState = uiState.copy(cloudEntryMode = mode)
            }
            if (mode == BookCloudEntryMode.CACHE_PACKAGE) {
                showBookCloudBackupDialog(targetBook)
            }
        }
    }

    private fun showBookCloudBackupDialog(targetBook: Book) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4.dpToPx(), 0, 4.dpToPx(), 0)
        }
        val summaryView = TextView(this).apply {
            textSize = 13f
            setTextColor(secondaryTextColor)
            setPadding(0, 0, 0, 8.dpToPx())
            applyUiBodyTypefaceDeep(this@BookInfoActivity.uiTypeface())
        }
        val listLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val scrollView = NestedScrollView(this).apply {
            addView(
                listLayout,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.55f).toInt()
            )
        }
        content.addView(summaryView)
        content.addView(scrollView)
        AndroidAlertBuilder(this).apply {
            setTitle(getString(R.string.book_cloud_cache_package_mode))
            setCustomView(content)
            negativeButton(R.string.cancel)
        }.show()

        fun reload() {
            summaryView.text = appCtx.getString(R.string.ui_book_reading_cloud_backup, targetBook.name)
            listLayout.removeAllViews()
            lifecycleScope.launch {
                val result = runCatching {
                    cacheManageViewModel.loadBookCloudBackupItems(targetBook)
                }
                result.onSuccess { items ->
                    renderBookCloudBackupItems(targetBook, summaryView, listLayout, items, ::reload)
                }.onFailure {
                    summaryView.text = it.localizedMessage ?: getString(R.string.error)
                }
            }
        }
        reload()
    }

    private fun renderBookCloudBackupItems(
        targetBook: Book,
        summaryView: TextView,
        listLayout: LinearLayout,
        items: List<CacheBookItem>,
        reload: () -> Unit
    ) {
        listLayout.removeAllViews()
        if (items.isEmpty()) {
            summaryView.text = appCtx.getString(R.string.ui_book_no_local_or_cloud_backup, targetBook.name)
            return
        }
        val localCount = items.sumOf { if (it.localCachedCount > 0) 1 else 0 }
        val remoteCount = items.sumOf { if (it.hasRemoteCache()) 1 else 0 }
        summaryView.text = appCtx.getString(R.string.ui_book_sources_local_cloud, items.size, localCount, remoteCount)
        items.forEach { item ->
            listLayout.addView(createBookCloudBackupRow(item, reload))
        }
    }

    private fun createBookCloudBackupRow(item: CacheBookItem, reload: () -> Unit): View {
        val sourceTitle = if (item.sourceAvailable) {
            item.sourceName
        } else {
            getString(R.string.cache_manage_source_deleted, item.sourceName)
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14.dpToPx(), 10.dpToPx(), 14.dpToPx(), 10.dpToPx())
            background = UiCorner.opaqueRounded(
                context.themeCardColorOrDefault(),
                UiCorner.panelRadius(context)
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 10.dpToPx()
            }
            addView(TextView(context).apply {
                text = sourceTitle
                textSize = 15f
                setTextColor(primaryTextColor)
                applyUiTitleTypeface(context)
            })
            addView(TextView(context).apply {
                text = "本地 ${item.localCachedCount}/${item.totalChapterCount} · 云端 ${item.remoteCachedCount}/${item.totalChapterCount}"
                textSize = 13f
                setTextColor(secondaryTextColor)
                setPadding(0, 4.dpToPx(), 0, 8.dpToPx())
                applyUiBodyTypefaceDeep(context.uiTypeface())
            })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(createBookCloudBackupAction(getString(R.string.cache_manage_upload), item.localCachedCount > 0) {
                    selectBookCloudBackupSyncStrategy(R.string.cache_manage_upload_strategy_title) { strategy ->
                        runBookCloudBackupAction(
                            message = appCtx.getString(R.string.ui_book_uploading_cloud_backup),
                            block = { cacheManageViewModel.uploadCacheItem(item, strategy) }
                        ) {
                            toastOnUi(appCtx.getString(R.string.ui_book_cloud_backup_uploaded))
                            reload()
                        }
                    }
                })
                addView(createBookCloudBackupAction(getString(R.string.action_download), item.hasRemoteCache()) {
                    selectBookCloudBackupSyncStrategy(R.string.cache_manage_download_strategy_title) { strategy ->
                        runBookCloudBackupAction(
                            message = appCtx.getString(R.string.ui_book_downloading_cloud_backup),
                            block = { cacheManageViewModel.downloadRemoteCache(item, strategy) }
                        ) {
                            toastOnUi(R.string.cache_manage_download_success)
                            reload()
                        }
                    }
                })
                addView(createBookCloudBackupAction(getString(if (item.inBookshelf) R.string.cache_manage_use_cache else R.string.cache_manage_add_bookshelf), item.localCachedCount > 0) {
                    if (item.localCachedCount <= 0) {
                        toastOnUi(R.string.cache_manage_download_first)
                        return@createBookCloudBackupAction
                    }
                    runBookCloudBackupAction(
                        message = appCtx.getString(R.string.ui_book_applying_local_cache),
                        block = { cacheManageViewModel.restoreCacheToBookshelf(item) }
                    ) { success ->
                        toastOnUi(
                            if (success) {
                                if (item.inBookshelf) R.string.cache_manage_use_cache_success
                                else R.string.cache_manage_add_bookshelf_success
                            } else {
                                R.string.cache_manage_no_cache
                            }
                        )
                        reload()
                    }
                })
            })
        }
    }

    private fun createBookCloudBackupAction(
        text: String,
        enabled: Boolean,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 14f
            setTextColor(if (enabled) accentColor else secondaryTextColor)
            alpha = if (enabled) 1f else 0.45f
            isEnabled = enabled
            setPadding(0, 4.dpToPx(), 14.dpToPx(), 4.dpToPx())
            applyUiBodyTypefaceDeep(this@BookInfoActivity.uiTypeface())
            setOnClickListener { onClick() }
        }
    }

    private fun selectBookCloudBackupSyncStrategy(
        titleRes: Int,
        onSelected: (CacheSyncStrategy) -> Unit
    ) {
        val strategies = CacheSyncStrategy.entries
        showComposeChoiceListDialog(
            title = getString(titleRes),
            labels = strategies.map { getString(it.labelRes) }
        ) { index ->
            strategies.getOrNull(index)?.let(onSelected)
        }
    }

    private fun <T> runBookCloudBackupAction(
        message: String,
        block: suspend () -> T,
        onSuccess: (T) -> Unit
    ) {
        waitDialog.setText(message)
        waitDialog.show()
        lifecycleScope.launch {
            val result = runCatching {
                withContext(IO) { block() }
            }
            waitDialog.dismiss()
            result.onSuccess(onSuccess).onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun upLoadBook(
        targetBook: Book,
        bookWebDav: RemoteBookWebDav? = AppWebDav.defaultBookWebDav,
    ) {
        lifecycleScope.launch {
            waitDialog.setText(getString(R.string.book_info_uploading))
            waitDialog.show()
            try {
                bookWebDav
                    ?.upload(targetBook)
                    ?: throw NoStackTraceException(getString(R.string.webdav_not_configured))
                targetBook.lastCheckTime = System.currentTimeMillis()
                viewModel.saveBook(targetBook)
            } catch (e: Exception) {
                toastOnUi(e.localizedMessage)
            } finally {
                waitDialog.dismiss()
            }
        }
    }

    private fun callSourceCustomButton() {
        viewModel.bookSource?.customButton?.let {
            viewModel.getBook()?.let { targetBook ->
                SourceCallBack.callBackBtn(
                    this,
                    SourceCallBack.CLICK_CUSTOM_BUTTON,
                    viewModel.bookSource,
                    targetBook,
                    null
                )
            }
        }
    }

    private fun setSourceVariable() {
        lifecycleScope.launch {
            val source = viewModel.bookSource
            if (source == null) {
                toastOnUi(R.string.book_source_not_found)
                return@launch
            }
            val comment =
                source.getDisplayVariableComment(getString(R.string.source_variable_hint))
            val variable = withContext(IO) { source.getVariable() }
            showDialogFragment(
                VariableDialog(
                    getString(R.string.set_source_variable),
                    source.getKey(),
                    variable,
                    comment
                )
            )
        }
    }

    private fun setBookVariable() {
        lifecycleScope.launch {
            val source = viewModel.bookSource
            if (source == null) {
                toastOnUi(R.string.book_source_not_found)
                return@launch
            }
            val targetBook = viewModel.getBook() ?: return@launch
            val variable = withContext(IO) { targetBook.getCustomVariable() }
            val comment = source.getDisplayVariableComment(
                getString(R.string.book_variable_hint)
            )
            showDialogFragment(
                VariableDialog(
                    getString(R.string.set_book_variable),
                    targetBook.bookUrl,
                    variable,
                    comment
                )
            )
        }
    }

    override fun setVariable(key: String, variable: String?) {
        when (key) {
            viewModel.bookSource?.getKey() -> viewModel.bookSource?.setVariable(variable)
            viewModel.bookData.value?.bookUrl -> viewModel.bookData.value?.let { targetBook ->
                targetBook.putCustomVariable(variable)
                if (viewModel.inBookshelf) {
                    viewModel.saveBook(targetBook)
                }
            }
        }
    }

    private fun deleteBook() {
        confirmDeleteBook(viewModel) {
            setResult(RESULT_OK)
            finish()
        }
    }

    private fun openChapterListSafely() {
        val targetBook = viewModel.getBook() ?: return
        val chapters = viewModel.chapterListData.value
        if (!chapters.isNullOrEmpty()) {
            launchTocList(targetBook)
            return
        }
        when (viewModel.tocLoadPhase(targetBook.bookUrl)) {
            BookInfoTocPhase.LOADING -> {
                pendingTocJump = true
                toastOnUi(R.string.loading)
            }
            BookInfoTocPhase.NOT_LOADED, BookInfoTocPhase.ERROR -> {
                pendingTocJump = true
                toastOnUi(R.string.loading)
                refreshToc()
            }
            BookInfoTocPhase.READY -> {
                if (chapters == null) {
                    pendingTocJump = true
                    toastOnUi(R.string.loading)
                } else {
                    toastOnUi(R.string.chapter_list_empty)
                }
            }
            BookInfoTocPhase.EMPTY -> toastOnUi(R.string.chapter_list_empty)
        }
    }

    private fun maybeOpenPendingTocJump() {
        if (!pendingTocJump) return
        val targetBook = viewModel.getBook() ?: return
        if (!viewModel.chapterListData.value.isNullOrEmpty()) {
            pendingTocJump = false
            launchTocList(targetBook)
            return
        }
        when (viewModel.tocLoadPhase(targetBook.bookUrl)) {
            BookInfoTocPhase.ERROR -> {
                pendingTocJump = false
                toastOnUi(R.string.error_load_toc)
            }
            BookInfoTocPhase.EMPTY -> {
                pendingTocJump = false
                toastOnUi(R.string.chapter_list_empty)
            }
            else -> Unit
        }
    }

    private fun launchTocList(targetBook: Book) {
        viewModel.prepareBookForEntry(targetBook) { preparedBook ->
            tocActivityResult.launch(preparedBook.bookUrl)
        }
    }

    private fun openChapterDirect(chapter: BookChapter) {
        viewModel.getBook()?.let { targetBook ->
            chapterChanged = true
            viewModel.saveBookAtChapter(targetBook, chapter) { savedBook ->
                startReadActivity(savedBook)
            }
        }
    }

    private fun showWebFileDownloadAlert(
        onClick: ((Book) -> Unit)? = null,
    ) {
        val webFiles = viewModel.webFiles
        if (webFiles.isEmpty()) {
            toastOnUi("Unexpected webFileData")
            return
        }
        showComposeChoiceListDialog(
            title = getString(R.string.download_and_import_file),
            labels = webFiles.map { it.toString() }
        ) { index ->
            val webFile = webFiles[index]
            if (webFile.isSupported) {
                viewModel.importOrDownloadWebFile<Book>(webFile) {
                    onClick?.invoke(it)
                }
            } else if (webFile.isSupportDecompress) {
                viewModel.importOrDownloadWebFile<Uri>(webFile) { uri ->
                    viewModel.getArchiveFilesName(uri) { fileNames ->
                        if (fileNames.size == 1) {
                            viewModel.importArchiveBook(uri, fileNames[0]) {
                                onClick?.invoke(it)
                            }
                        } else {
                            showDecompressFileImportAlert(uri, fileNames, onClick)
                        }
                    }
                }
            } else {
                showComposeConfirmDialog(
                    title = getString(R.string.draw),
                    message = getString(R.string.file_not_supported, webFile.name),
                    positiveText = getString(R.string.open_fun),
                    negativeText = getString(R.string.no),
                    onPositive = {
                        viewModel.importOrDownloadWebFile<Uri>(webFile) {
                            openFileUri(it, "*/*")
                        }
                    }
                )
            }
        }
    }

    private fun showDecompressFileImportAlert(
        archiveFileUri: Uri,
        fileNames: List<String>,
        success: ((Book) -> Unit)? = null,
    ) {
        if (fileNames.isEmpty()) {
            toastOnUi(R.string.unsupport_archivefile_entry)
            return
        }
        showComposeChoiceListDialog(
            title = getString(R.string.import_select_book),
            labels = fileNames
        ) { index ->
            val name = fileNames[index]
            viewModel.importArchiveBook(archiveFileUri, name) {
                success?.invoke(it)
            }
        }
    }

    private fun readBook(targetBook: Book) {
        viewModel.prepareBookForEntry(targetBook) { preparedBook ->
            startReadActivity(preparedBook)
        }
    }

    private fun startReadActivity(targetBook: Book) {
        when {
            targetBook.isAudio -> readBookResult.launch(
                Intent(this, AudioPlayActivity::class.java)
                    .putExtra("bookUrl", targetBook.bookUrl)
                    .putExtra("inBookshelf", viewModel.inBookshelf)
            )

            targetBook.isVideo -> readBookResult.launch(
                Intent(this, VideoPlayerActivity::class.java)
                    .putExtra("bookUrl", targetBook.bookUrl)
                    .putExtra("inBookshelf", viewModel.inBookshelf)
            )

            else -> readBookResult.launch(
                Intent(
                    this,
                    when {
                        !targetBook.isLocal && targetBook.isImage && AppConfig.showMangaUi -> ReadMangaActivity::class.java
                        else -> ReadBookActivity::class.java
                    }
                )
                    .putExtra("bookUrl", targetBook.bookUrl)
                    .putExtra("inBookshelf", viewModel.inBookshelf)
                    .putExtra("chapterChanged", chapterChanged)
            )
        }
    }

    override val oldBook: Book?
        get() = viewModel.bookData.value

    override fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>) {
        viewModel.changeTo(source, book, toc)
    }

    override fun coverChangeTo(coverUrl: String) {
        viewModel.bookData.value?.let { targetBook ->
            targetBook.customCoverUrl = coverUrl
            updateUiState()
            if (viewModel.inBookshelf) {
                viewModel.saveBook(targetBook)
            }
        }
    }

    override fun upGroup(requestCode: Int, groupId: Long) {
        viewModel.getBook()?.let { targetBook ->
            targetBook.group = groupId
            if (viewModel.inBookshelf) {
                viewModel.saveBook(targetBook)
            } else if (groupId > 0) {
                viewModel.addToBookshelf {
                    updateUiState()
                }
            }
            updateGroup(targetBook)
            updateUiState()
        }
    }

    private fun upWaitDialogStatus(isShow: Boolean) {
        val showText = "Loading....."
        if (isShow) {
            waitDialog.run {
                setText(showText)
                show()
            }
        } else {
            waitDialog.dismiss()
        }
    }
}
