package io.legado.app.help.config

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ReadBookConfigBgFallbackTest {

    @Test
    fun jpgFileNameFallsBackToWebp() {
        assertEquals(
            listOf("bg${File.separator}羊皮纸2.jpg", "bg${File.separator}羊皮纸2.webp"),
            resolveAssetBgCandidates("羊皮纸2.jpg")
        )
    }

    @Test
    fun uppercaseJpgAndJpegFallBackToWebp() {
        assertEquals(
            listOf("bg${File.separator}paper.JPG", "bg${File.separator}paper.webp"),
            resolveAssetBgCandidates("paper.JPG")
        )
        assertEquals(
            listOf("bg${File.separator}paper.jpeg", "bg${File.separator}paper.webp"),
            resolveAssetBgCandidates("paper.jpeg")
        )
    }

    @Test
    fun webpAndNonJpgDoNotDuplicateCandidates() {
        assertEquals(
            listOf("bg${File.separator}羊皮纸2.webp"),
            resolveAssetBgCandidates("羊皮纸2.webp")
        )
        assertEquals(
            listOf("bg${File.separator}custom_bg"),
            resolveAssetBgCandidates("custom_bg")
        )
    }

    @Test
    fun blankFileNameReturnsEmptyList() {
        assertEquals(emptyList<String>(), resolveAssetBgCandidates("   "))
    }
}
