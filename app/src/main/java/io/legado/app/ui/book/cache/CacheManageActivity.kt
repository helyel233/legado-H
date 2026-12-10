package io.legado.app.ui.book.cache

import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.AppCloudStorage
import io.legado.app.help.cache.CacheCoordinator
import io.legado.app.help.cache.CacheLifecycle
import io.legado.app.help.cache.CachePhase
import io.legado.app.help.cache.CacheSubmission
import io.legado.app.help.review.ReviewSnapshotStore
import io.legado.app.help.review.ReviewWindowPrefetcher
import io.legado.app.lib.cloud.CloudStorageType
import io.legado.app.lib.cloud.S3ContainerScope
import io.legado.app.model.ReadBookChapterIndexPolicy
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.ConvertUtils
import io.legado.app.utils.cnCompare
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CacheManageActivity :
    VMBaseActivity<ViewBinding, CacheManageViewModel>(),
    CacheChapterDialog.Callback {

    companion object {
        const val EXTRA_INITIAL_SEARCH_KEY = "initialSearchKey"
    }

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<CacheManageViewModel>()

    private var audioTaskReloadJob: Job? = null
    private var cloudContainerRefreshJob: Job? = null
    private var lastMissingTaskReloadAt = 0L
    private val handledTerminalTaskReloads = hashSetOf<String>()
    private var cloudContainerId: String? = null
    private var rawItems: List<CacheBookItem> = emptyList()
    // 顶栏搜索框保留用户原始输入（含尾部空格），过滤时再 trim，避免输入被强行吃掉
    private var searchQueryState by mutableStateOf("")
    private var sortModeState by mutableStateOf(CacheManageSortMode.RECENT)
    private var s3ContainerVisible by mutableStateOf(false)
    private var s3ContainerLabel by mutableStateOf("")

    private var screenMode by mutableStateOf(CacheManageMode.BOOK)
    private var screenItems by mutableStateOf<List<CacheBookItem>>(emptyList())
    private var screenSummary by mutableStateOf<CacheSummary?>(null)
    private var screenLoading by mutableStateOf(false)
    private var audioTaskStateMap by mutableStateOf<Map<String, AudioCacheTaskState>>(emptyMap())
    private var webDavTaskStateMap by mutableStateOf<Map<String, WebDavTaskState>>(emptyMap())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val initialSearchKey = intent.getStringExtra(EXTRA_INITIAL_SEARCH_KEY).orEmpty().trim()
        if (initialSearchKey.isNotBlank()) {
            searchQueryState = initialSearchKey
        }
        initView()
        observeData()
        observeTasks()
        viewModel.load(CacheManageMode.BOOK)
    }

    override fun onResume() {
        super.onResume()
        refreshCloudContainerState()
    }

    private fun initView() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    // menuActions 不是 @Composable 上下文，导出项文案需在此提前解析
                    val exportLabel = stringResource(R.string.book_cache_export_title)
                    AppComposeTopBar(
                        title = stringResource(R.string.cache_manage_title),
                        onBack = ::finish,
                        searchQuery = searchQueryState,
                        searchHint = stringResource(R.string.cache_manage_search_book),
                        onSearchChange = ::updateSearchKey,
                        actions = buildList {
                            add(
                                AppManagementAction(
                                    text = stringResource(
                                        R.string.cache_manage_sort_current,
                                        stringResource(sortModeState.titleRes)
                                    ),
                                    iconRes = R.drawable.ic_baseline_sort_24,
                                    onClick = ::showSortSelector
                                )
                            )
                            if (s3ContainerVisible) {
                                add(
                                    AppManagementAction(
                                        text = s3ContainerLabel.ifBlank {
                                            stringResource(R.string.s3_bucket)
                                        },
                                        iconRes = R.drawable.ic_outline_cloud_24,
                                        onClick = ::showContainerSelector
                                    )
                                )
                            }
                            add(
                                AppManagementAction(
                                    text = stringResource(R.string.more_menu),
                                    iconRes = R.drawable.ic_more_vert,
                                    menuActions = {
                                        listOf(
                                            AppManagementMenuAction(
                                                text = exportLabel,
                                                onClick = {
                                                    startActivity<BookCacheExportActivity>()
                                                }
                                            )
                                        )
                                    }
                                )
                            )
                        }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        CacheManageScreen(
                            mode = screenMode,
                            items = screenItems,
                            summary = screenSummary,
                            loading = screenLoading,
                            audioTaskStates = audioTaskStateMap,
                            webDavTaskStates = webDavTaskStateMap,
                            onModeChange = ::switchMode,
                            onOpenChapters = ::openChapters,
                            onUpload = ::upload,
                            onRestore = ::restoreToBookshelf,
                            onDelete = ::deleteBookCache,
                            onStopAudio = ::stopAudioCache,
                            onOpenReviews = ::openReviewSnapshots,
                            onSelectSource = ::selectSource,
                            onDownload = ::download,
                            onSelectSyncAction = ::selectSyncAction,
                            onUploadAll = ::uploadAll,
                            onDeleteAll = ::deleteAll
                        )
                    }
                }
            }
        }
    }

    /**
     * S3 容器按钮的可见性与标题由当前云存储配置决定：
     * 非 S3 时隐藏，S3 时显示当前 CACHE scope 选中的桶。
     */
    private fun refreshCloudContainerState() {
        cloudContainerRefreshJob?.cancel()
        cloudContainerRefreshJob = lifecycleScope.launch {
            val (containerId, visible, label) = withContext(Dispatchers.IO) {
                if (AppCloudStorage.type != CloudStorageType.S3) {
                    Triple(null, false, "")
                } else {
                    val containers = AppCloudStorage.listContainers().filter { it.enabled }
                    val selectedId = AppCloudStorage.selectedContainer(S3ContainerScope.CACHE)?.id
                        ?: containers.firstOrNull()?.id
                    val displayLabel = containers.firstOrNull { it.id == selectedId }
                        ?.let(AppCloudStorage::containerDisplayLabel)
                        .orEmpty()
                    Triple(selectedId, true, displayLabel)
                }
            }
            cloudContainerId = containerId
            s3ContainerVisible = visible
            s3ContainerLabel = label
        }
    }

    private fun showContainerSelector() {
        lifecycleScope.launch {
            val containers = withContext(Dispatchers.IO) {
                AppCloudStorage.listContainers().filter { it.enabled }
            }
            if (containers.isEmpty()) {
                toastOnUi(R.string.cloud_storage_config_required)
                return@launch
            }
            val selected = cloudContainerId ?: AppCloudStorage.selectedContainer(S3ContainerScope.CACHE)?.id
            showComposeChoiceListDialog(
                title = getString(R.string.s3_bucket),
                labels = containers.map(AppCloudStorage::containerDisplayLabel),
                selectedIndex = containers.indexOfFirst { it.id == selected }
            ) { index ->
                val container = containers.getOrNull(index) ?: return@showComposeChoiceListDialog
                if (container.id == selected) return@showComposeChoiceListDialog
                AppCloudStorage.selectContainer(S3ContainerScope.CACHE, container.id)
                cloudContainerId = container.id
                refreshCloudContainerState()
                viewModel.clearDisplay()
                viewModel.load()
            }
        }
    }

    private fun observeData() {
        viewModel.itemsLiveData.observe(this) { items ->
            rawItems = items
            applyFilters()
        }
        viewModel.summaryLiveData.observe(this) { summary ->
            screenSummary = summary
        }
        viewModel.loadingLiveData.observe(this) { loading ->
            screenLoading = loading
        }
    }

    private fun updateSearchKey(key: String) {
        val previousTrimmed = searchQueryState.trim()
        searchQueryState = key
        if (previousTrimmed != key.trim()) {
            applyFilters()
        }
    }

    private fun showSortSelector() {
        val modes = CacheManageSortMode.entries
        showComposeChoiceListDialog(
            title = getString(R.string.cache_manage_sort_title),
            labels = modes.map { getString(it.titleRes) },
            selectedIndex = modes.indexOf(sortModeState)
        ) { index ->
            val mode = modes.getOrNull(index) ?: return@showComposeChoiceListDialog
            if (sortModeState == mode) return@showComposeChoiceListDialog
            sortModeState = mode
            applyFilters()
        }
    }

    private fun applyFilters() {
        screenItems = filterAndSortCacheItems(rawItems, searchQueryState, sortModeState)
    }

    private fun observeTasks() {
        lifecycleScope.launch {
            viewModel.audioTaskStateFlow.collectLatest { states ->
                audioTaskStateMap = states
                if (viewModel.mode == CacheManageMode.AUDIO) {
                    reloadAudioItemsWhenNeeded(states)
                }
            }
        }
        lifecycleScope.launch {
            WebDavTaskManager.states.collectLatest { states ->
                webDavTaskStateMap = states
                reloadItemsWhenWebDavTaskFinished(states)
            }
        }
    }

    private fun reloadItemsWhenWebDavTaskFinished(states: Map<String, WebDavTaskState>) {
        states.values
            .filter { !it.active && it.status.isTerminalForListRefresh() }
            .forEach { state ->
                val key = "webdav:${state.key}:${state.type}:${state.status}"
                if (handledTerminalTaskReloads.add(key)) {
                    viewModel.load()
                }
            }
    }
    private fun reloadAudioItemsWhenNeeded(states: Map<String, AudioCacheTaskState>) {
        val stateValues = states.values
        val activeTaskBookUrls = stateValues
            .asSequence()
            .filter { it.active }
            .mapTo(hashSetOf<String>()) { it.bookUrl }
        if (activeTaskBookUrls.isNotEmpty()) {
            val visibleBookUrls = hashSetOf<String>()
            screenItems.forEach { item ->
                if (item.sourceVariants.isEmpty()) {
                    visibleBookUrls.add(item.book.bookUrl)
                } else {
                    item.sourceVariants.forEach { visibleBookUrls.add(it.book.bookUrl) }
                }
            }
            val missingActiveTasks = activeTaskBookUrls - visibleBookUrls
            if (missingActiveTasks.isNotEmpty()) {
                val now = System.currentTimeMillis()
                if (now - lastMissingTaskReloadAt > MISSING_TASK_RELOAD_INTERVAL_MS && !viewModel.isLoading()) {
                    lastMissingTaskReloadAt = now
                    scheduleAudioTaskReload(MISSING_TASK_RELOAD_DELAY_MS)
                }
            }
        }
        stateValues
            .filter { !it.active && it.status.isTerminalForListRefresh() }
            .forEach { state ->
                val key = "${state.bookUrl}:${state.status}:${state.completedChapters}:${state.totalChapters}"
                if (handledTerminalTaskReloads.add(key)) {
                    scheduleAudioTaskReload(TERMINAL_TASK_RELOAD_DELAY_MS)
                }
            }
    }

    private fun scheduleAudioTaskReload(delayMs: Long) {
        if (audioTaskReloadJob?.isActive == true) return
        audioTaskReloadJob = lifecycleScope.launch {
            delay(delayMs)
            if (viewModel.mode == CacheManageMode.AUDIO && !viewModel.isLoading()) {
                viewModel.load(CacheManageMode.AUDIO)
            }
        }
    }

    private fun switchMode(mode: CacheManageMode) {
        if (viewModel.mode == mode) return
        screenMode = mode
        rawItems = emptyList()
        applyFilters()
        viewModel.load(mode)
    }

    private fun openChapters(item: CacheBookItem) {
        if (item.localCachedCount <= 0) {
            toastOnUi(R.string.cache_manage_download_first)
            return
        }
        showDialogFragment(CacheChapterDialog.newInstance(item.book))
    }

    private fun upload(item: CacheBookItem) {
        selectSyncStrategy(R.string.cache_manage_upload_strategy_title) { strategy ->
            val queued = WebDavTaskManager.enqueueCacheUpload(item) {
                viewModel.uploadCacheItem(item, strategy)
            }
            toastOnUi(if (queued) R.string.cache_manage_upload_queued else R.string.cache_manage_webdav_task_duplicate)
        }
    }

    private fun download(item: CacheBookItem) {
        selectSyncStrategy(R.string.cache_manage_download_strategy_title) { strategy ->
            val queued = WebDavTaskManager.enqueueCacheDownload(item) {
                viewModel.downloadRemoteCache(item, strategy)
            }
            toastOnUi(if (queued) R.string.cache_manage_download_queued else R.string.cache_manage_webdav_task_duplicate)
        }
    }

    private fun selectSyncAction(item: CacheBookItem) {
        val actions = listOf(
            R.string.cache_manage_upload to { upload(item) },
            R.string.action_download to { download(item) }
        )
        showComposeChoiceListDialog(
            title = getString(R.string.cache_manage_sync_action),
            labels = actions.map { getString(it.first) }
        ) { index ->
            actions.getOrNull(index)?.second?.invoke()
        }
    }

    private fun restoreToBookshelf(item: CacheBookItem) {
        lifecycleScope.launch {
            kotlin.runCatching {
                viewModel.restoreCacheToBookshelf(item)
            }.onSuccess { success ->
                if (success) {
                    toastOnUi(
                        if (item.inBookshelf) R.string.cache_manage_use_cache_success
                        else R.string.cache_manage_add_bookshelf_success
                    )
                    viewModel.load()
                } else {
                    toastOnUi(R.string.cache_manage_no_cache)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun deleteBookCache(item: CacheBookItem) {
        selectDeleteTarget(
            item = item,
            localAvailable = item.localCachedCount > 0,
            remoteAvailable = item.hasRemoteCache()
        ) { target ->
            confirmDeleteTarget(target, 1) {
                viewModel.deleteBookCache(item, target) { result ->
                    toastDeleteResult(result)
                }
            }
        }
    }

    private fun stopAudioCache(item: CacheBookItem) {
        val bookUrls = buildList {
            add(item.book.bookUrl)
            item.sourceVariants.forEach { add(it.book.bookUrl) }
        }
        val task = bookUrls.firstNotNullOfOrNull { bookUrl ->
            CacheCoordinator.snapshot.value.activeTasksFor(bookUrl)
                .firstOrNull { it.phase == CachePhase.MEDIA }
        } ?: return
        val submission = CacheSubmission(task.sessionId, task.taskId)
        when (task.status) {
            CacheLifecycle.RUNNING -> {
                if (!CacheCoordinator.pause(submission)) toastOnUi(R.string.error)
            }

            CacheLifecycle.PAUSED -> {
                if (!CacheCoordinator.resume(submission)) toastOnUi(R.string.error)
            }

            else -> Unit
        }
    }

    private fun openReviewSnapshots(item: CacheBookItem) {
        lifecycleScope.launch {
            val (chapterCount, totalBytes) = withContext(Dispatchers.IO) {
                ReviewSnapshotStore.chapterUrls(item.book).size to
                    ReviewSnapshotStore.totalBytes(item.book)
            }
            if (chapterCount == 0 && totalBytes == 0L) {
                toastOnUi(R.string.cache_manage_review_empty)
                return@launch
            }
            val sizeText = ConvertUtils.formatFileSize(totalBytes)
            val statsLine = getString(R.string.cache_manage_review_stats, chapterCount, sizeText)
            val confirmBody = getString(R.string.cache_manage_review_clear_confirm, sizeText)
            showComposeConfirmDialog(
                title = getString(R.string.cache_manage_review_clear),
                message = "$statsLine\n\n$confirmBody",
                positiveText = getString(R.string.yes),
                negativeText = getString(R.string.no),
                dangerPositive = true,
                onPositive = {
                    lifecycleScope.launch {
                        val removed = withContext(Dispatchers.IO) {
                            ReviewWindowPrefetcher.clearCooldown(item.book.bookUrl)
                            ReviewSnapshotStore.clearAll(item.book)
                        }
                        toastOnUi(getString(R.string.cache_manage_review_cleared, removed))
                        viewModel.load()
                    }
                }
            )
        }
    }

    private fun selectSource(item: CacheBookItem) {
        val variants = item.sourceVariants
        if (variants.size <= 1) return
        val labels: List<CharSequence> = variants.map { variant ->
            buildString {
                append(
                    if (variant.sourceAvailable) {
                        variant.sourceName
                    } else {
                        getString(R.string.cache_manage_source_deleted, variant.sourceName)
                    }
                )
                append(" · ")
                append(variant.cacheCountText(this@CacheManageActivity))
            }
        }
        showComposeChoiceListDialog(
            title = getString(R.string.cache_manage_select_source),
            labels = labels
        ) { index ->
            val variant = variants.getOrNull(index) ?: return@showComposeChoiceListDialog
            viewModel.selectSource(item.groupKey, variant.sourceKey)
        }
    }

    private fun uploadAll() {
        val items = screenItems.filter {
            it.cachedCount > 0 && !it.hasLockedCacheTask(audioTaskStateMap)
        }
        if (items.isEmpty()) {
            toastOnUi(R.string.cache_manage_batch_empty)
            return
        }
        val queued = items.count { item ->
            WebDavTaskManager.enqueueCacheUpload(item) {
                viewModel.uploadCacheItem(item)
            }
        }
        toastOnUi(getString(R.string.cache_manage_batch_upload_queued, queued))
    }

    private fun deleteAll() {
        val items = screenItems.filter {
            !it.hasLockedCacheTask(audioTaskStateMap) &&
                (it.localCachedCount > 0 || it.hasRemoteCache())
        }
        if (items.isEmpty()) {
            toastOnUi(R.string.cache_manage_batch_empty)
            return
        }
        val localAvailable = items.any { it.localCachedCount > 0 }
        val remoteAvailable = items.any { it.hasRemoteCache() }
        selectDeleteTarget(localAvailable = localAvailable, remoteAvailable = remoteAvailable) { target ->
            val targets = items.filter { item -> target.canDelete(item) }
            if (targets.isEmpty()) {
                toastOnUi(R.string.cache_manage_batch_empty)
                return@selectDeleteTarget
            }
            confirmDeleteTarget(target, targets.size) {
                viewModel.deleteBookCaches(targets, target) { result ->
                    toastDeleteResult(result)
                }
            }
        }
    }

    private fun selectDeleteTarget(
        item: CacheBookItem? = null,
        localAvailable: Boolean,
        remoteAvailable: Boolean,
        onSelected: (CacheDeleteTarget) -> Unit
    ) {
        val targets = CacheDeleteTarget.entries.filter { target ->
            when (target) {
                CacheDeleteTarget.LOCAL -> localAvailable
                CacheDeleteTarget.REMOTE -> remoteAvailable
                CacheDeleteTarget.BOTH -> localAvailable && remoteAvailable
            }
        }
        if (targets.isEmpty()) {
            toastOnUi(R.string.cache_manage_no_cache)
            return
        }
        if (targets.size == 1) {
            onSelected(targets.first())
            return
        }
        val title = item?.let { getString(R.string.cache_manage_delete_book_title, it.book.name) }
            ?: getString(R.string.delete)
        showComposeChoiceListDialog(
            title = title,
            labels = targets.map { getString(it.labelRes) }
        ) { index ->
            targets.getOrNull(index)?.let(onSelected)
        }
    }

    private fun confirmDeleteTarget(
        target: CacheDeleteTarget,
        count: Int,
        onConfirmed: () -> Unit
    ) {
        val message = when (target) {
            CacheDeleteTarget.LOCAL -> getString(R.string.cache_manage_delete_local_confirm, count)
            CacheDeleteTarget.REMOTE -> getString(R.string.cache_manage_delete_remote_confirm, count)
            CacheDeleteTarget.BOTH -> getString(R.string.cache_manage_delete_both_confirm, count)
        }
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = message,
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = onConfirmed
        )
    }

    private fun selectSyncStrategy(
        titleRes: Int,
        onSelected: (CacheSyncStrategy) -> Unit
    ) {
        val strategies = CacheSyncStrategy.entries
        showComposeChoiceListDialog(
            title = getString(titleRes),
            labels = strategies.map { getString(it.labelRes) }
        ) { index ->
            strategies.getOrNull(index)?.let(onSelected)
        }
    }

    private fun toastDeleteResult(result: CacheDeleteResult) {
        result.messageRes?.let {
            toastOnUi(it)
            return
        }
        toastOnUi(result.errorMessage ?: getString(R.string.error))
    }

    override fun onCacheChanged() {
        viewModel.load()
    }

    override fun openCacheChapter(book: Book, chapter: BookChapter) {
        lifecycleScope.launch {
            val target = withContext(Dispatchers.IO) {
                val chapterSize = appDb.bookChapterDao.getChapterCount(book.bookUrl)
                book.apply {
                    // 缓存清单里的章节号可能是旧目录的序号，写回前按当前目录长度夹取，
                    // 否则打开阅读页会命中「章节索引超出范围」且翻不动下一章
                    durChapterIndex = ReadBookChapterIndexPolicy.clamp(chapter.index, chapterSize)
                    durChapterTitle = chapter.title
                    durChapterPos = 0
                }.also { appDb.bookDao.update(it) }
            }
            startActivityForBook(target)
        }
    }
}

private fun CacheTaskStatus.isTerminalForListRefresh(): Boolean {
    return this == CacheTaskStatus.COMPLETED ||
        this == CacheTaskStatus.PAUSED ||
        this == CacheTaskStatus.CANCELLED ||
        this == CacheTaskStatus.FAILED
}

private fun WebDavTaskStatus.isTerminalForListRefresh(): Boolean {
    return this == WebDavTaskStatus.COMPLETED ||
        this == WebDavTaskStatus.CANCELLED ||
        this == WebDavTaskStatus.FAILED
}

private const val MISSING_TASK_RELOAD_INTERVAL_MS = 2500L
private const val MISSING_TASK_RELOAD_DELAY_MS = 250L
private const val TERMINAL_TASK_RELOAD_DELAY_MS = 600L

enum class CacheManageSortMode(val titleRes: Int) {
    RECENT(R.string.cache_manage_sort_time),
    LAST_READ(R.string.cache_manage_sort_last_read),
    NAME(R.string.cache_manage_sort_name);

    fun comparator(): Comparator<CacheBookItem> {
        return when (this) {
            RECENT -> Comparator { o1, o2 ->
                o2.lastCacheUpdatedAt().compareTo(o1.lastCacheUpdatedAt()).takeIf { it != 0 }
                    ?: o1.book.name.cnCompare(o2.book.name).takeIf { it != 0 }
                    ?: o1.sourceName.cnCompare(o2.sourceName)
            }
            LAST_READ -> Comparator { o1, o2 ->
                o2.lastReadAt().compareTo(o1.lastReadAt()).takeIf { it != 0 }
                    ?: o1.book.name.cnCompare(o2.book.name).takeIf { it != 0 }
                    ?: o1.sourceName.cnCompare(o2.sourceName).takeIf { it != 0 }
                    ?: o2.lastCacheUpdatedAt().compareTo(o1.lastCacheUpdatedAt())
            }
            NAME -> Comparator { o1, o2 ->
                o1.book.name.cnCompare(o2.book.name).takeIf { it != 0 }
                    ?: o1.sourceName.cnCompare(o2.sourceName).takeIf { it != 0 }
                    ?: o2.lastCacheUpdatedAt().compareTo(o1.lastCacheUpdatedAt())
            }
        }
    }
}

/** 缓存管理页的检索 + 排序策略（纯函数，便于单测；Activity 与测试共用）。 */
internal fun filterAndSortCacheItems(
    items: List<CacheBookItem>,
    searchKey: String,
    sortMode: CacheManageSortMode
): List<CacheBookItem> {
    val key = searchKey.trim()
    return items
        .asSequence()
        .filter { it.matchesSearch(key) }
        .sortedWith(sortMode.comparator())
        .toList()
}

private fun CacheBookItem.matchesSearch(key: String): Boolean {
    if (key.isBlank()) return true
    return book.name.contains(key, ignoreCase = true) ||
        book.author.contains(key, ignoreCase = true) ||
        sourceName.contains(key, ignoreCase = true) ||
        sourceVariants.any {
            it.book.name.contains(key, ignoreCase = true) ||
                it.book.author.contains(key, ignoreCase = true) ||
                it.sourceName.contains(key, ignoreCase = true)
        }
}

private fun CacheBookItem.lastCacheUpdatedAt(): Long {
    val variantTime = sourceVariants.maxOfOrNull {
        maxOf(it.localUpdatedAt, it.remoteUpdatedAt)
    } ?: 0L
    return maxOf(localUpdatedAt, remoteUpdatedAt, variantTime)
}

private fun CacheBookItem.lastReadAt(): Long {
    val variantTime = sourceVariants.maxOfOrNull { variant ->
        variant.book.durChapterTime.takeIf { variant.inBookshelf } ?: 0L
    } ?: 0L
    val itemTime = book.durChapterTime.takeIf { inBookshelf } ?: 0L
    return maxOf(itemTime, variantTime)
}

private fun CacheBookItem.hasLockedCacheTask(
    taskStates: Map<String, AudioCacheTaskState>
): Boolean {
    if (taskStates[book.bookUrl].locksCacheActions()) return true
    if (WebDavTaskManager.snapshot(cacheKey)?.active == true) return true
    return sourceVariants.any {
        taskStates[it.book.bookUrl].locksCacheActions() ||
            WebDavTaskManager.snapshot(it.cacheKey)?.active == true
    }
}

private fun AudioCacheTaskState?.locksCacheActions(): Boolean {
    return this?.active == true || this?.status == CacheTaskStatus.PAUSED
}

private fun CacheDeleteTarget.canDelete(item: CacheBookItem): Boolean {
    return when (this) {
        CacheDeleteTarget.LOCAL -> item.localCachedCount > 0
        CacheDeleteTarget.REMOTE -> item.hasRemoteCache()
        CacheDeleteTarget.BOTH -> item.localCachedCount > 0 || item.hasRemoteCache()
    }
}
