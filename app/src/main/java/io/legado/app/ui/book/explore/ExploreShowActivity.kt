package io.legado.app.ui.book.explore

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.entities.SearchBook
import io.legado.app.domain.model.HomepageModuleType
import io.legado.app.help.webView.WebViewPool
import io.legado.app.lib.theme.accentColor
import io.legado.app.ui.book.SearchBookOpenHelper
import io.legado.app.ui.main.homepage.HomepageModuleBuilder
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.number.NumberPickerDialog
import io.legado.app.utils.dpToPx
import io.legado.app.utils.stableSearchBookKey
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExploreShowActivity : VMBaseActivity<ViewBinding, ExploreShowViewModel>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<ExploreShowViewModel>()

    private val composeBooks = mutableStateListOf<SearchBook>()
    private val composeBottomLoading = mutableStateOf(false)
    private val composeTopLoading = mutableStateOf(false)
    private val composeHasMore = mutableStateOf(true)
    private val composeHasPrevious = mutableStateOf(false)
    private val composeBottomError = mutableStateOf<String?>(null)
    private val composeTopError = mutableStateOf<String?>(null)
    private val composeScrollToTopSignal = mutableIntStateOf(0)
    private val composeKeepPositionAfterPrependSignal = mutableIntStateOf(0)
    private val composePrependedItemCount = mutableIntStateOf(0)
    private val bookshelfTick = mutableIntStateOf(0)
    private var oldPage = -1
    private var isClearAll = false
    private var composeListCanScrollBackward = false

    private var pageLabel by mutableStateOf("")
    private var composeRefreshing by mutableStateOf(false)

    private fun showPagePicker() {
        val page = viewModel.pageLiveData.value ?: 1
        NumberPickerDialog(this)
            .setTitle(getString(R.string.change_page))
            .setMaxValue(999)
            .setMinValue(1)
            .setValue(page)
            .show { targetPage ->
                if (page != targetPage) {
                    oldPage = targetPage
                    // 跳页会作废在途请求（含下拉刷新的请求）：作废的结果
                    // 不会走成功/失败回调，刷新圈必须在这里主动收起，
                    // 否则下拉刷新与跳页连续操作时转圈卡死
                    composeRefreshing = false
                    viewModel.skipPage(targetPage)
                    isClearAll = true
                    composeBooks.clear()
                    composeHasMore.value = true
                    composeHasPrevious.value = targetPage > 1
                    composeBottomError.value = null
                    composeTopError.value = null
                    composeTopLoading.value = false
                    scrollToBottom(forceLoad = true)
                }
            }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        pageLabel = getString(R.string.menu_page, 1)
        initComposeList()
        viewModel.booksData.observe(this) { upData(it) }
        viewModel.addBooksData.observe(this) { upDataTop(it) }
        viewModel.errorLiveData.observe(this) {
            composeBottomLoading.value = false
            composeBottomError.value = it
            composeRefreshing = false
        }
        viewModel.errorTopLiveData.observe(this) {
            composeTopLoading.value = false
            composeTopError.value = it
            composeHasPrevious.value = oldPage > 1
            composeRefreshing = false
        }
        viewModel.upAdapterLiveData.observe(this) {
            bookshelfTick.intValue++
        }
        viewModel.pageLiveData.observe(this) {
            //统一维护"当前页"：正常翻页、跳页、快照恢复都从这里校准，
            //并让恢复到多页快照时立即可向上翻页
            oldPage = it
            pageLabel = getString(R.string.menu_page, it)
            composeHasPrevious.value = it > 1
        }
        viewModel.initData(intent)
    }

    private fun pinToHomepage() {
        val sourceUrl = intent.getStringExtra("sourceUrl")?.takeIf { it.isNotBlank() } ?: return
        val exploreUrl = intent.getStringExtra("exploreUrl").orEmpty()
        val exploreName = intent.getStringExtra("exploreName").orEmpty()
        run {
                val styleTypes = HomepageModuleBuilder.quickModuleTypes.filter {
                    it != HomepageModuleType.ButtonGroup
                }
                val labels = styleTypes.map { type ->
                    "${getString(type.titleRes)} · ${getString(HomepageModuleBuilder.styleDescriptionRes(type))}"
                }
                showComposeChoiceListDialog(
                    title = getString(R.string.homepage_choose_style),
                    labels = labels
                ) { index ->
                    val chosen = styleTypes.getOrNull(index) ?: return@showComposeChoiceListDialog
                    lifecycleScope.launch {
                        HomepageModuleBuilder.pinExploreCategory(
                            sourceUrl = sourceUrl,
                            categoryTitle = exploreName,
                            categoryUrl = exploreUrl,
                            moduleType = chosen,
                        )
                        toastOnUi(getString(R.string.homepage_pinned_to_homepage, exploreName.ifBlank { chosen.key }))
                    }
                }
        }
    }

    /**
     * 下拉刷新：回到第 1 页重新加载。skipPage 作废所有在途请求，
     * 成功后覆盖列表与快照缓存。
     */
    private fun refreshBooks() {
        if (composeTopLoading.value) return
        oldPage = 1
        // skipPage 会作废在途请求（不会走成功/失败回调）：先收起刷新圈，
        // 加载指示交由 composeBottomLoading 的底部加载态接管
        composeRefreshing = false
        viewModel.skipPage(1)
        isClearAll = true
        composeBooks.clear()
        composeHasMore.value = true
        composeHasPrevious.value = false
        composeBottomError.value = null
        composeTopError.value = null
        composeTopLoading.value = false
        composeBottomLoading.value = true
        viewModel.explore()
    }

    private fun initComposeList() {
        composeBottomLoading.value = true
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
            Column(modifier = Modifier.fillMaxSize()) {
                AppComposeTopBar(
                    title = intent.getStringExtra("exploreName").orEmpty(),
                    onBack = ::finish,
                    actions = listOf(
                        AppManagementAction(
                            text = pageLabel,
                            showText = true,
                            onClick = ::showPagePicker
                        ),
                        AppManagementAction(
                            text = stringResource(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOfNotNull(
                                    intent.getStringExtra("sourceUrl")
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let {
                                            AppManagementMenuAction(
                                                text = getString(R.string.homepage_pin_to_homepage),
                                                onClick = ::pinToHomepage
                                            )
                                        }
                                )
                            }
                        )
                    )
                )
                PullToRefreshBox(
                    isRefreshing = composeRefreshing,
                    onRefresh = ::refreshBooks,
                    modifier = Modifier.weight(1f)
                ) {
                ExploreShowComposeScreen(
                    books = composeBooks,
                    isLoading = composeBottomLoading.value,
                    isLoadingPrevious = composeTopLoading.value,
                    hasMore = composeHasMore.value,
                    hasPrevious = composeHasPrevious.value,
                    errorMessage = composeBottomError.value,
                    previousErrorMessage = composeTopError.value,
                    scrollToTopSignal = composeScrollToTopSignal.intValue,
                    keepPositionAfterPrependSignal = composeKeepPositionAfterPrependSignal.intValue,
                    prependedItemCount = composePrependedItemCount.intValue,
                    bookshelfTick = bookshelfTick.intValue,
                    isInBookshelf = { book -> isInBookshelf(book) },
                    lifecycle = lifecycle,
                    onBookClick = { book -> showBookInfo(book) },
                    onLoadMore = { scrollToBottom(forceLoad = composeBottomError.value != null) },
                    onLoadPrevious = { scrollToTop(forceLoad = composeTopError.value != null) },
                    onCanScrollBackwardChanged = { composeListCanScrollBackward = it }
                )
                }
                }
            }
        }
    }

    private fun scrollToBottom(forceLoad: Boolean = false) {
        val canLoad = composeHasMore.value && !composeBottomLoading.value && !composeTopLoading.value
        if (!canLoad && !forceLoad) return
        composeHasMore.value = true
        composeBottomLoading.value = true
        composeBottomError.value = null
        viewModel.explore()
    }

    private fun scrollToTop(forceLoad: Boolean = false) {
        if (composeBottomLoading.value || composeTopLoading.value) return
        val targetPage = if (forceLoad) oldPage else oldPage - 1
        if (targetPage < 1) return
        oldPage = targetPage
        composeTopLoading.value = true
        composeTopError.value = null
        composeHasPrevious.value = targetPage > 1
        viewModel.explore(targetPage)
    }

    private fun upData(books: List<SearchBook>) {
        val oldSize = composeBooks.size
        composeBottomLoading.value = false
        composeBottomError.value = null
        composeRefreshing = false
        if (books.isEmpty() && oldSize == 0) {
            composeHasMore.value = false
            replaceComposeBooks(emptyList())
            isClearAll = false
            return
        }
        composeHasMore.value = isClearAll || books.size > oldSize
        replaceComposeBooks(books)
        if (isClearAll) {
            composeScrollToTopSignal.intValue++
            isClearAll = false
        }
    }

    private fun upDataTop(books: List<SearchBook>) {
        val oldSize = composeBooks.size
        val oldFirstKey = composeBooks.firstOrNull()?.stableSearchBookKey()
        composeTopLoading.value = false
        composeTopError.value = null
        composeRefreshing = false
        replaceComposeBooks(books, resetPrepend = false)
        val prependedCount = oldFirstKey?.let { key ->
            books.indexOfFirst { it.stableSearchBookKey() == key }
        }?.takeIf { it > 0 } ?: (books.size - oldSize).coerceAtLeast(0)
        if (prependedCount > 0) {
            composePrependedItemCount.intValue = prependedCount
            composeKeepPositionAfterPrependSignal.intValue++
        } else {
            composePrependedItemCount.intValue = 0
        }
        composeHasPrevious.value = oldPage > 1
    }

    private fun replaceComposeBooks(books: List<SearchBook>, resetPrepend: Boolean = true) {
        composeBooks.clear()
        composeBooks.addAll(books)
        if (resetPrepend) {
            composePrependedItemCount.intValue = 0
        }
    }

    private fun isInBookshelf(book: SearchBook): Boolean {
        return viewModel.isInBookShelf(book)
    }

    private fun showBookInfo(book: SearchBook) {
        lifecycleScope.launch {
            val isVideo = withContext(IO) {
                SearchBookOpenHelper.isVideoResult(book, viewModel.sourceTypeHint())
            }
            SearchBookOpenHelper.open(this@ExploreShowActivity, book, isVideo)
        }
    }

    override fun onPause() {
        WebViewPool.scheduleDestroyScope(WebViewPool.Scope.DISCOVERY)
        super.onPause()
    }

    override fun onDestroy() {
        WebViewPool.destroyScope(WebViewPool.Scope.DISCOVERY)
        super.onDestroy()
    }
}
