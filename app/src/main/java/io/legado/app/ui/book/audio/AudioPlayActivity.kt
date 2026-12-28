package io.legado.app.ui.book.audio

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.SeekBar
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.BookType
import io.legado.app.constant.EventBus
import io.legado.app.constant.Status
import io.legado.app.constant.Theme
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.removeType
import io.legado.app.help.config.AppConfig
import io.legado.app.model.AudioPlay
import io.legado.app.model.BookCover
import io.legado.app.model.inheritNotShelfStateFrom
import io.legado.app.model.resolveStoredBookshelfState
import io.legado.app.service.AudioPlayService
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.ShelfExitRequestGate
import io.legado.app.ui.book.changesource.ChangeBookSourceDialog
import io.legado.app.ui.book.cache.CacheManageViewModel
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.toc.TocActivityResult
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextFormDialog
import io.legado.app.ui.widget.seekbar.SeekBarChangeListener
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.applyNavigationBarPadding
import io.legado.app.utils.dpToPx
import io.legado.app.utils.invisible
import io.legado.app.utils.observeEvent
import io.legado.app.utils.observeEventSticky
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.toDurationTime
import io.legado.app.utils.visible
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.views.onLongClick
import java.util.Locale
import io.legado.app.ui.book.audio.config.AudioSkipCredits
import com.dirror.lyricviewx.OnPlayClickListener
import io.legado.app.lib.theme.ThemeStore.Companion.accentColor
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.ui.book.audio.SliderPopup.Companion.SPEED
import io.legado.app.ui.book.audio.SliderPopup.Companion.TIMER
import io.legado.app.ui.glass.BackdropCropGravity
import io.legado.app.ui.glass.ContentBackdropHost
import io.legado.app.ui.glass.captureRawViewBackdrop
import io.legado.app.ui.glass.captureViewBackdrop
import io.legado.app.model.SourceCallBack
import io.legado.app.utils.gone
import splitties.init.appCtx

/**
 * 音频播放
 */
@SuppressLint("ObsoleteSdkInt")
class AudioPlayActivity :
    VMBaseActivity<AudioPlayViews, AudioPlayViewModel>(toolBarTheme = Theme.Dark),
    ChangeBookSourceDialog.CallBack,
    AudioPlay.CallBack,
    ContentBackdropHost {

    override val binding by lazy { AudioPlayViews.create(this) }

    /** 本页背景是满屏封面 + 黑色压暗层（`iv_bg` / `vw_bg`），不是主题壁纸。 */
    override val showsWallpaperBehindContent: Boolean get() = false

    override fun captureContentBackdrop(
        gravity: BackdropCropGravity,
        targetWidth: Int,
        targetHeight: Int,
        blurRadius: Int
    ): Bitmap? = captureViewBackdrop(
        source = binding.ivBg,
        gravity = gravity,
        targetWidth = targetWidth,
        targetHeight = targetHeight,
        blurRadius = blurRadius
    )

    override fun captureRawContentBackdrop(
        gravity: BackdropCropGravity,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? = captureRawViewBackdrop(
        source = binding.ivBg,
        gravity = gravity,
        targetWidth = targetWidth,
        targetHeight = targetHeight
    )

    override fun contentGlassTintBaseColor(): Int = bottomBackground
    override val viewModel by viewModels<AudioPlayViewModel>()
    private val cacheViewModel by viewModels<CacheManageViewModel>()
    private val timerSliderPopup by lazy { SliderPopup(this, TIMER) }
    private val speedControlPopup by lazy { SliderPopup(this, SPEED) }
    private var adjustProgress = false
    private var playMode = AudioPlay.PlayMode.LIST_END_STOP
    private val lyricViewX by lazy { binding.lyricViewX }
    private var lyricOn = false
    private var oldLyric: String? = null
    private val topBarTitleState = mutableStateOf("")
    private val topBarCustomBtnVisibleState = mutableStateOf(false)
    private val shelfExitRequestGate = ShelfExitRequestGate()

    private val tocActivityResult = registerForActivityResult(TocActivityResult()) {
        it?.let {
            if (it[0] != AudioPlay.book?.durChapterIndex
                || it[1] == 0
            ) {
                AudioPlay.skipTo(it[0] as Int)
            }
        }
    }
    private val sourceEditResult =
        registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
            if (it.resultCode == RESULT_OK) {
                viewModel.upSource()
            }
        }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.titleBar.setContent {
            LegadoComposeTheme {
                val actions = buildList {
                    if (topBarCustomBtnVisibleState.value) {
                        add(
                            AppManagementAction(
                                text = stringResource(R.string.custom_button),
                                iconRes = R.drawable.ic_custom,
                                onClick = {
                                    AudioPlay.bookSource?.let { source ->
                                        AudioPlay.book?.let { book ->
                                            SourceCallBack.callBackBtn(
                                                this@AudioPlayActivity,
                                                SourceCallBack.CLICK_CUSTOM_BUTTON,
                                                source,
                                                book,
                                                AudioPlay.durChapter,
                                                BookType.audio
                                            )
                                        }
                                    }
                                }
                            )
                        )
                    }
                    add(
                        AppManagementAction(
                            text = stringResource(R.string.change_origin),
                            iconRes = R.drawable.ic_exchange,
                            onClick = {
                                AudioPlay.book?.let { showDialogFragment(ChangeBookSourceDialog(it.name, it.author)) }
                            }
                        )
                    )
                    add(
                        AppManagementAction(
                            text = stringResource(R.string.more),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                buildList {
                                    if (!AudioPlay.bookSource?.loginUrl.isNullOrBlank()) {
                                        add(AppManagementMenuAction(text = getString(R.string.login)) {
                                            AudioPlay.bookSource?.let {
                                                startActivity<SourceLoginActivity> { putExtra("bookType", BookType.audio) }
                                            }
                                        })
                                    }
                                    add(AppManagementMenuAction(text = getString(R.string.copy_play_url)) {
                                        AudioPlay.book?.let {
                                            val url = AudioPlayService.url
                                            SourceCallBack.callBackBtn(
                                                this@AudioPlayActivity,
                                                SourceCallBack.CLICK_COPY_PLAY_URL,
                                                AudioPlay.bookSource,
                                                it,
                                                AudioPlay.durChapter,
                                                BookType.audio,
                                                url
                                            ) { sendToClip(url) }
                                        }
                                    })
                                    add(AppManagementMenuAction(text = getPlayModeTitle(playMode)) { AudioPlay.changePlayMode() })
                                    add(AppManagementMenuAction(text = getString(R.string.edit_book_source)) {
                                        AudioPlay.bookSource?.let {
                                            sourceEditResult.launch { putExtra("sourceUrl", it.bookSourceUrl) }
                                        }
                                    })
                                    add(AppManagementMenuAction(text = getString(R.string.audio_play_wake_lock), checked = AppConfig.audioPlayUseWakeLock) {
                                        AppConfig.audioPlayUseWakeLock = !AppConfig.audioPlayUseWakeLock
                                    })
                                    add(AppManagementMenuAction(text = getString(R.string.skip_book_credits)) {
                                        AudioPlay.book?.let { showDialogFragment(AudioSkipCredits.newInstance(it)) }
                                    })
                                    add(AppManagementMenuAction(text = getString(R.string.log)) { showDialogFragment<AppLogDialog>() })
                                }
                            }
                        )
                    )
                }
                AppComposeTopBar(
                    title = topBarTitleState.value,
                    onBack = { finish() },
                    actions = actions,
                    transparentOverlay = true,
                    contentColorOverride = Color.White
                )
            }
        }
        AudioPlay.register(this)
        viewModel.titleData.observe(this) { name ->
            topBarTitleState.value = name
            val lyric = AudioPlay.durChapter?.getVariable("lyric")?.takeIf { it.isNotBlank() }
            upLyric(lyric ?: AudioPlay.durLyric)
        }
        viewModel.coverData.observe(this) {
            upCover(it)
        }
        viewModel.customBtnListData.observe(this) { topBarCustomBtnVisibleState.value = it }
        viewModel.initData(intent) {
            initListener()
        }
        initView()
    }

    private fun initView() {
        observeEventSticky<AudioPlay.PlayMode>(EventBus.PLAY_MODE_CHANGED) {
            playMode = it
        }
        binding.playerProgress.setOnSeekBarChangeListener(object : SeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                binding.tvDurTime.text = progress.toDurationTime()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                adjustProgress = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                adjustProgress = false
                if (seekBar.max <= 0) return
                AudioPlay.adjustProgress(seekBar.progress)
            }
        })
        /* 低于安卓6不显示调速按钮 */
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            binding.ivSpeedControl.invisible()
        }
        
        binding.ivSpeedControl.setOnClickListener {
            speedControlPopup.showAsDropDown(it, 0, (-100).dpToPx(), Gravity.TOP)
        }

        binding.ivTimer.setOnClickListener {
            timerSliderPopup.showAsDropDown(it, 0, (-100).dpToPx(), Gravity.TOP)
        }
        binding.llPlayMenu.applyNavigationBarPadding()
    }

    private fun initListener() {
        binding.ivCache.setOnClickListener {
            AudioPlay.book?.let {
                showAudioCacheRangeDialog(it)
            }
        }
        binding.fabPlayStop.setOnClickListener {
            playButton()
        }
        binding.fabPlayStop.onLongClick {
            AudioPlay.stop()
        }
        binding.ivSkipNext.setOnClickListener {
            AudioPlay.next()
        }
        binding.ivSkipPrevious.setOnClickListener {
            AudioPlay.prev()
        }
        binding.ivChapter.setOnClickListener {
            AudioPlay.book?.let {
                tocActivityResult.launch(it.bookUrl)
            }
        }
    }

    private fun showAudioCacheRangeDialog(book: Book) {
        val total = book.totalChapterNum.takeIf { it > 0 } ?: AudioPlay.simulatedChapterSize
        showComposeTextFormDialog(
            title = getString(R.string.offline_cache),
            labels = listOf(getString(R.string.start), getString(R.string.end)),
            initialValues = listOf(
                (book.durChapterIndex + 1).coerceAtLeast(1).toString(),
                total.coerceAtLeast(1).toString()
            ),
            numericFields = setOf(0, 1),
            onPositive = { values ->
                lifecycleScope.launch {
                    val start = values.getOrNull(0)?.trim()?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val end = values.getOrNull(1)?.trim()?.toIntOrNull()?.coerceAtLeast(start)
                        ?: total.coerceAtLeast(start)
                    val chapters = withContext(IO) {
                        appDb.bookChapterDao.getChapterList(book.bookUrl, start - 1, end - 1)
                    }
                    if (chapters.isEmpty()) {
                        toastOnUi(R.string.chapter_list_empty)
                        return@launch
                    }
                    kotlin.runCatching {
                        cacheViewModel.cacheAudioChapters(book, chapters)
                    }.onSuccess { count ->
                        if (count > 0) {
                            toastOnUi(getString(R.string.cache_manage_audio_cache_started, count))
                        } else {
                            toastOnUi(R.string.cache_manage_batch_empty)
                        }
                    }.onFailure {
                        toastOnUi(getString(R.string.cache_manage_cache_failed, it.localizedMessage))
                    }
                }
            }
        )
    }

    private fun getPlayModeTitle(mode: AudioPlay.PlayMode): String {
        return when (mode) {
            AudioPlay.PlayMode.LIST_END_STOP -> getString(R.string.play_mode)
            AudioPlay.PlayMode.SINGLE_LOOP -> getString(R.string.play_mode) + appCtx.getString(R.string.ui_book_repeat_one)
            AudioPlay.PlayMode.RANDOM -> getString(R.string.play_mode) + appCtx.getString(R.string.ui_book_shuffle)
            AudioPlay.PlayMode.LIST_LOOP -> getString(R.string.play_mode) + appCtx.getString(R.string.ui_book_repeat_all)
        }
    }

    private fun upCover(path: String?) {
        BookCover.load(this, path, sourceOrigin = AudioPlay.bookSource?.bookSourceUrl) {
            BookCover.loadBlur(this, path, sourceOrigin = AudioPlay.bookSource?.bookSourceUrl)
                .into(binding.ivBg)
        }.into(binding.ivCover)
    }

    override fun upLyric(lyric: String?) {
        if (oldLyric == lyric) return
        oldLyric = lyric
        if(lyric.isNullOrBlank()) {
            binding.lyricViewX.gone()
            return
        }
        lyricViewX.loadLyric(lyric)
        binding.lyricViewX.visible()
        if (lyricOn) {
            upLyricP(AudioPlay.durChapterPos)
        } else {
            lyricOn = true
            lyricViewX.apply {
                setNormalTextSize(50F)
                setCurrentTextSize(60F)
                setTimelineTextColor(accentColor)
                setDraggable(true, object : OnPlayClickListener {
                    override fun onPlayClick(time: Long): Boolean {
                        AudioPlay.adjustProgress(time.toInt())
                        playButton(false)
                        return true
                    }
                })
            }
            lyricViewX.postDelayed({
                upLyricP(AudioPlay.durChapterPos)
            }, 100)
        }
    }
    override fun upLyricP(position: Int) {
        lyricViewX.updateTime(position.toLong(),false)
    }

    private fun playButton(noLyr: Boolean = true) {
        val status = AudioPlay.status
        when (status) {
            Status.PLAY if noLyr -> {
                AudioPlay.pause(this)
            }
            Status.PAUSE -> {
                AudioPlay.resume(this)
            }
            else -> {
                AudioPlay.loadOrUpPlayUrl()
            }
        }
    }

    override val oldBook: Book?
        get() = AudioPlay.book

    override fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>) {
        if (book.isAudio) {
            viewModel.changeTo(source, book, toc)
        } else {
            AudioPlay.stop()
            lifecycleScope.launch {
                withContext(IO) {
                    val oldBook = AudioPlay.book
                    oldBook?.migrateTo(book, toc)
                    book.inheritNotShelfStateFrom(oldBook)
                    book.removeType(BookType.updateError)
                    oldBook?.delete()
                    appDb.bookDao.insert(book)
                }
                startActivityForBook(book) {
                    putExtra("inBookshelf", resolveStoredBookshelfState(book))
                }
                super.finish()
            }
        }
    }

    override fun finish() {
        if (isFinishing) return
        val book = AudioPlay.book ?: return super.finish()
        if (AudioPlay.inBookshelf) {
            callBackBookEnd()
            return super.finish()
        }
        if (!shelfExitRequestGate.tryBegin()) return
        if (!AppConfig.showAddToShelfAlert) {
            callBackBookEnd()
            viewModel.removeFromBookshelf { super.finish() }
        } else {
            showComposeConfirmDialog(
                title = getString(R.string.add_to_bookshelf),
                message = getString(R.string.check_add_bookshelf, book.name),
                negativeText = getString(R.string.no),
                onPositive = {
                    AudioPlay.book?.removeType(BookType.notShelf)
                    AudioPlay.book?.save()
                    SourceCallBack.callBackBook(SourceCallBack.ADD_BOOK_SHELF, AudioPlay.bookSource, AudioPlay.book)
                    AudioPlay.inBookshelf = true
                    setResult(RESULT_OK)
                    callBackBookEnd()
                    super.finish()
                },
                onNegative = {
                    callBackBookEnd()
                    viewModel.removeFromBookshelf { super.finish() }
                },
                onDismissAction = { shelfExitRequestGate.cancel() }
            )
        }
    }

    private fun callBackBookEnd() {
        SourceCallBack.callBackBook(SourceCallBack.END_READ, AudioPlay.bookSource, AudioPlay.book, AudioPlay.durChapter)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (AudioPlay.status != Status.PLAY) {
            AudioPlay.stop()
        }
        AudioPlay.unregister(this)
    }

    @SuppressLint("SetTextI18n")
    override fun observeLiveBus() {
        observeEvent<Boolean>(EventBus.MEDIA_BUTTON) {
            if (it) {
                playButton()
            }
        }
        observeEventSticky<Int>(EventBus.AUDIO_STATE) {
            AudioPlay.status = it
            if (it == Status.PLAY) {
                binding.fabPlayStop.setImageResource(R.drawable.ic_pause_24dp)
            } else {
                binding.fabPlayStop.setImageResource(R.drawable.ic_play_24dp)
            }
        }
        observeEventSticky<String>(EventBus.AUDIO_SUB_TITLE) {
            binding.tvSubTitle.text = it
            binding.ivSkipPrevious.isEnabled = AudioPlay.durChapterIndex > 0
            binding.ivSkipNext.isEnabled =
                AudioPlay.durChapterIndex < AudioPlay.simulatedChapterSize - 1
        }
        observeEventSticky<Int>(EventBus.AUDIO_SIZE) {
            binding.playerProgress.max = it
            binding.tvAllTime.text = it.toDurationTime()
        }
        observeEventSticky<Int>(EventBus.AUDIO_PROGRESS) {
            if (!adjustProgress) binding.playerProgress.progress = it
            binding.tvDurTime.text = it.toDurationTime()
        }
        observeEventSticky<Int>(EventBus.AUDIO_BUFFER_PROGRESS) {
            binding.playerProgress.secondaryProgress = it
        }
        observeEventSticky<Float>(EventBus.AUDIO_SPEED) {
            if (it == 1f) {
                binding.tvSpeed.invisible()
            } else {
                binding.tvSpeed.text = String.format(Locale.ROOT, "%.1fX", it)
                binding.tvSpeed.visible()
            }
        }
        observeEventSticky<Int>(EventBus.AUDIO_DS) {
            binding.tvTimer.text = "${it}m"
            binding.tvTimer.visible(it > 0)
        }
    }

    override fun upLoading(loading: Boolean) {
        runOnUiThread {
            binding.progressLoading.visible(loading)
        }
    }
}
