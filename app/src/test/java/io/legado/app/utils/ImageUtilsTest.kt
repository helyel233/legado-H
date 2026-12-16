package io.legado.app.utils

import android.app.Application
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ContentRule
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

/**
 * ImageUtils 的图片头识别、data URL 跳过解密及解密失败回退。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ImageUtilsTest {

    @Before
    fun setUp() {
        // 解密失败路径会走 AppLog.putDebug 读 AppConfig，需要初始化 appCtx
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    private val throwingSource = BookSource(
        bookSourceUrl = "https://example.com",
        bookSourceName = "test",
        ruleContent = ContentRule(imageDecode = "throw new Error('不应执行解密规则')"),
    )

    private val corruptingSource = BookSource(
        bookSourceUrl = "https://example.com",
        bookSourceName = "corrupt",
        ruleContent = ContentRule(imageDecode = "java.lang.String('not-an-image').getBytes()"),
    )

    private val pngBytes = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    )
    private val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    private val webpBytes = "RIFF\u0010\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.US_ASCII)
    private val gifBytes = "GIF89a".toByteArray(Charsets.US_ASCII)
    private val svgBytes = "<?xml version=\"1.0\"?><svg xmlns=\"http://www.w3.org/2000/svg\"/>"
        .toByteArray(Charsets.UTF_8)
    private val xmlErrorBytes = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Error><Code>AccessDenied</Code></Error>"
        .toByteArray(Charsets.UTF_8)
    private val encryptedBytes = byteArrayOf(0x60, 0x79, 0x74, 0x76, 0x3D, 0xB8.toByte(), 0x71, 0x33)

    @Test
    fun `识别常见图片格式的文件头`() {
        assertTrue(ImageUtils.isImageBytes(pngBytes))
        assertTrue(ImageUtils.isImageBytes(jpegBytes))
        assertTrue(ImageUtils.isImageBytes(webpBytes))
        assertTrue(ImageUtils.isImageBytes(gifBytes))
        assertTrue(ImageUtils.isImageBytes(svgBytes))
    }

    @Test
    fun `异或后的图片头和非SVG的XML报错不算图片`() {
        assertFalse(ImageUtils.isImageBytes(encryptedBytes))
        assertFalse(ImageUtils.isImageBytes(byteArrayOf(1, 2, 3, 4)))
        assertFalse(ImageUtils.isImageBytes(xmlErrorBytes))
    }

    @Test
    fun `data URL 已是成品图片时不执行解密`() {
        assertSame(pngBytes, ImageUtils.decode("data:image/png;base64,AAAA", pngBytes, false, throwingSource))
    }

    @Test
    fun `大写 DATA 前缀同样跳过解密`() {
        assertSame(jpegBytes, ImageUtils.decode("DATA:image/jpeg;base64,AAAA", jpegBytes, false, throwingSource))
    }

    @Test
    fun `data URL 流已是成品图片时不执行解密`() {
        val decoded = ImageUtils.decode("data:image/webp;base64,AAAA", webpBytes.inputStream(), false, throwingSource)
        assertArrayEquals(webpBytes, decoded?.readBytes())
    }

    @Test
    fun `非 data URL 解密异常或产物非图片时仅对原始图片回退`() {
        assertSame(pngBytes, ImageUtils.decode("https://img.test/a.png", pngBytes, false, throwingSource))
        assertSame(pngBytes, ImageUtils.decode("https://img.test/a.png", pngBytes, false, corruptingSource))
        assertNull(ImageUtils.decode("https://img.test/err.png", xmlErrorBytes, false, throwingSource))
        assertNull(ImageUtils.decode("https://img.test/err.png", encryptedBytes, false, throwingSource))
    }
}
