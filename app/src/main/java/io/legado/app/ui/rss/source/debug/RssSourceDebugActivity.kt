package io.legado.app.ui.rss.source.debug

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
import io.legado.app.help.source.sortUrls
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch
import splitties.init.appCtx

/**
 * 订阅源调试。日志与辅助面板状态改由 Compose 持有，原 XML 版通过
 * RecyclerView + SearchView 操作视图的做法全部去掉。
 */
class RssSourceDebugActivity : VMBaseActivity<ViewBinding, RssSourceDebugModel>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<RssSourceDebugModel>()

    private val logs = mutableStateListOf<String>()
    private var query by mutableStateOf("")
    private var helpVisible by mutableStateOf(true)
    private var isLoading by mutableStateOf(false)
    private var sortChipText by mutableStateOf("")
    private var sortKinds: List<Pair<String, String>> = emptyList()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        viewModel.initData(intent.getStringExtra("key")) { initSortKinds() }
        viewModel.observe { state, msg ->
            lifecycleScope.launch {
                // Debug 回调可能在 Activity 销毁后到达，操作状态前判生命周期，并切回主线程写 Compose 状态
                if (isDestroyed || isFinishing) return@launch
                logs.add(msg)
                if (state == -1 || state == 1000) isLoading = false
            }
        }
    }

    override fun onDestroy() {
        // observe 的回调 lambda 捕获本 Activity，VM 生命周期更长，finish 时置空防泄漏。
        // 只能在 isFinishing 时清：旋转重建时新 Activity 的 observe 先于本 onDestroy 执行，
        // 无条件清空会误清新实例刚注册的回调，日志不再显示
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
                val stages by viewModel.stages.collectAsState()
                RssSourceDebugScreen(
                    logs = logs,
                    stages = stages,
                    query = query,
                    helpVisible = helpVisible,
                    isLoading = isLoading,
                    sortChipText = sortChipText,
                    onQueryChange = { query = it },
                    onSubmitQuery = ::startSearch,
                    onLongClickSortChip = ::showSortKindsDialog,
                    onShowListSrc = {
                        showDialogFragment(TextDialog("Html", viewModel.listSrc))
                    },
                    onShowContentSrc = {
                        showDialogFragment(TextDialog("Html", viewModel.contentSrc))
                    },
                    onBack = ::finish
                )
            }
        }
    }

    private fun startSearch(key: String) {
        helpVisible = false
        logs.clear()
        viewModel.startDebug(key, {
            isLoading = true
        }, {
            toastOnUi(appCtx.getString(R.string.ui_main_no_source_obtained))
        })
    }

    private fun showSortKindsDialog() {
        val kinds = sortKinds
        if (kinds.isEmpty()) return
        showComposeChoiceListDialog(
            title = appCtx.getString(R.string.homepage_kind_select_title),
            labels = kinds.map { it.first }
        ) { index ->
            val sort = kinds.getOrNull(index) ?: return@showComposeChoiceListDialog
            sortChipText = "${sort.first}::${sort.second}"
            startSearch(sortChipText)
        }
    }

    private fun initSortKinds() {
        lifecycleScope.launch {
            val kinds = viewModel.rssSource?.sortUrls()
                ?.filter { it.second.isNotBlank() }
                ?: return@launch
            sortKinds = kinds
            val first = kinds.firstOrNull() ?: return@launch
            sortChipText = "${first.first}::${first.second}"
            if (first.first.startsWith("ERROR:")) {
                logs.add(
                    appCtx.getString(R.string.ui_main_failed_load_discover_n, first.second)
                )
                helpVisible = false
            }
        }
    }
}
