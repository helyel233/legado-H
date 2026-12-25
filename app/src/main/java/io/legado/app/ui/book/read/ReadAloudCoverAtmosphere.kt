package io.legado.app.ui.book.read

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.book.info.compose.loadCoverThemeColor
import io.legado.app.ui.book.info.compose.peekCachedCoverThemeColor
import io.legado.app.ui.main.bookshelf.compose.BookCoverCraftPolicy
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import kotlin.math.abs

/**
 * 听书播放器流体背景三色板（纯 ARGB Int，便于纯 JVM 策略测试）。
 */
data class ReadAloudFluidPalette(
    val fluidAArgb: Int,
    val fluidBArgb: Int,
    val fluidCArgb: Int
)

/**
 * 歌词/原文行按距当前句距离计算的视觉焦距（透明度与缩放）。
 */
data class LyricFocusVisual(
    val alpha: Float,
    val scale: Float
)

/**
 * 听书播放器氛围与焦距纯策略（纯 JVM，零 Android 框架依赖）。
 */
object ReadAloudAtmospherePolicy {

    /**
     * 基于封面主色（经安全钳位）与主题强调色推导三组和谐流光色：
     * - 封面色有效时，以封面主色为 fluidA，色相 +28° / -34° 生成 fluidB / fluidC；
     * - 封面色缺失时，安全回退到主题 accentArgb / primaryArgb 衍生色；
     * - 灰阶中性色保持中性灰，不凭空拉出红色相。
     */
    fun deriveFluidPalette(
        coverArgb: Int?,
        accentArgb: Int,
        primaryArgb: Int,
        isDark: Boolean
    ): ReadAloudFluidPalette {
        val fluidA = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(
            extractedArgb = coverArgb,
            fallbackAccentArgb = accentArgb,
            isDark = isDark
        )
        val hslA = BookCoverCraftPolicy.argbToHsl(fluidA)
        val isNeutralA = hslA[1] < 0.08f
        val fluidB = if (isNeutralA) {
            val lB = (hslA[2] + if (isDark) 0.08f else -0.06f).coerceIn(0.22f, 0.72f)
            BookCoverCraftPolicy.hslToArgb(0f, 0f, lB)
        } else {
            val hB = (hslA[0] + 28f) % 360f
            val sB = (hslA[1] * 0.92f).coerceIn(0.18f, if (isDark) 0.56f else 0.50f)
            val lB = (hslA[2] + if (isDark) 0.04f else -0.04f).coerceIn(0.26f, 0.68f)
            BookCoverCraftPolicy.hslToArgb(hB, sB, lB)
        }
        val fluidC = if (coverArgb != null) {
            if (isNeutralA) {
                val lC = (hslA[2] + if (isDark) -0.06f else 0.06f).coerceIn(0.22f, 0.72f)
                BookCoverCraftPolicy.hslToArgb(0f, 0f, lC)
            } else {
                val hC = ((hslA[0] - 34f) % 360f + 360f) % 360f
                val sC = (hslA[1] * 0.86f).coerceIn(0.18f, if (isDark) 0.54f else 0.48f)
                val lC = (hslA[2] + if (isDark) -0.04f else 0.04f).coerceIn(0.26f, 0.68f)
                BookCoverCraftPolicy.hslToArgb(hC, sC, lC)
            }
        } else {
            val baseC = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(
                extractedArgb = primaryArgb,
                fallbackAccentArgb = accentArgb,
                isDark = isDark
            )
            val hslC = BookCoverCraftPolicy.argbToHsl(baseC)
            if (hslC[1] < 0.08f) {
                val lC = (hslC[2] + if (isDark) -0.06f else 0.06f).coerceIn(0.22f, 0.72f)
                BookCoverCraftPolicy.hslToArgb(0f, 0f, lC)
            } else {
                val hC = ((hslC[0] - 22f) % 360f + 360f) % 360f
                val sC = (hslC[1] * 0.88f).coerceIn(0.18f, if (isDark) 0.54f else 0.48f)
                val lC = hslC[2].coerceIn(0.26f, 0.68f)
                BookCoverCraftPolicy.hslToArgb(hC, sC, lC)
            }
        }
        return ReadAloudFluidPalette(
            fluidAArgb = fluidA,
            fluidBArgb = fluidB,
            fluidCArgb = fluidC
        )
    }

    /**
     * 按距当前播放句的距离返回透明度与缩放焦距：
     * - E-Ink 下关闭缩放并保持非当前句高可读（alpha = 0.72f）；
     * - 常规屏当前句 1.0f / 1.03x，相邻句 0.52f / 0.98x，远句 0.30f / 0.96x。
     */
    fun lyricFocusForDistance(distanceFromCurrent: Int, isEInk: Boolean): LyricFocusVisual {
        val distance = abs(distanceFromCurrent)
        if (isEInk) {
            return if (distance == 0) {
                LyricFocusVisual(alpha = 1f, scale = 1f)
            } else {
                LyricFocusVisual(alpha = 0.72f, scale = 1f)
            }
        }
        return when {
            distance == 0 -> LyricFocusVisual(alpha = 1f, scale = 1.03f)
            distance == 1 -> LyricFocusVisual(alpha = 0.52f, scale = 0.98f)
            else -> LyricFocusVisual(alpha = 0.30f, scale = 0.96f)
        }
    }

    /**
     * 拖动进度跨段时触发刻度触觉；首次初始化（-1）或同段不触发。
     */
    fun shouldTickOnParagraphChange(previousParagraph: Int, nextParagraph: Int): Boolean {
        return previousParagraph >= 0 && nextParagraph >= 0 && previousParagraph != nextParagraph
    }
}

/**
 * 读取听书当前封面主色（命中 LruCache 立即返回，否则后台异步采样；E-Ink 或默认封面开关直接返回 null）。
 */
@Composable
fun rememberReadAloudCoverArgb(coverPath: String?): Int? {
    val tokens = LocalLegadoTokens.current
    val isEInk = tokens?.env?.isEInk ?: AppConfig.isEInkMode
    if (isEInk || AppConfig.useDefaultCover || coverPath.isNullOrBlank()) return null
    val context = LocalContext.current
    var coverArgb by remember(coverPath) {
        mutableStateOf(peekCachedCoverThemeColor(coverPath))
    }
    LaunchedEffect(coverPath) {
        if (coverArgb == null) {
            coverArgb = loadCoverThemeColor(context, coverPath)
        }
    }
    return coverArgb
}
