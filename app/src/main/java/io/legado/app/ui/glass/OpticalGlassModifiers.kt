package io.legado.app.ui.glass

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class OpticalRimSpec(
    val enabled: Boolean,
    val topLeftAlpha: Float,
    val midAlpha: Float,
    val bottomRightAlpha: Float
)

/**
 * 纯 JVM 光学材质策略：控制液态玻璃 45° 定向高光边与暗黑实底卡片顶部微高光，
 * 在 E-Ink 模式下无条件归零。
 */
object OpticalGlassPolicy {

    fun resolveRimSpec(
        glassActive: Boolean,
        isDark: Boolean,
        isEInk: Boolean
    ): OpticalRimSpec {
        if (isEInk || !glassActive) {
            return OpticalRimSpec(
                enabled = false,
                topLeftAlpha = 0f,
                midAlpha = 0f,
                bottomRightAlpha = 0f
            )
        }
        return if (isDark) {
            OpticalRimSpec(
                enabled = true,
                topLeftAlpha = 0.28f,
                midAlpha = 0.12f,
                bottomRightAlpha = 0.05f
            )
        } else {
            OpticalRimSpec(
                enabled = true,
                topLeftAlpha = 0.62f,
                midAlpha = 0.18f,
                bottomRightAlpha = 0.08f
            )
        }
    }

    fun resolveTonalSheenAlpha(
        isDark: Boolean,
        glassActive: Boolean,
        isEInk: Boolean
    ): Float {
        if (isEInk || glassActive || !isDark) return 0f
        return 0.09f
    }
}

/**
 * 45° 光学玻璃定向高光边：左上高光折射 → 中段通透 → 右下微弱收口。
 */
fun Modifier.opticalGlassRim(
    shape: Shape,
    tintColor: Color,
    spec: OpticalRimSpec,
    strokeWidth: Dp
): Modifier {
    if (!spec.enabled || strokeWidth <= 0.dp) return this
    return drawWithCache {
        val strokePx = strokeWidth.toPx()
        if (strokePx <= 0f || size.width <= strokePx || size.height <= strokePx) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }
        val insetSize = Size(
            width = (size.width - strokePx).coerceAtLeast(0f),
            height = (size.height - strokePx).coerceAtLeast(0f)
        )
        val outline = shape.createOutline(insetSize, layoutDirection, this)
        val brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = spec.topLeftAlpha),
                tintColor.copy(alpha = spec.midAlpha),
                tintColor.copy(alpha = spec.bottomRightAlpha)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
        val stroke = Stroke(width = strokePx)
        onDrawWithContent {
            drawContent()
            inset(strokePx / 2f) {
                drawOutline(outline = outline, brush = brush, style = stroke)
            }
        }
    }
}

/**
 * 暗黑实底卡片顶部 1px 居中微高光，在无重阴影的暗色画布下提供层级光感。
 */
fun Modifier.tonalSurfaceSheen(
    shape: Shape,
    sheenAlpha: Float
): Modifier {
    if (sheenAlpha <= 0f) return this
    return drawWithCache {
        if (size.width <= 0f || size.height <= 0f) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }
        val path = Path().apply {
            addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
        }
        val brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = sheenAlpha),
                Color.Transparent
            ),
            startX = 0f,
            endX = size.width
        )
        onDrawWithContent {
            drawContent()
            clipPath(path) {
                drawLine(
                    brush = brush,
                    start = Offset(0f, 0.5f),
                    end = Offset(size.width, 0.5f),
                    strokeWidth = 1f
                )
            }
        }
    }
}

/**
 * 滚动轨两端柔和渐隐遮罩（E-Ink 或未启用时零开销短路）。
 */
fun Modifier.progressiveEdgeFade(
    orientation: Orientation,
    startFadeDp: Dp = 0.dp,
    endFadeDp: Dp = 16.dp,
    enabled: Boolean = true
): Modifier {
    if (!enabled || (startFadeDp <= 0.dp && endFadeDp <= 0.dp)) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithCache {
            val span = if (orientation == Orientation.Horizontal) size.width else size.height
            val startFrac = if (span > 0f) (startFadeDp.toPx() / span).coerceIn(0f, 0.45f) else 0f
            val endFrac = if (span > 0f) (endFadeDp.toPx() / span).coerceIn(0f, 0.45f) else 0f
            val brush = if (startFrac <= 0f && endFrac <= 0f) {
                null
            } else {
                val stops = arrayOf(
                    0f to if (startFrac > 0f) Color.Transparent else Color.Black,
                    startFrac to Color.Black,
                    (1f - endFrac) to Color.Black,
                    1f to if (endFrac > 0f) Color.Transparent else Color.Black
                )
                if (orientation == Orientation.Horizontal) {
                    Brush.horizontalGradient(colorStops = stops)
                } else {
                    Brush.verticalGradient(colorStops = stops)
                }
            }
            onDrawWithContent {
                drawContent()
                if (brush != null) {
                    drawRect(brush = brush, blendMode = BlendMode.DstIn)
                }
            }
        }
}
