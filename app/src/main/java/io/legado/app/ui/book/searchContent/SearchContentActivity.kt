package io.legado.app.ui.book.searchContent

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.IntentData
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.replace.edit.ReplaceEditActivity
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchContentActivity : VMBaseActivity<ViewBinding, SearchContentViewModel>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<SearchContentViewModel>()

    private var durChapterIndex by mutableIntStateOf(0)
    private var searchJob: Job? = null
    @Volatile
    private var searchToken = 0
    private var initJob: Job? = null

    private var queryText by mutableStateOf("")
    private var isSearching by mutableStateOf(false)
    private var resultCount by mutableIntStateOf(0)
    private var replaceEnabled by mutableStateOf(SearchContentViewModel.replaceEnabled)
    private var regexReplace by mutableStateOf(SearchContentViewModel.regexReplace)
    private var ignoreCase by mutableStateOf(true)
    private var groupByChapter by mutableStateOf(false)
    private var regexError by mutableStateOf<String?>(null)
    private val collapsedChapters = mutableStateMapOf<Int, Boolean>()
    private var autoFocusSearch by mutableStateOf(false)
    private var pendingScrollIndex by mutableStateOf<Int?>(null)
    private val results = mutableStateListOf<SearchResult>()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val searchResultList = IntentData.get<List<SearchResult>>("searchResultList")
        val position = intent.getIntExtra("searchResultIndex", 0)
        val noSearchResult = searchResultList == null

        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                val listState = rememberLazyListState()
                val scope = rememberCoroutineScope()
                val focusManager = LocalFocusManager.current
                val keyboardController = LocalSoftwareKeyboardController.current
                val searchFocusRequester = remember { FocusRequester() }

                LaunchedEffect(autoFocusSearch) {
                    if (autoFocusSearch) {
                        autoFocusSearch = false
                        searchFocusRequester.requestFocus()
                        keyboardController?.show()
                    }
                }

                LaunchedEffect(pendingScrollIndex, results.size) {
                    val target = pendingScrollIndex
                    if (target != null && results.isNotEmpty()) {
                        pendingScrollIndex = null
                        listState.scrollToItem(target.coerceIn(0, results.lastIndex))
                    }
                }

                AppManagementScaffold(
                    title = getString(R.string.search),
                    selectedCount = 0,
                    totalCount = 0,
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOf(
                                    AppManagementMenuAction(
                                        text = getString(R.string.replace),
                                        checked = replaceEnabled,
                                        onClick = {
                                            replaceEnabled = !replaceEnabled
                                            SearchContentViewModel.replaceEnabled = replaceEnabled
                                        }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.regex),
                                        checked = regexReplace,
                                        onClick = {
                                            regexReplace = !regexReplace
                                            SearchContentViewModel.regexReplace = regexReplace
                                        }
                                    )
                                )
                            }
                        )
                    ),
                    onBack = ::finish
                ) { palette ->
                    val isEInk = AppConfig.isEInkMode
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppSearchField(
                                query = queryText,
                                onQueryChange = { queryText = it },
                                modifier = Modifier.weight(1f),
                                hint = getString(R.string.search),
                                palette = palette,
                                onSearch = {
                                    val query = queryText.trim()
                                    if (query.isNotBlank()) {
                                        focusManager.clearFocus()
                                        startContentSearch(query)
                                    }
                                },
                                focusRequester = searchFocusRequester
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AppManagementIconAction(
                                iconRes = R.drawable.ic_search,
                                contentDescription = getString(R.string.search),
                                tint = palette.settings.accent,
                                onClick = {
                                    val query = queryText.trim()
                                    if (query.isNotBlank()) {
                                        focusManager.clearFocus()
                                        startContentSearch(query)
                                    }
                                }
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppChoiceChip(
                                text = getString(R.string.regex),
                                selected = regexReplace,
                                palette = palette.miuix,
                                onClick = {
                                    regexReplace = !regexReplace
                                    SearchContentViewModel.regexReplace = regexReplace
                                    regexError = ContentSearchFilter.validateRegex(queryText.trim(), regexReplace)
                                }
                            )
                            AppChoiceChip(
                                text = getString(R.string.search_content_match_case),
                                selected = !ignoreCase,
                                palette = palette.miuix,
                                onClick = { ignoreCase = !ignoreCase }
                            )
                            AppChoiceChip(
                                text = getString(R.string.search_content_group_by_chapter),
                                selected = groupByChapter,
                                palette = palette.miuix,
                                onClick = { groupByChapter = !groupByChapter }
                            )
                        }
                        regexError?.let { err ->
                            AppStatusBadge(
                                text = err,
                                tone = AppBadgeTone.Danger,
                                palette = palette.miuix,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        if (isSearching) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp),
                                color = palette.settings.accent,
                                trackColor = Color.Transparent
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            val groupedState = remember(results.size, groupByChapter) {
                                if (groupByChapter) {
                                    val indexMap = java.util.IdentityHashMap<SearchResult, Int>(results.size)
                                    results.forEachIndexed { idx, res -> indexMap[res] = idx }
                                    ContentSearchFilter.groupByChapter(results) to indexMap
                                } else {
                                    emptyList<ChapterSearchGroup>() to null
                                }
                            }
                            val chapterGroups = groupedState.first
                            val indexByItem = groupedState.second
                            val replaceLabel = getString(R.string.search_content_add_replace)
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (groupByChapter) {
                                    chapterGroups.forEach { group ->
                                        val isCollapsed = collapsedChapters[group.chapterIndex] == true
                                        item(key = "grp_${group.chapterIndex}") {
                                            AppManagementCard(
                                                palette = palette,
                                                onClick = {
                                                    collapsedChapters[group.chapterIndex] = !isCollapsed
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = group.chapterTitle,
                                                        color = palette.settings.primaryText,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    AppStatusBadge(
                                                        text = "${group.items.size}",
                                                        tone = AppBadgeTone.Accent,
                                                        palette = palette.miuix
                                                    )
                                                }
                                            }
                                        }
                                        if (!isCollapsed) {
                                            itemsIndexed(
                                                group.items,
                                                key = { idx, item -> "g_${group.chapterIndex}:${item.queryIndexInChapter}:$idx" }
                                            ) { _, item ->
                                                val globalIdx = indexByItem?.get(item) ?: 0
                                                SearchContentResultCard(
                                                    item = item,
                                                    isCurrentChapter = durChapterIndex == item.chapterIndex &&
                                                        item.query.isNotBlank(),
                                                    palette = palette,
                                                    isEInk = isEInk,
                                                    replaceLabel = replaceLabel,
                                                    onClick = { openSearchResult(item, globalIdx) },
                                                    onAddReplace = {
                                                        startActivity(
                                                            ReplaceEditActivity.startIntent(
                                                                this@SearchContentActivity,
                                                                pattern = if (item.isRegex) {
                                                                    viewModel.lastQuery.ifBlank { item.query }
                                                                } else {
                                                                    item.query
                                                                },
                                                                isRegex = item.isRegex,
                                                                scope = viewModel.book?.name
                                                            )
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        results,
                                        key = { index, item -> "${item.chapterIndex}:${item.queryIndexInChapter}:$index" }
                                    ) { index, item ->
                                        SearchContentResultCard(
                                            item = item,
                                            isCurrentChapter = durChapterIndex == item.chapterIndex &&
                                                item.query.isNotBlank(),
                                            palette = palette,
                                            isEInk = isEInk,
                                            replaceLabel = replaceLabel,
                                            onClick = { openSearchResult(item, index) },
                                            onAddReplace = {
                                                startActivity(
                                                    ReplaceEditActivity.startIntent(
                                                        this@SearchContentActivity,
                                                        pattern = if (item.isRegex) {
                                                            viewModel.lastQuery.ifBlank { item.query }
                                                        } else {
                                                            item.query
                                                        },
                                                        isRegex = item.isRegex,
                                                        scope = viewModel.book?.name
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            ComposeLazyListFastScroller(
                                state = listState,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )

                            if (isSearching) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.stop),
                                    palette = palette.miuix,
                                    danger = true,
                                    onClick = { searchJob?.cancel() },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(16.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            AppManagementCard(
                                palette = palette,
                                insidePadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${getString(R.string.search_content_size)}: $resultCount",
                                        color = palette.settings.primaryText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = palette.settings.bodyFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                searchFocusRequester.requestFocus()
                                                keyboardController?.show()
                                            }
                                            .padding(horizontal = 6.dp, vertical = 8.dp)
                                    )
                                    AppManagementIconAction(
                                        iconRes = R.drawable.ic_arrow_drop_up,
                                        contentDescription = getString(R.string.go_to_top),
                                        tint = palette.settings.primaryText,
                                        onClick = {
                                            scope.launch {
                                                if (results.isNotEmpty()) {
                                                    listState.scrollToItem(0)
                                                }
                                            }
                                        }
                                    )
                                    AppManagementIconAction(
                                        iconRes = R.drawable.ic_arrow_drop_down,
                                        contentDescription = getString(R.string.go_to_bottom),
                                        tint = palette.settings.primaryText,
                                        onClick = {
                                            scope.launch {
                                                if (results.isNotEmpty()) {
                                                    listState.scrollToItem(results.lastIndex)
                                                }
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

        val bookUrl = intent.getStringExtra("bookUrl") ?: return
        viewModel.initBook(bookUrl) {
            initSearchResultList(searchResultList, position)
            initBook(noSearchResult)
        }
    }

    override fun onDestroy() {
        searchJob?.cancel()
        initJob?.cancel()
        super.onDestroy()
    }

    private fun initSearchResultList(list: List<SearchResult>?, position: Int) {
        list ?: return
        viewModel.searchResultList.addAll(list)
        viewModel.searchResultCounts = list.size
        resultCount = list.size
        results.clear()
        results.addAll(list)
        pendingScrollIndex = position
    }

    private fun initBook(submit: Boolean = true) {
        resultCount = viewModel.searchResultCounts
        viewModel.book?.let { book ->
            initCacheFileNames(book)
            durChapterIndex = book.durChapterIndex
            val searchWord = intent.getStringExtra("searchWord")
            if (!searchWord.isNullOrBlank()) {
                queryText = searchWord
                if (submit) {
                    startContentSearch(searchWord.trim())
                }
            } else if (submit) {
                autoFocusSearch = true
            }
        }
    }

    private fun initCacheFileNames(book: Book) {
        initJob = lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                viewModel.cacheChapterNames.addAll(BookHelp.getChapterFiles(book))
            }
        }
    }

    override fun observeLiveBus() {
        observeEvent<Pair<Book, BookChapter>>(EventBus.SAVE_CONTENT) { (book, chapter) ->
            viewModel.book?.bookUrl?.let { bookUrl ->
                if (book.bookUrl == bookUrl) {
                    viewModel.cacheChapterNames.addAll(
                        BookHelp.getChapterCacheFileNames(book, chapter)
                    )
                }
            }
        }
    }

    fun startContentSearch(query: String) {
        if (query.isBlank()) return
        val err = ContentSearchFilter.validateRegex(query, regexReplace)
        regexError = err
        if (err != null) return
        val options = ContentSearchOptions(
            useRegex = regexReplace,
            ignoreCase = ignoreCase,
            groupByChapter = groupByChapter
        )
        searchJob?.cancel()
        val token = ++searchToken
        results.clear()
        collapsedChapters.clear()
        viewModel.searchResultList.clear()
        viewModel.searchResultCounts = 0
        resultCount = 0
        viewModel.lastQuery = query
        isSearching = true
        searchJob = lifecycleScope.launch(Dispatchers.IO) {
            try {
                initJob?.join()
                appDb.bookChapterDao.getChapterList(viewModel.bookUrl).forEach { bookChapter ->
                    ensureActive()
                    if (token != searchToken) return@launch
                    val currentBook = viewModel.book ?: return@forEach
                    val isCached = BookHelp.getChapterCacheFileNames(currentBook, bookChapter)
                        .any(viewModel.cacheChapterNames::contains)
                    val searchResults = if (isLocalBook || isCached) {
                        viewModel.searchChapter(query, bookChapter, options)
                    } else {
                        return@forEach
                    }
                    ensureActive()
                    if (token != searchToken) return@launch
                    if (searchResults.isNotEmpty()) {
                        viewModel.searchResultList.addAll(searchResults)
                        val countSnapshot = viewModel.searchResultCounts
                        withContext(Dispatchers.Main) {
                            if (token == searchToken) {
                                resultCount = countSnapshot
                                results.addAll(searchResults)
                            }
                        }
                    }
                }
                if (token == searchToken && viewModel.searchResultCounts == 0) {
                    val noSearchResult = SearchResult(
                        resultText = getString(R.string.search_content_empty)
                    )
                    withContext(Dispatchers.Main) {
                        if (token == searchToken) {
                            results.add(noSearchResult)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                AppLog.put("全文搜索出错\n${e.localizedMessage}", e)
            } finally {
                withContext(NonCancellable + Dispatchers.Main) {
                    if (token == searchToken) {
                        isSearching = false
                    }
                }
            }
        }
    }

    private val isLocalBook: Boolean
        get() = viewModel.book?.isLocal == true

    private fun openSearchResult(searchResult: SearchResult, index: Int) {
        searchJob?.cancel()
        val snapshot = results.toList()
        postEvent(EventBus.SEARCH_RESULT, snapshot)
        val searchData = Intent()
        val key = System.currentTimeMillis()
        IntentData.put("searchResult$key", searchResult)
        IntentData.put("searchResultList$key", snapshot)
        searchData.putExtra("key", key)
        searchData.putExtra("index", index)
        setResult(RESULT_OK, searchData)
        finish()
    }
}

@Composable
private fun SearchContentResultCard(
    item: SearchResult,
    isCurrentChapter: Boolean,
    palette: io.legado.app.ui.widget.compose.AppManagementPalette,
    isEInk: Boolean,
    replaceLabel: String,
    onClick: () -> Unit,
    onAddReplace: () -> Unit
) {
    val annotatedText = remember(
        item,
        palette.settings.primaryText,
        palette.settings.accent,
        isEInk
    ) {
        buildSearchResultAnnotatedString(
            item = item,
            textColor = palette.settings.primaryText,
            accentColor = palette.settings.accent,
            isEInk = isEInk
        )
    }
    AppManagementCard(
        palette = palette,
        onClick = if (item.query.isNotBlank()) onClick else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = annotatedText,
                color = palette.settings.primaryText,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 20.sp,
                fontWeight = if (isCurrentChapter) FontWeight.Bold else FontWeight.Normal,
                fontFamily = palette.settings.bodyFontFamily,
                modifier = Modifier.weight(1f)
            )
            if (item.query.isNotBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                LegadoMiuixActionButton(
                    text = replaceLabel,
                    palette = palette.miuix,
                    minWidth = 0.dp,
                    onClick = onAddReplace
                )
            }
        }
    }
}

private fun buildSearchResultAnnotatedString(
    item: SearchResult,
    textColor: Color,
    accentColor: Color,
    isEInk: Boolean
): AnnotatedString = buildAnnotatedString {
    val highlightStyle = if (isEInk) {
        SpanStyle(color = textColor, textDecoration = TextDecoration.Underline)
    } else {
        SpanStyle(color = accentColor)
    }
    val normalStyle = SpanStyle(color = textColor)
    if (item.query.isBlank()) {
        withStyle(normalStyle) {
            append(item.resultText)
        }
        return@buildAnnotatedString
    }
    val text = item.resultText
    val qLen = item.query.length
    val matchRange: IntRange? = if (
        item.queryIndexInResult >= 0 &&
        item.queryIndexInResult + qLen <= text.length
    ) {
        item.queryIndexInResult until (item.queryIndexInResult + qLen)
    } else {
        val searchStart = 20.coerceAtMost(text.length)
        val idx = text.indexOf(item.query, searchStart).let {
            if (it >= 0) it else text.indexOf(item.query)
        }
        if (idx >= 0) idx until (idx + qLen) else null
    }
    if (matchRange != null && !matchRange.isEmpty()) {
        withStyle(highlightStyle) {
            append(item.chapterTitle)
        }
        append('\n')
        val start = matchRange.first
        val end = matchRange.last + 1
        withStyle(normalStyle) {
            append(text.substring(0, start))
        }
        withStyle(highlightStyle) {
            append(text.substring(start, end))
        }
        withStyle(normalStyle) {
            append(text.substring(end))
        }
    } else {
        withStyle(normalStyle) {
            append(text)
        }
    }
}
