package io.legado.app.ui.book.manage

import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.data.entities.BookSource
import io.legado.app.help.DirectLinkUpload
import io.legado.app.help.book.contains
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.model.AutoTaskBookSettings
import io.legado.app.ui.book.group.GroupManageDialog
import io.legado.app.ui.book.group.GroupSelectDialog
import io.legado.app.ui.book.info.BookInfoNavigator
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementLazyColumn
import io.legado.app.ui.widget.compose.AppManagementListRow
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextFormDialogWithChecks
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.cnCompare
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.math.max

/**
 * 书架管理
 */
class BookshelfManageActivity :
    VMBaseActivity<ViewBinding, BookshelfManageViewModel>(),
    SourcePickerDialog.Callback,
    GroupSelectDialog.CallBack {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    override val viewModel by viewModels<BookshelfManageViewModel>()

    private val groupRequestCode = 22
    private val singleBookGroupRequestCode = 12
    private val addToGroupRequestCode = 34
    private val removeToGroupRequestCode = 42

    private var groupListState by mutableStateOf<List<BookGroup>>(emptyList())
    private var groupNameState by mutableStateOf("")
    private var searchQuery by mutableStateOf("")
    private var allBooks by mutableStateOf<List<Book>>(emptyList())
    private var selectedBookUrls by mutableStateOf<Set<String>>(emptySet())
    private var canDragSort by mutableStateOf(AppConfig.bookshelfSort == 3)
    private var openBookInfoByClickTitle by mutableStateOf(AppConfig.openBookInfoByClickTitle)
    private var actionItem: Book? = null
    private var booksFlowJob: Job? = null
    private val waitDialogDelegate = lazy { WaitDialog(this) }
    private val waitDialog by waitDialogDelegate

    private val exportDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showComposeTextInputDialog(
                title = getString(R.string.export_success),
                hint = getString(R.string.path),
                initialValue = uri.toString(),
                message = if (uri.toString().isAbsUrl()) DirectLinkUpload.getSummary() else null,
                readOnly = true,
                onPositive = {
                    sendToClip(uri.toString())
                }
            )
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        viewModel.groupId = intent.getLongExtra("groupId", -1)
        groupNameState = getString(R.string.no_group)
        lifecycleScope.launch {
            val resolvedName = withContext(IO) {
                appDb.bookGroupDao.getByID(viewModel.groupId)?.groupName
                    ?: getString(R.string.no_group)
            }
            viewModel.groupName = resolvedName
            groupNameState = resolvedName
        }
        waitDialog.setOnCancelListener {
            viewModel.batchChangeSourceCoroutine?.cancel()
        }

        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val visible = visibleBooks()
                val selected = visible.filter { it.bookUrl in selectedBookUrls }
                val dragEnabled = canDragSort && searchQuery.isEmpty()
                val lazyListState = rememberLazyListState()
                var orderedBooks by remember {
                    mutableStateOf(visible, referentialEqualityPolicy())
                }
                val visibleSignature = visible.joinToString("\u001F") { "${it.bookUrl}:${it.order}:${it.group}:${it.name}" }
                LaunchedEffect(visibleSignature) {
                    orderedBooks = visible
                }
                val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
                    orderedBooks = orderedBooks.toMutableList().apply {
                        add(to.index, removeAt(from.index))
                    }
                }

                AppManagementScaffold(
                    title = getString(R.string.bookshelf_management),
                    selectedCount = selected.size,
                    totalCount = visible.size,
                    searchQuery = searchQuery,
                    searchHint = getString(R.string.screen) + " • " + groupNameState,
                    onSearchChange = { searchQuery = it },
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.group),
                            iconRes = R.drawable.ic_groups,
                            menuActions = {
                                buildList {
                                    add(
                                        AppManagementMenuAction(
                                            text = getString(R.string.group_manage),
                                            onClick = { showDialogFragment<GroupManageDialog>() }
                                        )
                                    )
                                    groupListState.forEach { bookGroup ->
                                        add(
                                            AppManagementMenuAction(
                                                text = bookGroup.groupName,
                                                checked = bookGroup.groupId == viewModel.groupId,
                                                onClick = {
                                                    viewModel.groupName = bookGroup.groupName
                                                    groupNameState = bookGroup.groupName
                                                    viewModel.groupId = bookGroup.groupId
                                                    upBookDataByGroupId()
                                                }
                                            )
                                        )
                                    }
                                }
                            }
                        ),
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOf(
                                    AppManagementMenuAction(
                                        text = getString(R.string.export_all_use_book_source),
                                        onClick = {
                                            viewModel.saveAllUseBookSourceToFile { file ->
                                                exportDir.launch {
                                                    mode = HandleFileContract.EXPORT
                                                    fileData = HandleFileContract.FileData(
                                                        "bookSource.json",
                                                        file,
                                                        "application/json"
                                                    )
                                                }
                                            }
                                        }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.open_book_info_by_click_title),
                                        checked = openBookInfoByClickTitle,
                                        onClick = {
                                            val next = !openBookInfoByClickTitle
                                            AppConfig.openBookInfoByClickTitle = next
                                            openBookInfoByClickTitle = next
                                        }
                                    )
                                )
                            }
                        )
                    ),
                    bottomActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.move_to_group),
                            primary = true,
                            onClick = { selectGroup(groupRequestCode, 0) }
                        ),
                        AppManagementAction(
                            text = getString(R.string.allow_update),
                            onClick = { viewModel.upCanUpdate(selectedBooks(), true) }
                        ),
                        AppManagementAction(
                            text = getString(R.string.disable_update),
                            onClick = { viewModel.upCanUpdate(selectedBooks(), false) }
                        ),
                        AppManagementAction(
                            text = getString(R.string.add_to_group),
                            onClick = { selectGroup(addToGroupRequestCode, 0) }
                        ),
                        AppManagementAction(
                            text = getString(R.string.remove_group),
                            onClick = { selectGroup(removeToGroupRequestCode, 0) }
                        ),
                        AppManagementAction(
                            text = getString(R.string.change_source_batch),
                            onClick = { showDialogFragment<SourcePickerDialog>() }
                        ),
                        AppManagementAction(
                            text = getString(R.string.clear_cache),
                            onClick = { viewModel.clearCache(selectedBooks()) }
                        ),
                        AppManagementAction(
                            text = getString(R.string.check_selected_interval),
                            onClick = ::checkSelectedInterval
                        ),
                        AppManagementAction(
                            text = getString(R.string.batch_auto_task_update),
                            onClick = ::showBatchAutoTaskDialog
                        ),
                        AppManagementAction(
                            text = getString(R.string.delete),
                            danger = true,
                            onClick = ::alertDelSelection
                        )
                    ),
                    onBack = ::finish,
                    onSelectAll = ::toggleSelectAll,
                    onInvertSelection = ::revertSelection
                ) { palette ->
                    if (orderedBooks.isEmpty()) {
                        ListStatePlaceholder(
                            text = getString(R.string.empty),
                            textColor = palette.settings.secondaryText,
                            accentColor = palette.settings.accent,
                            fontFamily = palette.settings.bodyFontFamily
                        )
                    } else {
                        AppManagementLazyColumn(
                            palette = palette,
                            state = lazyListState
                        ) {
                            items(
                                items = orderedBooks,
                                key = { it.bookUrl },
                                contentType = { "manageBook" }
                            ) { book ->
                                val isSelected = book.bookUrl in selectedBookUrls
                                ReorderableItem(reorderState, key = book.bookUrl) {
                                    AppManagementListRow(
                                        title = book.name,
                                        subtitle = buildBookSubtitle(book),
                                        palette = palette,
                                        selected = isSelected,
                                        selectionVisible = true,
                                        subtitleMaxLines = 2,
                                        onToggleSelection = { toggleSelection(book.bookUrl) },
                                        onClick = {
                                            if (openBookInfoByClickTitle) {
                                                openBook(book)
                                            } else {
                                                toggleSelection(book.bookUrl)
                                            }
                                        },
                                        leadingContent = if (dragEnabled) {
                                            {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_drag_handle),
                                                    contentDescription = stringResource(R.string.sort),
                                                    tint = palette.settings.secondaryText,
                                                    modifier = Modifier
                                                        .padding(end = 6.dp)
                                                        .size(20.dp)
                                                        .draggableHandle(onDragStopped = { persistBookOrder(orderedBooks) })
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        trailingBeforeSwitch = {
                                            AppManagementIconAction(
                                                iconRes = R.drawable.ic_groups,
                                                contentDescription = getString(R.string.group),
                                                tint = palette.settings.secondaryText,
                                                onClick = {
                                                    actionItem = book
                                                    selectGroup(singleBookGroupRequestCode, book.group)
                                                }
                                            )
                                        },
                                        onDelete = { deleteBook(book) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        initGroupData()
        upBookDataByGroupId()
    }

    override fun observeLiveBus() {
        viewModel.batchChangeSourceState.observe(this) {
            if (it) {
                waitDialog.setText(R.string.change_source_batch)
                waitDialog.show()
            } else {
                waitDialog.dismiss()
            }
        }
        viewModel.batchChangeSourceProcessLiveData.observe(this) {
            waitDialog.setText(it)
        }
    }

    override fun onDestroy() {
        if (waitDialogDelegate.isInitialized() && waitDialog.isShowing) {
            waitDialog.dismiss()
        }
        super.onDestroy()
    }

    private fun initGroupData() {
        lifecycleScope.launch {
            appDb.bookGroupDao.flowAll().catch {
                AppLog.put("书架管理界面获取分组数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect {
                groupListState = it
            }
        }
    }

    private fun upBookDataByGroupId() {
        booksFlowJob?.cancel()
        booksFlowJob = lifecycleScope.launch {
            val bookSort = AppConfig.getBookSortByGroupId(viewModel.groupId)
            appDb.bookDao.flowByGroup(viewModel.groupId).map { list ->
                when (bookSort) {
                    1 -> list.sortedByDescending { it.latestChapterTime }
                    2 -> list.sortedWith { o1, o2 -> o1.name.cnCompare(o2.name) }
                    3 -> list.sortedBy { it.order }
                    4 -> list.sortedByDescending { max(it.latestChapterTime, it.durChapterTime) }
                    else -> list.sortedByDescending { it.durChapterTime }
                }
            }.catch {
                AppLog.put("书架管理界面获取书籍列表失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect { loaded ->
                allBooks = loaded
                val validUrls = loaded.mapTo(hashSetOf()) { it.bookUrl }
                selectedBookUrls = selectedBookUrls.filterTo(linkedSetOf()) { it in validUrls }
                canDragSort = bookSort == 3
            }
        }
    }

    private fun visibleBooks(): List<Book> {
        return if (searchQuery.isEmpty()) {
            allBooks
        } else {
            allBooks.filter { it.contains(searchQuery) }
        }
    }

    private fun selectedBooks(): List<Book> {
        return visibleBooks().filter { it.bookUrl in selectedBookUrls }
    }

    private fun buildBookSubtitle(book: Book): String {
        val origin = if (book.isLocal) getString(R.string.local_book) else book.originName
        val groupsText = groupListState
            .filter { it.groupId > 0 && (it.groupId and book.group) > 0 }
            .joinToString(",") { it.groupName }
            .ifBlank { getString(R.string.no_group) }
        return listOf(book.author, origin, groupsText)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }

    private fun toggleSelection(bookUrl: String) {
        selectedBookUrls = if (bookUrl in selectedBookUrls) {
            selectedBookUrls - bookUrl
        } else {
            selectedBookUrls + bookUrl
        }
    }

    private fun toggleSelectAll() {
        val visible = visibleBooks()
        if (visible.isEmpty()) return
        val visibleUrls = visible.mapTo(linkedSetOf()) { it.bookUrl }
        selectedBookUrls = if (visibleUrls.all { it in selectedBookUrls }) {
            selectedBookUrls - visibleUrls
        } else {
            selectedBookUrls + visibleUrls
        }
    }

    private fun revertSelection() {
        val visible = visibleBooks()
        if (visible.isEmpty()) return
        val next = selectedBookUrls.toMutableSet()
        visible.forEach { book ->
            if (!next.add(book.bookUrl)) {
                next.remove(book.bookUrl)
            }
        }
        selectedBookUrls = next
    }

    private fun checkSelectedInterval() {
        val visible = visibleBooks()
        val positions = visible.mapIndexedNotNull { index, book ->
            index.takeIf { book.bookUrl in selectedBookUrls }
        }
        if (positions.isEmpty()) return
        val minPos = positions.first()
        val maxPos = positions.last()
        selectedBookUrls = selectedBookUrls + visible.subList(minPos, maxPos + 1).map { it.bookUrl }
    }

    private fun persistBookOrder(reordered: List<Book>) {
        if (reordered.map { it.bookUrl } == allBooks.map { it.bookUrl }) return
        val orders = allBooks.map { it.order }
        val useExistingOrders = orders.size == reordered.size && orders.distinct().size == orders.size
        val updated = reordered.mapIndexedNotNull { index, book ->
            val targetOrder = if (useExistingOrders) orders[index] else index + 1
            if (book.order != targetOrder) book.copy(order = targetOrder) else null
        }
        if (updated.isNotEmpty()) {
            viewModel.updateBook(*updated.toTypedArray())
        }
    }

    private fun showBatchAutoTaskDialog() {
        val selected = selectedBooks()
        if (selected.isEmpty()) {
            toastOnUi(R.string.no_book_can_auto_update)
            return
        }
        viewModel.findAutoTaskBooks(selected) { books ->
            if (books.isEmpty()) {
                toastOnUi(R.string.no_book_can_auto_update)
                return@findAutoTaskBooks
            }
            val defaultHours = LocalConfig.bookAutoTaskIntervalHours.coerceIn(
                AutoTaskBookSettings.MIN_INTERVAL_HOURS,
                AutoTaskBookSettings.MAX_INTERVAL_HOURS
            )
            showComposeTextFormDialogWithChecks(
                title = getString(R.string.batch_auto_task_update_dialog_title, books.size),
                labels = listOf("${getString(R.string.auto_task_interval)} (${getString(R.string.time_hour)})"),
                initialValues = listOf(defaultHours.toString()),
                numericFields = setOf(0),
                checkboxLabels = listOf(
                    getString(R.string.auto_task_enable),
                    getString(R.string.auto_task_notify_switch),
                    getString(R.string.auto_task_cache_switch)
                ),
                checkedIndices = setOf(0, 1),
                onPositive = { values, checks ->
                    val hours = values.firstOrNull()
                        ?.trim()
                        ?.toIntOrNull()
                        ?.coerceIn(
                            AutoTaskBookSettings.MIN_INTERVAL_HOURS,
                            AutoTaskBookSettings.MAX_INTERVAL_HOURS
                        )
                        ?: defaultHours
                    val settings = AutoTaskBookSettings(
                        enabled = checks.getOrNull(0) == true,
                        notifyEnabled = checks.getOrNull(1) == true,
                        cacheEnabled = checks.getOrNull(2) == true,
                        intervalHours = hours
                    )
                    viewModel.saveAutoTaskBooks(books, settings) { savedCount ->
                        if (savedCount == 0) {
                            toastOnUi(R.string.no_book_can_auto_update)
                        } else {
                            LocalConfig.bookAutoTaskIntervalHours = hours
                            toastOnUi(
                                if (settings.enabled) R.string.auto_task_book_update_saved
                                else R.string.auto_task_book_update_deleted
                            )
                        }
                    }
                }
            )
        }
    }

    private fun alertDelSelection() {
        val selected = selectedBooks()
        if (selected.isEmpty()) return
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            advancedCheckboxLabel = getString(R.string.delete_book_file),
            advancedCheckboxDefault = LocalConfig.deleteBookOriginal,
            directCheckbox = true,
            onPositiveWithCheck = { checked ->
                LocalConfig.deleteBookOriginal = checked
                viewModel.deleteBook(selected, checked)
            }
        )
    }

    private fun selectGroup(requestCode: Int, groupId: Long) {
        showDialogFragment(GroupSelectDialog(groupId, requestCode))
    }

    override fun upGroup(requestCode: Int, groupId: Long) {
        when (requestCode) {
            groupRequestCode -> selectedBooks().let { books ->
                val array = Array(books.size) { books[it].copy(group = groupId) }
                viewModel.updateBook(*array)
            }
            singleBookGroupRequestCode -> {
                actionItem?.let {
                    viewModel.updateBook(it.copy(group = groupId))
                }
            }
            addToGroupRequestCode -> selectedBooks().let { books ->
                val array = Array(books.size) { index ->
                    val book = books[index]
                    book.copy(group = book.group or groupId)
                }
                viewModel.updateBook(*array)
            }
            removeToGroupRequestCode -> selectedBooks().let { books ->
                val array = Array(books.size) { index ->
                    val book = books[index]
                    book.copy(group = book.group and groupId.inv())
                }
                viewModel.updateBook(*array)
            }
        }
    }

    private fun deleteBook(book: Book) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            // 非本地书没有原文件可删，不渲染复选框，回调拿到的是 advancedCheckboxDefault
            advancedCheckboxLabel = getString(R.string.delete_book_file).takeIf { book.isLocal },
            advancedCheckboxDefault = LocalConfig.deleteBookOriginal,
            directCheckbox = true,
            onPositiveWithCheck = { checked ->
                LocalConfig.deleteBookOriginal = checked
                viewModel.deleteBook(listOf(book), checked)
            }
        )
    }

    private fun openBook(book: Book) {
        BookInfoNavigator.open(this, book)
    }

    override fun sourceOnClick(source: BookSource) {
        viewModel.changeSource(selectedBooks(), source)
        viewModel.batchChangeSourceState.value = true
    }
}
