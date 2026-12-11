package io.legado.app.ui.book.info

import androidx.compose.runtime.Immutable
import io.legado.app.help.book.BookCloudEntryMode
import io.legado.app.help.config.BookInfoComponentItem
import io.legado.app.help.config.BookInfoComponentType

/** 书籍详情页排版模式。 */
enum class BookInfoLayoutMode {
    PORTRAIT_SINGLE_COLUMN,
    LANDSCAPE_TWO_COLUMN,
}

/** 书籍类型分类（用于详情页操作/展示策略判定）。 */
enum class BookInfoBookKind {
    WEB_TEXT,
    LOCAL_TEXT,
    LOCAL_OTHER,
    AUDIO,
    MANGA,
    VIDEO,
    WEB_FILE,
}

/** 菜单与动作可见性矩阵（纯 Kotlin，便于单元测试直接校验）。 */
@Immutable
data class BookInfoActionMatrix(
    val inBookshelf: Boolean,
    val showEditMenu: Boolean,
    val showCustomButton: Boolean,
    val showCloudEntryMode: Boolean = true,
    val showLoginMenu: Boolean,
    val showSourceVariableMenu: Boolean,
    val showBookVariableMenu: Boolean,
    val showAllowUpdateMenu: Boolean,
    val showSplitLongChapterMenu: Boolean,
    val showUploadMenu: Boolean,
    val showAutoTaskMenu: Boolean,
    val showChangeSource: Boolean,
    val canEditSource: Boolean,
)

/** 目录预览/内嵌目录列表行。 */
@Immutable
data class BookInfoCatalogRowUi(
    val index: Int,
    val title: String,
    val isVolume: Boolean = false,
    val isCurrent: Boolean = false,
    val isCached: Boolean = false,
    val isCollapsed: Boolean = false,
    val metaText: String = "",
)

/**
 * 书籍详情页纯状态层（无 Android Context 依赖，便于单元测试直接锁定布局与交互策略）。
 */
@Immutable
data class BookInfoUiState(
    val bookUrl: String = "",
    val sourceUrl: String = "",
    val name: String = "",
    val author: String = "",
    val originName: String = "",
    val latestChapterTitle: String = "",
    val readTimeText: String = "",
    val coverPath: String? = null,
    val intro: String = "",
    val kinds: List<String> = emptyList(),
    val groupText: String = "",
    val tocText: String = "",
    val loading: Boolean = false,
    val isLocal: Boolean = false,
    val isLocalTxt: Boolean = false,
    val isWebFile: Boolean = false,
    val isAudio: Boolean = false,
    val isImage: Boolean = false,
    val isVideo: Boolean = false,
    val chapters: List<BookInfoCatalogRowUi> = emptyList(),
    val totalLogicalChapters: Int = 0,
    val currentChapterIndex: Int = -1,
    val catalogQuery: String = "",
    val collapsedVolumeIndexes: Set<Int> = emptySet(),
    val tocLoadPhase: BookInfoTocPhase = BookInfoTocPhase.NOT_LOADED,
    val aiImageCount: Int = 0,
    val aiImagePaths: List<String> = emptyList(),
    val inBookshelf: Boolean = false,
    val canUpdate: Boolean = true,
    val splitLongChapter: Boolean = true,
    val deleteAlert: Boolean = true,
    val hasCustomButton: Boolean = false,
    val hasSourceLogin: Boolean = false,
    val hasBookSource: Boolean = false,
    val cloudEntryMode: BookCloudEntryMode = BookCloudEntryMode.CACHE_PACKAGE,
    val components: List<BookInfoComponentItem> = emptyList(),
) {
    val visibleComponents: List<BookInfoComponentType>
        get() = BookInfoLayoutPolicy.visibleComponents(components)

    val hasCatalogComponent: Boolean
        get() = BookInfoComponentType.CATALOG in visibleComponents

    val filteredChapters: List<BookInfoCatalogRowUi>
        get() = BookInfoLayoutPolicy.filterCatalogChapters(
            chapters = chapters,
            query = catalogQuery,
            collapsedVolumeIndexes = collapsedVolumeIndexes
        )

    val bookKind: BookInfoBookKind
        get() = BookInfoLayoutPolicy.resolveBookKind(
            isLocal = isLocal,
            isLocalTxt = isLocalTxt,
            isWebFile = isWebFile,
            isAudio = isAudio,
            isImage = isImage,
            isVideo = isVideo
        )

    val actionMatrix: BookInfoActionMatrix
        get() = BookInfoLayoutPolicy.buildActionMatrix(
            inBookshelf = inBookshelf,
            hasBookSource = hasBookSource,
            hasSourceLogin = hasSourceLogin,
            hasCustomButton = hasCustomButton,
            isLocal = isLocal,
            isLocalTxt = isLocalTxt
        )
}

/** 详情页纯布局与策略计算。 */
object BookInfoLayoutPolicy {

    val defaultComponentOrder: List<BookInfoComponentType> = listOf(
        BookInfoComponentType.HEADER,
        BookInfoComponentType.META,
        BookInfoComponentType.DETAIL,
        BookInfoComponentType.CATALOG,
        BookInfoComponentType.AI_IMAGES,
    )

    private val landscapeLeftTypes: Set<BookInfoComponentType> = setOf(
        BookInfoComponentType.HEADER,
        BookInfoComponentType.META,
    )

    fun layoutMode(isLandscape: Boolean): BookInfoLayoutMode {
        return if (isLandscape) {
            BookInfoLayoutMode.LANDSCAPE_TWO_COLUMN
        } else {
            BookInfoLayoutMode.PORTRAIT_SINGLE_COLUMN
        }
    }

    /** 按用户配置严格过滤启用项并保留排序；空列表时回退默认顺序。 */
    fun visibleComponents(items: List<BookInfoComponentItem>): List<BookInfoComponentType> {
        val visible = items
            .asSequence()
            .filter { it.enabled && it.type != BookInfoComponentType.ACTIONS }
            .map { it.type }
            .distinct()
            .toList()
        return visible.ifEmpty { defaultComponentOrder }
    }

    /** 横屏双栏分栏：左栏放 HEADER/META，右栏放 DETAIL/CATALOG/AI_IMAGES，均保留各自相对顺序。 */
    fun splitLandscapeComponents(
        visible: List<BookInfoComponentType>,
    ): Pair<List<BookInfoComponentType>, List<BookInfoComponentType>> {
        val normalized = visible.ifEmpty { defaultComponentOrder }
        val left = normalized.filter { it in landscapeLeftTypes }
        val right = normalized.filterNot { it in landscapeLeftTypes }
        return when {
            left.isNotEmpty() && right.isNotEmpty() -> left to right
            left.isEmpty() -> right.take(1) to right.drop(1)
            else -> left.take(1) to left.drop(1)
        }
    }

    fun resolveBookKind(
        isLocal: Boolean,
        isLocalTxt: Boolean,
        isWebFile: Boolean,
        isAudio: Boolean,
        isImage: Boolean,
        isVideo: Boolean,
    ): BookInfoBookKind = when {
        isWebFile -> BookInfoBookKind.WEB_FILE
        isVideo -> BookInfoBookKind.VIDEO
        isAudio -> BookInfoBookKind.AUDIO
        isImage -> BookInfoBookKind.MANGA
        isLocalTxt -> BookInfoBookKind.LOCAL_TEXT
        isLocal -> BookInfoBookKind.LOCAL_OTHER
        else -> BookInfoBookKind.WEB_TEXT
    }

    fun buildActionMatrix(
        inBookshelf: Boolean,
        hasBookSource: Boolean,
        hasSourceLogin: Boolean,
        hasCustomButton: Boolean,
        isLocal: Boolean,
        isLocalTxt: Boolean,
    ): BookInfoActionMatrix = BookInfoActionMatrix(
        inBookshelf = inBookshelf,
        showEditMenu = inBookshelf,
        showCustomButton = hasCustomButton,
        showCloudEntryMode = true,
        showLoginMenu = hasSourceLogin,
        showSourceVariableMenu = hasBookSource,
        showBookVariableMenu = hasBookSource,
        showAllowUpdateMenu = hasBookSource,
        showSplitLongChapterMenu = isLocalTxt,
        showUploadMenu = isLocal,
        showAutoTaskMenu = inBookshelf && hasBookSource && !isLocal,
        showChangeSource = !isLocal,
        canEditSource = !isLocal && hasBookSource,
    )

    fun filterCatalogChapters(
        chapters: List<BookInfoCatalogRowUi>,
        query: String,
        collapsedVolumeIndexes: Set<Int>,
    ): List<BookInfoCatalogRowUi> {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            return chapters.filter { it.title.contains(trimmed, ignoreCase = true) }
        }
        if (collapsedVolumeIndexes.isEmpty()) return chapters
        val result = ArrayList<BookInfoCatalogRowUi>(chapters.size)
        var hideUntilNextVolume = false
        for (chapter in chapters) {
            if (chapter.isVolume) {
                val collapsed = chapter.index in collapsedVolumeIndexes
                result += chapter.copy(isCollapsed = collapsed)
                hideUntilNextVolume = collapsed
            } else if (!hideUntilNextVolume) {
                result += chapter
            }
        }
        return result
    }

    /** 目录 Tab 预览窗口：围绕当前阅读章节居中截取，避免长篇书永远只停在前 30 章。 */
    fun buildTocPreviewWindow(
        chapters: List<BookInfoCatalogRowUi>,
        currentChapterIndex: Int,
        windowSize: Int = 30,
    ): List<BookInfoCatalogRowUi> {
        if (chapters.size <= windowSize) return chapters
        val currentPos = chapters.indexOfFirst { !it.isVolume && it.index == currentChapterIndex }
        if (currentPos < 0) return chapters.take(windowSize)
        var start = (currentPos - windowSize / 2).coerceAtLeast(0)
        val end = (start + windowSize).coerceAtMost(chapters.size)
        if (end - start < windowSize) {
            start = (end - windowSize).coerceAtLeast(0)
        }
        return chapters.subList(start, end)
    }

    private val htmlIntroPattern = Regex(
        "<(/?(p|br|div|span|a|img|b|strong|i|em|ul|ol|li|h[1-6]|font|table|tr|td|hr|blockquote|button))(\\s|/|>)|&(nbsp|lt|gt|amp|quot);",
        RegexOption.IGNORE_CASE
    )

    /** 判定简介是否包含需要富文本 HTML 渲染的标签/实体（未带显式前缀时也避免露出源码）。 */
    fun shouldRenderAsHtmlIntro(rawIntro: String): Boolean {
        return rawIntro.startsWith("<usehtml>", ignoreCase = true) ||
            htmlIntroPattern.containsMatchIn(rawIntro)
    }

    fun formatOriginDisplay(originName: String, isLocal: Boolean, localLabel: String): String {
        val clean = originName.trim()
        return if (clean.isNotEmpty()) clean else if (isLocal) localLabel else ""
    }

    fun formatLatestDisplay(
        latestChapterTitle: String,
        isWebFile: Boolean,
        downloadingLabel: String,
    ): String {
        return if (isWebFile) downloadingLabel else latestChapterTitle.trim()
    }
}
