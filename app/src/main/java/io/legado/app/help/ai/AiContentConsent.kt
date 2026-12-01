package io.legado.app.help.ai

import android.content.Context
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.ComposeConfirmDialog
import io.legado.app.ui.widget.compose.findAppCompatActivity
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import splitties.init.appCtx

/**
 * 书籍正文外发授权闸门。
 *
 * 阅读页问 AI、AI 章节总结、AI 多角色朗读等能力会把章节正文发送给用户配置的第三方
 * AI 服务商处理，正文会离开本机。首次使用时弹窗告知并请求授权；授权决策为
 * ask（每次询问，默认）/ allow（始终允许）/ deny（始终禁止），可在「AI 设置 - 正文隐私授权」修改。
 */
object AiContentConsent {

    fun isAllowed(): Boolean {
        return AppConfig.aiExternalContentConsent == AppConfig.AI_CONTENT_CONSENT_ALLOW
    }

    fun isDenied(): Boolean {
        return AppConfig.aiExternalContentConsent == AppConfig.AI_CONTENT_CONSENT_DENY
    }

    /**
     * 带授权执行 [onAllowed]：
     * - 始终允许（或本次已允许）→ 直接执行
     * - 始终禁止 → toast 提示并回调 [onDenied]
     * - 每次询问 → 弹窗，用户选择后执行
     * 无法定位 Activity（非 UI 场景）时按禁止处理。
     */
    fun withConsent(
        context: Context,
        feature: String,
        onDenied: (() -> Unit)? = null,
        onAllowed: () -> Unit
    ) {
        when {
            isAllowed() -> onAllowed()
            isDenied() -> {
                context.toastOnUi(appCtx.getString(R.string.ai_state_sending_book_content_disabled_ai, feature))
                onDenied?.invoke()
            }
            else -> {
                val activity = context.findAppCompatActivity()
                if (activity == null || activity.isFinishing || activity.isDestroyed || activity.supportFragmentManager.isStateSaved) {
                    context.toastOnUi(appCtx.getString(R.string.ai_state_needs_send_book_content_allow, feature))
                    onDenied?.invoke()
                    return
                }
                activity.showComposeConfirmDialog(
                    title = activity.getString(R.string.ai_content_consent_title),
                    message = activity.getString(R.string.ai_content_consent_message, feature),
                    positiveText = activity.getString(R.string.ai_content_consent_allow_once),
                    negativeText = activity.getString(R.string.ai_content_consent_deny_once),
                    neutralText = activity.getString(R.string.ai_content_consent_allow_always),
                    onPositive = onAllowed,
                    onNeutral = {
                        AppConfig.aiExternalContentConsent = AppConfig.AI_CONTENT_CONSENT_ALLOW
                        onAllowed()
                    },
                    onNegative = {
                        context.toastOnUi(appCtx.getString(R.string.ai_state_cancelled_you_can_change_permission))
                        onDenied?.invoke()
                    }
                )
            }
        }
    }

    /**
     * 挂起式授权，用于协程内已排除缓存命中等场景后再请求授权。
     * 返回 true 表示用户同意发送正文。弹窗在主线程展示。
     */
    suspend fun awaitConsent(context: Context, feature: String): Boolean {
        if (isAllowed()) return true
        if (isDenied()) {
            context.toastOnUi(appCtx.getString(R.string.ai_state_sending_book_content_disabled_ai, feature))
            return false
        }
        val activity = context.findAppCompatActivity() ?: run {
            context.toastOnUi(appCtx.getString(R.string.ai_state_needs_send_book_content_allow, feature))
            return false
        }
        return withContext(Dispatchers.Main.immediate) {
            if (activity.isFinishing || activity.isDestroyed || activity.supportFragmentManager.isStateSaved) {
                return@withContext false
            }
            suspendCancellableCoroutine { continuation ->
                var resumed = false
                fun resume(value: Boolean) {
                    if (!resumed) {
                        resumed = true
                        continuation.resume(value)
                    }
                }
                val dialog = ComposeConfirmDialog.create(
                    title = activity.getString(R.string.ai_content_consent_title),
                    message = activity.getString(R.string.ai_content_consent_message, feature),
                    positiveText = activity.getString(R.string.ai_content_consent_allow_once),
                    negativeText = activity.getString(R.string.ai_content_consent_deny_once),
                    neutralText = activity.getString(R.string.ai_content_consent_allow_always),
                    positiveRequiresCallback = true,
                    negativeRequiresCallback = false,
                    onPositive = { resume(true) },
                    onNeutral = {
                        AppConfig.aiExternalContentConsent = AppConfig.AI_CONTENT_CONSENT_ALLOW
                        resume(true)
                    },
                    onNegative = {
                        activity.toastOnUi(appCtx.getString(R.string.ai_state_cancelled_you_can_change_permission))
                        resume(false)
                    },
                    onDismissAction = { resume(false) }
                )
                activity.showDialogFragment(dialog)
                continuation.invokeOnCancellation { runCatching { dialog.dismissAllowingStateLoss() } }
            }
        }
    }
}
