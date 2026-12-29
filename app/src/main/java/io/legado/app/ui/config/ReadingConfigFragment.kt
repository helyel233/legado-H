package io.legado.app.ui.config

import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.EpubReadEnginePolicy
import io.legado.app.help.config.TextReadEnginePolicy
import io.legado.app.help.review.ReviewOpenModePolicy
import io.legado.app.help.review.ReviewSnapshotStore
import io.legado.app.help.review.ReviewWindowPrefetcher
import io.legado.app.ui.book.read.config.ContentSelectMenuConfigDialog
import io.legado.app.ui.config.compose.ComposeSettingFragment
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingChoiceOption
import io.legado.app.ui.config.compose.SettingChoiceSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.ConvertUtils
import io.legado.app.utils.postEvent
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 阅读设置：正文交互、解析引擎、离线预载、书架与启动、评论缓存。
 *
 * 听书与漫画/视频各自保留独立二级页（[AudioConfigFragment]、[MangaVideoConfigFragment]）；
 * EPUB 加载模板与分享笔记模板统一归口至「阅读装饰中心」。
 */
class ReadingConfigFragment : ComposeSettingFragment() {

    override val titleRes: Int = R.string.reading_setting

    @Volatile
    private var cachedTotalBytes: Long? = null

    override fun onResume() {
        super.onResume()
        refreshCachedTotalBytesAsync()
    }

    override fun buildPageSpec(): SettingPageSpec {
        val cacheEnabled = booleanSetting(PreferKey.syncCacheReview, true)
        val wifiOnly = booleanSetting(PreferKey.reviewPreheatWifiOnly, false)
        val openModeOptions = listOf(
            SettingChoiceOption(
                value = AppConfig.ReviewOpenMode.NETWORK,
                label = str(R.string.menu_review_open_mode_network)
            ),
            SettingChoiceOption(
                value = AppConfig.ReviewOpenMode.SNAPSHOT_FIRST,
                label = str(R.string.menu_review_open_mode_snapshot_first)
            )
        )
        val rawOpenMode = stringSetting(PreferKey.reviewOpenMode, AppConfig.ReviewOpenMode.NETWORK)
        val selectedOpenMode = ReviewOpenModePolicy.normalize(rawOpenMode)
        val ttlDays = AppConfig.reviewSnapshotTtlDays
        val ttlOptions = listOf(1, 3, 5, 7, 30).map { days ->
            SettingChoiceOption(
                value = days.toString(),
                label = str(R.string.menu_review_snapshot_ttl_days, days)
            )
        }
        val clearSummary = cachedTotalBytes?.let { bytes ->
            str(R.string.review_cache_clear_all_summary, ConvertUtils.formatFileSize(bytes))
        } ?: str(R.string.review_cache_clear_all_summary_loading)

        return SettingPageSpec(
            titleRes = titleRes,
            sections = listOf(
                SettingSectionSpec(
                    title = str(R.string.reading_content_interaction_section),
                    items = listOf(
                        SettingActionSpec(
                            key = PreferKey.contentSelectMenuConfig,
                            navigates = true,
                            title = str(R.string.content_select_menu_config),
                            summary = str(R.string.content_select_menu_config_summary),
                            onClick = {
                                ContentSelectMenuConfigDialog()
                                    .show(parentFragmentManager, "contentSelectMenuConfig")
                            }
                        )
                    )
                ),
                SettingSectionSpec(
                    title = str(R.string.reading_engine_section),
                    items = listOf(
                        choice(
                            key = PreferKey.epubReadEngine,
                            title = str(R.string.epub_read_engine),
                            summary = epubReadEngineSummary(),
                            entriesRes = R.array.epub_read_engine_entries,
                            valuesRes = R.array.epub_read_engine_values,
                            defaultValue = EpubReadEnginePolicy.DEFAULT
                        ),
                        choice(
                            key = PreferKey.textReadEngine,
                            title = str(R.string.text_read_engine),
                            summary = str(R.string.text_read_engine_summary),
                            entriesRes = R.array.text_read_engine_entries,
                            valuesRes = R.array.text_read_engine_values,
                            defaultValue = TextReadEnginePolicy.DEFAULT
                        )
                    )
                ),
                SettingSectionSpec(
                    title = str(R.string.offline_preload_section),
                    items = listOf(
                        numberAction(
                            key = PreferKey.preDownloadNum,
                            title = str(R.string.pre_download),
                            summary = str(R.string.pre_download_s, AppConfig.preDownloadNum.toString()),
                            min = 0,
                            max = 9999,
                            value = AppConfig.preDownloadNum,
                            onSelected = { AppConfig.preDownloadNum = it }
                        ),
                        switch(
                            key = PreferKey.prefetchNextChapter,
                            title = str(R.string.prefetch_next_chapter),
                            summary = str(R.string.prefetch_next_chapter_summary),
                            defaultValue = true
                        ),
                        switch(
                            key = PreferKey.preDownloadWifiOnly,
                            title = str(R.string.pre_download_wifi_only),
                            summary = str(R.string.pre_download_wifi_only_summary),
                            defaultValue = false,
                            enabled = AppConfig.preDownloadNum > 0 || booleanSetting(PreferKey.prefetchNextChapter, true),
                            indentLevel = 1
                        ),
                        switch(
                            key = PreferKey.replaceEnableDefault,
                            title = str(R.string.replace_enable_default_t),
                            summary = str(R.string.replace_enable_default_s),
                            defaultValue = true
                        ),
                        switch(
                            key = PreferKey.autoRefreshMediaToc,
                            title = str(R.string.auto_refresh_media_toc),
                            summary = str(R.string.auto_refresh_media_toc_summary),
                            defaultValue = true
                        )
                    )
                ),
                SettingSectionSpec(
                    title = str(R.string.bookshelf_launch_section),
                    items = listOf(
                        switch(
                            key = PreferKey.showAddToShelfAlert,
                            title = str(R.string.show_add_to_shelf_alert_title),
                            summary = str(R.string.show_add_to_shelf_alert_summary),
                            defaultValue = true,
                            searchKeys = listOf("书架", "书架设置", "bookshelf")
                        ),
                        switch(
                            key = PreferKey.autoRefresh,
                            title = str(R.string.pt_auto_refresh),
                            summary = str(R.string.ps_auto_refresh),
                            defaultValue = false
                        ),
                        switch(
                            key = PreferKey.onlyUpdateRead,
                            title = str(R.string.only_update_read),
                            summary = str(R.string.ps_only_update_read),
                            defaultValue = false,
                            enabled = booleanSetting(PreferKey.autoRefresh, false),
                            indentLevel = 1
                        ),
                        switch(
                            key = PreferKey.defaultToRead,
                            title = str(R.string.pt_default_read),
                            summary = str(R.string.ps_default_read),
                            defaultValue = false
                        ),
                        choice(
                            key = PreferKey.defaultHomePage,
                            title = str(R.string.default_home_page),
                            entriesRes = R.array.default_home_page,
                            valuesRes = R.array.default_home_page_value,
                            defaultValue = "bookshelf",
                            searchKeys = listOf("书架", "默认主页", "bookshelf")
                        )
                    )
                ),
                SettingSectionSpec(
                    title = str(R.string.review_cache_section),
                    items = listOf(
                        switch(
                            key = PreferKey.syncCacheReview,
                            title = str(R.string.menu_sync_cache_review),
                            summary = str(R.string.ps_sync_cache_review),
                            defaultValue = true,
                            searchKeys = listOf("评论", "评论抓取", "review", "comment")
                        ),
                        SettingChoiceSpec(
                            key = PreferKey.reviewSnapshotTtlDays,
                            title = str(R.string.menu_review_snapshot_ttl),
                            options = ttlOptions,
                            selectedValue = ttlDays.toString(),
                            enabled = cacheEnabled,
                            indentLevel = 1,
                            onSelected = { value ->
                                value.toIntOrNull()?.let { selectedDays ->
                                    AppConfig.reviewSnapshotTtlDays = selectedDays
                                    lifecycleScope.launch(Dispatchers.IO) {
                                        ReviewSnapshotStore.pruneExpiredAll()
                                        withContext(Dispatchers.Main) {
                                            if (isAdded) refreshCachedTotalBytesAsync()
                                        }
                                    }
                                }
                                refreshSettings()
                            }
                        ),
                        switch(
                            key = PreferKey.autoPruneOldReviewCache,
                            title = str(R.string.menu_auto_prune_old_review_cache),
                            summary = str(R.string.ps_auto_prune_old_review_cache),
                            defaultValue = true,
                            enabled = cacheEnabled,
                            indentLevel = 1
                        ),
                        SettingChoiceSpec(
                            key = PreferKey.reviewOpenMode,
                            title = str(R.string.menu_review_open_mode),
                            options = openModeOptions,
                            selectedValue = selectedOpenMode,
                            onSelected = { mode ->
                                updateStringSetting(PreferKey.reviewOpenMode, mode)
                                refreshSettings()
                            }
                        ),
                        switch(
                            key = PreferKey.reviewPreheatWifiOnly,
                            title = str(R.string.menu_review_preheat_wifi_only),
                            summary = str(
                                if (wifiOnly) R.string.review_preheat_wifi_only_on
                                else R.string.review_preheat_wifi_only_off
                            ),
                            defaultValue = false,
                            enabled = cacheEnabled,
                            indentLevel = 1
                        ),
                        SettingActionSpec(
                            key = KEY_CLEAR_ALL_REVIEW_CACHE,
                            title = str(R.string.review_cache_clear_all),
                            summary = clearSummary,
                            danger = true,
                            onClick = ::confirmClearAllReviewCache
                        )
                    )
                )
            )
        )
    }

    /**
     * 切换解析引擎必须通知阅读页重载排版管线，否则正在看的书要到下次
     * 翻章才生效。这两个 key 的事件处理原来在「其它设置」里，拆页时不能丢。
     */
    override fun onSettingPreferenceChanged(key: String) {
        when (key) {
            PreferKey.epubReadEngine, PreferKey.textReadEngine ->
                postEvent(EventBus.UP_CONFIG, arrayListOf(13))
        }
    }

    private fun epubReadEngineSummary(): String {
        val current = when (AppConfig.epubReadEngine) {
            "core" -> str(R.string.epub_read_engine_core)
            else -> str(R.string.epub_read_engine_text)
        }
        return "${str(R.string.epub_read_engine_summary)}\n$current"
    }

    private fun refreshCachedTotalBytesAsync() {
        val owner = viewLifecycleOwnerLiveData.value ?: return
        owner.lifecycleScope.launch(Dispatchers.IO) {
            val total = runCatching { ReviewSnapshotStore.totalBytesAll() }.getOrDefault(0L)
            withContext(Dispatchers.Main) {
                if (!isAdded) return@withContext
                cachedTotalBytes = total
                refreshSettings()
            }
        }
    }

    private fun confirmClearAllReviewCache() {
        val owner = viewLifecycleOwnerLiveData.value ?: return
        owner.lifecycleScope.launch {
            val totalBytes = cachedTotalBytes ?: withContext(Dispatchers.IO) {
                runCatching { ReviewSnapshotStore.totalBytesAll() }.getOrDefault(0L)
            }
            if (!isAdded) return@launch
            if (totalBytes <= 0L) {
                toastOnUi(R.string.cache_manage_review_empty)
                cachedTotalBytes = 0L
                refreshSettings()
                return@launch
            }
            val sizeText = ConvertUtils.formatFileSize(totalBytes)
            showComposeConfirmDialog(
                title = str(R.string.review_cache_clear_all),
                message = str(R.string.review_cache_clear_all_confirm, sizeText),
                positiveText = str(R.string.yes),
                negativeText = str(R.string.no),
                dangerPositive = true,
                onPositive = {
                    owner.lifecycleScope.launch {
                        val removed = withContext(Dispatchers.IO) {
                            ReviewWindowPrefetcher.clearAllCooldown()
                            ReviewSnapshotStore.clearAllGlobal()
                        }
                        if (!isAdded) return@launch
                        toastOnUi(str(R.string.cache_manage_review_cleared, removed))
                        cachedTotalBytes = null
                        refreshSettings()
                        refreshCachedTotalBytesAsync()
                    }
                }
            )
        }
    }

    private companion object {
        const val KEY_CLEAR_ALL_REVIEW_CACHE = "clear_all_review_cache"
    }
}
