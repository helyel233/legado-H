package io.legado.app.ui.browser

import android.app.Application
import android.webkit.MimeTypeMap
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class WebFileChooserMimeTest {

    @Before
    fun setUpMimeTypes() {
        Shadows.shadowOf(MimeTypeMap.getSingleton()).apply {
            addExtensionMimeTypeMapping("jpg", "image/jpeg")
            addExtensionMimeTypeMapping("png", "image/png")
        }
    }

    @Test
    fun `falls back to wildcard when acceptTypes is null empty or unknown`() {
        assertArrayEquals(arrayOf("*/*"), resolveFileChooserMimeTypes(null))
        assertArrayEquals(arrayOf("*/*"), resolveFileChooserMimeTypes(emptyArray()))
        assertArrayEquals(arrayOf("*/*"), resolveFileChooserMimeTypes(arrayOf("", "   ", ".unknownextxyz")))
    }

    @Test
    fun `preserves explicit mime types and short-circuits wildcard`() {
        assertArrayEquals(
            arrayOf("image/*", "text/plain"),
            resolveFileChooserMimeTypes(arrayOf("IMAGE/*", " text/plain "))
        )
        assertArrayEquals(
            arrayOf("*/*"),
            resolveFileChooserMimeTypes(arrayOf("text/plain", "*/*"))
        )
    }

    @Test
    fun `converts file extensions to mime types`() {
        val resolved = resolveFileChooserMimeTypes(arrayOf(".jpg", ".png"))
        assertTrue(resolved.contains("image/jpeg"))
    }
}
