package io.legado.app.ui.book.changesource

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle.State.STARTED
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.book.BookHelp
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.source.manage.BookSourceActivity
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.launch
import io.legado.app.utils.observeEvent
import io.legado.app.utils.setLayout
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import splitties.init.appCtx

class ChangeChapterSourceDialog() : ComposeDialogFragment() {

    constructor(name: String, author: String, chapterIndex: Int, chapterTitle: String) : this() {
        arguments = Bundle().apply {
            putString("name", name)
            putString("author", author)
            putInt("chapterIndex", chapterIndex)
            putString("chapterTitle", chapterTitle)
        }
    }

    private val callBack: CallBack? get() = activity as? CallBack
    private val viewModel: ChangeChapterSourceViewModel by viewModels()

    private var searchBooks by mutableStateOf<List<SearchBook>>(emptyList())
    private var isSearching by mutableStateOf(false)
    private var showSearch by mutableStateOf(false)
    private var searchQuery by mutableStateOf("")
    private var curBookUrl by mutableStateOf<String?>(null)
    private var scoreRevision by mutableStateOf(0)
    private var checkAuthor by mutableStateOf(AppConfig.changeSourceCheckAuthor)
    private var loadWordCount by mutableStateOf(AppConfig.changeSourceLoadWordCount)
    private var loadInfo by mutableStateOf(AppConfig.changeSourceLoadInfo)
    private var loadToc by mutableStateOf(AppConfig.changeSourceLoadToc)
    private var selectedGroup by mutableStateOf(AppConfig.searchGroup)
    private var groups by mutableStateOf<List<String>>(emptyList())

    private var showTocOverlay by mutableStateOf(false)
    private var isTocLoading by mutableStateOf(false)
    private var tocChapters by mutableStateOf<List<BookChapter>>(emptyList())
    private var durTocChapterIndex by mutableStateOf(0)
    private var tocScrollRequest by mutableStateOf(0)
    private var searchBook: SearchBook? = null

    private val editSourceResult =
        registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
            viewModel.startSearch()
        }

    private val contentSuccess: (content: String) -> Unit = contentSuccess@{
        if (!isViewAlive()) return@contentSuccess
        isTocLoading = false
        callBack?.replaceContent(it)
        dismissAllowingStateLoss()
    }

    private val searchFinishCallback: (isEmpty: Boolean) -> Unit = callback@{ isEmpty ->
        if (!isEmpty) return@callback
        val searchGroup = AppConfig.searchGroup
        if (searchGroup.isNotEmpty()) {
            val owner = viewLifecycleOwnerLiveData.value ?: return@callback
            owner.lifecycleScope.launch {
                if (!isAdded || isDetached) return@launch
                showComposeConfirmDialog(
                    title = appCtx.getString(R.string.ui_book_no_search_results),
                    message = appCtx.getString(
                        R.string.ui_book_no_results_group_switch_all_2,
                        searchGroup
                    ),
                    onPositive = {
                        AppConfig.searchGroup = ""
                        selectedGroup = ""
                        viewModel.startSearch()
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        setLayout(1f, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    override fun handleDialogBack(): Boolean {
        if (showTocOverlay) {
            showTocOverlay = false
            return true
        }
        return super.handleDialogBack()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.DIALOG,
                        corners = SurfaceCorners.ALL
                    )
                    val style = surfaceState.style
                    val listState = rememberLazyListState()
                    val tocListState = rememberLazyListState()
                    val scope = rememberCoroutineScope()
                    val firstBookUrl = searchBooks.firstOrNull()?.bookUrl
                    val currentScoreRevision = scoreRevision
                    val durOriginName = callBack?.oldBook?.originName.orEmpty()

                    LaunchedEffect(firstBookUrl) {
                        if (searchBooks.isNotEmpty()) {
                            listState.scrollToItem(0)
                        }
                    }

                    LaunchedEffect(tocScrollRequest) {
                        if (tocChapters.isNotEmpty()) {
                            tocListState.scrollToItem((durTocChapterIndex - 5).coerceAtLeast(0))
                        }
                    }

                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            ChangeSourceHeader(
                                title = viewModel.chapterTitle.ifEmpty { arguments?.getString("chapterTitle").orEmpty() },
                                subtitle = null,
                                showBack = false,
                                showSearch = showSearch,
                                searchQuery = searchQuery,
                                isSearching = isSearching,
                                style = style,
                                onBack = { dismissAllowingStateLoss() },
                                onToggleSearch = {
                                    if (showSearch) {
                                        showSearch = false
                                        if (searchQuery.isNotEmpty()) {
                                            searchQuery = ""
                                            viewModel.screen(null)
                                        }
                                    } else {
                                        showSearch = true
                                    }
                                },
                                onSearchQueryChange = { query ->
                                    searchQuery = query
                                    viewModel.screen(query)
                                },
                                onStartStopSearch = { viewModel.startOrStopSearch() },
                                onOpenMoreMenu = ::openMoreMenu
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (searchBooks.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.empty),
                                                color = style.secondaryText,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    } else {
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                        ) {
                                            items(
                                                items = searchBooks,
                                                key = { it.bookUrl }
                                            ) { item ->
                                                @Suppress("UNUSED_EXPRESSION")
                                                currentScoreRevision
                                                ChangeSourceItemRow(
                                                    item = item,
                                                    isCurrent = item.bookUrl == curBookUrl,
                                                    score = viewModel.getBookScore(item),
                                                    showWordCount = loadWordCount,
                                                    style = style,
                                                    onClick = { openToc(item) },
                                                    onLongClick = { showItemMenu(item) },
                                                    onSetScore = { score ->
                                                        viewModel.setBookScore(item, score)
                                                        scoreRevision++
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    ChangeSourceBottomBar(
                                        durText = durOriginName,
                                        style = style,
                                        onScrollToDur = {
                                            val idx =
                                                searchBooks.indexOfFirst { it.bookUrl == curBookUrl }
                                            if (idx >= 0) {
                                                scope.launch {
                                                    listState.scrollToItem(idx)
                                                }
                                            }
                                        },
                                        onScrollToTop = {
                                            if (searchBooks.isNotEmpty()) {
                                                scope.launch { listState.scrollToItem(0) }
                                            }
                                        },
                                        onScrollToBottom = {
                                            if (searchBooks.isNotEmpty()) {
                                                scope.launch {
                                                    listState.scrollToItem(
                                                        (searchBooks.size - 1).coerceAtLeast(0)
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }

                                if (showTocOverlay) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(style.surface)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 40.dp)
                                                .background(style.fieldSurface)
                                                .clickable { showTocOverlay = false },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_down),
                                                contentDescription = stringResource(R.string.close),
                                                tint = style.primaryText
                                            )
                                        }
                                        HorizontalDivider(color = style.stroke.copy(alpha = 0.5f))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                        ) {
                                            LazyColumn(
                                                state = tocListState,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                itemsIndexed(
                                                    items = tocChapters,
                                                    key = { index, chapter -> "${chapter.url}_$index" }
                                                ) { index, chapter ->
                                                    val isDur = durTocChapterIndex == chapter.index
                                                    val rowBg = if (chapter.isVolume) {
                                                        colorResource(R.color.btn_bg_press)
                                                    } else {
                                                        Color.Transparent
                                                    }
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 46.dp)
                                                            .background(rowBg)
                                                            .clickable {
                                                                clickChapter(
                                                                    chapter,
                                                                    tocChapters.getOrNull(index + 1)?.url
                                                                )
                                                            }
                                                            .padding(
                                                                horizontal = 12.dp,
                                                                vertical = 10.dp
                                                            ),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Text(
                                                                text = chapter.title,
                                                                color = if (isDur) {
                                                                    style.accent
                                                                } else {
                                                                    style.primaryText
                                                                },
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = if (isDur) {
                                                                    FontWeight.SemiBold
                                                                } else {
                                                                    FontWeight.Normal
                                                                },
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (!chapter.tag.isNullOrEmpty() && !chapter.isVolume) {
                                                                Text(
                                                                    text = chapter.tag.orEmpty(),
                                                                    color = style.secondaryText,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                        if (isDur) {
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Icon(
                                                                painter = painterResource(R.drawable.ic_check),
                                                                contentDescription = null,
                                                                tint = style.accent,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                    HorizontalDivider(
                                                        color = style.stroke.copy(alpha = 0.4f)
                                                    )
                                                }
                                            }
                                            if (isTocLoading) {
                                                io.legado.app.ui.widget.compose.ListLoadingIndicator(
                                                    accentColor = style.accent,
                                                    modifier = Modifier.align(Alignment.Center)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        curBookUrl = callBack?.oldBook?.bookUrl
        if (savedInstanceState == null || viewModel.chapterTitle.isEmpty()) {
            viewModel.initData(arguments, callBack?.oldBook, activity is ReadBookActivity)
        }
        viewModel.searchFinishCallback = searchFinishCallback
        viewModel.searchStateData.observe(viewLifecycleOwner) {
            isSearching = it
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(STARTED) {
                viewModel.searchDataFlow.conflate().collect {
                    searchBooks = it.distinctBy { book -> book.bookUrl }
                    delay(1000)
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(STARTED) {
                appDb.bookSourceDao.flowEnabledGroups().conflate().collect {
                    groups = it
                }
            }
        }
        observeEvent<String>(EventBus.SOURCE_CHANGED) {
            curBookUrl = callBack?.oldBook?.bookUrl
        }
    }

    override fun onDestroyView() {
        viewModel.searchFinishCallback = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.searchFinishCallback = null
    }

    private fun openMoreMenu() {
        val groupLabel = if (selectedGroup.isEmpty()) {
            getString(R.string.group)
        } else {
            "${getString(R.string.group)}($selectedGroup)"
        }
        showComposeActionListDialog(
            title = getString(R.string.more),
            labels = listOf(
                getString(R.string.book_source_manage),
                getString(R.string.checkAuthor),
                getString(R.string.load_word_count),
                getString(R.string.load_info),
                getString(R.string.load_toc),
                groupLabel,
                getString(R.string.close)
            ),
            toggleIndices = setOf(1, 2, 3, 4),
            isChecked = { index ->
                when (index) {
                    1 -> checkAuthor
                    2 -> loadWordCount
                    3 -> loadInfo
                    4 -> loadToc
                    else -> false
                }
            }
        ) { index ->
            when (index) {
                0 -> startActivity<BookSourceActivity>()
                1 -> {
                    val next = !checkAuthor
                    AppConfig.changeSourceCheckAuthor = next
                    checkAuthor = next
                    viewModel.refresh()
                }

                2 -> {
                    val next = !loadWordCount
                    AppConfig.changeSourceLoadWordCount = next
                    loadWordCount = next
                    viewModel.onLoadWordCountChecked(next)
                }

                3 -> {
                    val next = !loadInfo
                    AppConfig.changeSourceLoadInfo = next
                    loadInfo = next
                }

                4 -> {
                    val next = !loadToc
                    AppConfig.changeSourceLoadToc = next
                    loadToc = next
                }

                5 -> openGroupPicker()
                6 -> dismissAllowingStateLoss()
            }
        }
    }

    private fun openGroupPicker() {
        val allLabel = getString(R.string.all_source)
        val labels = listOf(allLabel) + groups
        val selectedIndex = if (selectedGroup.isEmpty()) {
            0
        } else {
            labels.indexOf(selectedGroup).takeIf { it >= 0 } ?: 0
        }
        requireContext().showComposeChoiceListDialog(
            title = getString(R.string.group),
            labels = labels,
            selectedIndex = selectedIndex
        ) { index ->
            val nextGroup = if (index == 0) "" else labels[index]
            if (nextGroup != AppConfig.searchGroup) {
                AppConfig.searchGroup = nextGroup
                selectedGroup = nextGroup
                lifecycleScope.launch(IO) {
                    viewModel.stopSearch()
                    if (viewModel.refresh()) {
                        viewModel.startSearch()
                    }
                }
            }
        }
    }

    private fun showItemMenu(searchBook: SearchBook) {
        showComposeActionListDialog(
            title = searchBook.originName,
            labels = listOf(
                getString(R.string.to_top),
                getString(R.string.to_bottom),
                getString(R.string.edit_source),
                getString(R.string.disable_source),
                getString(R.string.delete_source)
            ),
            dangerIndices = setOf(4)
        ) { index ->
            when (index) {
                0 -> viewModel.topSource(searchBook)
                1 -> viewModel.bottomSource(searchBook)
                2 -> editSourceResult.launch {
                    putExtra("sourceUrl", searchBook.origin)
                }

                3 -> viewModel.disableSource(searchBook)
                4 -> deleteSource(searchBook)
            }
        }
    }

    private fun openToc(searchBook: SearchBook) {
        if (!isViewAlive()) return
        this.searchBook = searchBook
        tocChapters = emptyList()
        showTocOverlay = true
        isTocLoading = true
        val book = searchBook.toBook()
        viewModel.getToc(book, tocSuccess@{ toc: List<BookChapter>, _: BookSource ->
            if (!isViewAlive()) return@tocSuccess
            durTocChapterIndex =
                BookHelp.getDurChapter(viewModel.chapterIndex, viewModel.chapterTitle, toc)
            isTocLoading = false
            tocChapters = toc
            tocScrollRequest++
        }, tocError@{
            if (!isViewAlive()) return@tocError
            isTocLoading = false
            showTocOverlay = false
            AppLog.put("单章换源获取目录出错\n$it", it, true)
        })
    }

    private fun deleteSource(searchBook: SearchBook) {
        viewModel.del(searchBook)
        if (curBookUrl == searchBook.bookUrl) {
            viewModel.autoChangeSource(callBack?.oldBook?.type) { book, toc, source ->
                callBack?.changeTo(source, book, toc)
            }
        }
    }

    private fun clickChapter(bookChapter: BookChapter, nextChapterUrl: String?) {
        if (!isViewAlive()) return
        searchBook?.let {
            isTocLoading = true
            viewModel.getContent(
                it.toBook(),
                bookChapter,
                nextChapterUrl,
                contentSuccess,
                contentError@{ msg ->
                    if (!isViewAlive()) return@contentError
                    isTocLoading = false
                    showTocOverlay = false
                    toastOnUi(msg)
                }
            )
        }
    }

    private fun isViewAlive(): Boolean {
        val owner = viewLifecycleOwnerLiveData.value ?: return false
        return view != null && owner.lifecycle.currentState.isAtLeast(STARTED)
    }

    interface CallBack {
        val oldBook: Book?
        fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>)
        fun replaceContent(content: String)
    }
}
