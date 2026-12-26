package io.legado.app.ui.main.readrecord

import android.app.DatePickerDialog
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseFragment
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.ui.about.DailyReadSummary
import io.legado.app.ui.about.ReadRecordComponentConfigDialog
import io.legado.app.ui.about.ReadRecordComponentItem
import io.legado.app.ui.about.ReadRecordComponents
import io.legado.app.ui.about.ReadRecordCoverUi
import io.legado.app.ui.about.ReadRecordDashboard
import io.legado.app.ui.about.ReadRecordDayUi
import io.legado.app.ui.about.ReadRecordGoalConfig
import io.legado.app.ui.about.ReadRecordRankDialog
import io.legado.app.ui.about.ReadRecordRankItem
import io.legado.app.ui.about.ReadRecordRankUi
import io.legado.app.ui.about.ReadRecordRecentBookUi
import io.legado.app.ui.about.ReadRecordScreen
import io.legado.app.ui.about.ReadRecordScreenState
import io.legado.app.ui.about.ReadRecordWidgetStore
import io.legado.app.ui.about.ReadRecentVisualItem
import io.legado.app.ui.about.RecentReadBook
import io.legado.app.ui.about.buildReadRecordDashboard
import io.legado.app.ui.about.buildReadRecordDaySubtitle
import io.legado.app.ui.about.buildReadRecordGoalUi
import io.legado.app.ui.about.buildReadRecordRecentBookMeta
import io.legado.app.ui.about.formatReadRecordDuring
import io.legado.app.ui.about.openReadRecordBook
import io.legado.app.ui.about.showReadRecordBookActionDialog
import io.legado.app.ui.about.showReadRecordGoalDialog
import io.legado.app.ui.about.toBentoUi
import io.legado.app.ui.about.toOverviewUi
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.glass.wallpaperGlassSignature
import io.legado.app.ui.image.ImageCropContract
import io.legado.app.ui.widget.MainTopBarView
import io.legado.app.ui.widget.RoundedTagBarView
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.shouldEnableTopBarBackdrop
import io.legado.app.utils.ImageCropHelper
import io.legado.app.utils.applyStatusBarPadding
import io.legado.app.utils.observeEvent
import io.legado.app.utils.registerForActivityResult
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.legado.app.utils.DateFormatPool
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class ReadRecordFragment : BaseFragment(0) {

    private lateinit var contentComposeView: ComposeView
    private lateinit var topBar: MainTopBarView

    private val headlineFormatter by lazy {
        DateTimeFormatter.ofPattern(getString(R.string.read_record_date_pattern), Locale.getDefault())
    }
    private val fullDayFormatter by lazy {
        DateTimeFormatter.ofPattern(getString(R.string.read_record_date_pattern), Locale.getDefault())
    }
    private val monthFormatter by lazy {
        DateTimeFormatter.ofPattern(getString(R.string.read_record_month_pattern), Locale.getDefault())
    }
    private val lastOpenFormatter
        get() = DateFormatPool.get("MM-dd HH:mm", Locale.getDefault())

    private var selectedDate: LocalDate = LocalDate.now()
    private var loadJob: Job? = null
    private var loadedDate: LocalDate? = null
    private var lastLoadTime = 0L
    private var lastRecentReadTime = 0L
    private var lastGlassRebindSignature: String? = null

    private var componentItems = ReadRecordComponents.load()
    private var currentRankItems: List<ReadRecordRankItem> = emptyList()
    private var currentGoalConfig: ReadRecordGoalConfig = ReadRecordWidgetStore.loadGoalConfig()
    private var currentTodayTime: Long = 0L
    private var currentTotalTime: Long = 0L
    private var currentReadBookCount: Int = 0
    private var currentDashboard: ReadRecordDashboard? = null
    private var currentRecentBooks: List<RecentReadBook> = emptyList()
    private var currentDailyTimeline: List<DailyReadSummary> = emptyList()
    private var currentVisibleRankItems: List<ReadRecordRankItem> = emptyList()
    private var currentRecentCovers: List<ReadRecentVisualItem> = emptyList()
    private var recordDaysExpanded = false

    private var screenState by mutableStateOf(
        ReadRecordScreenState(componentItems = componentItems)
    )
    private var topContentPadding by mutableStateOf(0.dp)
    private var regularTopBarState by mutableStateOf(false)
    private var lastOverlayHeight: Int = -1
    private var lastOverlayVisible: Boolean? = null
    private var lastOverlayMode: Boolean? = null

    private var pendingAvatarUpdate: ((String) -> Unit)? = null
    private var pendingAvatarCropRequest: ImageCropHelper.Request? = null
    private val selectGoalAvatar = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            startAvatarCrop(uri)
        } ?: run {
            pendingAvatarUpdate = null
        }
    }
    private val cropGoalAvatar = registerForActivityResult(ImageCropContract()) { result ->
        pendingAvatarCropRequest ?: return@registerForActivityResult
        pendingAvatarCropRequest = null
        if (result == null) {
            pendingAvatarUpdate = null
            return@registerForActivityResult
        }
        if (java.io.File(result.path).exists()) {
            pendingAvatarUpdate?.invoke(result.path)
        } else {
            toastOnUi(getString(R.string.image_crop_failed, getString(R.string.unknown)))
        }
        pendingAvatarUpdate = null
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val root = FrameLayout(ctx)
        contentComposeView = ComposeView(ctx).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                LegadoComposeTheme {
                val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val extraBottom = (
                    resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding) /
                        resources.displayMetrics.density
                    ).dp
                ReadRecordScreen(
                    state = screenState,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = navBottom + extraBottom,
                    applyStatusBarPaddingToHeader = !regularTopBarState,
                    onDateClick = {
                        if (isRegularReadRecordTopBar()) {
                            showYearSelector()
                        } else {
                            showDatePicker()
                        }
                    },
                    onComponentMenuClick = ::showComponentConfigDialog,
                    onRecentBookClick = ::openRecentBook,
                    onRecentBookLongClick = ::showRecentBookActions,
                    onDailyLongClick = ::confirmDeleteDailyRecord,
                    onRecentCoverClick = ::openRecentCover,
                    onRecentCoverLongClick = ::showRecentCoverActions,
                    onRankMoreClick = ::openAllRankDialog,
                    onRankClick = ::openRankBook,
                    onRankLongClick = ::showRankBookActions,
                    onGoalEditClick = ::openGoalEditDialog
                )
            }
                }
        }
        root.addView(
            contentComposeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        topBar = MainTopBarView(ctx).apply {
            applyStatusBarPadding(withInitialPadding = true)
            setMode(MainTopBarView.Mode.READ_RECORD)
            setSearchEntryVisible(false)
            isVisible = false
        }
        root.addView(
            topBar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )
        return root
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        topBar.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (topBar.height != lastOverlayHeight ||
                topBar.isVisible != lastOverlayVisible ||
                topBar.isOverlayMode() != lastOverlayMode
            ) {
                topBar.post { updateTopBarOverlay() }
            }
        }
        topBar.setOnHeightChangedListener {
            topBar.post { updateTopBarOverlay() }
        }
        topBar.setOnFilterExpandedChangedListener {
            recordDaysExpanded = it
        }
        topBar.titleSelect.setOnClickListener {
            showYearSelector()
        }
        topBar.moreButton.setOnClickListener {
            showComponentConfigDialog()
        }
        topBar.primaryBar.setOnTagClickListener { index ->
            selectMonth(index + 1)
        }
        topBar.tagsBar.setOnTagClickListener { index ->
            val month = YearMonth.from(selectedDate)
            val date = month.atDay((index + 1).coerceIn(1, month.lengthOfMonth()))
            if (selectedDate != date) {
                selectedDate = date
                recordDaysExpanded = false
                loadData(force = true)
            }
        }
        preloadData()
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        loadJob = null
        if (::topBar.isInitialized) {
            topBar.setBackdropBlur(null)
        }
        lastOverlayHeight = -1
        lastOverlayVisible = null
        lastOverlayMode = null
        super.onDestroyView()
    }

    private fun updateTopBarOverlay() {
        if (view == null) return
        val visible = topBar.isVisible
        val height = topBar.height
        val overlayMode = topBar.isOverlayMode()
        lastOverlayHeight = height
        lastOverlayVisible = visible
        lastOverlayMode = overlayMode
        topContentPadding = if (visible) {
            (height / resources.displayMetrics.density).dp
        } else {
            0.dp
        }
        // 兄弟采样：只能传 contentComposeView，传根 FrameLayout 会 RenderNode 重入录制导致 hwui abort。
        topBar.setBackdropBlur(
            if (visible && shouldEnableTopBarBackdrop(
                    overlayContent = overlayMode,
                    sdkInt = Build.VERSION.SDK_INT,
                    sourceAvailable = true
                )
            ) {
                contentComposeView
            } else {
                null
            }
        )
    }

    override fun observeLiveBus() {
        observeEvent<Boolean>(EventBus.TOP_BAR_CHANGED) {
            if (it == AppConfig.isNightTheme) {
                topBar.refreshStyle()
                currentDashboard?.let(::renderDateTopBar)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (regularTopBarState != isRegularReadRecordTopBar()) {
            currentDashboard?.let(::renderDateTopBar)
        }
        val glassSignature = wallpaperGlassSignature(requireContext())
        if (lastGlassRebindSignature != null && glassSignature != lastGlassRebindSignature) {
            lastGlassRebindSignature = glassSignature
            screenState = screenState.copy(chromeVersion = screenState.chromeVersion + 1)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val latestRecentReadTime = withContext(IO) {
                appDb.readRecentBookDao.latestReadTime() ?: 0L
            }
            loadData(
                force = loadedDate == null ||
                    loadedDate != selectedDate ||
                    isDataStale() ||
                    latestRecentReadTime != lastRecentReadTime
            )
        }
    }

    private fun preloadData() {
        loadData(force = true)
    }

    private fun isDataStale(): Boolean {
        return System.currentTimeMillis() - lastLoadTime > DATA_STALE_MS
    }

    private fun loadData(force: Boolean = false) {
        if (!force && loadedDate == selectedDate) return
        if (loadJob?.isActive == true) {
            if (!force) return
            loadJob?.cancel()
        }
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            val dashboard = withContext(IO) {
                buildReadRecordDashboard(selectedDate)
            }
            loadedDate = selectedDate
            lastLoadTime = System.currentTimeMillis()
            lastRecentReadTime = dashboard.latestRecentReadTime
            renderDashboard(dashboard)
        }
    }

    private fun openAllRankDialog() {
        val ctx = requireContext()
        ReadRecordRankDialog.show(ctx, currentRankItems, { formatReadRecordDuring(ctx, it) }) { item ->
            viewLifecycleOwner.lifecycleScope.launch {
                withContext(IO) {
                    appDb.readRecordDao.deleteByName(item.displayName)
                }
                loadData(force = true)
            }
        }
    }

    private fun openGoalEditDialog() {
        val ctx = requireContext()
        ctx.showReadRecordGoalDialog(
            initial = currentGoalConfig,
            onPickAvatarRequest = { update ->
                pendingAvatarUpdate = update
                selectGoalAvatar.launch {
                    mode = HandleFileContract.IMAGE
                    title = getString(R.string.read_record_goal_avatar)
                }
            }
        ) { config ->
            currentGoalConfig = config
            ReadRecordWidgetStore.saveGoalConfig(config)
            screenState = screenState.copy(
                goalUi = buildReadRecordGoalUi(ctx, currentGoalConfig, currentTodayTime, currentTotalTime, currentReadBookCount)
            )
        }
    }

    private fun startAvatarCrop(uri: Uri) {
        val request = ImageCropHelper.buildRequest(
            context = requireContext(),
            sourceUri = uri,
            requestCode = 502,
            aspectWidth = 1,
            aspectHeight = 1,
            dirName = "readRecordGoalAvatar",
            prefix = "avatar",
            targetWidth = 512
        )
        pendingAvatarCropRequest = request
        cropGoalAvatar.launch(request.params)
    }

    private fun renderDashboard(dashboard: ReadRecordDashboard) {
        currentDashboard = dashboard
        val startDate = dashboard.heatmapCells.firstOrNull()?.date ?: dashboard.today
        val centerDate = dashboard.heatmapCells.getOrNull(dashboard.heatmapCells.size / 2)?.date
            ?: dashboard.today
        val endDate = dashboard.heatmapCells.lastOrNull()?.date ?: dashboard.today
        currentTodayTime = dashboard.todayTime
        currentTotalTime = dashboard.totalTime
        currentReadBookCount = dashboard.readBookCount
        currentGoalConfig = dashboard.goalConfig
        currentRecentBooks = dashboard.recentBooks
        currentDailyTimeline = if (dashboard.hasDailyStats) dashboard.dailyTimeline else emptyList()
        currentRecentCovers = dashboard.recentCoverItems
        currentRankItems = dashboard.rankItems
        currentVisibleRankItems = dashboard.rankItems.take(5)

        val ctx = requireContext()
        val recentBooksUi = dashboard.recentBooks.map {
            ReadRecordRecentBookUi(
                name = it.book.name,
                meta = buildReadRecordRecentBookMeta(ctx, it.book, lastOpenFormatter),
                readTime = formatReadRecordDuring(ctx, it.totalReadTime)
            )
        }
        val dailyRecordsUi = if (dashboard.hasDailyStats) {
            dashboard.dailyTimeline.map {
                ReadRecordDayUi(
                    title = it.date.format(fullDayFormatter),
                    subtitle = buildReadRecordDaySubtitle(ctx, it.date),
                    readTime = formatReadRecordDuring(ctx, it.readTime)
                )
            }
        } else {
            emptyList()
        }
        val recentCoversUi = dashboard.recentCoverItems.map {
            ReadRecordCoverUi(book = it.book, snapshot = it.snapshot)
        }
        val rankUi = currentVisibleRankItems.mapIndexed { index, item ->
            val name = item.book?.name ?: item.snapshot?.name ?: item.displayName
            val author = item.book?.author ?: item.snapshot?.author ?: item.displayAuthor
            ReadRecordRankUi(
                name = name,
                meta = if (author.isBlank()) {
                    getString(R.string.read_record_rank_number, index + 1)
                } else {
                    "${index + 1}. $author"
                },
                readTime = formatReadRecordDuring(ctx, item.readTime),
                dimmed = item.book == null,
                book = item.book,
                snapshot = item.snapshot
            )
        }

        lastGlassRebindSignature = wallpaperGlassSignature(ctx)
        val regular = isRegularReadRecordTopBar()
        regularTopBarState = regular
        renderDateTopBar(dashboard)

        screenState = screenState.copy(
            dateText = dashboard.today.format(headlineFormatter),
            dateHintText = getString(
                if (dashboard.hasDailyStats) {
                    R.string.read_record_stats_ready
                } else {
                    R.string.read_record_stats_waiting
                }
            ),
            showHeader = !regular,
            componentItems = ensureAtLeastOneComponentEnabled(),
            overviewUi = dashboard.toOverviewUi(ctx),
            bentoUi = dashboard.toBentoUi(),
            heatmapCells = dashboard.heatmapCells,
            heatmapMonthStart = startDate.format(monthFormatter),
            heatmapMonthCenter = centerDate.format(monthFormatter),
            heatmapMonthEnd = endDate.format(monthFormatter),
            heatmapEmpty = !dashboard.hasDailyStats,
            recentBooks = recentBooksUi,
            recentBooksEmpty = dashboard.recentBooks.isEmpty(),
            dailyRecords = dailyRecordsUi,
            dailyRecordsEmpty = !dashboard.hasDailyStats || dashboard.dailyTimeline.isEmpty(),
            recentCovers = recentCoversUi,
            recentCoversEmpty = dashboard.recentCoverItems.isEmpty(),
            rankItems = rankUi,
            rankEmpty = currentVisibleRankItems.isEmpty(),
            rankHasMore = dashboard.rankItems.isNotEmpty(),
            goalUi = buildReadRecordGoalUi(ctx, currentGoalConfig, dashboard.todayTime, dashboard.totalTime, dashboard.readBookCount),
            chromeVersion = screenState.chromeVersion + 1
        )
    }

    private fun ensureAtLeastOneComponentEnabled(): List<ReadRecordComponentItem> {
        if (componentItems.none { it.enabled }) {
            componentItems.firstOrNull()?.enabled = true
            ReadRecordComponents.save(componentItems)
        }
        return componentItems.map { it.copy() }
    }

    private fun renderDateTopBar(dashboard: ReadRecordDashboard) {
        val regular = isRegularReadRecordTopBar()
        regularTopBarState = regular
        topBar.isVisible = regular
        screenState = screenState.copy(showHeader = !regular)
        if (!regular) {
            updateTopBarOverlay()
            return
        }
        val month = YearMonth.from(dashboard.today)
        topBar.setMode(MainTopBarView.Mode.READ_RECORD)
        topBar.setSearchEntryVisible(false)
        topBar.setTitle(getString(R.string.read_record_year_value, dashboard.today.year))
        topBar.setPrimaryItems(
            (1..12).map { RoundedTagBarView.Item(getString(R.string.read_record_month_value, it)) },
            dashboard.today.monthValue - 1
        )
        topBar.selectsBar.submitItems(emptyList(), -1)
        topBar.showSelects(false)
        topBar.tagsBar.submitItems(
            (1..month.lengthOfMonth()).map { RoundedTagBarView.Item(it.toString()) },
            dashboard.today.dayOfMonth - 1
        )
        topBar.showTags(true)
        val defaultExpanded = TopBarConfig.currentConfig(requireContext(), AppConfig.isNightTheme).expandFiltersByDefault
        topBar.setFiltersExpanded(defaultExpanded || recordDaysExpanded)
        topBar.post { updateTopBarOverlay() }
    }

    private fun selectMonth(monthValue: Int) {
        val targetMonth = YearMonth.of(selectedDate.year, monthValue)
        selectedDate = targetMonth.atDay(selectedDate.dayOfMonth.coerceAtMost(targetMonth.lengthOfMonth()))
        recordDaysExpanded = false
        loadData(force = true)
    }

    private fun showYearSelector() {
        val years = ((selectedDate.year - 5)..(selectedDate.year + 1)).toList()
        showComposeChoiceListDialog(
            title = getString(R.string.read_record_select_year),
            labels = years.map { getString(R.string.read_record_year_value, it) },
            selectedIndex = years.indexOf(selectedDate.year)
        ) { index ->
            val targetYear = years[index]
            val targetMonth = YearMonth.of(targetYear, selectedDate.monthValue)
            selectedDate = targetMonth.atDay(selectedDate.dayOfMonth.coerceAtMost(targetMonth.lengthOfMonth()))
            recordDaysExpanded = false
            loadData(force = true)
        }
    }

    private fun isRegularReadRecordTopBar(): Boolean {
        return TopBarConfig.currentConfig(requireContext(), AppConfig.isNightTheme).style == TopBarConfig.STYLE_REGULAR
    }

    private fun showComponentConfigDialog() {
        ReadRecordComponentConfigDialog.show(requireContext(), componentItems) { items ->
            componentItems = items.toMutableList()
            ReadRecordComponents.save(componentItems)
            screenState = screenState.copy(
                componentItems = ensureAtLeastOneComponentEnabled(),
                chromeVersion = screenState.chromeVersion + 1
            )
        }
    }

    private fun showDatePicker() {
        val date = selectedDate
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                selectedDate = LocalDate.of(year, month + 1, dayOfMonth)
                loadData(force = true)
            },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth
        ).show()
    }

    private fun openRecentBook(index: Int) {
        currentRecentBooks.getOrNull(index)?.let {
            startActivityForBook(it.book)
        }
    }

    private fun showRecentBookActions(index: Int) {
        val item = currentRecentBooks.getOrNull(index) ?: return
        requireContext().showReadRecordBookActionDialog(item.book.name, item.book, item.book.name) {
            viewLifecycleOwner.lifecycleScope.launch {
                withContext(IO) {
                    appDb.readRecentBookDao.deleteSameBook(item.book.name, item.book.author)
                    ReadRecordWidgetStore.removeRecentSnapshot(item.book)
                }
                loadData(force = true)
            }
        }
    }

    private fun confirmDeleteDailyRecord(index: Int) {
        val item = currentDailyTimeline.getOrNull(index) ?: return
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = item.date.format(fullDayFormatter),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                viewLifecycleOwner.lifecycleScope.launch {
                    withContext(IO) {
                        appDb.readRecordDailyDao.delete(item.date.toString())
                    }
                    loadData(force = true)
                }
            }
        )
    }

    private fun openRecentCover(index: Int) {
        currentRecentCovers.getOrNull(index)?.let {
            requireContext().openReadRecordBook(it.book, it.snapshot.name)
        }
    }

    private fun showRecentCoverActions(index: Int) {
        val item = currentRecentCovers.getOrNull(index) ?: return
        requireContext().showReadRecordBookActionDialog(
            title = item.book?.name ?: item.snapshot.name,
            book = item.book,
            fallbackName = item.snapshot.name
        ) {
            viewLifecycleOwner.lifecycleScope.launch {
                withContext(IO) {
                    item.book?.let { book ->
                        appDb.readRecentBookDao.deleteSameBook(book.name, book.author)
                        ReadRecordWidgetStore.removeRecentSnapshot(book)
                    } ?: run {
                        appDb.readRecentBookDao.delete(item.snapshot.bookUrl)
                        ReadRecordWidgetStore.removeRecentSnapshot(item.snapshot.bookUrl)
                    }
                }
                loadData(force = true)
            }
        }
    }

    private fun openRankBook(index: Int) {
        currentVisibleRankItems.getOrNull(index)?.let {
            requireContext().openReadRecordBook(it.book, it.displayName)
        }
    }

    private fun showRankBookActions(index: Int) {
        val item = currentVisibleRankItems.getOrNull(index) ?: return
        requireContext().showReadRecordBookActionDialog(
            title = item.book?.name ?: item.snapshot?.name ?: item.displayName,
            book = item.book,
            fallbackName = item.displayName
        ) {
            viewLifecycleOwner.lifecycleScope.launch {
                withContext(IO) {
                    appDb.readRecordDao.deleteByName(item.displayName)
                }
                loadData(force = true)
            }
        }
    }
}

private const val DATA_STALE_MS = 60_000L
