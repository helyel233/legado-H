package io.legado.app.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 主题壁纸「先缩小再模糊」时，半径要按实际解码宽度等比例缩；
 * 图片没被缩小（inSampleSize 仍是 1）时不能被减半，否则小壁纸模糊变弱。
 */
class BlurRadiusScaleTest {

    @Test
    fun radiusFollowsDecodedWidth() {
        // 1080 宽屏幕按一半解码并模糊：半径同步减半，视觉等效
        assertEquals(10, scaledBlurRadius(20, 540, 1080))
        // 原图 720 宽、目标 1080：没被 inSampleSize 缩小，按实际比例 2/3
        assertEquals(13, scaledBlurRadius(20, 720, 1080))
        // 原图不小于目标：保持原半径
        assertEquals(20, scaledBlurRadius(20, 1080, 1080))
        // 解码图比目标大一倍（inSampleSize 没敢再往下取）：半径要翻倍，缩放后视觉才等效
        assertEquals(40, scaledBlurRadius(20, 2160, 1080))
    }

    @Test
    fun radiusNeverDropsBelowOne() {
        assertEquals(1, scaledBlurRadius(1, 540, 1080))
        assertEquals(1, scaledBlurRadius(2, 100, 4000))
    }

    @Test
    fun zeroRadiusStaysZero() {
        assertEquals(0, scaledBlurRadius(0, 540, 1080))
    }
}
