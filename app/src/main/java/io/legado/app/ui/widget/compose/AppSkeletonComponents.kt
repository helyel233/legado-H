package io.legado.app.ui.widget.compose

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import io.legado.app.help.config.AppConfig

data class SkeletonPulseSpec(
    val minAlpha: Float,
    val maxAlpha: Float,
    val durationMs: Int,
    val animated: Boolean
)

/**
 * 骨架屏呼吸透明度纯策略：非 E-Ink 轻呼吸 [0.38f, 0.72f] / 1400ms；
 * E-Ink 退化为固定 0.18f 静态线框，零闪烁刷新。
 */
object AppSkeletonPolicy {

    fun resolvePulseSpec(isEInk: Boolean): SkeletonPulseSpec {
        return if (isEInk) {
            SkeletonPulseSpec(
                minAlpha = 0.18f,
                maxAlpha = 0.18f,
                durationMs = 0,
                animated = false
            )
        } else {
            SkeletonPulseSpec(
                minAlpha = 0.38f,
                maxAlpha = 0.72f,
                durationMs = 1400,
                animated = true
            )
        }
    }
}

@Composable
fun rememberSkeletonPulseAlpha(): Float {
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    val spec = AppSkeletonPolicy.resolvePulseSpec(isEInk)
    if (!spec.animated) return spec.minAlpha
    val transition = rememberInfiniteTransition(label = "appSkeletonPulse")
    val alpha by transition.animateFloat(
        initialValue = spec.minAlpha,
        targetValue = spec.maxAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = spec.durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "appSkeletonPulseAlpha"
    )
    return alpha
}

@Composable
fun AppSkeletonBox(
    modifier: Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    pulseAlpha: Float = rememberSkeletonPulseAlpha()
) {
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    val fill = if (isEInk) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = pulseAlpha)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = pulseAlpha)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill, shape)
            .then(
                if (isEInk) {
                    Modifier.border(
                        width = AppStrokeTokens.current(AppStrokeTokens.Hairline),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
    )
}

@Composable
fun AppBookRowSkeletonList(
    count: Int = 4,
    modifier: Modifier = Modifier
) {
    val pulseAlpha = rememberSkeletonPulseAlpha()
    val coverShape = MaterialTheme.shapes.extraSmall
    val barShape = MaterialTheme.shapes.small
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppLayoutTokens.currentPageHorizontal(), vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count.coerceAtLeast(1)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppSkeletonBox(
                    modifier = Modifier
                        .width(56.dp)
                        .aspectRatio(0.75f),
                    shape = coverShape,
                    pulseAlpha = pulseAlpha
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(15.dp),
                        shape = barShape,
                        pulseAlpha = pulseAlpha
                    )
                    AppSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(11.dp),
                        shape = barShape,
                        pulseAlpha = pulseAlpha
                    )
                    AppSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(11.dp),
                        shape = barShape,
                        pulseAlpha = pulseAlpha
                    )
                }
            }
        }
    }
}

@Composable
fun AppBookGridSkeletonRow(
    columns: Int = 3,
    modifier: Modifier = Modifier,
    pulseAlpha: Float = rememberSkeletonPulseAlpha()
) {
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(columns.coerceAtLeast(1)) {
            Column(modifier = Modifier.weight(1f)) {
                AppSkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.75f),
                    shape = shape,
                    pulseAlpha = pulseAlpha
                )
                Spacer(modifier = Modifier.height(6.dp))
                AppSkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(12.dp),
                    shape = shape,
                    pulseAlpha = pulseAlpha
                )
            }
        }
    }
}
