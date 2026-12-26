package io.legado.app.ui.about

import android.app.DatePickerDialog
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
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
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.image.ImageCropContract
import io.legado.app.ui.main.readrecord.YearlyReportActivity
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.ImageCropHelper
import io.legado.app.utils.registerForActivityResult
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.legado.app.utils.DateFormatPool
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class ReadRecordActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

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
    private var componentItems = ReadRecordComponents.load()
    private var currentRankItems: List<ReadRecordRankItem> = emptyList()
    private var currentGoalConfig: ReadRecordGoalConfig = ReadRecordWidgetStore.loadGoalConfig()
    private var currentTodayTime: Long = 0L
    private var currentTotalTime: Long = 0L
    private var currentReadBookCount: Int = 0
    private var screenState by mutableStateOf(
        ReadRecordScreenState(componentItems = componentItems)
    )
    private var enableReadRecordState by mutableStateOf(AppConfig.enableReadRecord)
    private var currentRecentBooks: List<RecentReadBook> = emptyList()
    private var currentDailyTimeline: List<DailyReadSummary> = emptyList()
    private var currentVisibleRankItems: List<ReadRecordRankItem> = emptyList()
    private var currentRecentCovers: List<ReadRecentVisualItem> = emptyList()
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

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
    }

    override fun onResume() {
        super.onResume()
        enableReadRecordState = AppConfig.enableReadRecord
        screenState = screenState.copy(chromeVersion = screenState.chromeVersion + 1)
        loadData()
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                Column(modifier = Modifier.fillMaxSize()) {
                    AppComposeTopBar(
                        title = stringResource(R.string.read_record),
                        onBack = ::finish,
                        actions = listOf(
                            AppManagementAction(
                                text = stringResource(R.string.more_menu),
                                iconRes = R.drawable.ic_more_vert,
                                menuActions = ::buildTopBarMenuActions
                            )
                        )
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        ReadRecordScreen(
                            state = screenState,
                            bottomContentPadding = navBottom,
                            onDateClick = ::showDatePicker,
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
        }
    }

    private fun buildTopBarMenuActions(): List<AppManagementMenuAction> {
        return listOf(
            AppManagementMenuAction(
                text = getString(R.string.enable_record),
                checked = enableReadRecordState,
                onClick = {
                    val next = !AppConfig.enableReadRecord
                    AppConfig.enableReadRecord = next
                    enableReadRecordState = next
                }
            ),
            AppManagementMenuAction(
                text = getString(R.string.yearly_report),
                onClick = { startActivity<YearlyReportActivity>() }
            ),
            AppManagementMenuAction(
                text = getString(R.string.read_record_clear_all),
                onClick = ::confirmClearAllRecords
            )
        )
    }

    private fun confirmClearAllRecords() {
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.sure_del),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(IO) {
                        appDb.readRecordDao.clear()
                        appDb.readRecordDailyDao.clear()
                        appDb.readRecentBookDao.clear()
                        ReadRecordWidgetStore.clearRecentSnapshots()
                    }
                    loadData()
                }
            }
        )
    }

    private fun openAllRankDialog() {
        ReadRecordRankDialog.show(this, currentRankItems, { formatReadRecordDuring(this, it) }) { item ->
            lifecycleScope.launch {
                withContext(IO) {
                    appDb.readRecordDao.deleteByName(item.displayName)
                }
                loadData()
            }
        }
    }

    private fun openGoalEditDialog() {
        showReadRecordGoalDialog(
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
                goalUi = buildReadRecordGoalUi(this, currentGoalConfig, currentTodayTime, currentTotalTime, currentReadBookCount)
            )
        }
    }

    private fun loadData() {
        loadJob?.cancel()
        val loadDate = selectedDate
        loadJob = lifecycleScope.launch {
            val dashboard = withContext(IO) {
                buildReadRecordDashboard(loadDate)
            }
            if (loadDate != selectedDate) return@launch
            renderDashboard(dashboard)
        }
    }

    private fun startAvatarCrop(uri: Uri) {
        val request = ImageCropHelper.buildRequest(
            context = this,
            sourceUri = uri,
            requestCode = requestGoalAvatar,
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

        val recentBooksUi = dashboard.recentBooks.map {
            ReadRecordRecentBookUi(
                name = it.book.name,
                meta = buildReadRecordRecentBookMeta(this, it.book, lastOpenFormatter),
                readTime = formatReadRecordDuring(this, it.totalReadTime)
            )
        }
        val dailyRecordsUi = if (dashboard.hasDailyStats) {
            dashboard.dailyTimeline.map {
                ReadRecordDayUi(
                    title = it.date.format(fullDayFormatter),
                    subtitle = buildReadRecordDaySubtitle(this, it.date),
                    readTime = formatReadRecordDuring(this, it.readTime)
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
                readTime = formatReadRecordDuring(this, item.readTime),
                dimmed = item.book == null,
                book = item.book,
                snapshot = item.snapshot
            )
        }

        screenState = screenState.copy(
            dateText = dashboard.today.format(headlineFormatter),
            dateHintText = getString(
                if (dashboard.hasDailyStats) {
                    R.string.read_record_stats_ready
                } else {
                    R.string.read_record_stats_waiting
                }
            ),
            showHeader = true,
            componentItems = ensureAtLeastOneComponentEnabled(),
            overviewUi = dashboard.toOverviewUi(this),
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
            goalUi = buildReadRecordGoalUi(this, currentGoalConfig, dashboard.todayTime, dashboard.totalTime, dashboard.readBookCount),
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

    private fun showComponentConfigDialog() {
        ReadRecordComponentConfigDialog.show(this, componentItems) { items ->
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
            this,
            { _, year, month, dayOfMonth ->
                selectedDate = LocalDate.of(year, month + 1, dayOfMonth)
                loadData()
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
        showReadRecordBookActionDialog(item.book.name, item.book, item.book.name) {
            lifecycleScope.launch {
                withContext(IO) {
                    appDb.readRecentBookDao.deleteSameBook(item.book.name, item.book.author)
                    ReadRecordWidgetStore.removeRecentSnapshot(item.book)
                }
                loadData()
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
                lifecycleScope.launch {
                    withContext(IO) {
                        appDb.readRecordDailyDao.delete(item.date.toString())
                    }
                    loadData()
                }
            }
        )
    }

    private fun openRecentCover(index: Int) {
        currentRecentCovers.getOrNull(index)?.let {
            openReadRecordBook(it.book, it.snapshot.name)
        }
    }

    private fun showRecentCoverActions(index: Int) {
        val item = currentRecentCovers.getOrNull(index) ?: return
        showReadRecordBookActionDialog(
            title = item.book?.name ?: item.snapshot.name,
            book = item.book,
            fallbackName = item.snapshot.name
        ) {
            lifecycleScope.launch {
                withContext(IO) {
                    item.book?.let { book ->
                        appDb.readRecentBookDao.deleteSameBook(book.name, book.author)
                        ReadRecordWidgetStore.removeRecentSnapshot(book)
                    } ?: run {
                        appDb.readRecentBookDao.delete(item.snapshot.bookUrl)
                        ReadRecordWidgetStore.removeRecentSnapshot(item.snapshot.bookUrl)
                    }
                }
                loadData()
            }
        }
    }

    private fun openRankBook(index: Int) {
        currentVisibleRankItems.getOrNull(index)?.let {
            openReadRecordBook(it.book, it.displayName)
        }
    }

    private fun showRankBookActions(index: Int) {
        val item = currentVisibleRankItems.getOrNull(index) ?: return
        showReadRecordBookActionDialog(
            title = item.book?.name ?: item.snapshot?.name ?: item.displayName,
            book = item.book,
            fallbackName = item.displayName
        ) {
            lifecycleScope.launch {
                withContext(IO) {
                    appDb.readRecordDao.deleteByName(item.displayName)
                }
                loadData()
            }
        }
    }

    companion object {
        private const val requestGoalAvatar = 501
    }
}
