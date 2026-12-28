package io.legado.app.ui.book.import.remote

import android.net.Uri
import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.model.remote.RemoteBook
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.import.BaseImportBookActivity
import io.legado.app.ui.book.import.ImportBookItemUi
import io.legado.app.ui.book.import.ImportBookScreen
import io.legado.app.ui.book.import.ImportBookSelection
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.ArchiveUtils
import io.legado.app.utils.ConvertUtils
import io.legado.app.utils.FileDoc
import io.legado.app.utils.find
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File

/**
 * 展示远程书籍
 */
class RemoteBookActivity : BaseImportBookActivity<RemoteBookViewModel>(),
    ServersDialog.Callback {

    override val viewModel by viewModels<RemoteBookViewModel>()
    private var rawBooks: List<RemoteBook> = emptyList()
    private var isFetchingRemote = false

    private val itemsState = mutableStateOf<List<ImportBookItemUi>>(emptyList())
    private val selectedIdsState = mutableStateOf<Set<String>>(emptySet())
    private val searchQueryState = mutableStateOf("")
    private val pathTextState = mutableStateOf("")
    private val canGoBackState = mutableStateOf(false)
    private val isLoadingState = mutableStateOf(false)
    private val showEmptyState = mutableStateOf(false)
    private val sortKeyState = mutableStateOf(RemoteBookSort.Default)

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        sortKeyState.value = viewModel.sortKey
        initComposeContent()
        onBackPressedDispatcher.addCallback(this) {
            if (!goBackDir()) {
                finish()
            }
        }
        lifecycleScope.launch {
            if (!setBookStorage()) {
                finish()
                return@launch
            }
            if (!LocalConfig.webDavBookHelpVersionIsLast) {
                showHelp("webDavBookHelp")
            }
            launch {
                viewModel.dataFlow.conflate().collect { sortedRemoteBooks ->
                    rawBooks = sortedRemoteBooks.toList()
                    val mapped = rawBooks.map { it.toUi() }
                    itemsState.value = mapped
                    selectedIdsState.value = ImportBookSelection.pruneSelection(
                        mapped,
                        selectedIdsState.value
                    )
                    isLoadingState.value = isFetchingRemote
                    showEmptyState.value = !isFetchingRemote && sortedRemoteBooks.isEmpty()
                    delay(500)
                }
            }
            viewModel.initData {
                upPath()
            }
        }
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
            val currentSort = sortKeyState.value
            ImportBookScreen(
                title = getString(R.string.remote_book),
                searchQuery = searchQueryState.value,
                searchHint = getString(R.string.screen) + " • " + getString(R.string.remote_book),
                onSearchChange = { query ->
                    searchQueryState.value = query
                    onSearchTextChange(query)
                },
                topActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.refresh),
                        iconRes = R.drawable.ic_refresh_black_24dp,
                        onClick = ::upPath
                    ),
                    AppManagementAction(
                        text = getString(R.string.sort),
                        iconRes = R.drawable.ic_baseline_sort_24,
                        menuActions = {
                            listOf(
                                AppManagementMenuAction(
                                    text = getString(R.string.sort_by_name),
                                    checked = currentSort == RemoteBookSort.Name,
                                    onClick = {
                                        sortCheck(RemoteBookSort.Name)
                                        upPath()
                                    }
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.sort_by_lastUpdateTime),
                                    checked = currentSort == RemoteBookSort.Default,
                                    onClick = {
                                        sortCheck(RemoteBookSort.Default)
                                        upPath()
                                    }
                                )
                            )
                        }
                    ),
                    AppManagementAction(
                        text = getString(R.string.more_menu),
                        iconRes = R.drawable.ic_more_vert,
                        menuActions = {
                            listOf(
                                AppManagementMenuAction(
                                    text = getString(R.string.server_config),
                                    onClick = { showDialogFragment<ServersDialog>() }
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.help),
                                    onClick = { showHelp("webDavBookHelp") }
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.log),
                                    onClick = { showDialogFragment<AppLogDialog>() }
                                )
                            )
                        }
                    )
                ),
                bottomActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.add_to_bookshelf),
                        primary = true,
                        onClick = ::addSelectedToBookshelf
                    )
                ),
                pathText = pathTextState.value,
                canGoBack = canGoBackState.value,
                onGoBackDir = { goBackDir() },
                isLoading = isLoadingState.value,
                items = itemsState.value,
                selectedIds = selectedIdsState.value,
                emptyText = getString(R.string.empty),
                showEmpty = showEmptyState.value,
                onBack = ::finish,
                onSelectAll = ::toggleSelectAll,
                onInvertSelection = ::revertSelection,
                onItemClick = ::onItemClick,
                onItemLongClick = ::onItemLongClick
            )
        }
            }
    }

    override fun observeLiveBus() {
        viewModel.permissionDenialLiveData.observe(this) {
            localBookTreeSelect.launch {
                title = getString(R.string.select_book_folder)
            }
        }
    }

    private fun sortCheck(sortKey: RemoteBookSort) {
        if (viewModel.sortKey == sortKey) {
            viewModel.sortAscending = !viewModel.sortAscending
        } else {
            viewModel.sortAscending = true
            viewModel.sortKey = sortKey
        }
        sortKeyState.value = viewModel.sortKey
    }

    private fun toggleSelectAll() {
        val items = itemsState.value
        val checkableCount = ImportBookSelection.checkableIds(items).size
        val selectAll = selectedIdsState.value.size < checkableCount
        selectedIdsState.value = ImportBookSelection.selectAll(items, selectAll)
    }

    private fun revertSelection() {
        selectedIdsState.value = ImportBookSelection.revertSelection(
            itemsState.value,
            selectedIdsState.value
        )
    }

    private fun addSelectedToBookshelf() {
        val selected = rawBooks.filter { it.path in selectedIdsState.value }.toHashSet()
        if (selected.isEmpty()) return
        isLoadingState.value = true
        viewModel.addToBookshelf(selected) {
            selectedIdsState.value = emptySet()
            itemsState.value = rawBooks.map { it.toUi() }
            isLoadingState.value = false
        }
    }

    private fun onItemClick(item: ImportBookItemUi) {
        val remoteBook = rawBooks.firstOrNull { it.path == item.id } ?: return
        when {
            remoteBook.isDir -> openDir(remoteBook)
            remoteBook.isOnBookShelf -> startRead(remoteBook)
            else -> {
                selectedIdsState.value = ImportBookSelection.toggleSelection(
                    selectedIdsState.value,
                    item
                )
            }
        }
    }

    private fun onItemLongClick(item: ImportBookItemUi) {
        val remoteBook = rawBooks.firstOrNull { it.path == item.id } ?: return
        if (remoteBook.isOnBookShelf) {
            addToBookShelfAgain(remoteBook)
        }
    }

    private fun goBackDir(): Boolean {
        if (viewModel.dirList.isEmpty()) {
            return false
        }
        viewModel.dirList.removeLastOrNull()
        upPath()
        return true
    }

    private fun upPath() {
        canGoBackState.value = viewModel.dirList.isNotEmpty()
        var path = if (viewModel.isDefaultWebdav) {
            "books" + File.separator
        } else {
            File.separator
        }
        viewModel.dirList.forEach {
            path = path + it.filename + File.separator
        }
        pathTextState.value = path
        rawBooks = emptyList()
        itemsState.value = emptyList()
        selectedIdsState.value = emptySet()
        showEmptyState.value = false
        viewModel.loadRemoteBookList(
            viewModel.dirList.lastOrNull()?.path
        ) { loading ->
            isFetchingRemote = loading
            isLoadingState.value = loading
            if (!loading && rawBooks.isEmpty()) {
                showEmptyState.value = true
            }
        }
    }

    private fun openDir(remoteBook: RemoteBook) {
        viewModel.dirList.add(remoteBook)
        upPath()
    }

    override fun onDialogDismiss(tag: String) {
        viewModel.initData {
            upPath()
        }
    }

    override fun onSearchTextChange(newText: String?) {
        viewModel.updateCallBackFlow(newText)
    }

    private fun showRemoteBookDownloadAlert(
        remoteBook: RemoteBook,
        onDownloadFinish: (() -> Unit)? = null
    ) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.archive_not_found),
            positiveText = getString(R.string.ok),
            negativeText = getString(R.string.no),
            onPositive = {
                viewModel.addToBookshelf(hashSetOf(remoteBook)) {
                    onDownloadFinish?.invoke()
                }
            }
        )
    }

    private fun startRead(remoteBook: RemoteBook) {
        val downloadFileName = remoteBook.filename
        if (!ArchiveUtils.isArchive(downloadFileName)) {
            lifecycleScope.launch {
                val book = withContext(Dispatchers.IO) {
                    appDb.bookDao.getBookByFileName(downloadFileName)
                }
                if (isFinishing || isDestroyed) return@launch
                book?.let { startReadBook(it) }
            }
        } else {
            AppConfig.defaultBookTreeUri ?: return
            val downloadArchiveFileDoc = FileDoc.fromUri(Uri.parse(AppConfig.defaultBookTreeUri), true)
                .find(downloadFileName)
            if (downloadArchiveFileDoc == null) {
                showRemoteBookDownloadAlert(remoteBook) {
                    startRead(remoteBook)
                }
            } else {
                onArchiveFileClick(downloadArchiveFileDoc)
            }
        }
    }

    private fun addToBookShelfAgain(remoteBook: RemoteBook) {
        showComposeConfirmDialog(
            title = getString(R.string.sure),
            message = appCtx.getString(R.string.ui_book_add_bookshelf_again),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            onPositive = {
                isLoadingState.value = true
                viewModel.addToBookshelf(hashSetOf(remoteBook)) {
                    isLoadingState.value = false
                }
            }
        )
    }

    private fun RemoteBook.toUi(): ImportBookItemUi {
        return ImportBookItemUi(
            id = path,
            name = filename,
            isDir = isDir,
            isOnBookShelf = isOnBookShelf,
            tag = if (isDir) "" else contentType,
            sizeText = if (isDir) "" else ConvertUtils.formatFileSize(size),
            dateText = if (isDir) "" else AppConst.dateFormat.format(lastModify),
        )
    }
}
