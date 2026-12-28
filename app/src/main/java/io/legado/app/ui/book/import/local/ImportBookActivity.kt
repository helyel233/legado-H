package io.legado.app.ui.book.import.local

import android.app.ProgressDialog
import android.net.Uri
import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.dialogs.progressDialog
import io.legado.app.lib.permission.Permissions
import io.legado.app.lib.permission.PermissionsCompat
import io.legado.app.ui.book.import.BaseImportBookActivity
import io.legado.app.ui.book.import.ImportBookItemUi
import io.legado.app.ui.book.import.ImportBookScreen
import io.legado.app.ui.book.import.ImportBookSelection
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.ArchiveUtils
import io.legado.app.utils.ConvertUtils
import io.legado.app.utils.FileDoc
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.isUri
import io.legado.app.utils.launch
import io.legado.app.utils.putPrefInt
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File

/**
 * 导入本地书籍界面
 */
class ImportBookActivity : BaseImportBookActivity<ImportBookViewModel>() {

    override val viewModel by viewModels<ImportBookViewModel>()
    private var scanDocJob: Job? = null
    private var currentPathText: String = ""
    private var importProgressDialog: ProgressDialog? = null
    private var rawDocs: List<ImportBook> = emptyList()

    private val itemsState = mutableStateOf<List<ImportBookItemUi>>(emptyList())
    private val selectedIdsState = mutableStateOf<Set<String>>(emptySet())
    private val searchQueryState = mutableStateOf("")
    private val pathTextState = mutableStateOf("")
    private val canGoBackState = mutableStateOf(false)
    private val isLoadingState = mutableStateOf(false)
    private val showEmptyState = mutableStateOf(false)
    private val sortState = mutableIntStateOf(0)

    private val selectFolder = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            AppConfig.importBookPath = uri.toString()
            initRootDoc(true)
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        sortState.intValue = viewModel.sort
        initComposeContent()
        onBackPressedDispatcher.addCallback(this) {
            if (!goBackDir()) {
                finish()
            }
        }
        lifecycleScope.launch {
            if (setBookStorage() && AppConfig.importBookPath.isNullOrBlank()) {
                AppConfig.importBookPath = AppConfig.defaultBookTreeUri
            }
            initData()
        }
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
            val currentSort = sortState.intValue
            ImportBookScreen(
                title = getString(R.string.local_book),
                searchQuery = searchQueryState.value,
                searchHint = getString(R.string.screen) + " • " + getString(R.string.local_book),
                onSearchChange = { query ->
                    searchQueryState.value = query
                    onSearchTextChange(query)
                },
                topActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.select_folder),
                        iconRes = R.drawable.ic_folder_open,
                        onClick = { selectFolder.launch() }
                    ),
                    AppManagementAction(
                        text = getString(R.string.sort),
                        iconRes = R.drawable.ic_sort,
                        menuActions = {
                            listOf(
                                AppManagementMenuAction(
                                    text = getString(R.string.sort_by_name),
                                    checked = currentSort == 0,
                                    onClick = { upSort(0) }
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.sort_by_size),
                                    checked = currentSort == 1,
                                    onClick = { upSort(1) }
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.sort_by_time),
                                    checked = currentSort == 2,
                                    onClick = { upSort(2) }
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
                                    text = getString(R.string.scan_folder),
                                    onClick = ::scanFolder
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.import_file_name),
                                    onClick = ::alertImportFileName
                                )
                            )
                        }
                    )
                ),
                bottomActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.delete),
                        onClick = ::deleteSelected
                    ),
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
                emptyText = getString(R.string.empty_msg_import_book),
                showEmpty = showEmptyState.value,
                onBack = ::finish,
                onSelectAll = ::toggleSelectAll,
                onInvertSelection = ::revertSelection,
                onItemClick = ::onItemClick
            )
        }
            }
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

    private fun deleteSelected() {
        val selected = rawDocs.filter { it.file.toString() in selectedIdsState.value }.toHashSet()
        if (selected.isEmpty()) return
        viewModel.deleteDoc(selected) {
            rawDocs = rawDocs.filterNot { it in selected }
            selectedIdsState.value = emptySet()
            itemsState.value = rawDocs.map { it.toUi() }
            viewModel.dataCallback?.removeItems(selected)
        }
    }

    override fun onDestroy() {
        importProgressDialog?.dismiss()
        importProgressDialog = null
        super.onDestroy()
    }

    private fun addSelectedToBookshelf() {
        val selected = rawDocs.filter { it.file.toString() in selectedIdsState.value }.toHashSet()
        if (selected.isEmpty()) return
        importProgressDialog?.dismiss()
        importProgressDialog = progressDialog(
            title = appCtx.getString(R.string.ui_book_import_books),
            message = appCtx.getString(R.string.ui_book_preparing_import),
        ) {
            max = selected.size.coerceAtLeast(1)
            progress = 0
            setCancelable(false)
        }
        viewModel.addToBookshelfWithProgress(selected, onProgress = {}) {
            importProgressDialog?.dismiss()
            importProgressDialog = null
            selected.forEach {
                it.isOnBookShelf = true
            }
            selectedIdsState.value = emptySet()
            itemsState.value = rawDocs.map { it.toUi() }
        }
    }

    private fun onItemClick(item: ImportBookItemUi) {
        val doc = rawDocs.firstOrNull { it.file.toString() == item.id } ?: return
        when {
            doc.isDir -> nextDoc(doc.file)
            doc.isOnBookShelf -> startRead(doc.file)
            else -> {
                selectedIdsState.value = ImportBookSelection.toggleSelection(
                    selectedIdsState.value,
                    item
                )
            }
        }
    }

    private fun initData() {
        viewModel.dataFlowStart = {
            initRootDoc()
        }
        lifecycleScope.launch {
            viewModel.dataFlow.conflate().collect { docs ->
                rawDocs = docs.toList()
                val mapped = rawDocs.map { it.toUi() }
                itemsState.value = mapped
                selectedIdsState.value = ImportBookSelection.pruneSelection(
                    mapped,
                    selectedIdsState.value
                )
            }
        }
        lifecycleScope.launch {
            viewModel.scanProgressFlow.collect { progress ->
                if (progress == null) {
                    isLoadingState.value = false
                    pathTextState.value = currentPathText
                } else {
                    isLoadingState.value = true
                    pathTextState.value =
                        "扫描中：已扫${progress.scannedDirs}个文件夹，发现${progress.foundBooks}本，待扫${progress.pendingDirs}个"
                }
            }
        }
        lifecycleScope.launch {
            viewModel.importProgressFlow.collect { progress ->
                if (progress == null) {
                    isLoadingState.value = false
                    pathTextState.value = currentPathText
                } else {
                    isLoadingState.value = true
                    val message = progress.message.ifBlank {
                        "导入中：${progress.processed}/${progress.total}，成功${progress.imported}，失败${progress.failed}"
                    }
                    pathTextState.value = message
                    importProgressDialog?.run {
                        max = progress.total
                        this.progress = progress.processed
                        setMessage("${message}\n成功${progress.imported}本，失败${progress.failed}本")
                    }
                }
            }
        }
    }

    private fun initRootDoc(changedFolder: Boolean = false) {
        if (viewModel.rootDoc != null && !changedFolder) {
            upPath()
        } else {
            val lastPath = AppConfig.importBookPath
            if (lastPath.isNullOrBlank()) {
                showEmptyState.value = true
                selectFolder.launch()
            } else {
                val rootUri = if (lastPath.isUri()) {
                    lastPath.toUri()
                } else {
                    Uri.fromFile(File(lastPath))
                }
                when {
                    rootUri.isContentScheme() -> initRootPath(rootUri)
                    else -> initRootPath(rootUri.path!!)
                }
            }
        }
    }

    private fun initRootPath(rootUri: Uri) {
        kotlin.runCatching {
            val doc = DocumentFile.fromTreeUri(this, rootUri)
            if (doc == null || doc.name.isNullOrEmpty() || !doc.isDirectory) {
                showEmptyState.value = true
                selectFolder.launch()
            } else {
                viewModel.subDocs.clear()
                viewModel.rootDoc = FileDoc.fromDocumentFile(doc)
                upPath()
            }
        }.onFailure {
            showEmptyState.value = true
            selectFolder.launch()
        }
    }

    private fun initRootPath(path: String) {
        showEmptyState.value = true
        PermissionsCompat.Builder()
            .addPermissions(*Permissions.Group.STORAGE)
            .rationale(R.string.tip_perm_request_storage)
            .onGranted {
                kotlin.runCatching {
                    val file = File(path)
                    if (!file.isDirectory) {
                        showEmptyState.value = true
                        selectFolder.launch()
                    } else {
                        viewModel.subDocs.clear()
                        viewModel.rootDoc = FileDoc.fromFile(file)
                        upPath()
                    }
                }.onFailure {
                    showEmptyState.value = true
                    selectFolder.launch()
                }
            }
            .request()
    }

    private fun upSort(sort: Int) {
        viewModel.sort = sort
        sortState.intValue = sort
        putPrefInt(PreferKey.localBookImportSort, sort)
        if (scanDocJob?.isActive != true) {
            viewModel.dataCallback?.upAdapter()
        }
    }

    @Synchronized
    private fun upPath() {
        canGoBackState.value = viewModel.subDocs.isNotEmpty()
        viewModel.rootDoc?.let {
            scanDocJob?.cancel()
            upDocs(it)
        }
    }

    private fun upDocs(rootDoc: FileDoc) {
        showEmptyState.value = false
        var path = rootDoc.name + File.separator
        var lastDoc = rootDoc
        for (doc in viewModel.subDocs) {
            lastDoc = doc
            path = path + doc.name + File.separator
        }
        currentPathText = path
        pathTextState.value = currentPathText
        selectedIdsState.value = emptySet()
        rawDocs = emptyList()
        itemsState.value = emptyList()
        viewModel.loadDoc(lastDoc)
    }

    /**
     * 扫描当前文件夹及所有子文件夹
     */
    private fun scanFolder() {
        viewModel.rootDoc?.let { doc ->
            rawDocs = emptyList()
            selectedIdsState.value = emptySet()
            itemsState.value = emptyList()
            val lastDoc = viewModel.subDocs.lastOrNull() ?: doc
            isLoadingState.value = true
            scanDocJob?.cancel()
            scanDocJob = lifecycleScope.launch(IO) {
                viewModel.scanDoc(lastDoc)
                withContext(Main) {
                    isLoadingState.value = false
                }
            }
        }
    }

    private fun alertImportFileName() {
        showComposeTextInputDialog(
            title = getString(R.string.import_file_name),
            message = appCtx.getString(R.string.ui_book_use_js_filename_variable_src),
            hint = "js",
            initialValue = AppConfig.bookImportFileName.orEmpty(),
            onPositive = { AppConfig.bookImportFileName = it }
        )
    }

    @Synchronized
    private fun nextDoc(fileDoc: FileDoc) {
        viewModel.subDocs.add(fileDoc)
        upPath()
    }

    @Synchronized
    private fun goBackDir(): Boolean {
        return if (viewModel.subDocs.isNotEmpty()) {
            viewModel.subDocs.removeAt(viewModel.subDocs.lastIndex)
            upPath()
            true
        } else {
            false
        }
    }

    override fun onSearchTextChange(newText: String?) {
        viewModel.updateCallBackFlow(newText)
    }

    private fun startRead(fileDoc: FileDoc) {
        if (!ArchiveUtils.isArchive(fileDoc.name)) {
            lifecycleScope.launch {
                val book = withContext(IO) {
                    appDb.bookDao.getBookByFileName(fileDoc.name)?.also {
                        val filePath = fileDoc.toString()
                        if (it.bookUrl != filePath) {
                            it.bookUrl = filePath
                            appDb.bookDao.insert(it)
                        }
                    }
                }
                if (isFinishing || isDestroyed) return@launch
                book?.let { startReadBook(it) }
            }
        } else {
            onArchiveFileClick(fileDoc)
        }
    }

    private fun ImportBook.toUi(): ImportBookItemUi {
        return ImportBookItemUi(
            id = file.toString(),
            name = name,
            isDir = isDir,
            isOnBookShelf = isOnBookShelf,
            tag = if (isDir) "" else name.substringAfterLast("."),
            sizeText = if (isDir) "" else ConvertUtils.formatFileSize(size),
            dateText = if (isDir) "" else AppConst.dateFormat.format(lastModified),
        )
    }
}
