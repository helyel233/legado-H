package io.legado.app.ui.main.bookshelf.compose

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

@Immutable
data class BookshelfHeroUi(
    val item: BookshelfBookItemUi,
    val progressFraction: Float,
    val progressPercentText: String,
    val remainingChapters: Int
)

/**
 * 书架在读焦点卡选书与显示策略（纯 JVM，无 Android 依赖）。
 */
object BookshelfHeroPolicy {

    fun shouldDisplayOnGroup(
        isAllOrRootGroup: Boolean,
        enabledByPref: Boolean
    ): Boolean = isAllOrRootGroup && enabledByPref

    /**
     * 选出最近阅读时间（durChapterTime）最大的书籍；不修改原列表，
     * 网格/列表仍完整保留该书。
     */
    fun pickHeroBook(
        items: List<BookshelfItemUi>,
        isAllOrRootGroup: Boolean,
        enabledByPref: Boolean
    ): BookshelfHeroUi? {
        if (!shouldDisplayOnGroup(isAllOrRootGroup, enabledByPref)) return null
        val bookItems = items.filterIsInstance<BookshelfBookItemUi>()
        if (bookItems.isEmpty()) return null
        val hero = bookItems.maxBy { it.display.durChapterTime }
        val progress = BookCoverCraftPolicy.computeReadProgressFraction(
            durChapterIndex = hero.display.durChapterIndex,
            totalChapterNum = hero.display.totalChapterNum
        ) ?: 0f
        val remaining = (hero.display.totalChapterNum - hero.display.durChapterIndex - 1)
            .coerceAtLeast(0)
        return BookshelfHeroUi(
            item = hero,
            progressFraction = progress,
            progressPercentText = "${(progress * 100f).roundToInt()}%",
            remainingChapters = remaining
        )
    }
}
