package io.legado.app.ui.book.source.debug

import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.help.source.SourceDiagnosisEngine
import io.legado.app.help.source.clearExploreKindsCache
import io.legado.app.help.source.exploreKinds
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.utils.launch
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch
import splitties.init.appCtx

/**
 * 书源调试。日志与辅助面板状态由 Compose 持有。
 */
class BookSourceDebugActivity : VMBaseActivity<ViewBinding, BookSourceDebugModel>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<BookSourceDebugModel>()

    private val logs = mutableStateListOf<String>()
    private var query by mutableStateOf("")
    private var helpVisible by mutableStateOf(true)
    private var isLoading by mutableStateOf(false)
    private var checkKeyWordChipText by mutableStateOf("")
    private var exploreChipText by mutableStateOf("")
    private var exploreKinds: List<ExploreKind> = emptyList()

    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it?.let(::startSearch)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        checkKeyWordChipText = getString(R.string.my)
        initComposeContent()
        viewModel.init(intent.getStringExtra("key")) {
            initHelpData()
        }
        viewModel.observe { state, msg ->
            lifecycleScope.launch {
                if (isDestroyed || isFinishing) return@launch
                logs.add(msg)
                if (state == -1 || state == 1000) {
                    isLoading = false
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            viewModel.observe(null)
        }
        super.onDestroy()
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                val stageDiagnostics by viewModel.stageDiagnostics.collectAsState()
                BookSourceDebugScreen(
                    logs = logs,
                    stageDiagnostics = stageDiagnostics,
                    query = query,
                    helpVisible = helpVisible,
                    isLoading = isLoading,
                    checkKeyWordChipText = checkKeyWordChipText,
                    exploreChipText = exploreChipText,
                    onQueryChange = { query = it },
                    onFocusSearch = { helpVisible = true },
                    onSubmitQuery = ::startSearch,
                    onStageClick = { diag ->
                        val url = viewModel.bookSource?.bookSourceUrl ?: return@BookSourceDebugScreen
                        startActivity<BookSourceEditActivity> {
                            putExtra("sourceUrl", url)
                            putExtra("initialRuleTab", SourceDiagnosisEngine.editTabFor(diag.stage))
                        }
                    },
                    onLongClickExploreChip = ::showExploreKindsDialog,
                    onPrefixAutoComplete = ::prefixAutoComplete,
                    onScanQr = { qrCodeResult.launch() },
                    onShowSearchSrc = { showDialogFragment(TextDialog("html", viewModel.searchSrc)) },
                    onShowBookSrc = { showDialogFragment(TextDialog("html", viewModel.bookSrc)) },
                    onShowTocSrc = { showDialogFragment(TextDialog("html", viewModel.tocSrc)) },
                    onShowContentSrc = { showDialogFragment(TextDialog("html", viewModel.contentSrc)) },
                    onRefreshExplore = ::refreshExplore,
                    onShowHelp = { showHelp("debugHelp") },
                    onBack = ::finish
                )
            }
        }
    }

    private fun initHelpData() {
        viewModel.bookSource?.ruleSearch?.checkKeyWord?.takeIf { it.isNotBlank() }?.let {
            checkKeyWordChipText = it
        }
        initExploreKinds()
    }

    private fun initExploreKinds() {
        lifecycleScope.launch {
            val kinds = viewModel.bookSource?.exploreKinds()?.filter {
                !it.url.isNullOrBlank()
            } ?: return@launch
            exploreKinds = kinds
            val first = kinds.firstOrNull() ?: return@launch
            exploreChipText = "${first.title}::${first.url}"
            if (first.title.startsWith("ERROR:")) {
                logs.add(appCtx.getString(R.string.ui_book_failed_load_discover_n, first.url))
                helpVisible = false
            }
        }
    }

    private fun showExploreKindsDialog() {
        val kinds = exploreKinds
        if (kinds.isEmpty()) return
        @Suppress("USELESS_ELVIS")
        val titles = kinds.map { it.title ?: "" }
        showComposeChoiceListDialog(
            title = appCtx.getString(R.string.ui_book_select_discover),
            labels = titles
        ) { index ->
            val explore = kinds.getOrNull(index) ?: return@showComposeChoiceListDialog
            exploreChipText = "${explore.title}::${explore.url}"
            startSearch(exploreChipText)
        }
    }

    private fun prefixAutoComplete(prefix: String) {
        val current = query
        if (current.isBlank() || current.length <= 2) {
            query = prefix
        } else if (!current.startsWith(prefix)) {
            startSearch("$prefix$current")
        } else {
            startSearch(current)
        }
    }

    private fun refreshExplore() {
        lifecycleScope.launch {
            viewModel.bookSource?.clearExploreKindsCache()
            exploreKinds = emptyList()
            exploreChipText = ""
            logs.clear()
            helpVisible = true
            initExploreKinds()
        }
    }

    private fun startSearch(key: String) {
        query = key
        helpVisible = false
        logs.clear()
        viewModel.startDebug(key, {
            isLoading = true
        }, {
            isLoading = false
            toastOnUi(appCtx.getString(R.string.ui_main_no_source_obtained))
        })
    }
}
