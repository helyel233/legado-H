package io.legado.app.ui.book.read

import io.legado.app.R
import io.legado.app.ui.book.read.epub.EpubPerformanceMode

internal data class EpubCoreNavigationRequest(
    val chapterIndex: Int,
    val resetPageOffset: Boolean,
    val boundaryTransition: Boolean = false,
    val targetFragmentId: String? = null
)

internal enum class EpubCoreNavigationMode {
    Sequential,
    ExplicitReplace
}

internal enum class EpubCoreScheduleMode(
    val key: String,
    val titleRes: Int
) {
    Smart(EpubPerformanceMode.Smart.key, R.string.epub_core_schedule_mode_smart),
    PowerSave(EpubPerformanceMode.PowerSave.key, R.string.epub_core_schedule_mode_power_save),
    Balanced(EpubPerformanceMode.Balanced.key, R.string.epub_core_schedule_mode_balanced),
    Smooth(EpubPerformanceMode.Smooth.key, R.string.epub_core_schedule_mode_smooth),
    Extreme(EpubPerformanceMode.Extreme.key, R.string.epub_core_schedule_mode_extreme);

    companion object {
        fun fromKey(key: String?): EpubCoreScheduleMode {
            val normalized = EpubPerformanceMode.fromKey(key).key
            return values().firstOrNull { it.key == normalized } ?: Smart
        }
    }
}

internal object EpubCoreNavigationPolicy {
    enum class DirectReadyAction {
        PAGE_TURN_CONTINUATION,
        COMMIT,
        IGNORE
    }

    fun classifyDirectReady(
        isEpubCoreMode: Boolean,
        callbackSeq: Long,
        requestSeq: Long,
        isLoading: Boolean,
        actualChapter: Int,
        expectedChapter: Int?,
        committedChapter: Int?
    ): DirectReadyAction {
        return if (
            isEpubCoreMode &&
            callbackSeq == 0L &&
            !isLoading &&
            actualChapter == committedChapter
        ) {
            DirectReadyAction.PAGE_TURN_CONTINUATION
        } else if (
            !isEpubCoreMode ||
            callbackSeq == 0L ||
            callbackSeq != requestSeq ||
            actualChapter != expectedChapter
        ) {
            DirectReadyAction.IGNORE
        } else {
            DirectReadyAction.COMMIT
        }
    }
}
