package io.legado.app.ui.book.bookmark

import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Bookmark
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivityForBook
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 所有书签
 */
class AllBookmarkActivity : VMBaseActivity<ViewBinding, AllBookmarkViewModel>() {

    override val viewModel by viewModels<AllBookmarkViewModel>()
    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    private val bookmarksState = mutableStateOf<List<Bookmark>>(emptyList())
    private val selectedBookKeyState = mutableStateOf<String?>(null)
    private val sortModeState = mutableStateOf(BookmarkSortMode.TIME_DESC)
    private val exportDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            when (it.requestCode) {
                1 -> viewModel.exportBookmark(uri)
                2 -> viewModel.exportBookmarkMd(
                    uri,
                    AllBookmarkFilter.apply(
                        bookmarksState.value,
                        selectedBookKeyState.value,
                        sortModeState.value
                    )
                )
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        lifecycleScope.launch {
            appDb.bookmarkDao.flowAll().catch {
                AppLog.put("所有书签界面获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect { bookmarks ->
                bookmarksState.value = bookmarks
            }
        }
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppComposeTopBar(
                        title = stringResource(R.string.bookmark),
                        onBack = ::finish,
                        actions = listOf(
                            AppManagementAction(
                                text = stringResource(R.string.export_md),
                                iconRes = R.drawable.ic_export,
                                onClick = { exportDir.launch { requestCode = 2 } }
                            ),
                            AppManagementAction(
                                text = stringResource(R.string.more_menu),
                                iconRes = R.drawable.ic_more_vert,
                                menuActions = {
                                    listOf(
                                        AppManagementMenuAction(
                                            text = getString(R.string.export),
                                            onClick = { exportDir.launch { requestCode = 1 } }
                                        ),
                                        AppManagementMenuAction(
                                            text = getString(R.string.export_md),
                                            onClick = { exportDir.launch { requestCode = 2 } }
                                        )
                                    )
                                }
                            )
                        )
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val allBookmarks = bookmarksState.value
                        val selectedKey = selectedBookKeyState.value
                        val sortMode = sortModeState.value
                        val bookOptions = remember(allBookmarks) {
                            AllBookmarkFilter.extractBooks(allBookmarks)
                        }
                        val filtered = remember(allBookmarks, selectedKey, sortMode) {
                            AllBookmarkFilter.apply(allBookmarks, selectedKey, sortMode)
                        }
                        AllBookmarkScreen(
                            bookmarks = filtered,
                            bookOptions = bookOptions,
                            selectedBookKey = selectedKey,
                            sortMode = sortMode,
                            onSelectBook = { selectedBookKeyState.value = it },
                            onSelectSortMode = { sortModeState.value = it },
                            onItemClick = ::onItemClick,
                            onItemLongClick = ::onItemLongClick
                        )
                    }
                }
            }
        }
    }

    private fun onItemClick(bookmark: Bookmark, position: Int) {
        lifecycleScope.launch {
            val book = withContext(IO) {
                appDb.bookDao.getBook(bookmark.bookName, bookmark.bookAuthor)
            }
            if (book == null) {
                showDialogFragment(BookmarkDialog(bookmark, position))
            } else {
                startActivityForBook(book) {
                    putExtra("index", bookmark.chapterIndex)
                    putExtra("chapterPos", bookmark.chapterPos)
                }
            }
        }
    }

    private fun onItemLongClick(bookmark: Bookmark, position: Int) {
        showDialogFragment(BookmarkDialog(bookmark, position))
    }

}
