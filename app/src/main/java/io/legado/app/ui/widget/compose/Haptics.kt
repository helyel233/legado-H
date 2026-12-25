package io.legado.app.ui.widget.compose

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.UiAestheticPrefs

enum class AppHapticType {
    Tick,
    Tap,
    Confirm,
    Threshold
}

/**
 * 4 档语义触觉纯 JVM 策略：按 API 分层映射系统常量，E-Ink 下无条件静默。
 */
object AppHapticPolicy {

    fun resolveConstant(type: AppHapticType, sdkInt: Int): Int {
        return when (type) {
            AppHapticType.Tick -> HapticFeedbackConstants.CLOCK_TICK
            AppHapticType.Tap -> HapticFeedbackConstants.KEYBOARD_TAP
            AppHapticType.Confirm -> {
                if (sdkInt >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
            }
            AppHapticType.Threshold -> HapticFeedbackConstants.LONG_PRESS
        }
    }

    fun shouldTrigger(isEInk: Boolean, enabledByPref: Boolean): Boolean {
        return !isEInk && enabledByPref
    }
}

/**
 * 统一触觉反馈入口：在组件层（卡片/按钮/弹窗）统一注入，
 * 页面无需各自处理。
 */
@Composable
fun rememberHapticView(): View = LocalView.current

fun View.performSemanticHaptic(type: AppHapticType, enabled: Boolean = true) {
    if (!enabled) return
    performHapticFeedback(AppHapticPolicy.resolveConstant(type, Build.VERSION.SDK_INT))
}

@Composable
fun rememberSemanticHaptic(): (AppHapticType) -> Unit {
    val view = LocalView.current
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    return remember(view, isEInk) {
        { type ->
            if (AppHapticPolicy.shouldTrigger(isEInk = isEInk, enabledByPref = UiAestheticPrefs.tactileHaptics)) {
                view.performSemanticHaptic(type)
            }
        }
    }
}

fun View.performLongPressHaptic() {
    performSemanticHaptic(
        AppHapticType.Threshold,
        enabled = AppHapticPolicy.shouldTrigger(AppConfig.isEInkMode, UiAestheticPrefs.tactileHaptics)
    )
}

fun View.performClickHaptic() {
    performSemanticHaptic(
        AppHapticType.Tap,
        enabled = AppHapticPolicy.shouldTrigger(AppConfig.isEInkMode, UiAestheticPrefs.tactileHaptics)
    )
}
