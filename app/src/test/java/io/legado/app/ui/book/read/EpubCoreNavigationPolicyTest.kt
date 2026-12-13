package io.legado.app.ui.book.read

import io.legado.app.ui.book.read.epub.EpubPerformanceMode
import org.junit.Assert.assertEquals
import org.junit.Test

class EpubCoreNavigationPolicyTest {

    @Test
    fun `schedule mode fromKey maps all known keys and falls back to Smart`() {
        assertEquals(EpubCoreScheduleMode.Smart, EpubCoreScheduleMode.fromKey(EpubPerformanceMode.Smart.key))
        assertEquals(EpubCoreScheduleMode.PowerSave, EpubCoreScheduleMode.fromKey(EpubPerformanceMode.PowerSave.key))
        assertEquals(EpubCoreScheduleMode.Balanced, EpubCoreScheduleMode.fromKey(EpubPerformanceMode.Balanced.key))
        assertEquals(EpubCoreScheduleMode.Smooth, EpubCoreScheduleMode.fromKey(EpubPerformanceMode.Smooth.key))
        assertEquals(EpubCoreScheduleMode.Extreme, EpubCoreScheduleMode.fromKey(EpubPerformanceMode.Extreme.key))
        assertEquals(EpubCoreScheduleMode.Smart, EpubCoreScheduleMode.fromKey(null))
        assertEquals(EpubCoreScheduleMode.Smart, EpubCoreScheduleMode.fromKey("unknown_mode"))
    }

    @Test
    fun `classifyDirectReady returns PAGE_TURN_CONTINUATION when idle on committed chapter`() {
        val action = EpubCoreNavigationPolicy.classifyDirectReady(
            isEpubCoreMode = true,
            callbackSeq = 0L,
            requestSeq = 7L,
            isLoading = false,
            actualChapter = 3,
            expectedChapter = null,
            committedChapter = 3
        )
        assertEquals(EpubCoreNavigationPolicy.DirectReadyAction.PAGE_TURN_CONTINUATION, action)
    }

    @Test
    fun `classifyDirectReady returns COMMIT when seq and expected chapter match`() {
        val action = EpubCoreNavigationPolicy.classifyDirectReady(
            isEpubCoreMode = true,
            callbackSeq = 9L,
            requestSeq = 9L,
            isLoading = true,
            actualChapter = 4,
            expectedChapter = 4,
            committedChapter = 3
        )
        assertEquals(EpubCoreNavigationPolicy.DirectReadyAction.COMMIT, action)
    }

    @Test
    fun `classifyDirectReady returns IGNORE on stale seq mismatched chapter or non-epub mode`() {
        assertEquals(
            EpubCoreNavigationPolicy.DirectReadyAction.IGNORE,
            EpubCoreNavigationPolicy.classifyDirectReady(
                isEpubCoreMode = true,
                callbackSeq = 8L,
                requestSeq = 9L,
                isLoading = true,
                actualChapter = 4,
                expectedChapter = 4,
                committedChapter = 3
            )
        )
        assertEquals(
            EpubCoreNavigationPolicy.DirectReadyAction.IGNORE,
            EpubCoreNavigationPolicy.classifyDirectReady(
                isEpubCoreMode = true,
                callbackSeq = 9L,
                requestSeq = 9L,
                isLoading = true,
                actualChapter = 5,
                expectedChapter = 4,
                committedChapter = 3
            )
        )
        assertEquals(
            EpubCoreNavigationPolicy.DirectReadyAction.IGNORE,
            EpubCoreNavigationPolicy.classifyDirectReady(
                isEpubCoreMode = false,
                callbackSeq = 9L,
                requestSeq = 9L,
                isLoading = false,
                actualChapter = 4,
                expectedChapter = 4,
                committedChapter = 4
            )
        )
    }
}
