package io.legado.app.ui.main.homepage

/**
 * 纯 JVM 主页模块加载优先级与分页边界判定（不依赖 `appCtx` / Android View），
 * 供 [HomepageViewModel] 与 [HomepageScreen] 共用，并可直接做 JVM 单测。
 */
internal object HomepageModulePriority {

    const val INITIAL_VISIBLE_FALLBACK_COUNT = 3
    const val INFINITE_GRID_ROW_KEY_MARKER = "#row#"
    const val INFINITE_GRID_PREFETCH_ROWS = 2

    data class GridDisplayPlan(
        val visibleCount: Int,
        val showLoadMoreBar: Boolean,
        val hasHiddenLocal: Boolean,
        val shouldRequestRemote: Boolean,
    )

    /**
     * 首屏/切页初始化加载优先级：
     * - 分源 Tab 模式（`layoutMode == 1`）：当前激活集内模块为 [HomepageLoadScheduler.PRIORITY_VISIBLE]，
     *   相邻预加载集为 [HomepageLoadScheduler.PRIORITY_PRELOAD]；
     * - 混合列表模式（`layoutMode == 0`）：命中 [visibleIds] 为可见高优；
     *   首帧尚未收到可见区回报（`visibleIds.isEmpty()`）时前 [INITIAL_VISIBLE_FALLBACK_COUNT] 个模块兜底高优。
     */
    fun resolveInitialLoadPriority(
        layoutMode: Int,
        moduleId: String,
        moduleSetId: String?,
        activeSetId: String?,
        visibleIds: Set<String>,
        index: Int,
    ): Int = when {
        layoutMode == 1 -> if (moduleSetId != null && moduleSetId == activeSetId) {
            HomepageLoadScheduler.PRIORITY_VISIBLE
        } else {
            HomepageLoadScheduler.PRIORITY_PRELOAD
        }

        moduleId in visibleIds || (visibleIds.isEmpty() && index < INITIAL_VISIBLE_FALLBACK_COUNT) ->
            HomepageLoadScheduler.PRIORITY_VISIBLE

        else -> HomepageLoadScheduler.PRIORITY_PRELOAD
    }

    /**
     * 下拉刷新加载优先级：命中当前可见集合或排在前 [INITIAL_VISIBLE_FALLBACK_COUNT] 位优先刷新。
     */
    fun resolveRefreshPriority(
        moduleId: String,
        visibleIds: Set<String>,
        index: Int,
    ): Int = if (moduleId in visibleIds || index < INITIAL_VISIBLE_FALLBACK_COUNT) {
        HomepageLoadScheduler.PRIORITY_VISIBLE
    } else {
        HomepageLoadScheduler.PRIORITY_PRELOAD
    }

    /**
     * 构造无限网格展开行的 LazyColumn item key，可被 [extractVisibleModuleIds] 与
     * [parseInfiniteGridRowKey] 双向解析。
     */
    fun infiniteGridRowKey(moduleId: String, rowIndex: Int): String =
        "$moduleId$INFINITE_GRID_ROW_KEY_MARKER$rowIndex"

    /**
     * 解析无限网格展开行 key，返回 `(moduleId, rowIndex)`；非行 key 返回 null。
     */
    fun parseInfiniteGridRowKey(key: Any): Pair<String, Int>? {
        val raw = key as? String ?: return null
        val sep = raw.indexOf(INFINITE_GRID_ROW_KEY_MARKER)
        if (sep <= 0) return null
        val rowIndex = raw.substring(sep + INFINITE_GRID_ROW_KEY_MARKER.length).toIntOrNull()
            ?: return null
        return raw.substring(0, sep) to rowIndex
    }

    /**
     * 从 `LazyListState.layoutInfo.visibleItemsInfo` 的 item key 列表提取有效的模块 `globalId` 集合，
     * 支持普通模块 key 与无限网格展开行 key（`<globalId>#row#<n>`），自动过滤非模块占位/头部 key。
     */
    fun extractVisibleModuleIds(
        visibleKeys: Collection<Any>,
        knownModuleIds: Set<String>? = null,
    ): Set<String> {
        if (visibleKeys.isEmpty()) return emptySet()
        val result = LinkedHashSet<String>(visibleKeys.size)
        for (key in visibleKeys) {
            val raw = key as? String ?: continue
            if (raw.isEmpty()) continue
            val id = parseInfiniteGridRowKey(raw)?.first ?: raw
            if (knownModuleIds == null || id in knownModuleIds) {
                result.add(id)
            }
        }
        return result
    }

    /**
     * 判断无限网格是否到达触底加载阈值：
     * - 必须处于 `hasMore && !isLoadingMore` 且已有书籍；
     * - 最后一个可见行进入最后 [INFINITE_GRID_PREFETCH_ROWS] 行；
     * - 同批书籍数量未被触发过，避免 `modules` 更新重启监听后陷入无手势自动翻页循环。
     */
    fun shouldTriggerInfiniteGridLoadMore(
        lastVisibleRowIndex: Int,
        totalRows: Int,
        totalBooks: Int,
        hasMore: Boolean,
        isLoadingMore: Boolean,
        lastTriggeredBookCount: Int?,
    ): Boolean {
        if (!hasMore || isLoadingMore || totalBooks <= 0 || totalRows <= 0) return false
        if (lastTriggeredBookCount == totalBooks) return false
        return lastVisibleRowIndex >= (totalRows - INFINITE_GRID_PREFETCH_ROWS).coerceAtLeast(0)
    }

    /**
     * 计算网格模块的展示数量与底部「加载更多」按钮行为：
     * 当首批返回超过 [initialMaxItems] 本但无下一页（`hasMore == false`）时，仍展示按钮用于展开本地剩余书籍，
     * 且点击后不发起多余网络请求。
     */
    fun resolveGridDisplay(
        totalBooks: Int,
        isMoreShown: Boolean,
        hasMore: Boolean,
        isLoadingMore: Boolean,
        initialMaxItems: Int = 6,
    ): GridDisplayPlan {
        val hasHiddenLocal = !isMoreShown && totalBooks > initialMaxItems
        val visibleCount = if (hasHiddenLocal) initialMaxItems else totalBooks
        return GridDisplayPlan(
            visibleCount = visibleCount,
            showLoadMoreBar = hasHiddenLocal || hasMore || isLoadingMore,
            hasHiddenLocal = hasHiddenLocal,
            shouldRequestRemote = hasMore,
        )
    }
}
