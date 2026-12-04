package io.legado.app.ui.login

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceLoginFlexLayoutTest {

    @Test
    fun twoHalfPercentButtonsStayOnOneRowWithGap() {
        val items = listOf(
            FlexItemSpec(0, 300, 0.5f, 1f, 1f, false, false),
            FlexItemSpec(1, 300, 0.5f, 1f, 1f, false, false)
        )
        val lines = layoutFlexLines(items, containerWidth = 1000, hGap = 16)
        assertEquals(1, lines.size)
        assertEquals(listOf(492, 492), lines[0].map { it.width })
    }

    @Test
    fun mixedAutoAndGrowStayOnSameRow() {
        val items = listOf(
            FlexItemSpec(0, 200, -1f, 0f, 1f, false, false),
            FlexItemSpec(1, 200, -1f, 1f, 1f, false, false)
        )
        val lines = layoutFlexLines(items, containerWidth = 1000, hGap = 20)
        assertEquals(1, lines.size)
        assertEquals(listOf(200, 780), lines[0].map { it.width })
    }

    @Test
    fun wrapBeforeAndFullWidthInputBreakLinesProperly() {
        val items = listOf(
            FlexItemSpec(0, 1000, -1f, 0f, 1f, false, true),
            FlexItemSpec(1, 240, 0.3f, 0f, 1f, false, false),
            FlexItemSpec(2, 240, 0.3f, 0f, 1f, true, false)
        )
        val lines = layoutFlexLines(items, containerWidth = 1000, hGap = 10)
        assertEquals(3, lines.size)
        assertEquals(listOf(1000), lines[0].map { it.width })
        assertEquals(listOf(300), lines[1].map { it.width })
        assertEquals(listOf(300), lines[2].map { it.width })
    }

    @Test
    fun zeroShrinkPercentButtonsStillFitWithinContainer() {
        val items = listOf(
            FlexItemSpec(0, 300, 0.5f, 0f, 0f, false, false),
            FlexItemSpec(1, 300, 0.5f, 0f, 0f, false, false)
        )
        val lines = layoutFlexLines(items, containerWidth = 1000, hGap = 16)
        assertEquals(1, lines.size)
        assertEquals(listOf(492, 492), lines[0].map { it.width })
    }
}
