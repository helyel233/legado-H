package io.legado.app.ui.widget.compose

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.UiAestheticPolicy
import io.legado.app.help.config.UiAestheticUserPrefs

enum class AppSpringTier {
    Snappy,
    Expressive,
    Gentle
}

data class SpringParams(
    val dampingRatio: Float,
    val stiffness: Float
)

/**
 * 全域弹簧物理 Token：对齐 M3 Expressive 物理阻尼曲线，
 * 在 E-Ink 或系统减弱动画下自动退化为 snap()。
 */
object AppSpringTokens {

    fun resolveParams(tier: AppSpringTier, disabled: Boolean): SpringParams? {
        if (disabled) return null
        return when (tier) {
            AppSpringTier.Snappy -> SpringParams(dampingRatio = 0.85f, stiffness = 900f)
            AppSpringTier.Expressive -> SpringParams(dampingRatio = 0.68f, stiffness = 520f)
            AppSpringTier.Gentle -> SpringParams(dampingRatio = 0.90f, stiffness = 320f)
        }
    }

    fun <T> spec(tier: AppSpringTier, disabled: Boolean = false): FiniteAnimationSpec<T> {
        val params = resolveParams(tier, disabled) ?: return snap()
        return spring(dampingRatio = params.dampingRatio, stiffness = params.stiffness)
    }

    @Composable
    fun <T> current(tier: AppSpringTier, disabled: Boolean = false): FiniteAnimationSpec<T> {
        val motionOff = disabled || isTactileMotionDisabled()
        return remember(tier, motionOff) { spec(tier, disabled = motionOff) }
    }
}

@Composable
internal fun isTactileMotionDisabled(): Boolean {
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current ?: remember(context) { isSystemReducedMotion(context) }
    return !UiAestheticPolicy.resolveEffective(
        prefs = UiAestheticUserPrefs(),
        isEInk = isEInk,
        reducedMotion = reducedMotion
    ).tactileMotion
}

internal fun isSystemReducedMotion(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)
}

/**
 * 触感按压微形变：按下轻缩、松手以 Snappy 弹簧回弹；E-Ink 或减弱动画下直接短路。
 */
fun Modifier.tactilePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this
    return composed {
        if (isTactileMotionDisabled()) return@composed this
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) pressedScale else 1f,
            animationSpec = AppSpringTokens.current(AppSpringTier.Snappy),
            label = "tactilePressScale"
        )
        graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    }
}
