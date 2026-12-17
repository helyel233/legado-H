package io.legado.app.ui.book.cache

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppConst.charsets
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.constant.IntentAction
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.isLocal
import io.legado.app.help.cache.CacheCoordinator
import io.legado.app.help.cache.CacheRequestSource
import io.legado.app.help.cache.CacheSubmission
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.model.ReadBook
import io.legado.app.service.ExportBookService
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementLazyColumn
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppPackageManageActionButton
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeSuggestionTextInputDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.ACache
import io.legado.app.utils.FileDoc
import io.legado.app.utils.checkWrite
import io.legado.app.utils.cnCompare
import io.legado.app.utils.enableCustomExport
import io.legado.app.utils.flowWithLifecycleAndDatabaseChange
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.observeEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startService
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * cache/download 缓存界面
 */
class CacheActivity : VMBaseActivity<ViewBinding, CacheViewModel>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    override val viewModel by viewModels<CacheViewModel>()

    private val exportBookPathKey = "exportBookPath"
    private val exportTypes = arrayListOf("txt", "epub")
    private var booksFlowJob: Job? = null
    private var groupId: Long = -1
    private var groupName by mutableStateOf("")
    private var groupList by mutableStateOf<List<BookGroup>>(emptyList())
    private var booksState by mutableStateOf<List<Book>>(emptyList())
    private var hasActiveTasks by mutableStateOf(CacheCoordinator.snapshot.value.hasActiveTasks())
    private var progressTick by mutableIntStateOf(0)

    private val exportDir = registerForActivityResult(HandleFileContract()) { result ->
        var isReadyPath = false
        var dirPath = ""
        result.uri?.let { uri ->
            if (uri.isContentScheme()) {
                ACache.get().put(exportBookPathKey, uri.toString())
                dirPath = uri.toString()
                isReadyPath = true
            } else {
                uri.path?.let { path ->
                    ACache.get().put(exportBookPathKey, path)
                    dirPath = path
                    isReadyPath = true
                }
            }
        }
        if (!isReadyPath) {
            return@registerForActivityResult
        }
        if (enableCustomExport()) {// 启用自定义导出 and 导出类型为Epub
            configExportSection(dirPath, result.requestCode)
        } else {
            startExport(dirPath, result.requestCode)
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        groupId = intent.getLongExtra("groupId", -1)
        lifecycleScope.launch {
            groupName = withContext(IO) {
                appDb.bookGroupDao.getByID(groupId)?.groupName
                    ?: getString(R.string.no_group)
            }
        }

        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val books = booksState
                val tick = progressTick
                val titleText = if (groupName.isNotBlank()) {
                    "${getString(R.string.offline_cache)} · $groupName"
                } else {
                    getString(R.string.offline_cache)
                }
                val downloadAction = if (hasActiveTasks) {
                    AppManagementAction(
                        text = getString(R.string.stop),
                        iconRes = R.drawable.ic_stop_black_24dp,
                        onClick = { CacheCoordinator.cancelAll() }
                    )
                } else {
                    AppManagementAction(
                        text = getString(R.string.download_start),
                        iconRes = R.drawable.ic_play_24dp,
                        menuActions = {
                            listOf(
                                AppManagementMenuAction(
                                    text = getString(R.string.menu_download_after),
                                    onClick = ::startDownloadAfter
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.menu_download_all),
                                    onClick = ::startDownloadAll
                                )
                            )
                        }
                    )
                }

                AppManagementScaffold(
                    title = titleText,
                    selectedCount = 0,
                    totalCount = 0,
                    topActions = listOf(
                        downloadAction,
                        AppManagementAction(
                            text = getString(R.string.group),
                            iconRes = R.drawable.ic_groups,
                            menuActions = {
                                groupList.map { bookGroup ->
                                    AppManagementMenuAction(
                                        text = bookGroup.groupName,
                                        checked = bookGroup.groupId == groupId,
                                        onClick = {
                                            groupName = bookGroup.groupName
                                            groupId = bookGroup.groupId
                                            initBookData()
                                        }
                                    )
                                }
                            }
                        ),
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = ::overflowMenuActions
                        )
                    ),
                    onBack = ::finish
                ) { palette ->
                    // Touch progressTick so Compose re-reads chapter/export maps on updates.
                    @Suppress("UNUSED_VARIABLE")
                    val unusedTick = tick
                    if (books.isEmpty()) {
                        ListStatePlaceholder(
                            text = getString(R.string.no_book),
                            textColor = palette.settings.secondaryText,
                            accentColor = palette.settings.accent,
                            fontFamily = palette.settings.bodyFontFamily
                        )
                    } else {
                        AppManagementLazyColumn(palette = palette) {
                            itemsIndexed(
                                items = books,
                                key = { _, book -> book.bookUrl },
                                contentType = { _, _ -> "cacheBook" }
                            ) { index, book ->
                                val progressText = if (book.isLocal) {
                                    getString(R.string.local_book)
                                } else {
                                    val cs = viewModel.cacheChapters[book.bookUrl]
                                    if (cs == null) {
                                        getString(R.string.loading)
                                    } else {
                                        val reviewCount = viewModel.reviewChapters[book.bookUrl]?.size ?: 0
                                        formatCacheProgressText(
                                            this@CacheActivity,
                                            cs.size,
                                            book.totalChapterNum,
                                            reviewCount
                                        )
                                    }
                                }
                                val downloading = isBookDownloading(book.bookUrl)
                                val exportMessage = ExportBookService.exportMsg[book.bookUrl]
                                val exportProgress = ExportBookService.exportProgress[book.bookUrl]

                                AppManagementCard(palette = palette) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = book.name,
                                                color = palette.settings.primaryText,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                fontFamily = palette.settings.bodyFontFamily,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${getString(R.string.author_show, book.getRealAuthor())} · $progressText",
                                                color = palette.settings.secondaryText,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = palette.settings.bodyFontFamily,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = AppLayoutTokens.TextMetaSpacing)
                                            )
                                        }
                                        if (!book.isLocal) {
                                            AppManagementIconAction(
                                                iconRes = if (downloading) R.drawable.ic_stop_black_24dp else R.drawable.ic_play_24dp,
                                                contentDescription = getString(if (downloading) R.string.stop else R.string.download_start),
                                                tint = palette.settings.accent,
                                                onClick = { toggleBookDownload(book) }
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        AppPackageManageActionButton(
                                            text = getString(R.string.export_str),
                                            palette = palette.miuix,
                                            onClick = { export(index) }
                                        )
                                    }
                                    if (exportMessage != null) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = exportMessage,
                                            color = palette.settings.secondaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = palette.settings.bodyFontFamily,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else if (exportProgress != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        val maxChapters = book.totalChapterNum.coerceAtLeast(1)
                                        LinearProgressIndicator(
                                            progress = { (exportProgress.toFloat() / maxChapters).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp),
                                            color = palette.settings.accent,
                                            trackColor = palette.settings.divider
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        initGroupData()
        initBookData()
        observeCoordinatorState()
    }

    private fun overflowMenuActions(): List<AppManagementMenuAction> {
        return listOf(
            AppManagementMenuAction(
                text = getString(R.string.export_all),
                onClick = ::exportAll
            ),
            AppManagementMenuAction(
                text = getString(R.string.replace_purify),
                checked = AppConfig.exportUseReplace,
                onClick = { AppConfig.exportUseReplace = !AppConfig.exportUseReplace }
            ),
            // 更改菜单状态[enableCustomExport]
            AppManagementMenuAction(
                text = getString(R.string.custom_export_section),
                checked = AppConfig.enableCustomExport,
                onClick = { AppConfig.enableCustomExport = !AppConfig.enableCustomExport }
            ),
            AppManagementMenuAction(
                text = getString(R.string.export_to_web_dav),
                checked = AppConfig.exportToWebDav,
                onClick = { AppConfig.exportToWebDav = !AppConfig.exportToWebDav }
            ),
            AppManagementMenuAction(
                text = getString(R.string.export_no_chapter_name),
                checked = AppConfig.exportNoChapterName,
                onClick = { AppConfig.exportNoChapterName = !AppConfig.exportNoChapterName }
            ),
            AppManagementMenuAction(
                text = getString(R.string.export_pics_file),
                checked = AppConfig.exportPictureFile,
                onClick = { AppConfig.exportPictureFile = !AppConfig.exportPictureFile }
            ),
            AppManagementMenuAction(
                text = getString(R.string.parallel_export_book),
                checked = AppConfig.parallelExportBook,
                onClick = { AppConfig.parallelExportBook = !AppConfig.parallelExportBook }
            ),
            AppManagementMenuAction(
                text = getString(R.string.export_folder),
                onClick = { selectExportFolder(-1) }
            ),
            AppManagementMenuAction(
                text = getString(R.string.export_file_name),
                onClick = ::alertExportFileName
            ),
            AppManagementMenuAction(
                text = "${getString(R.string.export_type)}(${getTypeName()})",
                onClick = ::showExportTypeConfig
            ),
            AppManagementMenuAction(
                text = "${getString(R.string.export_charset)}(${AppConfig.exportCharset})",
                onClick = ::showCharsetConfig
            ),
            AppManagementMenuAction(
                text = getString(R.string.log),
                onClick = { showDialogFragment<AppLogDialog>() }
            )
        )
    }

    private fun startDownloadAfter() {
        if (!CacheCoordinator.snapshot.value.hasActiveTasks()) {
            sureCacheBook {
                booksState.forEach { book ->
                    // 起点用内存实时进度（仅当缓存对象就是当前在读的那本书）：
                    // book.durChapterIndex 是落库进度，本次会话跳章后未必同步，
                    // 可能退回第 1 章；评论增量缓存跟随正文缓存范围，会一起从第一章开始。
                    // 末章 clamp 防目录变短后出现反向区间
                    val start = (if (ReadBook.book?.bookUrl == book.bookUrl) {
                        maxOf(ReadBook.durChapterIndex, book.durChapterIndex)
                    } else {
                        book.durChapterIndex
                    }).coerceAtMost(book.lastChapterIndex.coerceAtLeast(0))
                    submitBookDownload(book, start, book.lastChapterIndex)
                }
            }
        } else {
            CacheCoordinator.cancelAll()
        }
    }

    private fun startDownloadAll() {
        if (!CacheCoordinator.snapshot.value.hasActiveTasks()) {
            sureCacheBook {
                booksState.forEach { book ->
                    submitBookDownload(book, 0, book.lastChapterIndex)
                }
            }
        } else {
            CacheCoordinator.cancelAll()
        }
    }

    private fun initBookData() {
        booksFlowJob?.cancel()
        booksFlowJob = lifecycleScope.launch {
            appDb.bookDao.flowByGroup(groupId).map { books ->
                val booksDownload = books.filter { !it.isAudio }
                when (AppConfig.getBookSortByGroupId(groupId)) {
                    1 -> booksDownload.sortedByDescending { it.latestChapterTime }
                    2 -> booksDownload.sortedWith { o1, o2 -> o1.name.cnCompare(o2.name) }
                    3 -> booksDownload.sortedBy { it.order }
                    4 -> booksDownload.sortedByDescending { max(it.latestChapterTime, it.durChapterTime) }
                    else -> booksDownload.sortedByDescending { it.durChapterTime }
                }
            }.flowWithLifecycleAndDatabaseChange(
                lifecycle, table = AppDatabase.BOOK_TABLE_NAME
            ).catch {
                AppLog.put("缓存管理界面获取书籍列表失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect { books ->
                booksState = books
                viewModel.loadCacheFiles(books)
            }
        }
    }

    private fun initGroupData() {
        lifecycleScope.launch {
            appDb.bookGroupDao.flowAll().catch {
                AppLog.put("缓存管理界面获取分组数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect {
                groupList = it
            }
        }
    }

    /** 协调器快照驱动菜单与卡片状态，替代对旧引擎事件的隐式依赖。 */
    private fun observeCoordinatorState() {
        lifecycleScope.launch {
            CacheCoordinator.snapshot.collect {
                hasActiveTasks = it.hasActiveTasks()
                progressTick++
            }
        }
    }

    private fun submitBookDownload(book: Book, start: Int, end: Int) {
        if (book.isLocal) return
        kotlin.runCatching {
            CacheCoordinator.submitBookDownload(
                book = book,
                chapterIndexes = start..end,
                source = CacheRequestSource.CACHE_ACTIVITY,
            )
        }.onFailure {
            AppLog.put("提交缓存任务失败：${it.localizedMessage}", it)
        }
    }

    override fun observeLiveBus() {
        viewModel.upAdapterLiveData.observe(this) {
            progressTick++
        }
        observeEvent<String>(EventBus.EXPORT_BOOK) {
            progressTick++
        }
        observeEvent<String>(EventBus.UP_DOWNLOAD) {
            progressTick++
        }
        observeEvent<String>(EventBus.UP_DOWNLOAD_STATE) {
            hasActiveTasks = CacheCoordinator.snapshot.value.hasActiveTasks()
            progressTick++
        }
        observeEvent<Pair<Book, BookChapter>>(EventBus.SAVE_CONTENT) { (book, chapter) ->
            viewModel.cacheChapters[book.bookUrl]?.add(chapter.url)
            progressTick++
        }
        observeEvent<Triple<String, String, Boolean>>(EventBus.REVIEW_CACHE_SAVED) { (bookUrl, chapterUrl, hasSnapshot) ->
            val set = viewModel.reviewChapters[bookUrl] ?: if (hasSnapshot) {
                hashSetOf<String>().also { viewModel.reviewChapters[bookUrl] = it }
            } else {
                return@observeEvent
            }
            val changed = if (hasSnapshot) set.add(chapterUrl) else set.remove(chapterUrl)
            if (changed) progressTick++
        }
    }

    private fun export(position: Int) {
        val path = ACache.get().getAsString(exportBookPathKey)
        lifecycleScope.launch {
            if (path.isNullOrEmpty() ||
                withContext(IO) { !FileDoc.fromDir(path).checkWrite() }
            ) {
                selectExportFolder(position)
            } else if (enableCustomExport()) {// 启用自定义导出 and 导出类型为Epub
                configExportSection(path, position)
            } else {
                startExport(path, position)
            }
        }
    }

    private fun exportAll() {
        val path = ACache.get().getAsString(exportBookPathKey)
        if (path.isNullOrEmpty()) {
            selectExportFolder(-10)
        } else {
            startExport(path, -10)
        }
    }

    /**
     * 配置自定义导出对话框
     *
     * @param path  导出路径
     * @param position  book位置
     * @author Discut
     * @since 1.0.0
     */
    private fun configExportSection(path: String, position: Int) {
        showDialogFragment(
            ExportSectionDialog.create(
                book = booksState.getOrNull(position),
                position = position,
                onExportAll = { startExport(path, position) },
                onExportCustom = { epubSize, epubScope ->
                    booksState.getOrNull(position)?.let { book ->
                        startService<ExportBookService> {
                            action = IntentAction.start
                            putExtra("bookUrl", book.bookUrl)
                            putExtra("exportType", "epub")
                            putExtra("exportPath", path)
                            putExtra("epubSize", epubSize)
                            putExtra("epubScope", epubScope)
                        }
                    }
                }
            )
        )
    }

    private fun selectExportFolder(exportPosition: Int) {
        val default = arrayListOf<SelectItem<Int>>()
        val path = ACache.get().getAsString(exportBookPathKey)
        if (!path.isNullOrEmpty()) {
            default.add(SelectItem(path, -1))
        }
        exportDir.launch {
            otherActions = default
            requestCode = exportPosition
        }
    }

    private fun startExport(path: String, exportPosition: Int) {
        val exportType = when (AppConfig.exportType) {
            1 -> "epub"
            else -> "txt"
        }
        if (exportPosition == -10) {
            if (booksState.isNotEmpty()) {
                booksState.forEach { book ->
                    startService<ExportBookService> {
                        action = IntentAction.start
                        putExtra("bookUrl", book.bookUrl)
                        putExtra("exportType", exportType)
                        putExtra("exportPath", path)
                    }
                }
            } else {
                toastOnUi(R.string.no_book)
            }
        } else if (exportPosition >= 0) {
            booksState.getOrNull(exportPosition)?.let { book ->
                startService<ExportBookService> {
                    action = IntentAction.start
                    putExtra("bookUrl", book.bookUrl)
                    putExtra("exportType", exportType)
                    putExtra("exportPath", path)
                }
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun alertExportFileName() {
        showComposeTextInputDialog(
            title = getString(R.string.export_file_name),
            message = "Variable: name, author.",
            hint = "file name js",
            initialValue = AppConfig.bookExportFileName.orEmpty(),
            onPositive = { AppConfig.bookExportFileName = it }
        )
    }

    private fun getTypeName(): String {
        return exportTypes.getOrElse(AppConfig.exportType) {
            exportTypes[0]
        }
    }

    private fun showExportTypeConfig() {
        showComposeChoiceListDialog(
            title = getString(R.string.export_type),
            labels = exportTypes,
            selectedIndex = AppConfig.exportType
        ) { i ->
            AppConfig.exportType = i
        }
    }

    private fun showCharsetConfig() {
        showComposeSuggestionTextInputDialog(
            title = getString(R.string.set_charset),
            hint = "charset name",
            initialValue = AppConfig.exportCharset,
            suggestions = charsets,
            onPositive = { AppConfig.exportCharset = it.ifEmpty { "UTF-8" } }
        )
    }

    private fun sureCacheBook(action: () -> Unit) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_cache_book),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            onPositive = { action.invoke() }
        )
    }

    private fun isBookDownloading(bookUrl: String): Boolean {
        return CacheCoordinator.snapshot.value.activeTasksFor(bookUrl).isNotEmpty()
    }

    private fun toggleBookDownload(book: Book) {
        val active = CacheCoordinator.snapshot.value.activeTasksFor(book.bookUrl)
        if (active.isNotEmpty()) {
            active.forEach { task ->
                CacheCoordinator.cancel(CacheSubmission(task.sessionId, task.taskId))
            }
        } else {
            submitBookDownload(book, 0, book.lastChapterIndex)
        }
    }
}

internal fun formatCacheProgressText(
    context: Context,
    bodyCount: Int,
    totalCount: Int,
    reviewCount: Int
): String {
    if (reviewCount <= 0) {
        return context.getString(R.string.download_count, bodyCount, totalCount)
    }
    val reviewTotal = if (totalCount > 0) totalCount else reviewCount
    val clampedReviewCount = reviewCount.coerceAtMost(reviewTotal)
    return context.getString(
        R.string.download_count_with_review,
        bodyCount,
        totalCount,
        clampedReviewCount,
        reviewTotal
    )
}
