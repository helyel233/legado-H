package io.legado.app.ui.book.info

import io.legado.app.help.config.BookInfoComponentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookInfoEditorialPolicyTest {

    @Test
    fun shouldUseBorderlessCollapsingHero_requiresPortraitAndHeaderFirst() {
        assertTrue(
            BookInfoEditorialPolicy.shouldUseBorderlessCollapsingHero(
                isLandscape = false,
                visibleOrderedTypes = listOf(
                    BookInfoComponentType.HEADER,
                    BookInfoComponentType.META,
                    BookInfoComponentType.DETAIL
                )
            )
        )
        assertFalse(
            BookInfoEditorialPolicy.shouldUseBorderlessCollapsingHero(
                isLandscape = true,
                visibleOrderedTypes = listOf(
                    BookInfoComponentType.HEADER,
                    BookInfoComponentType.META
                )
            )
        )
        assertFalse(
            BookInfoEditorialPolicy.shouldUseBorderlessCollapsingHero(
                isLandscape = false,
                visibleOrderedTypes = listOf(
                    BookInfoComponentType.META,
                    BookInfoComponentType.HEADER
                )
            )
        )
        assertFalse(
            BookInfoEditorialPolicy.shouldUseBorderlessCollapsingHero(
                isLandscape = false,
                visibleOrderedTypes = emptyList()
            )
        )
    }

    @Test
    fun computeTopBarCollapseFraction_clampsAndRespectsEnabledFlag() {
        assertEquals(
            1f,
            BookInfoEditorialPolicy.computeTopBarCollapseFraction(
                scrollValuePx = 0,
                collapseDistancePx = 200f,
                enabled = false
            ),
            0.0001f
        )
        assertEquals(
            0f,
            BookInfoEditorialPolicy.computeTopBarCollapseFraction(
                scrollValuePx = 0,
                collapseDistancePx = 200f,
                enabled = true
            ),
            0.0001f
        )
        assertEquals(
            0.5f,
            BookInfoEditorialPolicy.computeTopBarCollapseFraction(
                scrollValuePx = 100,
                collapseDistancePx = 200f,
                enabled = true
            ),
            0.0001f
        )
        assertEquals(
            1f,
            BookInfoEditorialPolicy.computeTopBarCollapseFraction(
                scrollValuePx = 400,
                collapseDistancePx = 200f,
                enabled = true
            ),
            0.0001f
        )
        assertEquals(
            0f,
            BookInfoEditorialPolicy.computeTopBarCollapseFraction(
                scrollValuePx = -20,
                collapseDistancePx = 200f,
                enabled = true
            ),
            0.0001f
        )
    }

    @Test
    fun buildEditorialMetaSegments_filtersBlankAndCapsAtFour() {
        assertEquals(
            listOf("120万字", "连载中", "已读 2小时", "起点"),
            BookInfoEditorialPolicy.buildEditorialMetaSegments(
                wordCount = " 120万字 ",
                status = "连载中",
                readTime = "已读 2小时",
                originName = "起点"
            )
        )
        assertEquals(
            listOf("已完结", "本地"),
            BookInfoEditorialPolicy.buildEditorialMetaSegments(
                wordCount = null,
                status = "已完结",
                readTime = "   ",
                originName = "本地"
            )
        )
    }
}
