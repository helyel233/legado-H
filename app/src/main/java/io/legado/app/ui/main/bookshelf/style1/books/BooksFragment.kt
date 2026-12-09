package io.legado.app.ui.main.bookshelf.style1.books

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.annotation.SuppressLint
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.isGone
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerView.Adapter.StateRestorationPolicy
import io.legado.app.R
import io.legado.app.base.BaseFragment
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.databinding.FragmentBooksBinding
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.book.SmartGroupEngine
import io.legado.app.help.config.AppConfig
import io.legado.app.help.CoverWarmup
import splitties.init.appCtx
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.book.info.BookInfoNavigator
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.main.MainViewModel
import io.legado.app.ui.main.MainActivity
import io.legado.app.ui.main.bookshelf.BookCollectionActivity
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfCollectionItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfGridItem
import io.legado.app.ui.main.bookshelf.compose.BookshelfItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfListItem
import io.legado.app.ui.main.bookshelf.compose.BookshelfListItemStyle
import io.legado.app.ui.main.bookshelf.compose.BookshelfSnapshotStore
import io.legado.app.ui.main.bookshelf.compose.buildBookshelfItems
import io.legado.app.ui.main.bookshelf.compose.computeLocalChangedBookUrls
import io.legado.app.ui.main.bookshelf.compose.rememberBookshelfListRenderConfig
import io.legado.app.ui.main.bookshelf.compose.updateBookshelfItemUpdating
import io.legado.app.ui.widget.compose.ComposeLazyGridFastScroller
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.cnCompare
import io.legado.app.utils.applyMainBottomBarPadding
import io.legado.app.utils.dpToPx
import io.legado.app.utils.flowWithLifecycleAndDatabaseChangeFirst
import io.legado.app.utils.observeEvent
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * 书架界面
 */
class BooksFragment() : BaseFragment(R.layout.fragment_books) {

    constructor(position: Int, group: BookGroup) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        bundle.putLong("groupId", group.groupId)
        bundle.putInt("bookSort", group.getRealBookSort())
        bundle.putBoolean("enableRefresh", group.enableRefresh)
        bundle.putBoolean("onlyUpdateRead", group.onlyUpdateRead)
        arguments = bundle
    }

    private val binding by viewBinding(FragmentBooksBinding::bind)
    private val activityViewModel by activityViewModels<MainViewModel>()
    private val bookshelfLayout by lazy { AppConfig.bookshelfLayout }
    private var booksFlowJob: Job? = null
    var position = 0
        private set
    var groupId = -1L
        private set
    var bookSort = 0
        private set
    var structureVersion = 0
    private var upLastUpdateTimeJob: Job? = null
    private var enableRefresh = true
    private var onlyUpdateRead = false
    private var stateInitialized = false
    private var bookTagFilter = ""
    private var bookshelfMargin by mutableIntStateOf(AppConfig.bookshelfMargin)
    private var itemCount = 0
    private var totalRows = 0
    private var topOverlaySpace by mutableStateOf(0)
    private var topOverlayEnabled by mutableStateOf(false)
    private val useComposeList get() = bookshelfLayout < 2
    private val useComposeGrid get() = bookshelfLayout >= 2
    private val useComposeBookshelf get() = useComposeList || useComposeGrid
    private var composeItems by mutableStateOf<List<BookshelfItemUi>>(emptyList())
    private var collectionItems by mutableStateOf<List<BookshelfCollectionItemUi>>(emptyList())
    private var shelfDisplays: List<BookShelfDisplay> = emptyList()
    private var localChangedUrls: Set<String> = emptySet()
    private var composeCanScrollBackward by mutableStateOf(false)
    private var composeScrollToTopTick by mutableStateOf(0)
    private var composeImmediateScrollToTopTick by mutableStateOf(0)
    private var composeListItemStyle by mutableIntStateOf(AppConfig.bookshelfListItemStyle)
    private var composeListIntroLines by mutableIntStateOf(AppConfig.bookshelfListIntroLines)
    private var composeAppearanceVersion by mutableIntStateOf(0)
    private var scrollToTopWhenReturnFromRead = false

    private fun ensureArgsInitialized() {
        if (stateInitialized) return
        arguments?.let {
            position = it.getInt("position", position)
            groupId = it.getLong("groupId", groupId)
            bookSort = it.getInt("bookSort", bookSort)
            enableRefresh = it.getBoolean("enableRefresh", enableRefresh)
            onlyUpdateRead = it.getBoolean("onlyUpdateRead", onlyUpdateRead)
        }
        stateInitialized = true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        ensureArgsInitialized()
        outState.putInt("position", position)
        outState.putLong("groupId", groupId)
        outState.putInt("bookSort", bookSort)
        outState.putBoolean("enableRefresh", enableRefresh)
        outState.putBoolean("onlyUpdateRead", onlyUpdateRead)
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        if (savedInstanceState != null) {
            position = savedInstanceState.getInt("position", position)
            groupId = savedInstanceState.getLong("groupId", groupId)
            bookSort = savedInstanceState.getInt("bookSort", bookSort)
            enableRefresh = savedInstanceState.getBoolean("enableRefresh", enableRefresh)
            onlyUpdateRead = savedInstanceState.getBoolean("onlyUpdateRead", onlyUpdateRead)
            stateInitialized = true
        } else {
            ensureArgsInitialized()
        }
        binding.refreshLayout.isEnabled = enableRefresh
        initRecyclerView()
        upRecyclerData()
        // 数据流可能已死亡或被门控挂起且永不投递：每次回到 RESUMED 且书架仍为空时重启数据流
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (composeItems.isEmpty() && booksFlowJob?.isActive != true) {
                    upRecyclerData()
                }
            }
        }
        initEmptyShelfGuide()
    }

    /**
     * 空书架引导：点击空态文案，提供"导入书源 / 添加本地书籍"两个入口，
     * 缓解新用户装完是空壳不知道从哪开始的问题。
     */
    private fun initEmptyShelfGuide() {
        binding.tvEmptyMsg.setOnClickListener {
            showComposeConfirmDialog(
                title = getString(R.string.bookshelf_empty),
                message = getString(R.string.bookshelf_empty_guide),
                positiveText = getString(R.string.import_book_source),
                negativeText = getString(R.string.import_local),
                onPositive = {
                    startActivity<io.legado.app.ui.book.source.manage.BookSourceActivity>()
                },
                onNegative = {
                    startActivity<io.legado.app.ui.book.import.local.ImportBookActivity>()
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (scrollToTopWhenReturnFromRead) {
            scrollToTopWhenReturnFromRead = false
            binding.root.post {
                scrollBookshelfToTop(immediate = true)
            }
        }
    }

    private fun initRecyclerView() {
        binding.rvBookshelf.setEdgeEffectColor(primaryColor)
        binding.rvBookshelf.clipToPadding = false
        binding.rvBookshelf.applyMainBottomBarPadding()
        upFastScrollerBar()
        binding.refreshLayout.setColorSchemeColors(accentColor)
        bindRefreshScrollCallback()
        applyTopOverlaySpace()
        binding.refreshLayout.setOnRefreshListener {
            binding.refreshLayout.isRefreshing = false
            activityViewModel.upToc(getBooks(), onlyUpdateRead)
        }
        binding.rvBookshelf.isGone = useComposeBookshelf
        binding.composeBookshelf.isGone = !useComposeBookshelf
        if (useComposeBookshelf) {
            initComposeBookshelf()
            startLastUpdateTimeJob()
            return
        }
        if (bookshelfLayout >= 2) {
            binding.rvBookshelf.layoutManager = GridLayoutManager(context, bookshelfLayout)
            binding.rvBookshelf.setRecycledViewPool(activityViewModel.booksGridRecycledViewPool)
        } else {
            binding.rvBookshelf.layoutManager = LinearLayoutManager(context)
            binding.rvBookshelf.setRecycledViewPool(activityViewModel.booksListRecycledViewPool)
        }
        /**
         * 应该是当初没有使用override val keepScrollPosition = true 加的代码
         * 最近阅读插入顶部时会造成滚动
         * 但是采用keepScrollPosition = true复原滚动后,代码就多余了
         * 采用下面代码反而会向上多滚动一个行
         * 再加上2025/12/19代码,因为下面的代码会出现很奇怪的自动滚动到顶部现象,没理出原因,注释掉下面代码
         * **/
//        booksAdapter.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
//            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
//                val layoutManager = binding.rvBookshelf.layoutManager
//                if (positionStart == 0 && itemCount == 1 && layoutManager is LinearLayoutManager) {
//                    val scrollTo = layoutManager.findFirstVisibleItemPosition() - itemCount
//                    binding.rvBookshelf.scrollToPosition(max(0, scrollTo))
//                }
//            }
//
//            override fun onItemRangeMoved(fromPosition: Int, toPosition: Int, itemCount: Int) {
//                val layoutManager = binding.rvBookshelf.layoutManager
//                if (toPosition == 0 && itemCount == 1 && layoutManager is LinearLayoutManager) {
//                    val scrollTo = layoutManager.findFirstVisibleItemPosition() - itemCount
//                    binding.rvBookshelf.scrollToPosition(max(0, scrollTo))
//                }
//            }
//        })
        binding.rvBookshelf.addItemDecoration( object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(
                outRect: Rect,
                view: View,
                parent: RecyclerView,
                state: RecyclerView.State
            ) {
                val position = parent.getChildAdapterPosition(view)
                val topExtra = if (topOverlayEnabled) {
                    0
                } else {
                    resources.getDimensionPixelSize(R.dimen.bookshelf_content_margin_top)
                }
                if (bookshelfLayout >= 2) {
                    val spanCount = bookshelfLayout
                    val rowIndex = position / spanCount
                    when (rowIndex) {
                        0 -> { //第一行加额外上边距
                            outRect.set(bookshelfMargin, bookshelfMargin + topExtra, bookshelfMargin, bookshelfMargin)
                        }
                        totalRows - 1 -> { //最后一行加额外下边距
                            outRect.set(bookshelfMargin, bookshelfMargin, bookshelfMargin, bookshelfMargin)
                        }
                        else -> {
                            outRect.set(bookshelfMargin, bookshelfMargin, bookshelfMargin, bookshelfMargin)
                        }
                    }
                } else {
                    when (position) {
                        0 -> {
                            outRect.set(0, bookshelfMargin + topExtra, 0, bookshelfMargin)
                        }
                        itemCount - 1 -> {
                            outRect.set(0, bookshelfMargin, 0, bookshelfMargin)
                        }
                        else -> {
                            outRect.set(0, bookshelfMargin, 0, bookshelfMargin)
                        }
                    }
                }
            }
        })
        startLastUpdateTimeJob()
    }

    private fun bindRefreshScrollCallback() {
        binding.refreshLayout.setOnChildScrollUpCallback { _, _ ->
            if (useComposeBookshelf) {
                composeCanScrollBackward
            } else {
                binding.rvBookshelf.canScrollVertically(-1)
            }
        }
    }

    private fun initComposeBookshelf() {
        if (!useComposeBookshelf) return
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
        // 整页算一次玻璃签名并下传给 BookshelfGridItem：标签用的是同一份签名，
        // 逐项各注册一个偏好监听会让滚动反复建销监听器
        val glassSignature = rememberGlassConfigSignature()
        val canScrollBackward by remember {
            derivedStateOf {
                gridState.firstVisibleItemIndex > 0 ||
                        gridState.firstVisibleItemScrollOffset > 0
            }
        }
        val marginDp = with(LocalDensity.current) { bookshelfMargin.toDp() }
        val topExtraDp = with(LocalDensity.current) {
            val topExtra = if (topOverlayEnabled) {
                topOverlaySpace + resources.getDimensionPixelSize(R.dimen.bookshelf_top_overlay_gap)
            } else {
                resources.getDimensionPixelSize(R.dimen.bookshelf_content_margin_top)
            }
            topExtra.toDp()
        }
        val lazyModifier = if (topOverlayEnabled) {
            Modifier
                .fillMaxSize()
                .padding(top = topExtraDp)
                .clipToBounds()
        } else {
            Modifier.fillMaxSize()
        }
        val contentTopPadding = if (topOverlayEnabled) {
            marginDp
        } else {
            topExtraDp + marginDp
        }
        val bottomBarPadding = with(LocalDensity.current) {
            resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        LaunchedEffect(canScrollBackward) {
            composeCanScrollBackward = canScrollBackward
        }
        LaunchedEffect(composeImmediateScrollToTopTick) {
            if (composeImmediateScrollToTopTick > 0) {
                gridState.scrollToItem(0)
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
                    columns = GridCells.Fixed(bookshelfLayout.coerceAtLeast(2)),
                    state = gridState,
                    modifier = lazyModifier,
                    contentPadding = PaddingValues(
                        start = 8.dp,
                        top = contentTopPadding,
                        end = 8.dp,
                        bottom = marginDp + bottomBarPadding + 12.dp
                    )
                ) {
                    items(
                        items = composeItems,
                        key = { it.key },
                        contentType = { it.contentType }
                    ) { item ->
                        BookshelfGridItem(
                            item = item,
                            glassSignature = glassSignature,
                            modifier = Modifier.padding(marginDp.coerceAtLeast(2.dp)),
                            fragment = this@BooksFragment,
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
        val canScrollBackward by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 ||
                        listState.firstVisibleItemScrollOffset > 0
            }
        }
        val marginDp = with(LocalDensity.current) { bookshelfMargin.toDp() }
        val topExtraDp = with(LocalDensity.current) {
            val topExtra = if (topOverlayEnabled) {
                topOverlaySpace + resources.getDimensionPixelSize(R.dimen.bookshelf_top_overlay_gap)
            } else {
                resources.getDimensionPixelSize(R.dimen.bookshelf_content_margin_top)
            }
            topExtra.toDp()
        }
        val lazyModifier = if (topOverlayEnabled) {
            Modifier
                .fillMaxSize()
                .padding(top = topExtraDp)
                .clipToBounds()
        } else {
            Modifier.fillMaxSize()
        }
        val contentTopPadding = if (topOverlayEnabled) {
            marginDp
        } else {
            topExtraDp + marginDp
        }
        val bottomBarPadding = with(LocalDensity.current) {
            resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        val renderConfig = rememberBookshelfListRenderConfig()
        val glassSignature = rememberGlassConfigSignature()
        LaunchedEffect(canScrollBackward) {
            composeCanScrollBackward = canScrollBackward
        }
        LaunchedEffect(composeImmediateScrollToTopTick) {
            if (composeImmediateScrollToTopTick > 0) {
                listState.scrollToItem(0)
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
                    modifier = lazyModifier,
                    contentPadding = PaddingValues(
                        start = listHorizontalPadding,
                        top = contentTopPadding,
                        end = listHorizontalPadding,
                        bottom = marginDp + bottomBarPadding + 12.dp
                    )
                ) {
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
                            fragment = this@BooksFragment,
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

    fun setTopOverlaySpace(space: Int, overlay: Boolean) {
        topOverlaySpace = space
        topOverlayEnabled = overlay
        view?.post {
            applyTopOverlaySpace()
        }
    }

    private fun applyTopOverlaySpace() {
        if (view == null) return
        if (useComposeBookshelf) {
            binding.rvBookshelf.clipToPadding = true
            binding.rvBookshelf.setPadding(
                binding.rvBookshelf.paddingLeft,
                0,
                binding.rvBookshelf.paddingRight,
                binding.rvBookshelf.paddingBottom
            )
            if (topOverlayEnabled) {
                binding.refreshLayout.setProgressViewOffset(
                    true,
                    (topOverlaySpace - 28.dpToPx()).coerceAtLeast(0),
                    topOverlaySpace + 56.dpToPx()
                )
            } else {
                binding.refreshLayout.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
            }
            return
        }
        val topGap = if (topOverlayEnabled) {
            resources.getDimensionPixelSize(R.dimen.bookshelf_top_overlay_gap)
        } else {
            0
        }
        binding.rvBookshelf.clipToPadding = true
        binding.rvBookshelf.setPadding(
            binding.rvBookshelf.paddingLeft,
            if (topOverlayEnabled) topOverlaySpace + topGap else 0,
            binding.rvBookshelf.paddingRight,
            binding.rvBookshelf.paddingBottom
        )
        if (topOverlayEnabled) {
            binding.refreshLayout.setProgressViewOffset(
                true,
                (topOverlaySpace - 28.dpToPx()).coerceAtLeast(0),
                topOverlaySpace + 56.dpToPx()
            )
        } else {
            binding.refreshLayout.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
        }
        binding.rvBookshelf.invalidateItemDecorations()
    }

    private fun upFastScrollerBar() {
        if (useComposeBookshelf) {
            binding.rvBookshelf.setFastScrollEnabled(false)
            return
        }
        val showBookshelfFastScroller = AppConfig.showBookshelfFastScroller
        binding.rvBookshelf.setFastScrollEnabled(showBookshelfFastScroller)
        if (showBookshelfFastScroller) {
            binding.rvBookshelf.scrollBarSize = 0
        } else {
            binding.rvBookshelf.scrollBarSize =
                ViewConfiguration.get(requireContext()).scaledScrollBarSize
        }
    }

    fun updatePosition(newPosition: Int) {
        ensureArgsInitialized()
        val wasRoot = position == 0
        position = newPosition
        val isRoot = position == 0
        if (wasRoot != isRoot && isAdded && view != null) {
            upRecyclerData()
        }
    }

    fun upBookSort(sort: Int) {
        ensureArgsInitialized()
        bookSort = sort
        if (!isAdded || view == null) return
        binding.root.post {
            if (!isAdded || view == null) return@post
            upRecyclerData()
        }
    }

    fun setEnableRefresh(enable: Boolean) {
        ensureArgsInitialized()
        enableRefresh = enable
        if (!isAdded || view == null) return
        binding.refreshLayout.isEnabled = enable
    }

    fun setBookTagFilter(tag: String) {
        val normalized = tag.trim()
        if (bookTagFilter == normalized) return
        bookTagFilter = normalized
        if (!isAdded || view == null) return
        upRecyclerData()
    }

    /**
     * 更新书籍列表信息
     */
    private fun upRecyclerData() {
        booksFlowJob?.cancel()
        booksFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            if (useComposeBookshelf) {
                val snapshotKey = currentComposeSnapshotKey()
                restoreComposeSnapshot(snapshotKey)
                val collectionsFlow = if (position == 0) {
                    appDb.bookCollectionDao.flowRootCollections()
                } else {
                    flowOf(emptyList())
                }
                combine(
                    appDb.bookDao.flowShelfByGroup(groupId),
                    collectionsFlow
                ) { list, collections ->
                    val sortedList = sortShelfDisplays(list, bookSort)
                    val filteredList = if (bookTagFilter.isBlank()) {
                        sortedList
                    } else {
                        sortedList.filter { it.hasCustomTag(bookTagFilter) }
                    }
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
                    Triple(
                        sortedList,
                        filteredList,
                        collectionUiItems + buildBookshelfItems(
                            groups = emptyList(),
                            books = filteredList,
                            isRootGroup = false,
                            groupId = groupId,
                            isUpdating = ::isUpdate,
                            localChangedUrls = computeLocalChangedBookUrls(filteredList)
                        )
                    )
                }.flowWithLifecycleAndDatabaseChangeFirst(
                    viewLifecycleOwner.lifecycle,
                    Lifecycle.State.RESUMED,
                    AppDatabase.BOOK_TABLE_NAME
                ).catch {
                    AppLog.put("涔︽灦鏇存柊鍑洪敊", it)
                }.conflate().flowOn(Dispatchers.Default).collect { (allBooks, list, items) ->
                    shelfDisplays = list
                    //保存本轮「本地文件已更新」的书目，供 updateComposeItems 等重建路径复用
                    localChangedUrls = items
                        .filterIsInstance<BookshelfBookItemUi>()
                        .filter { it.localFileChanged }
                        .mapTo(hashSetOf()) { it.display.bookUrl }
                    collectionItems = items.filterIsInstance<BookshelfCollectionItemUi>()
                    (parentFragment as? io.legado.app.ui.main.bookshelf.style1.BookshelfFragment1)
                        ?.onShelfDisplaysChanged(groupId, allBooks)
                    itemCount = list.size
                    val spanCount = bookshelfLayout
                    if (spanCount >= 2) {
                        totalRows = if (itemCount % spanCount == 0) itemCount / spanCount else itemCount / spanCount + 1
                    }
                    binding.tvEmptyMsg.isGone = itemCount > 0
                    binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
                    composeItems = items
                    saveComposeSnapshot(snapshotKey, items)
                    warmUpShelfCovers(list)
                    delay(100)
                }
                return@launch
            }
            appDb.bookDao.flowByGroup(groupId).map { list ->
                //排序
                when (bookSort) {
                    1 -> list.sortedByDescending { it.latestChapterTime }
                    2 -> list.sortedWith { o1, o2 ->
                        o1.name.cnCompare(o2.name)
                    }

                    3 -> list.sortedBy { it.order }

                    // 综合排序 issue #3192
                    4 -> list.sortedByDescending {
                        max(it.latestChapterTime, it.durChapterTime)
                    }
                    // 按作者排序
                    5 -> list.sortedWith { o1, o2 ->
                        o1.author.cnCompare(o2.author)
                    }

                    else -> list.sortedByDescending { it.durChapterTime }
                }
            }.map { list ->
                val filteredList = if (bookTagFilter.isBlank()) {
                    list
                } else {
                    list.filter { it.hasCustomTag(bookTagFilter) }
                }
                list to filteredList
            }.flowWithLifecycleAndDatabaseChangeFirst(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.BOOK_TABLE_NAME
            ).catch {
                AppLog.put("书架更新出错", it)
            }.conflate().flowOn(Dispatchers.Default).collect { (allBooks, list) ->
                (parentFragment as? io.legado.app.ui.main.bookshelf.style1.BookshelfFragment1)
                    ?.onBooksChanged(groupId, allBooks)
                itemCount = list.size
                val spanCount = bookshelfLayout
                if (spanCount >= 2) {
                    totalRows = if (itemCount % spanCount == 0) itemCount / spanCount else itemCount / spanCount + 1
                }
                binding.tvEmptyMsg.isGone = itemCount > 0
                binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
                updateComposeItems(list.map { it.toShelfDisplay() })
                delay(100)
            }
        }
    }

    private fun startLastUpdateTimeJob() {
        upLastUpdateTimeJob?.cancel()
        if (!AppConfig.showLastUpdateTime || !useComposeList) {
            return
        }
        upLastUpdateTimeJob = viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (isActive) {
                    updateComposeItems(shelfDisplays)
                    delay(30 * 1000)
                }
            }
        }
    }

    fun getBooks(): List<Book> {
        return shelfDisplays.map { it.toMinimalBook() }
    }

    /**
     * 在列表数据 collect 到、首帧渲染之前，先把前几本书的封面解码进进程缓存。
     *
     * 放在这里而不是各自的 BookCoverImage 里，是因为首屏 N 个封面各自异步解码，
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

    private fun BookShelfDisplay.hasCustomTag(tag: String): Boolean {
        return BookTagHelper.has(customTag, tag)
    }

    private fun Book.hasCustomTag(tag: String): Boolean {
        return BookTagHelper.has(customTag, tag)
    }

    fun gotoTop() {
        scrollBookshelfToTop(immediate = false)
    }

    private fun scrollBookshelfToTop(immediate: Boolean) {
        if (!isAdded || view == null) return
        if (useComposeBookshelf) {
            if (immediate) {
                composeImmediateScrollToTopTick++
            } else {
                composeScrollToTopTick++
            }
            return
        }
        if (immediate || AppConfig.isEInkMode) {
            binding.rvBookshelf.scrollToPosition(0)
        } else {
            binding.rvBookshelf.smoothScrollToPosition(0)
        }
    }

    fun getBooksCount(): Int {
        return composeItems.size
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (useComposeBookshelf) {
            composeItems = emptyList()
            composeCanScrollBackward = false
            return
        }
        /**
         * 将 RecyclerView 中的视图全部回收到 RecycledViewPool 中
         */
        binding.rvBookshelf.setItemViewCacheSize(0)
        binding.rvBookshelf.adapter = null
    }

    private fun open(book: Book) {
        scrollToTopWhenReturnFromRead = AppConfig.bookshelfReturnToTopAfterRead
        startActivityForBook(book)
    }

    private fun openBookInfo(book: Book) {
        // 查库是挂起操作，期间 Fragment 可能已 detach：requireContext() 会抛
        // IllegalStateException，这里用可空 context 兜住
        val ctx = context ?: return
        BookInfoNavigator.open(ctx, book)
    }

    private fun isUpdate(bookUrl: String): Boolean {
        return activityViewModel.isUpdate(bookUrl)
    }

    private fun updateComposeItems(list: List<BookShelfDisplay>) {
        composeItems = collectionItems + buildBookshelfItems(
            groups = emptyList(),
            books = list,
            isRootGroup = false,
            groupId = groupId,
            isUpdating = ::isUpdate,
            localChangedUrls = localChangedUrls
        )
    }

    private fun currentComposeSnapshotKey(): String {
        return BookshelfSnapshotStore.buildKey(
            style = "style1",
            groupId = groupId,
            sort = bookSort,
            tagFilter = bookTagFilter,
            groups = emptyList()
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
        composeItems = items
        shelfDisplays = items.mapNotNull { (it as? BookshelfBookItemUi)?.display }
        itemCount = shelfDisplays.size
        val spanCount = bookshelfLayout
        if (spanCount >= 2) {
            totalRows = if (itemCount % spanCount == 0) {
                itemCount / spanCount
            } else {
                itemCount / spanCount + 1
            }
        }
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
            is BookshelfCollectionItemUi -> startActivity<BookCollectionActivity> {
                putExtra("collectionId", item.collection.collectionId)
            }

            else -> (item as? BookshelfBookItemUi)?.display?.toMinimalBook()?.let(::open)
        }
    }

    private fun onComposeItemLongClick(item: BookshelfItemUi) {
        val bookUrl = (item as? BookshelfBookItemUi)?.display?.bookUrl ?: return
        lifecycleScope.launch {
            val book = withContext(IO) { appDb.bookDao.getBook(bookUrl) } ?: return@launch
            openBookInfo(book)
        }
    }

    fun refreshAppearance() {
        if (!isAdded || view == null) return
        binding.refreshLayout.setColorSchemeColors(accentColor)
        binding.rvBookshelf.setEdgeEffectColor(primaryColor)
        binding.root.applyUiBodyTypefaceDeep(requireContext().uiTypeface())
        bookshelfMargin = AppConfig.bookshelfMargin
        composeListItemStyle = AppConfig.bookshelfListItemStyle
        composeListIntroLines = AppConfig.bookshelfListIntroLines
        if (useComposeBookshelf) {
            composeAppearanceVersion++
        }
    }

    private fun updateComposeItemUpdating(bookUrl: String) {
        composeItems = updateBookshelfItemUpdating(
            items = composeItems,
            bookUrl = bookUrl,
            isUpdating = ::isUpdate
        )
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
            updateComposeItems(shelfDisplays)
            startLastUpdateTimeJob()
            upFastScrollerBar()
            lifecycleScope.launch(IO) {
                SmartGroupEngine.autoRunIfNeeded()
            }
        }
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
            5 -> list.sortedWith { o1, o2 -> o1.author.cnCompare(o2.author) }
            else -> list.sortedByDescending { it.durChapterTime }
        }
    }

    private fun Book.toShelfDisplay(): BookShelfDisplay {
        return BookShelfDisplay(
            bookUrl = bookUrl,
            origin = origin,
            originName = originName,
            name = name,
            author = author,
            intro = intro,
            customIntro = customIntro,
            customTag = customTag,
            coverUrl = coverUrl,
            customCoverUrl = customCoverUrl,
            type = type,
            group = group,
            latestChapterTitle = latestChapterTitle,
            latestChapterTime = latestChapterTime,
            lastCheckCount = lastCheckCount,
            totalChapterNum = totalChapterNum,
            durChapterTitle = durChapterTitle,
            durChapterIndex = durChapterIndex,
            durChapterTime = durChapterTime,
            canUpdate = canUpdate,
            order = order,
            readConfig = readConfig
        )
    }
}
