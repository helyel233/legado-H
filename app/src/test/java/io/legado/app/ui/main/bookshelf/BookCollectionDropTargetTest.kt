package io.legado.app.ui.main.bookshelf

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class BookCollectionDropTargetTest {

    private val bounds = mapOf(
        "collection:1" to Rect(left = 0f, top = 0f, right = 100f, bottom = 100f),
        "book:a" to Rect(left = 120f, top = 0f, right = 220f, bottom = 100f)
    )

    @Test
    fun hitsCollectionCardAndBookCard() {
        assertEquals(
            "collection:1",
            findCollectionDropTarget(Offset(50f, 50f), bounds, emptySet())
        )
        assertEquals(
            "book:a",
            findCollectionDropTarget(Offset(150f, 80f), bounds, emptySet())
        )
    }

    @Test
    fun emptyAreaFallsBackToRoot() {
        assertEquals(
            COLLECTION_DROP_ROOT,
            findCollectionDropTarget(Offset(300f, 300f), bounds, emptySet())
        )
    }

    @Test
    fun excludedKeysAreIgnoredSoDraggedItemsDoNotCatchThemselves() {
        assertEquals(
            COLLECTION_DROP_ROOT,
            findCollectionDropTarget(Offset(50f, 50f), bounds, setOf("collection:1"))
        )
        assertEquals(
            "book:a",
            findCollectionDropTarget(Offset(150f, 50f), bounds, setOf("collection:1"))
        )
    }

    @Test
    fun rightAndBottomEdgesAreOutside() {
        assertEquals(
            COLLECTION_DROP_ROOT,
            findCollectionDropTarget(Offset(100f, 50f), bounds, emptySet())
        )
        assertEquals(
            COLLECTION_DROP_ROOT,
            findCollectionDropTarget(Offset(50f, 100f), bounds, emptySet())
        )
    }
}
