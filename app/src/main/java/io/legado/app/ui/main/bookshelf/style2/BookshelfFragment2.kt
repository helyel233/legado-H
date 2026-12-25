package io.legado.app.ui.main.bookshelf.style2

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.annotation.SuppressLint
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.widget.SearchView
import androidx.compose.ui.platform.ComposeView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.children
import androidx.core.view.isGone
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.UiAestheticPrefs
import io.legado.app.help.config.CoverCollectionManager
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.CoverWarmup
import splitties.init.appCtx
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.book.group.GroupEditDialog
import io.legado.app.ui.book.info.BookInfoNavigator
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.main.bookshelf.BaseBookshelfFragment
import io.legado.app.ui.main.bookshelf.BookCollectionActivity
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfCollectionItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfFolderItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfGridItem
import io.legado.app.ui.main.bookshelf.compose.BookshelfHeroPolicy
import io.legado.app.ui.main.bookshelf.compose.BookshelfHeroSpotlightCard
import io.legado.app.ui.main.bookshelf.compose.BookshelfItemUi
import io.legado.app.ui.main.bookshelf.compose.computeLocalChangedBookUrls
import io.legado.app.ui.main.bookshelf.compose.BookshelfListItem
import io.legado.app.ui.main.bookshelf.compose.BookshelfListItemStyle
import io.legado.app.ui.main.bookshelf.compose.BookshelfSnapshotStore
import io.legado.app.ui.main.bookshelf.compose.buildBookshelfItems
import io.legado.app.ui.main.bookshelf.compose.rememberBookshelfListRenderConfig
import io.legado.app.ui.main.bookshelf.compose.updateBookshelfItemUpdating
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.compose.ComposeLazyGridFastScroller
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.utils.cnCompare
import io.legado.app.utils.dpToPx
import io.legado.app.utils.flowWithLifecycleAndDatabaseChangeFirst
import io.legado.app.utils.observeEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * 书架界面
 */
class BookshelfFragment2 : BaseBookshelfFragment(0),
    SearchView.OnQueryTextListener {

    private class Bookshelf2Views(
        val root: ConstraintLayout,
        val titleBar: TitleBar,
        val refreshLayout: SwipeRefreshLayout,
        val composeBookshelf: ComposeView,
        val tvEmptyMsg: TextView,
    )

    private var _binding: Bookshelf2Views? = null
    private val binding: Bookshelf2Views
        get() = checkNotNull(_binding) { "BookshelfFragment2 views accessed outside view lifecycle" }
    private var bookshelfLayout by mutableIntStateOf(AppConfig.bookshelfLayout)
    private var bookGroups: List<BookGroup> = emptyList()
    private var booksFlowJob: Job? = null
    override var groupId = BookGroup.IdRoot
    override var books: List<Book> = emptyList()
    private var shelfDisplays: List<BookShelfDisplay> = emptyList()
    private var localChangedUrls: Set<String> = emptySet()

    /**
     * 在列表数据 collect 到、首帧渲染之前，先把前几本书的封面解码进进程缓存。
     *
     * 与 style1 的 BooksFragment 同一用意：首屏 N 个封面各自异步解码，
     * 会先渲染一批默认封面再逐个补上（tab 切换/视图重建后 remember 丢失时尤其明显）。
     * 预热是纯 IO 的活，且只解磁盘上已有的小缩略图，失败不影响正常流程。
     */
    private fun warmUpShelfCovers(displays: List<BookShelfDisplay>) {
        if (displays.isEmpty()) return
        // 不能在协程里 requireContext()：collect 有 delay，Fragment 若在此窗口销毁，
        // requireContext() 抛 IllegalStateException 直接崩。预热只需要读文件目录，
        // 用 appCtx 等价且与生命周期无关。
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                CoverWarmup.warmUpShelfCovers(appCtx, displays)
            }
        }
    }

    private var enableRefresh = true
    override var onlyUpdateRead = false
    private var bookshelfMargin by mutableIntStateOf(AppConfig.bookshelfMargin)
    private var itemCount = 0
    private val useComposeGrid get() = bookshelfLayout >= 2
    private val useComposeList get() = bookshelfLayout < 2
    private data class ComposeScrollPosition(val index: Int, val offset: Int)
    private val composeScrollPositions = mutableMapOf<Long, ComposeScrollPosition>()
    private var composeItems by mutableStateOf<List<BookshelfItemUi>>(emptyList())
    private var collectionItems by mutableStateOf<List<BookshelfCollectionItemUi>>(emptyList())
    private var composeGroupId by mutableStateOf(BookGroup.IdRoot)
    private var composeDataVersion by mutableStateOf(0)
    private var composeCanScrollBackward by mutableStateOf(false)
    private var composePendingScrollRestoreGroupId by mutableStateOf<Long?>(null)
    private var composeScrollToTopTick by mutableStateOf(0)
    private var composeListItemStyle by mutableIntStateOf(AppConfig.bookshelfListItemStyle)
    private var composeListIntroLines by mutableIntStateOf(AppConfig.bookshelfListIntroLines)
    private var showHeroSpotlight by mutableStateOf(UiAestheticPrefs.bookshelfHeroSpotlight)
    private var composeAppearanceVersion by mutableIntStateOf(0)
    private val appearanceRefreshRunnable = Runnable { refreshAppearanceNow() }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            attachToActivity = false
            setTitle(R.string.bookshelf)
        }
        val composeBookshelf = ComposeView(ctx)
        val refreshLayout = SwipeRefreshLayout(ctx).apply {
            addView(
                composeBookshelf,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        val tvEmptyMsg = TextView(ctx).apply {
            gravity = Gravity.CENTER
            setText(R.string.bookshelf_empty)
            visibility = View.GONE
        }
        val margin = 16.dpToPx()
        val root = ConstraintLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(
                titleBar,
                ConstraintLayout.LayoutParams(
                    ConstraintLayout.LayoutParams.MATCH_PARENT,
                    ConstraintLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                }
            )
            addView(
                refreshLayout,
                ConstraintLayout.LayoutParams(
                    ConstraintLayout.LayoutParams.MATCH_PARENT,
                    0
                ).apply {
                    topToBottom = titleBar.id
                    bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                }
            )
            addView(
                tvEmptyMsg,
                ConstraintLayout.LayoutParams(
                    ConstraintLayout.LayoutParams.WRAP_CONTENT,
                    ConstraintLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topToBottom = titleBar.id
                    bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                    endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                    setMargins(margin, margin, margin, margin)
                }
            )
        }
        _binding = Bookshelf2Views(root, titleBar, refreshLayout, composeBookshelf, tvEmptyMsg)
        return root
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        setSupportToolbar(binding.titleBar.toolbar)
        installModernBookshelfOverflow(binding.titleBar.toolbar)
        initRecyclerView()
        initComposeBookshelf()
        initBookGroupData()
        initBooksData()
        // 数据流可能已死亡或被门控挂起且永不投递：每次回到 RESUMED 且书架仍为空时重启数据流
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (composeItems.isEmpty() && booksFlowJob?.isActive != true) {
                    initBooksData()
                }
            }
        }
    }

    override fun onDestroyView() {
        view?.removeCallbacks(appearanceRefreshRunnable)
        _binding = null
        super.onDestroyView()
    }

    private fun initRecyclerView() {
        binding.refreshLayout.setColorSchemeColors(accentColor)
        binding.refreshLayout.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
        bindRefreshScrollCallback()
        binding.refreshLayout.setOnRefreshListener {
            binding.refreshLayout.isRefreshing = false
            activityViewModel.upToc(books, onlyUpdateRead)
        }
    }

    private fun bindRefreshScrollCallback() {
        binding.refreshLayout.setOnChildScrollUpCallback { _, _ ->
            composeCanScrollBackward
        }
    }

    private fun initComposeBookshelf() {
        binding.composeBookshelf.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeBookshelf.setContent {
            LegadoComposeTheme {
            if (useComposeGrid) {
                BookshelfGridContent()
            } else {
                BookshelfListContent()
            }
                    }
        }
    }

    @Composable
    private fun BookshelfGridContent() {
        val gridState = rememberLazyGridState()
        val currentGroupId = composeGroupId
        val pendingScrollRestoreGroupId = composePendingScrollRestoreGroupId
        // 整页算一次玻璃签名，往下传：放 BookshelfGridItem 里会让每个可见项各注册一个
        // 偏好监听（3 列 × 约 7 行 ≈ 20 个），滚动时反复建销
        val glassSignature = rememberGlassConfigSignature()
        val canScrollBackward by remember {
            derivedStateOf {
                gridState.firstVisibleItemIndex > 0 ||
                        gridState.firstVisibleItemScrollOffset > 0
            }
        }
        val marginDp = with(LocalDensity.current) { bookshelfMargin.toDp() }
        val bottomBarPadding = with(LocalDensity.current) {
            resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        DisposableEffect(currentGroupId) {
            onDispose {
                composeScrollPositions[currentGroupId] = ComposeScrollPosition(
                    index = gridState.firstVisibleItemIndex,
                    offset = gridState.firstVisibleItemScrollOffset
                )
            }
        }
        LaunchedEffect(canScrollBackward) {
            composeCanScrollBackward = canScrollBackward
        }
        val heroBook = remember(composeItems, currentGroupId, showHeroSpotlight) {
            BookshelfHeroPolicy.pickHeroBook(
                items = composeItems,
                isAllOrRootGroup = currentGroupId == BookGroup.IdRoot,
                enabledByPref = showHeroSpotlight
            )
        }
        LaunchedEffect(currentGroupId, pendingScrollRestoreGroupId, composeDataVersion) {
            if (pendingScrollRestoreGroupId == currentGroupId && composeDataVersion > 0) {
                val scrollPosition = composeScrollPositions[currentGroupId]
                val maxIndex = (composeItems.size + if (heroBook != null) 1 else 0) - 1
                if (scrollPosition != null && maxIndex >= 0) {
                    val targetIndex = scrollPosition.index.coerceAtMost(maxIndex)
                    val targetOffset = if (targetIndex == scrollPosition.index) {
                        scrollPosition.offset
                    } else {
                        0
                    }
                    gridState.scrollToItem(targetIndex, targetOffset)
                } else {
                    gridState.scrollToItem(0)
                }
                composePendingScrollRestoreGroupId = null
            }
        }
        LaunchedEffect(composeScrollToTopTick) {
            if (composeScrollToTopTick > 0) {
                if (AppConfig.isEInkMode) {
                    gridState.scrollToItem(0)
                } else {
                    gridState.animateScrollToItem(0)
                }
            }
        }
        val appearanceVersion = composeAppearanceVersion
        androidx.compose.runtime.CompositionLocalProvider(
            io.legado.app.ui.main.bookshelf.compose.LocalBookshelfAppearanceVersion provides appearanceVersion
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(bookshelfLayout),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 8.dp,
                        top = marginDp + 24.dp,
                        end = 8.dp,
                        bottom = marginDp + bottomBarPadding + 12.dp
                    )
                ) {
                    if (heroBook != null) {
                        item(
                            key = "bookshelf_hero",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "hero"
                        ) {
                            BookshelfHeroSpotlightCard(
                                hero = heroBook,
                                glassSignature = glassSignature,
                                onResumeClick = ::onComposeItemClick,
                                onLongClick = ::onComposeItemLongClick,
                                modifier = Modifier.padding(
                                    horizontal = marginDp.coerceAtLeast(2.dp),
                                    vertical = 6.dp
                                ),
                                fragment = this@BookshelfFragment2,
                                lifecycle = viewLifecycleOwner.lifecycle
                            )
                        }
                    }
                    items(
                        items = composeItems,
                        key = { it.key },
                        contentType = { it.contentType }
                    ) { item ->
                        BookshelfGridItem(
                            item = item,
                            glassSignature = glassSignature,
                            modifier = Modifier,
                            fragment = this@BookshelfFragment2,
                            lifecycle = viewLifecycleOwner.lifecycle,
                            onClick = ::onComposeItemClick,
                            onLongClick = ::onComposeItemLongClick
                        )
                    }
                }
                ComposeLazyGridFastScroller(
                    state = gridState,
                    enabled = AppConfig.showBookshelfFastScroller,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }

    @Composable
    private fun BookshelfListContent() {
        val listState = rememberLazyListState()
        val currentGroupId = composeGroupId
        val pendingScrollRestoreGroupId = composePendingScrollRestoreGroupId
        val canScrollBackward by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 ||
                        listState.firstVisibleItemScrollOffset > 0
            }
        }
        val marginDp = with(LocalDensity.current) { bookshelfMargin.toDp() }
        val bottomBarPadding = with(LocalDensity.current) {
            resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        val renderConfig = rememberBookshelfListRenderConfig()
        val glassSignature = rememberGlassConfigSignature()
        DisposableEffect(currentGroupId) {
            onDispose {
                composeScrollPositions[currentGroupId] = ComposeScrollPosition(
                    index = listState.firstVisibleItemIndex,
                    offset = listState.firstVisibleItemScrollOffset
                )
            }
        }
        LaunchedEffect(canScrollBackward) {
            composeCanScrollBackward = canScrollBackward
        }
        val heroBook = remember(composeItems, currentGroupId, showHeroSpotlight) {
            BookshelfHeroPolicy.pickHeroBook(
                items = composeItems,
                isAllOrRootGroup = currentGroupId == BookGroup.IdRoot,
                enabledByPref = showHeroSpotlight
            )
        }
        LaunchedEffect(currentGroupId, pendingScrollRestoreGroupId, composeDataVersion) {
            if (pendingScrollRestoreGroupId == currentGroupId && composeDataVersion > 0) {
                val scrollPosition = composeScrollPositions[currentGroupId]
                val maxIndex = (composeItems.size + if (heroBook != null) 1 else 0) - 1
                if (scrollPosition != null && maxIndex >= 0) {
                    val targetIndex = scrollPosition.index.coerceAtMost(maxIndex)
                    val targetOffset = if (targetIndex == scrollPosition.index) {
                        scrollPosition.offset
                    } else {
                        0
                    }
                    listState.scrollToItem(targetIndex, targetOffset)
                } else {
                    listState.scrollToItem(0)
                }
                composePendingScrollRestoreGroupId = null
            }
        }
        LaunchedEffect(composeScrollToTopTick) {
            if (composeScrollToTopTick > 0) {
                if (AppConfig.isEInkMode) {
                    listState.scrollToItem(0)
                } else {
                    listState.animateScrollToItem(0)
                }
            }
        }
        val appearanceVersion = composeAppearanceVersion
        val listHorizontalPadding = if (composeListItemStyle == BookshelfListItemStyle.RoundedCard) 12.dp else 8.dp
        androidx.compose.runtime.CompositionLocalProvider(
            io.legado.app.ui.main.bookshelf.compose.LocalBookshelfAppearanceVersion provides appearanceVersion
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = listHorizontalPadding,
                        top = marginDp + 24.dp,
                        end = listHorizontalPadding,
                        bottom = marginDp + bottomBarPadding + 12.dp
                    )
                ) {
                    if (heroBook != null) {
                        item(
                            key = "bookshelf_hero",
                            contentType = "hero"
                        ) {
                            BookshelfHeroSpotlightCard(
                                hero = heroBook,
                                glassSignature = glassSignature,
                                onResumeClick = ::onComposeItemClick,
                                onLongClick = ::onComposeItemLongClick,
                                modifier = Modifier.padding(bottom = 8.dp),
                                fragment = this@BookshelfFragment2,
                                lifecycle = viewLifecycleOwner.lifecycle
                            )
                        }
                    }
                    items(
                        items = composeItems,
                        key = { it.key },
                        contentType = { it.contentType }
                    ) { item ->
                        BookshelfListItem(
                            item = item,
                            listLayout = bookshelfLayout,
                            cardStyle = composeListItemStyle,
                            introMaxLines = composeListIntroLines,
                            renderConfig = renderConfig,
                            showReadProgress = AppConfig.showReadProgress,
                            glassSignature = glassSignature,
                            modifier = Modifier.padding(vertical = marginDp.coerceAtLeast(2.dp)),
                            fragment = this@BookshelfFragment2,
                            lifecycle = viewLifecycleOwner.lifecycle,
                            onClick = ::onComposeItemClick,
                            onLongClick = ::onComposeItemLongClick
                        )
                    }
                }
                ComposeLazyListFastScroller(
                    state = listState,
                    enabled = AppConfig.showBookshelfFastScroller,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }

    override fun upGroup(data: List<BookGroup>) {
        if (data != bookGroups) {
            bookGroups = data
            if (shelfDisplays.isEmpty() && composeItems.isEmpty()) {
                restoreComposeSnapshot(currentComposeSnapshotKey())
                // 快照恢复失败时兜底：强制用当前数据渲染分组，避免书架整页空白。
                // 记录 launch 时的 groupId，恢复后已切换分组则跳过，避免用旧分组数据渲染
                val launchGroupId = groupId
                viewLifecycleOwner.lifecycleScope.launch {
                    delay(600)
                    if (isAdded && groupId == launchGroupId && composeItems.isEmpty()) {
                        updateComposeItems(shelfDisplays)
                        itemCount = getItemCount()
                        binding.tvEmptyMsg.isGone = itemCount > 0
                        binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
                    }
                }
            } else {
                updateComposeItems(shelfDisplays)
                saveComposeSnapshot(currentComposeSnapshotKey(), composeItems)
            }
            itemCount = getItemCount()
            binding.tvEmptyMsg.isGone = itemCount > 0
            binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
        }
    }

    override fun upSort() {
        // initBooksData 会写 binding.titleBar、起 viewLifecycleOwner 作用域的协程，
        // View 已销毁时必须整段跳过（下次 onFragmentCreated 会重新初始化）
        if (!isViewReady()) return
        initBooksData()
    }

    private fun initBooksData() {
        if (groupId == BookGroup.IdRoot) {
            if (isAdded) {
                binding.titleBar.title = getString(R.string.bookshelf)
                binding.refreshLayout.isEnabled = true
                enableRefresh = true
                onlyUpdateRead = false
            }
        } else {
            bookGroups.firstOrNull {
                groupId == it.groupId
            }?.let {
                binding.titleBar.title = "${getString(R.string.bookshelf)}(${it.groupName})"
                binding.refreshLayout.isEnabled = it.enableRefresh
                enableRefresh = it.enableRefresh
                onlyUpdateRead = it.onlyUpdateRead
            }
        }
        booksFlowJob?.cancel()
        booksFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            val snapshotKey = currentComposeSnapshotKey()
            restoreComposeSnapshot(snapshotKey)
            val collectionsFlow = if (groupId == BookGroup.IdRoot) {
                appDb.bookCollectionDao.flowRootCollections()
            } else {
                flowOf(emptyList())
            }
            combine(
                appDb.bookDao.flowShelfByGroup(groupId),
                collectionsFlow
            ) { list, collections ->
                val sortedList = sortShelfDisplays(list, AppConfig.getBookSortByGroupId(groupId))
                val collectionUiItems = collections.map { withItems ->
                    BookshelfCollectionItemUi(
                        collection = withItems.collection,
                        bookCount = withItems.books.size + withItems.childCollections.size,
                        previewBooks = appDb.bookCollectionDao.previewBooksInCollection(
                            withItems.collection.collectionId,
                            4
                        )
                    )
                }
                val items = collectionUiItems + buildBookshelfItems(
                    groups = bookGroups,
                    books = sortedList,
                    isRootGroup = groupId == BookGroup.IdRoot,
                    groupId = groupId,
                    isUpdating = ::isUpdate,
                    localChangedUrls = computeLocalChangedBookUrls(sortedList)
                )
                sortedList to items
            }.flowWithLifecycleAndDatabaseChangeFirst(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.BOOK_TABLE_NAME
            ).catch {
                AppLog.put("书架更新出错", it)
            }.conflate().flowOn(Dispatchers.Default).collect { (list, items) ->
                shelfDisplays = list
                //保存本轮「本地文件已更新」的书目，供 updateComposeItems 等重建路径复用
                localChangedUrls = items
                    .filterIsInstance<BookshelfBookItemUi>()
                    .filter { it.localFileChanged }
                    .mapTo(hashSetOf()) { it.display.bookUrl }
                books = list.map { it.toMinimalBook() }
                collectionItems = items.filterIsInstance<BookshelfCollectionItemUi>()
                applyComposeItems(items)
                warmUpShelfCovers(list)
                composeDataVersion++
                itemCount = getItemCount()
                binding.tvEmptyMsg.isGone = itemCount > 0
                binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
                saveComposeSnapshot(currentComposeSnapshotKey(), items)
                delay(100)
            }
        }
    }

    fun back(): Boolean {
        if (groupId != BookGroup.IdRoot) {
            switchGroup(BookGroup.IdRoot)
            return true
        }
        return false
    }

    fun switchToGroupId(targetGroupId: Long) {
        switchGroup(targetGroupId)
    }

    override fun onQueryTextSubmit(query: String?): Boolean {
        SearchActivity.start(requireContext(), query)
        return false
    }

    override fun onQueryTextChange(newText: String?): Boolean {
        return false
    }

    override fun gotoTop() {
        composeScrollToTopTick++
    }

    private fun isUpdate(bookUrl: String): Boolean {
        return activityViewModel.isUpdate(bookUrl)
    }

    private fun updateComposeItems() {
        updateComposeItems(shelfDisplays)
    }

    private fun updateComposeItems(list: List<BookShelfDisplay>) {
        val collectionUiItems = if (groupId == BookGroup.IdRoot) collectionItems else emptyList()
        applyComposeItems(
            collectionUiItems + buildBookshelfItems(
                groups = bookGroups,
                books = list,
                isRootGroup = groupId == BookGroup.IdRoot,
                groupId = groupId,
                isUpdating = ::isUpdate,
                localChangedUrls = localChangedUrls
            )
        )
        composeDataVersion++
    }

    private fun applyComposeItems(items: List<BookshelfItemUi>) {
        val folderGroups = items.mapNotNull { (it as? BookshelfFolderItemUi)?.group }
        if (folderGroups.isNotEmpty()) {
            CoverCollectionManager.preAssignGroupNameMatches(folderGroups)
        }
        composeItems = items
    }

    private fun currentComposeSnapshotKey(): String {
        return BookshelfSnapshotStore.buildKey(
            style = "style2",
            groupId = groupId,
            sort = AppConfig.getBookSortByGroupId(groupId),
            tagFilter = "",
            groups = bookGroups
        )
    }

    private fun restoreComposeSnapshot(snapshotKey: String) {
        BookshelfSnapshotStore.getMemory(snapshotKey)?.let { items ->
            applyComposeSnapshot(snapshotKey, items)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch(IO) {
            val items = BookshelfSnapshotStore.read(snapshotKey) ?: return@launch
            withContext(Dispatchers.Main) {
                if (!isAdded || currentComposeSnapshotKey() != snapshotKey || composeItems.isNotEmpty()) {
                    return@withContext
                }
                applyComposeSnapshot(snapshotKey, items)
            }
        }
    }

    private fun applyComposeSnapshot(
        snapshotKey: String,
        items: List<BookshelfItemUi>
    ) {
        if (currentComposeSnapshotKey() != snapshotKey || items.isEmpty()) {
            return
        }
        applyComposeItems(items)
        shelfDisplays = items.mapNotNull { (it as? BookshelfBookItemUi)?.display }
        books = shelfDisplays.map { it.toMinimalBook() }
        composeDataVersion++
        itemCount = items.size
        binding.tvEmptyMsg.isGone = itemCount > 0
        binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
    }

    private fun saveComposeSnapshot(
        snapshotKey: String,
        items: List<BookshelfItemUi>
    ) {
        viewLifecycleOwner.lifecycleScope.launch(IO) {
            BookshelfSnapshotStore.save(snapshotKey, items)
        }
    }

    private fun onComposeItemClick(item: BookshelfItemUi) {
        when (item) {
            is BookshelfBookItemUi -> startActivityForBook(item.display.toMinimalBook())
            is BookshelfCollectionItemUi -> startActivity<BookCollectionActivity> {
                putExtra("collectionId", item.collection.collectionId)
            }
            is BookshelfFolderItemUi -> {
                switchGroup(item.group.groupId)
            }
        }
    }

    private fun switchGroup(targetGroupId: Long) {
        if (groupId == targetGroupId) {
            return
        }
        groupId = targetGroupId
        composeGroupId = targetGroupId
        composePendingScrollRestoreGroupId = targetGroupId
        composeItems = emptyList()
        composeDataVersion = 0
        composeCanScrollBackward = false
        binding.tvEmptyMsg.isGone = true
        initBooksData()
    }

    private fun onComposeItemLongClick(item: BookshelfItemUi) {
        when (item) {
            is BookshelfBookItemUi -> lifecycleScope.launch {
                val book = withContext(IO) { appDb.bookDao.getBook(item.display.bookUrl) } ?: return@launch
                BookInfoNavigator.open(requireContext(), book)
            }
            is BookshelfCollectionItemUi -> startActivity<BookCollectionActivity> {
                putExtra("collectionId", item.collection.collectionId)
            }
            is BookshelfFolderItemUi -> showDialogFragment(GroupEditDialog(item.group))
        }
    }

    fun getItemCount(): Int {
        return if (groupId == BookGroup.IdRoot) {
            bookGroups.size + books.size
        } else {
            books.size
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun observeLiveBus() {
        super.observeLiveBus()
        observeEvent<String>(EventBus.UP_BOOKSHELF) {
            updateComposeItemUpdating(it)
        }
        observeEvent<String>(EventBus.BOOKSHELF_REFRESH) {
            bookshelfMargin = AppConfig.bookshelfMargin
            composeListItemStyle = AppConfig.bookshelfListItemStyle
            composeListIntroLines = AppConfig.bookshelfListIntroLines
            showHeroSpotlight = UiAestheticPrefs.bookshelfHeroSpotlight
            updateComposeItems()
        }
        observeEvent<String>(EventBus.BOOKSHELF_STRUCTURE_CHANGED) {
            rebuildBookshelfContent()
        }
        observeEvent<Boolean>(EventBus.MAIN_APPEARANCE_KIT_CHANGED) {
            scheduleAppearanceRefresh()
        }
        observeEvent<Boolean>(EventBus.MAIN_THEME_BACKGROUND_CHANGED) {
            scheduleAppearanceRefresh()
        }
    }

    private fun scheduleAppearanceRefresh() {
        val rootView = view ?: return
        rootView.removeCallbacks(appearanceRefreshRunnable)
        rootView.post(appearanceRefreshRunnable)
    }

    private fun refreshAppearanceNow() {
        val rootView = view ?: return
        if (!isAdded) return
        val ctx = requireContext()
        if (!AppConfig.isEInkMode && ThemeConfig.hasUsableBgImage(ctx)) {
            ViewCompat.setBackgroundTintList(rootView, null)
            rootView.background = null
        }
        val pageShowsWallpaper = (activity as? BaseActivity<*>)?.showsWallpaperBehindContent
            ?: (!AppConfig.isEInkMode && ThemeConfig.hasUsableBgImage(ctx))
        binding.titleBar.applyAutoWallpaperGlass(pageShowsWallpaper)
        val titleColor = ctx.titleTextColor
        val titleTf = ctx.titleTypeface()
        binding.titleBar.setTextColor(titleColor)
        binding.titleBar.setColorFilter(titleColor)
        binding.titleBar.toolbar.children.filterIsInstance<TextView>().forEach {
            it.typeface = titleTf
            it.setTextColor(titleColor)
        }
        binding.refreshLayout.setColorSchemeColors(accentColor)
        binding.root.applyUiBodyTypefaceDeep(ctx.uiTypeface())
        bookshelfMargin = AppConfig.bookshelfMargin
        composeListItemStyle = AppConfig.bookshelfListItemStyle
        composeListIntroLines = AppConfig.bookshelfListIntroLines
        showHeroSpotlight = UiAestheticPrefs.bookshelfHeroSpotlight
        composeAppearanceVersion++
    }

    private fun rebuildBookshelfContent() {
        if (!isAdded) return
        val targetGroupId = groupId
        dismissBookshelfTransientUi()
        bookshelfLayout = AppConfig.bookshelfLayout.coerceIn(0, 6)
        bookshelfMargin = AppConfig.bookshelfMargin
        composeListItemStyle = AppConfig.bookshelfListItemStyle
        composeListIntroLines = AppConfig.bookshelfListIntroLines
        showHeroSpotlight = UiAestheticPrefs.bookshelfHeroSpotlight
        composeScrollPositions.clear()
        composeItems = emptyList()
        composeCanScrollBackward = false
        composePendingScrollRestoreGroupId = targetGroupId
        composeDataVersion = 0
        composeGroupId = targetGroupId
        bindRefreshScrollCallback()
        binding.tvEmptyMsg.isGone = true
        initBooksData()
    }

    private fun updateComposeItemUpdating(bookUrl: String) {
        composeItems = updateBookshelfItemUpdating(
            items = composeItems,
            bookUrl = bookUrl,
            isUpdating = ::isUpdate
        )
    }

    private fun sortShelfDisplays(
        list: List<BookShelfDisplay>,
        sort: Int
    ): List<BookShelfDisplay> {
        return when (sort) {
            1 -> list.sortedByDescending { it.latestChapterTime }
            2 -> list.sortedWith { o1, o2 -> o1.name.cnCompare(o2.name) }
            3 -> list.sortedBy { it.order }
            4 -> list.sortedByDescending { max(it.latestChapterTime, it.durChapterTime) }
            else -> list.sortedByDescending { it.durChapterTime }
        }
    }
}
