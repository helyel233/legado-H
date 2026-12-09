package io.legado.app.ui.rss.article

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.entities.RssSource
import io.legado.app.help.webView.WebViewPool
import io.legado.app.ui.rss.read.ReadRss
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi

class RssSearchActivity : VMBaseActivity<ViewBinding, RssSortViewModel>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<RssSortViewModel>()

    private var rssSource by mutableStateOf<RssSource?>(null)
    private var queryDraft by mutableStateOf("")
    private var submittedKey by mutableStateOf<String?>(null)
    private var autoFocusSearch by mutableStateOf(false)
    private var searchSignal by mutableIntStateOf(0)

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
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

                AppManagementScaffold(
                    title = submittedKey?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.rss_search_hint),
                    selectedCount = 0,
                    totalCount = 0,
                    onBack = ::finish
                ) { palette ->
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppSearchField(
                                query = queryDraft,
                                onQueryChange = { queryDraft = it },
                                modifier = Modifier.weight(1f),
                                hint = stringResource(R.string.rss_search_hint),
                                palette = palette,
                                onSearch = {
                                    val key = queryDraft.trim()
                                    if (key.isNotBlank()) {
                                        focusManager.clearFocus()
                                        submitSearch(key)
                                    }
                                },
                                focusRequester = searchFocusRequester
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AppManagementIconAction(
                                iconRes = R.drawable.ic_search,
                                contentDescription = stringResource(R.string.search),
                                tint = palette.settings.accent,
                                onClick = {
                                    val key = queryDraft.trim()
                                    if (key.isNotBlank()) {
                                        focusManager.clearFocus()
                                        submitSearch(key)
                                    }
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        ) {
                            val source = rssSource
                            val searchUrl = source?.searchUrl
                            val activeKey = submittedKey
                            if (source != null && !searchUrl.isNullOrBlank() && !activeKey.isNullOrBlank()) {
                                RssArticleFeedPane(
                                    source = source,
                                    sortName = stringResource(R.string.search),
                                    sortUrl = searchUrl,
                                    searchKey = activeKey,
                                    articleStyle = source.articleStyle,
                                    isActivePage = true,
                                    refreshSignal = searchSignal,
                                    palette = palette,
                                    onOpenArticle = { article ->
                                        ReadRss.readRss(this@RssSearchActivity, article, source)
                                    }
                                )
                            } else {
                                ListStatePlaceholder(
                                    text = stringResource(R.string.rss_search_hint),
                                    textColor = palette.settings.secondaryText,
                                    accentColor = palette.settings.accent,
                                    fontFamily = palette.settings.bodyFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }
        initData()
        onBackPressedDispatcher.addCallback(this) {
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        queryDraft = ""
        submittedKey = null
        initData()
    }

    override fun onPause() {
        WebViewPool.scheduleDestroyScope(WebViewPool.Scope.RSS)
        super.onPause()
    }

    override fun onDestroy() {
        WebViewPool.destroyScope(WebViewPool.Scope.RSS)
        super.onDestroy()
    }

    private fun initData() {
        viewModel.initData(intent) {
            val source = viewModel.rssSource
            if (source == null || source.searchUrl.isNullOrBlank()) {
                toastOnUi(R.string.rss_source_empty)
                finish()
                return@initData
            }
            rssSource = source
            val key = intent.getStringExtra("key").orEmpty()
            if (key.isBlank()) {
                queryDraft = ""
                submittedKey = null
                autoFocusSearch = true
            } else {
                queryDraft = key
                submitSearch(key)
            }
        }
    }

    private fun submitSearch(key: String) {
        val source = viewModel.rssSource ?: return
        if (source.searchUrl.isNullOrBlank()) return
        viewModel.searchKey = key
        submittedKey = key
        autoFocusSearch = false
        searchSignal++
    }

    companion object {
        fun start(context: Context, sourceUrl: String, key: String? = null) {
            context.startActivity<RssSearchActivity> {
                putExtra("sourceUrl", sourceUrl)
                putExtra("key", key)
            }
        }
    }
}
