package io.legado.app.ui.main.bookshelf.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 书籍封面质感策略（纯 JVM 算法，无 Android 框架依赖）。
 */
object BookCoverCraftPolicy {

    /**
     * 计算阅读进度比例 [0f, 1f]。总章节 <= 0 时返回 null（不渲染微进度条）。
     */
    fun computeReadProgressFraction(durChapterIndex: Int, totalChapterNum: Int): Float? {
        if (totalChapterNum <= 0) return null
        val normalized = (durChapterIndex + 1).coerceIn(0, totalChapterNum).toFloat() / totalChapterNum.toFloat()
        return normalized.coerceIn(0f, 1f)
    }

    /**
     * 清洗从封面提取的环境光晕色：
     * - 空值、近纯白、近纯黑或极低饱和度灰阶回退到主题强调色；
     * - 钳制饱和度与明度，避免高饱和荧光色或对比度过低导致文字发脏。
     */
    fun sanitizeAmbientGlowArgb(
        extractedArgb: Int?,
        fallbackAccentArgb: Int,
        isDark: Boolean
    ): Int {
        val raw = extractedArgb ?: return clampHsl(fallbackAccentArgb, isDark)
        val hsl = argbToHsl(raw)
        val s = hsl[1]
        val l = hsl[2]
        // 近纯白、近纯黑或近无彩色（灰阶）直接回退到主题强调色
        if (l <= 0.08f || l >= 0.92f || s < 0.08f) {
            return clampHsl(fallbackAccentArgb, isDark)
        }
        return clampHsl(raw, isDark)
    }

    private fun clampHsl(argb: Int, isDark: Boolean): Int {
        val hsl = argbToHsl(argb)
        // 无彩色/灰阶输入（如黑白极简主题强调色）保留中性灰，避免被拉出 0° 红色相
        val clampedS = if (hsl[1] < 0.08f) {
            0f
        } else {
            hsl[1].coerceIn(0.18f, if (isDark) 0.56f else 0.52f)
        }
        val clampedL = if (isDark) {
            hsl[2].coerceIn(0.28f, 0.52f)
        } else {
            hsl[2].coerceIn(0.42f, 0.68f)
        }
        return hslToArgb(hsl[0], clampedS, clampedL)
    }

    internal fun argbToHsl(argb: Int): FloatArray {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f))
        }
        val h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    internal fun hslToArgb(h: Float, s: Float, l: Float): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return -0x1000000 or (r shl 16) or (g shl 8) or b
    }
}

/**
 * 零解码实体书脊质感叠层：
 * - 左侧 6% 宽度纵向装订折痕高光/暗影渐变；
 * - 1px 极细内高光描边；
 * - E-Ink 或禁用状态直接短路返回原 Modifier。
 */
fun Modifier.bookSpineRealismOverlay(
    enabled: Boolean,
    cornerRadius: Dp
): Modifier {
    if (!enabled) return this
    return this.drawWithCache {
        val spineWidth = (size.width * 0.06f).coerceAtLeast(3f)
        val radiusPx = cornerRadius.toPx()
        val clipPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(Offset.Zero, size),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            )
        }
        val spineBrush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.0f to Color.Black.copy(alpha = 0.14f),
                0.45f to Color.White.copy(alpha = 0.22f),
                1.0f to Color.Transparent
            ),
            startX = 0f,
            endX = spineWidth
        )
        val spineSize = Size(spineWidth, size.height)
        val inset = 0.5f
        val strokeTopLeft = Offset(inset, inset)
        val strokeSize = Size(
            width = (size.width - inset * 2f).coerceAtLeast(0f),
            height = (size.height - inset * 2f).coerceAtLeast(0f)
        )
        val innerRadius = (radiusPx - inset).coerceAtLeast(0f)
        val strokeCorner = CornerRadius(innerRadius, innerRadius)
        val borderColor = Color.White.copy(alpha = 0.16f)
        val borderStroke = Stroke(width = 1f)
        onDrawWithContent {
            drawContent()
            clipPath(clipPath) {
                drawRect(
                    brush = spineBrush,
                    topLeft = Offset.Zero,
                    size = spineSize
                )
            }
            drawRoundRect(
                color = borderColor,
                topLeft = strokeTopLeft,
                size = strokeSize,
                cornerRadius = strokeCorner,
                style = borderStroke
            )
        }
    }
}

/**
 * 封面底边 2dp 极细阅读进度微条。
 */
@Composable
fun BookCoverProgressMicroBar(
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.24f))
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(accentColor)
            )
        }
    }
}
