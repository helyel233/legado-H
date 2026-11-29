package io.legado.app.web.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.io.IOException

/**
 * 静态资源服务的两个纯函数：路径归一化与 MIME 推断。
 * 它们不碰 appCtx，可以直接跑 JVM 单测。
 */
class AssetsWebTest {

    private fun expected(root: String, path: String): String =
        "$root/$path".replace("/+".toRegex(), File.separator)

    @Test
    fun normalizeAssetPath_acceptsNormalPaths() {
        assertEquals(expected("web", "css/main.css"), AssetsWeb.normalizeAssetPath("web", "/css/main.css"))
        assertEquals(expected("web", "css/main.css"), AssetsWeb.normalizeAssetPath("web", "css/main.css"))
        assertEquals(expected("web", "a/b/c.js"), AssetsWeb.normalizeAssetPath("web", "a//b//c.js"))
    }

    @Test
    fun normalizeAssetPath_rejectsTraversal() {
        assertThrows(IOException::class.java) {
            AssetsWeb.normalizeAssetPath("web", "../legado.db")
        }
        assertThrows(IOException::class.java) {
            AssetsWeb.normalizeAssetPath("web", "css/../../x")
        }
    }

    @Test
    fun getMimeType_byExtension() {
        assertEquals("text/css", AssetsWeb.getMimeType("web/css/a.css"))
        assertEquals("text/javascript", AssetsWeb.getMimeType("/web/a.JS"))
        assertEquals("text/html", AssetsWeb.getMimeType("web/index.html"))
        assertEquals("image/x-icon", AssetsWeb.getMimeType("favicon.ico"))
    }

    @Test
    fun getMimeType_withoutExtensionIsOctetStream() {
        assertEquals("application/octet-stream", AssetsWeb.getMimeType("web/LICENSE"))
        // 点出现在目录名里、文件名没有扩展名时也一样
        assertEquals("application/octet-stream", AssetsWeb.getMimeType("web/v1.2/README"))
    }
}
