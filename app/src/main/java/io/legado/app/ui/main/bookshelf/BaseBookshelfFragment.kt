package io.legado.app.ui.main.bookshelf

import android.annotation.SuppressLint
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.Toolbar
import androidx.core.view.children
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.LiveData
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseFragment
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.DirectLinkUpload
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.UiAestheticPrefs
import io.legado.app.help.storage.Restore
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.cache.CacheActivity
import io.legado.app.ui.book.group.GroupManageDialog
import io.legado.app.ui.book.import.local.ImportBookActivity
import io.legado.app.ui.book.import.remote.RemoteBookActivity
import io.legado.app.ui.book.manage.BookshelfManageActivity
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.main.MainViewModel
import io.legado.app.ui.main.librarysearch.LibrarySearchActivity
import io.legado.app.ui.widget.ModernActionPopup
import io.legado.app.ui.widget.compose.ComposeMultiChoiceDialog
import io.legado.app.ui.widget.compose.ComposeTextInputDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.postEvent
import io.legado.app.utils.readText
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import splitties.init.appCtx
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

abstract class BaseBookshelfFragment(layoutId: Int) : VMBaseFragment<BookshelfViewModel>(layoutId) {

    val activityViewModel by activityViewModels<MainViewModel>()
    override val viewModel by viewModels<BookshelfViewModel>()

    private val importBookshelf = registerForActivityResult(HandleFileContract()) {
        // Activity 结果回调在主线程：书架导出 JSON 可达数 MB，读文件放 IO，
        // 导入本身由 viewModel.execute 切后台。IO 里用回调时捕获的 context 与 appCtx toast，
        // requireContext()/Fragment.toastOnUi(requireActivity()) 在页面已关闭时会抛未捕获异常
        val context = context ?: return@registerForActivityResult
        lifecycleScope.launch(IO) {
            val text = kotlin.runCatching { it.uri?.readText(context) }.getOrElse { error ->
                appCtx.toastOnUi(error.localizedMessage ?: "ERROR")
                return@launch
            }
            text?.let { str -> viewModel.importBookshelf(str, groupId) }
        }
    }
    private val exportResult = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showDialogFragment(
                ComposeTextInputDialog.create(
                    title = getString(R.string.export_success),
                    hint = getString(R.string.path),
                    initialValue = uri.toString(),
                    message = DirectLinkUpload.getSummary().takeIf { uri.toString().isAbsUrl() },
                    readOnly = true,
                    positiveText = getString(android.R.string.ok),
                    negativeText = getString(android.R.string.cancel),
                    onPositive = { requireContext().sendToClip(it) }
                )
            )
        }
    }
    abstract val groupId: Long
    abstract val books: List<Book>
    abstract var onlyUpdateRead: Boolean
    private var groupsLiveData: LiveData<List<BookGroup>>? = null
    private val waitDialog by lazy {
        WaitDialog(requireContext()).apply {
            setOnCancelListener {
                viewModel.addBookJob?.cancel()
            }
        }
    }
    private var modernMenuPopup: ModernActionPopup.Handle? = null

    abstract fun gotoTop()

    override fun onCompatCreateOptionsMenu(menu: Menu) {
        bookshelfMenuSpecs.forEachIndexed { index, spec ->
            menu.add(Menu.NONE, spec.id, index, spec.titleRes).apply {
                setIcon(spec.iconRes)
                setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
            }
        }
    }

    protected fun installModernBookshelfOverflow(toolbar: Toolbar) {
        toolbar.post {
            toolbar.children
                .filterIsInstance<ActionMenuView>()
                .firstOrNull()
                ?.children
                ?.forEach { itemView ->
                    itemView.setOnClickListener {
                        showModernBookshelfMenu(itemView)
                    }
                }
        }
    }

    protected fun showModernBookshelfMenu(anchor: View) {
        val actions = bookshelfMenuSpecs.map { spec ->
            ModernActionPopup.Action(title = getString(spec.titleRes)) {
                handleBookshelfMenuAction(spec.id)
            }
        }
        modernMenuPopup = ModernActionPopup.show(
            anchor,
            actions,
            modernMenuPopup
        )
    }

    protected fun dismissBookshelfTransientUi() {
        modernMenuPopup?.dismiss()
        modernMenuPopup = null
    }

    override fun onCompatOptionsItemSelected(item: MenuItem) {
        super.onCompatOptionsItemSelected(item)
        handleBookshelfMenuAction(item.itemId)
    }

    private fun handleBookshelfMenuAction(actionId: Int) {
        when (actionId) {
            MENU_ID_REMOTE -> startActivity<RemoteBookActivity>()
            MENU_ID_UPDATE_TOC -> activityViewModel.upToc(books, onlyUpdateRead)
            MENU_ID_BOOKSHELF_LAYOUT -> configBookshelf()
            MENU_ID_GROUP_MANAGE -> showDialogFragment<GroupManageDialog>()
            MENU_ID_BOOK_TAG_MANAGE -> startActivity<BookshelfTagManageActivity> {
                putExtra("groupId", groupId)
            }
            MENU_ID_ADD_LOCAL -> startActivity<ImportBookActivity>()
            MENU_ID_LIBRARY_SEARCH -> startActivity<LibrarySearchActivity>()
            MENU_ID_ADD_URL -> showAddBookByUrlAlert()
            MENU_ID_BOOKSHELF_MANAGE -> startActivity<BookshelfManageActivity> {
                putExtra("groupId", groupId)
            }

            MENU_ID_BOOK_COLLECTION -> showDialogFragment(BookCollectionSelectDialog())

            MENU_ID_DOWNLOAD -> startActivity<CacheActivity> {
                putExtra("groupId", groupId)
            }

            MENU_ID_EXPORT_BOOKSHELF -> lifecycleScope.launch {
                val bookUrls = books.map { it.bookUrl }
                val fullBooks = withContext(IO) {
                    appDb.bookDao.getBooksSafe(bookUrls)
                }
                viewModel.exportBookshelf(fullBooks) { file ->
                    exportResult.launch {
                        mode = HandleFileContract.EXPORT
                        fileData =
                            HandleFileContract.FileData("bookshelf.json", file, "application/json")
                    }
                }
            }

            MENU_ID_IMPORT_BOOKSHELF -> importBookshelfAlert(groupId)
            MENU_ID_LOG -> showDialogFragment<AppLogDialog>()
        }
    }

    protected open fun showBookTagManageAlert() {
        val targetBooks = books
        val tags = targetBooks
            .flatMap { BookTagHelper.parse(it.customTag) }
            .distinct()
            .sorted()
        if (tags.isEmpty()) {
            toastOnUi(R.string.bookshelf_tag_none)
            return
        }
        val checked = BooleanArray(tags.size) { true }
        val labels = tags.map { tag ->
            "$tag (${targetBooks.count { BookTagHelper.has(it.customTag, tag) }})"
        }
        showDialogFragment(
            ComposeMultiChoiceDialog.create(
                title = getString(R.string.bookshelf_tag_manage),
                labels = labels,
                checked = checked,
                message = getString(R.string.bookshelf_tag_manage_hint),
                positiveText = getString(android.R.string.ok),
                negativeText = getString(android.R.string.cancel),
                onPositive = { result ->
                    val keepTags = tags.filterIndexed { index, _ -> result[index] }.toSet()
                lifecycleScope.launch(IO) {
                    val fullBooks = appDb.bookDao.getBooksSafe(targetBooks.map { it.bookUrl })
                    fullBooks.forEach { book ->
                        val normalized = BookTagHelper.join(
                            BookTagHelper.parse(book.customTag).filter { it in keepTags }
                        )
                        if (normalized != book.customTag) {
                            book.customTag = normalized
                            appDb.bookDao.update(book)
                        }
                    }
                    postEvent(EventBus.BOOKSHELF_REFRESH, "")
                }
                }
            )
        )
    }

    override fun onResume() {
        super.onResume()
        // 恢复备份时主界面可能在后台，RECREATE/刷新事件会被丢弃；
        // 这里在回到书架时消费标记并重建，保证恢复的数据立即显示
        if (Restore.consumeBookshelfRebuildPending()) {
            postEvent(EventBus.BOOKSHELF_STRUCTURE_CHANGED, "")
        }
    }

    protected fun initBookGroupData() {
        groupsLiveData?.removeObservers(viewLifecycleOwner)
        groupsLiveData = appDb.bookGroupDao.show.apply {
            observe(viewLifecycleOwner) {
                upGroup(it)
            }
        }
    }

    abstract fun upGroup(data: List<BookGroup>)

    abstract fun upSort()

    /**
     * View 是否还能用。
     *
     * [io.legado.app.ui.main.MainActivity.fragmentMap] 只是「位置 → Fragment」的弱映射，
     * 不做清理；ViewPager2 销毁离屏页 View 之后实例仍留在里面。所以任何「从 Activity
     * 或其他组件反向调书架方法」的路径，都必须先过这一句，否则碰 binding /
     * viewLifecycleOwner 会抛 IllegalStateException。
     */
    internal fun isViewReady(): Boolean = isAdded && view != null

    override fun observeLiveBus() {
        viewModel.addBookProgressLiveData.observe(this) { count ->
            if (count < 0) {
                waitDialog.dismiss()
            } else {
                waitDialog.setText(appCtx.getString(R.string.ui_main_adding, count))
            }
        }
    }

    @SuppressLint("InflateParams")
    fun showAddBookByUrlAlert() {
        showDialogFragment(
            ComposeTextInputDialog.create(
                title = getString(R.string.add_book_url),
                hint = "url",
                positiveText = getString(android.R.string.ok),
                negativeText = getString(android.R.string.cancel),
                onPositive = {
                    waitDialog.setText(appCtx.getString(R.string.ui_main_adding_2))
                    waitDialog.show()
                    viewModel.addBookByUrl(it)
                }
            )
        )
    }

    fun configBookshelf() {
        val groupStyleCount = resources.getStringArray(R.array.group_style).size
        if (AppConfig.bookGroupStyle !in 0 until groupStyleCount) {
            AppConfig.bookGroupStyle = 0
        }
        var bookshelfLayout = AppConfig.bookshelfLayout
        var bookshelfSort = AppConfig.bookshelfSort
        var showBookname = AppConfig.showBookname
        var listItemStyle = AppConfig.bookshelfListItemStyle
        var listIntroLines = AppConfig.bookshelfListIntroLines
        if (bookshelfLayout !in 0..6) {
            bookshelfLayout = 0
            AppConfig.bookshelfLayout = 0
        }
        if (bookshelfSort !in 0..5) {
            bookshelfSort = 0
            AppConfig.bookshelfSort = 0
        }
        if (showBookname !in 0..2) {
            showBookname = 0
            AppConfig.showBookname = 0
        }
        if (listItemStyle !in 0..2) {
            listItemStyle = 0
            AppConfig.bookshelfListItemStyle = 0
        }
        if (listIntroLines !in 0..3) {
            listIntroLines = 2
            AppConfig.bookshelfListIntroLines = 2
        }
        showDialogFragment(
            BookshelfConfigDialog.create(
                initialValues = BookshelfConfigValues(
                    groupStyle = AppConfig.bookGroupStyle,
                    showUnread = AppConfig.showUnread,
                    showLastUpdateTime = AppConfig.showLastUpdateTime,
                    showWaitUpCount = AppConfig.showWaitUpCount,
                    showFastScroller = AppConfig.showBookshelfFastScroller,
                    showReadProgress = AppConfig.showReadProgress,
                    returnToTopAfterRead = AppConfig.bookshelfReturnToTopAfterRead,
                    showHeroSpotlight = UiAestheticPrefs.bookshelfHeroSpotlight,
                    layout = bookshelfLayout,
                    sort = bookshelfSort,
                    showBookname = showBookname,
                    listItemStyle = listItemStyle,
                    listIntroLines = listIntroLines,
                    margin = AppConfig.bookshelfMargin
                ),
                onPreviewMarginChange = ::previewBookshelfMargin,
                onApply = { values ->
                    applyBookshelfConfig(
                        previousLayout = bookshelfLayout,
                        previousSort = bookshelfSort,
                        previousShowBookname = showBookname,
                        values = values
                    )
                }
            )
        )
    }

    private fun previewBookshelfMargin(margin: Int) {
        val normalizedMargin = margin.coerceIn(0, 60)
        if (AppConfig.bookshelfMargin == normalizedMargin) {
            return
        }
        AppConfig.bookshelfMargin = normalizedMargin
        postEvent(EventBus.BOOKSHELF_REFRESH, "")
    }

    private fun applyBookshelfConfig(
        previousLayout: Int,
        previousSort: Int,
        previousShowBookname: Int,
        values: BookshelfConfigValues
    ) {
        dismissBookshelfTransientUi()
        var notifyMain = false
        var refreshBookshelf = false
        var structureChanged = false
        val groupStyle = values.groupStyle.coerceIn(0, 1)
        val layout = values.layout.coerceIn(0, 6)
        val sort = values.sort.coerceIn(0, 5)
        val showBookname = values.showBookname.coerceIn(0, 2)
        val listItemStyle = values.listItemStyle.coerceIn(0, 2)
        val listIntroLines = values.listIntroLines.coerceIn(0, 3)
        val margin = values.margin.coerceIn(0, 60)
        if (AppConfig.bookGroupStyle != groupStyle) {
            AppConfig.bookGroupStyle = groupStyle
            notifyMain = true
        }
        if (previousShowBookname != showBookname) {
            AppConfig.showBookname = showBookname
            structureChanged = true
        }
        if (AppConfig.bookshelfMargin != margin) {
            AppConfig.bookshelfMargin = margin
            refreshBookshelf = true
        }
        if (AppConfig.bookshelfListItemStyle != listItemStyle) {
            AppConfig.bookshelfListItemStyle = listItemStyle
            refreshBookshelf = true
        }
        if (AppConfig.bookshelfListIntroLines != listIntroLines) {
            AppConfig.bookshelfListIntroLines = listIntroLines
            refreshBookshelf = true
        }
        if (AppConfig.showUnread != values.showUnread) {
            AppConfig.showUnread = values.showUnread
            refreshBookshelf = true
        }
        if (AppConfig.showLastUpdateTime != values.showLastUpdateTime) {
            AppConfig.showLastUpdateTime = values.showLastUpdateTime
            refreshBookshelf = true
        }
        if (AppConfig.showReadProgress != values.showReadProgress) {
            AppConfig.showReadProgress = values.showReadProgress
            refreshBookshelf = true
        }
        if (AppConfig.showWaitUpCount != values.showWaitUpCount) {
            AppConfig.showWaitUpCount = values.showWaitUpCount
            activityViewModel.postUpBooksLiveData(true)
        }
        if (AppConfig.showBookshelfFastScroller != values.showFastScroller) {
            AppConfig.showBookshelfFastScroller = values.showFastScroller
            refreshBookshelf = true
        }
        if (AppConfig.bookshelfReturnToTopAfterRead != values.returnToTopAfterRead) {
            AppConfig.bookshelfReturnToTopAfterRead = values.returnToTopAfterRead
        }
        if (UiAestheticPrefs.bookshelfHeroSpotlight != values.showHeroSpotlight) {
            UiAestheticPrefs.bookshelfHeroSpotlight = values.showHeroSpotlight
            refreshBookshelf = true
        }
        if (previousSort != sort) {
            AppConfig.bookshelfSort = sort
            upSort()
        }
        if (previousLayout != layout) {
            AppConfig.bookshelfLayout = layout
            if (AppConfig.bookshelfLayout < 2) {
                activityViewModel.booksGridRecycledViewPool.clear()
            } else {
                activityViewModel.booksListRecycledViewPool.clear()
            }
            structureChanged = true
        }
        if (notifyMain) {
            postEvent(EventBus.NOTIFY_MAIN, false)
        } else if (structureChanged) {
            view?.post {
                postEvent(EventBus.BOOKSHELF_STRUCTURE_CHANGED, "")
            }
        } else if (refreshBookshelf) {
            postEvent(EventBus.BOOKSHELF_REFRESH, "")
        } else if (notifyMain) {
            postEvent(EventBus.NOTIFY_MAIN, false)
        }
    }


    private fun importBookshelfAlert(groupId: Long) {
        showDialogFragment(
            ComposeTextInputDialog.create(
                title = getString(R.string.import_bookshelf),
                hint = "url/json",
                positiveText = getString(android.R.string.ok),
                negativeText = getString(android.R.string.cancel),
                neutralText = getString(R.string.select_file),
                onPositive = {
                    viewModel.importBookshelf(it, groupId)
                },
                onNeutral = {
                    importBookshelf.launch {
                        mode = HandleFileContract.FILE
                        allowExtensions = arrayOf("txt", "json")
                    }
                }
            )
        )
    }

    private data class BookshelfMenuSpec(
        val id: Int,
        val iconRes: Int,
        val titleRes: Int,
    )

    private companion object {
        const val MENU_ID_UPDATE_TOC = Menu.FIRST
        const val MENU_ID_ADD_LOCAL = Menu.FIRST + 1
        const val MENU_ID_REMOTE = Menu.FIRST + 2
        const val MENU_ID_ADD_URL = Menu.FIRST + 3
        const val MENU_ID_BOOKSHELF_MANAGE = Menu.FIRST + 4
        const val MENU_ID_BOOK_COLLECTION = Menu.FIRST + 5
        const val MENU_ID_DOWNLOAD = Menu.FIRST + 6
        const val MENU_ID_GROUP_MANAGE = Menu.FIRST + 7
        const val MENU_ID_BOOK_TAG_MANAGE = Menu.FIRST + 8
        const val MENU_ID_BOOKSHELF_LAYOUT = Menu.FIRST + 9
        const val MENU_ID_EXPORT_BOOKSHELF = Menu.FIRST + 10
        const val MENU_ID_IMPORT_BOOKSHELF = Menu.FIRST + 11
        const val MENU_ID_LIBRARY_SEARCH = Menu.FIRST + 12
        const val MENU_ID_LOG = Menu.FIRST + 13

        val bookshelfMenuSpecs = listOf(
            BookshelfMenuSpec(MENU_ID_UPDATE_TOC, R.drawable.ic_refresh_black_24dp, R.string.update_toc),
            BookshelfMenuSpec(MENU_ID_ADD_LOCAL, R.drawable.ic_add, R.string.book_local),
            BookshelfMenuSpec(MENU_ID_REMOTE, R.drawable.ic_add, R.string.add_remote_book),
            BookshelfMenuSpec(MENU_ID_ADD_URL, R.drawable.ic_add_online, R.string.add_url),
            BookshelfMenuSpec(MENU_ID_BOOKSHELF_MANAGE, R.drawable.ic_arrange, R.string.bookshelf_management),
            BookshelfMenuSpec(MENU_ID_BOOK_COLLECTION, R.drawable.ic_view_quilt, R.string.book_collection),
            BookshelfMenuSpec(MENU_ID_DOWNLOAD, R.drawable.ic_download_line, R.string.cache_export),
            BookshelfMenuSpec(MENU_ID_GROUP_MANAGE, R.drawable.ic_groups, R.string.group_manage),
            BookshelfMenuSpec(MENU_ID_BOOK_TAG_MANAGE, R.drawable.ic_groups, R.string.bookshelf_tag_manage),
            BookshelfMenuSpec(MENU_ID_BOOKSHELF_LAYOUT, R.drawable.ic_view_quilt, R.string.bookshelf_layout),
            BookshelfMenuSpec(MENU_ID_EXPORT_BOOKSHELF, R.drawable.ic_export, R.string.export_bookshelf),
            BookshelfMenuSpec(MENU_ID_IMPORT_BOOKSHELF, R.drawable.ic_import, R.string.import_bookshelf),
            BookshelfMenuSpec(MENU_ID_LIBRARY_SEARCH, R.drawable.ic_search, R.string.library_search),
            BookshelfMenuSpec(MENU_ID_LOG, R.drawable.ic_cfg_about, R.string.log),
        )
    }

}
