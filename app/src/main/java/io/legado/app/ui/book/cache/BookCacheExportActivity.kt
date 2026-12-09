package io.legado.app.ui.book.cache

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.utils.isContentScheme

/**
 * 书籍缓存单独导出（移植自 Legado_Max）
 */
class BookCacheExportActivity :
    BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    private val viewModel by viewModels<BookCacheExportViewModel>()

    private val selectDir = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            if (it.isContentScheme()) {
                val modeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                runCatching { contentResolver.takePersistableUriPermission(it, modeFlags) }
            }
            viewModel.exportSelectedBooks(it)
        }
    }

    private val selectZip = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            if (it.isContentScheme()) {
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        it, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.importFromZip(this, it)
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppComposeTopBar(
                        title = stringResource(R.string.book_cache_export_title),
                        onBack = ::finish
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        val items by viewModel.items.collectAsStateWithLifecycle()
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        BookCacheExportScreen(
                            items = items,
                            state = state,
                            onToggle = { viewModel.toggleSelect(it.book) },
                            onToggleAll = { viewModel.setAllSelected(!viewModel.isAllSelected()) },
                            onExport = { selectDir.launch(null) },
                            onImport = {
                                selectZip.launch(arrayOf("application/zip", "application/octet-stream"))
                            },
                            onDismiss = { finish() }
                        )
                    }
                }
            }
        }
    }
}
