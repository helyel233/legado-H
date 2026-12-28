package io.legado.app.ui.book.changesource

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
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
import io.legado.app.help.book.SourceChangeCacheMigrator
import io.legado.app.help.book.canMigrateChapterCache
import io.legado.app.help.book.isWebFile
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.source.manage.BookSourceActivity
import io.legado.app.ui.widget.compose.AppBottomSheetFrame
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.AppLoadingSize
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.ListLoadingIndicator
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeSingleChoiceDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.launch
import io.legado.app.utils.observeEvent
import io.legado.app.utils.setLayout
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

/**
 * 换源界面
 */
class ChangeBookSourceDialog() : ComposeDialogFragment() {

    constructor(name: String, author: String) : this() {
        arguments = Bundle().apply {
            putString("name", name)
            putString("author", author)
        }
    }

    private val callBack: CallBack? get() = activity as? CallBack
    private val viewModel: ChangeBookSourceViewModel by viewModels()
    private val waitDialog by lazy { WaitDialog(requireContext()) }

    private var searchBooks by mutableStateOf<List<SearchBook>>(emptyList())
    private var isSearching by mutableStateOf(false)
    private var showSearch by mutableStateOf(false)
    private var searchQuery by mutableStateOf("")
    private var durText by mutableStateOf("")
    private var curBookUrl by mutableStateOf<String?>(null)
    private var scoreRevision by mutableStateOf(0)
    private var checkAuthor by mutableStateOf(AppConfig.changeSourceCheckAuthor)
    private var loadWordCount by mutableStateOf(AppConfig.changeSourceLoadWordCount)
    private var loadInfo by mutableStateOf(AppConfig.changeSourceLoadInfo)
    private var loadToc by mutableStateOf(AppConfig.changeSourceLoadToc)
    private var selectedGroup by mutableStateOf(AppConfig.searchGroup)
    private var groups by mutableStateOf<List<String>>(emptyList())

    private val editSourceResult =
        registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
            val origin = it.data?.getStringExtra("origin") ?: return@registerForActivityResult
            viewModel.startSearch(origin)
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
                    val miuixPalette = style.toMiuixPalette()
                    val sortMode by viewModel.sortMode.collectAsState()
                    val previewState by viewModel.previewState.collectAsState()
                    val currentLatestTitle = callBack?.oldBook?.latestChapterTitle
                    val rankedBooks = remember(searchBooks, sortMode, currentLatestTitle) {
                        ChangeSourceScorer.rank(searchBooks, currentLatestTitle, sortMode)
                    }
                    val listState = rememberLazyListState()
                    val scope = rememberCoroutineScope()
                    val firstBookUrl = rankedBooks.firstOrNull()?.bookUrl
                    val currentScoreRevision = scoreRevision

                    LaunchedEffect(firstBookUrl) {
                        if (rankedBooks.isNotEmpty()) {
                            listState.scrollToItem(0)
                        }
                    }

                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            ChangeSourceHeader(
                                title = viewModel.name.ifEmpty { arguments?.getString("name").orEmpty() },
                                subtitle = viewModel.author.ifEmpty { arguments?.getString("author").orEmpty() },
                                showBack = true,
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

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppChoiceChip(
                                    text = stringResource(R.string.change_source_sort_recommended),
                                    selected = sortMode == ChangeSourceSortMode.RECOMMENDED,
                                    palette = miuixPalette,
                                    onClick = { viewModel.setSortMode(ChangeSourceSortMode.RECOMMENDED) }
                                )
                                AppChoiceChip(
                                    text = stringResource(R.string.change_source_sort_fastest),
                                    selected = sortMode == ChangeSourceSortMode.FASTEST,
                                    palette = miuixPalette,
                                    onClick = { viewModel.setSortMode(ChangeSourceSortMode.FASTEST) }
                                )
                                AppChoiceChip(
                                    text = stringResource(R.string.change_source_sort_latest),
                                    selected = sortMode == ChangeSourceSortMode.LATEST_CHAPTER,
                                    palette = miuixPalette,
                                    onClick = { viewModel.setSortMode(ChangeSourceSortMode.LATEST_CHAPTER) }
                                )
                            }

                            if (rankedBooks.isEmpty()) {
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
                                        items = rankedBooks,
                                        key = { it.bookUrl }
                                    ) { item ->
                                        @Suppress("UNUSED_EXPRESSION")
                                        currentScoreRevision
                                        val isCurrent = item.bookUrl == curBookUrl
                                        ChangeSourceItemRow(
                                            item = item,
                                            isCurrent = isCurrent,
                                            score = viewModel.getBookScore(item),
                                            showWordCount = loadWordCount,
                                            style = style,
                                            onClick = {
                                                if (!isCurrent) {
                                                    changeTo(item)
                                                } else {
                                                    // 该行就是当前书源（右侧带勾）。直接静默返回会让用户
                                                    // 分不清是设计如此还是程序坏了，必须给出可见反馈。
                                                    onCurrentSourceClick()
                                                }
                                            },
                                            onLongClick = { showItemMenu(item) },
                                            onSetScore = { score ->
                                                viewModel.setBookScore(item, score)
                                                scoreRevision++
                                            },
                                            onPreview = {
                                                val oldBook = callBack?.oldBook
                                                viewModel.previewChapter(
                                                    searchBook = item,
                                                    currentChapterIndex = oldBook?.durChapterIndex ?: 0,
                                                    currentChapterTitle = oldBook?.durChapterTitle.orEmpty()
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            ChangeSourceBottomBar(
                                durText = durText,
                                style = style,
                                onScrollToDur = {
                                    val idx = rankedBooks.indexOfFirst { it.bookUrl == curBookUrl }
                                    if (idx >= 0) {
                                        scope.launch {
                                            listState.scrollToItem(idx)
                                        }
                                    }
                                },
                                onScrollToTop = {
                                    if (rankedBooks.isNotEmpty()) {
                                        scope.launch { listState.scrollToItem(0) }
                                    }
                                },
                                onScrollToBottom = {
                                    if (rankedBooks.isNotEmpty()) {
                                        scope.launch {
                                            listState.scrollToItem((rankedBooks.size - 1).coerceAtLeast(0))
                                        }
                                    }
                                }
                            )
                        }
                    }

                    previewState?.let { preview ->
                        AppBottomSheetFrame(
                            onDismissRequest = { viewModel.dismissPreview() },
                            title = preview.sourceName,
                            subtitle = preview.chapterTitle
                        ) {
                            when {
                                preview.loading -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ListLoadingIndicator(
                                            accentColor = style.accent,
                                            size = AppLoadingSize.Medium
                                        )
                                    }
                                }

                                preview.error != null -> {
                                    Text(
                                        text = preview.error,
                                        color = style.danger,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                }

                                else -> {
                                    Text(
                                        text = preview.snippet.ifBlank { stringResource(R.string.empty) },
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f, fill = false)
                                            .verticalScroll(rememberScrollState())
                                            .padding(vertical = 8.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                            ) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.close),
                                    palette = miuixPalette,
                                    cornerRadius = style.actionRadius,
                                    onClick = { viewModel.dismissPreview() }
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.change_source_switch_here),
                                    palette = miuixPalette,
                                    primary = true,
                                    cornerRadius = style.actionRadius,
                                    onClick = {
                                        val target = preview.searchBook
                                        viewModel.dismissPreview()
                                        if (target.bookUrl != curBookUrl) {
                                            changeTo(target)
                                        } else {
                                            onCurrentSourceClick()
                                        }
                                    }
                                )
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
        durText = callBack?.oldBook?.originName.orEmpty()
        if (savedInstanceState == null || viewModel.name.isEmpty()) {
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
                viewModel.changeSourceProgress
                    .drop(1)
                    .collect { (count, name) ->
                        durText = getString(
                            R.string.change_source_progress,
                            searchBooks.size,
                            count,
                            viewModel.totalSourceCount,
                            name
                        )
                        delay(500)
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

    override fun onDismiss(dialog: DialogInterface) {
        viewModel.dismissPreview()
        super.onDismiss(dialog)
    }

    override fun onDestroyView() {
        viewModel.dismissPreview()
        viewModel.searchFinishCallback = null
        waitDialog.dismiss()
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
                getString(R.string.refresh_list),
                getString(R.string.checkAuthor),
                getString(R.string.load_word_count),
                getString(R.string.load_info),
                getString(R.string.load_toc),
                groupLabel,
                getString(R.string.close)
            ),
            toggleIndices = setOf(2, 3, 4, 5),
            isChecked = { index ->
                when (index) {
                    2 -> checkAuthor
                    3 -> loadWordCount
                    4 -> loadInfo
                    5 -> loadToc
                    else -> false
                }
            }
        ) { index ->
            when (index) {
                0 -> startActivity<BookSourceActivity>()
                1 -> viewModel.startRefreshList()
                2 -> {
                    val next = !checkAuthor
                    AppConfig.changeSourceCheckAuthor = next
                    checkAuthor = next
                    viewModel.refresh()
                }

                3 -> {
                    val next = !loadWordCount
                    AppConfig.changeSourceLoadWordCount = next
                    loadWordCount = next
                    viewModel.onLoadWordCountChecked(next)
                }

                4 -> {
                    val next = !loadInfo
                    AppConfig.changeSourceLoadInfo = next
                    loadInfo = next
                }

                5 -> {
                    val next = !loadToc
                    AppConfig.changeSourceLoadToc = next
                    loadToc = next
                }

                6 -> openGroupPicker()
                7 -> dismissAllowingStateLoss()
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
                4 -> showComposeConfirmDialog(
                    title = getString(R.string.draw),
                    message = getString(R.string.sure_del) + "\n" + searchBook.originName,
                    dangerPositive = true,
                    onPositive = { deleteSource(searchBook) }
                )
            }
        }
    }

    private fun changeTo(searchBook: SearchBook) {
        val oldBookType = callBack?.oldBook?.type ?: 0
        if (searchBook.sameBookTypeLocal(oldBookType)) {
            askMigrateModeThenChange(searchBook)
        } else {
            showComposeConfirmDialog(
                title = getString(R.string.book_type_different),
                message = getString(R.string.soure_change_source),
                onPositive = {
                    askMigrateModeThenChange(searchBook)
                }
            )
        }
    }

    private fun askMigrateModeThenChange(searchBook: SearchBook) {
        val oldBook = callBack?.oldBook
        if (oldBook == null || !oldBook.canMigrateChapterCache()) {
            changeSource(searchBook) { dismissAllowingStateLoss() }
            return
        }
        lifecycleScope.launch {
            val cachedCount = withContext(IO) {
                SourceChangeCacheMigrator.cachedChapters(oldBook).size
            }
            if (!isAdded || isDetached) return@launch
            if (cachedCount <= 0) {
                changeSource(searchBook) { dismissAllowingStateLoss() }
            } else {
                showMigrateModeDialog(cachedCount) {
                    changeSource(searchBook) { dismissAllowingStateLoss() }
                }
            }
        }
    }

    private fun showMigrateModeDialog(cachedCount: Int, onConfirm: () -> Unit) {
        showComposeSingleChoiceDialog(
            title = getString(R.string.change_source_migrate_dialog_title),
            message = getString(R.string.change_source_migrate_summary, cachedCount),
            labels = listOf(
                getString(R.string.change_source_migrate_none),
                getString(R.string.change_source_migrate_index),
                getString(R.string.change_source_migrate_title),
            ),
            descriptions = listOf(
                getString(R.string.change_source_migrate_none_desc),
                getString(R.string.change_source_migrate_index_desc),
                getString(R.string.change_source_migrate_title_desc),
            ),
            selectedIndex = AppConfig.changeSourceMigrateMode.coerceIn(0, 2),
            onPositive = { selected ->
                AppConfig.changeSourceMigrateMode = selected.coerceIn(0, 2)
                onConfirm()
            }
        )
    }

    /**
     * 点到当前正在使用的书源：不换源（重复解析目录没有意义），但必须告知原因，
     * 否则表现为「这一行点不动」——分不清是设计如此还是程序坏了。
     */
    private fun onCurrentSourceClick() {
        toastOnUi(R.string.change_source_current_in_use)
    }

    private fun deleteSource(searchBook: SearchBook) {
        viewModel.del(searchBook)
        if (curBookUrl == searchBook.bookUrl) {
            viewModel.autoChangeSource(callBack?.oldBook?.type) { book, toc, source ->
                callBack?.changeTo(source, book, toc)
            }
        }
    }

    private fun changeSource(searchBook: SearchBook, onSuccess: (() -> Unit)? = null) {
        waitDialog.setText(R.string.load_toc)
        waitDialog.show()
        val book = viewModel.bookMap[searchBook.primaryStr()] ?: searchBook.toBook()
        if (book.isWebFile) { // 文件类书源不解析目录
            lifecycleScope.launch {
                val source = withContext(IO) { appDb.bookSourceDao.getBookSource(book.origin) }
                waitDialog.dismiss()
                if (source == null) {
                    AppLog.put("书源不存在", null, true)
                    return@launch
                }
                callBack?.changeTo(source, book, emptyList())
                onSuccess?.invoke()
            }
            return
        }
        val coroutine = viewModel.getToc(book, { toc, source ->
            waitDialog.dismiss()
            callBack?.changeTo(source, book, toc)
            onSuccess?.invoke()
        }, {
            waitDialog.dismiss()
            AppLog.put("换源获取目录出错\n$it", it, true)
        })
        waitDialog.setOnCancelListener {
            coroutine.cancel()
        }
    }

    interface CallBack {
        val oldBook: Book?
        fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>)
    }
}
