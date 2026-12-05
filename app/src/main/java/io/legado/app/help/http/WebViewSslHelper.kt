package io.legado.app.help.http

import android.annotation.SuppressLint
import android.net.http.SslError
import android.webkit.SslErrorHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import java.util.concurrent.atomic.AtomicBoolean

enum class SslDecision {
    PROCEED,
    CANCEL
}

class OneShotSslHandler(
    private val onProceed: () -> Unit,
    private val onCancel: () -> Unit
) {
    private val decided = AtomicBoolean(false)

    fun proceed(): Boolean {
        if (!decided.compareAndSet(false, true)) return false
        onProceed()
        return true
    }

    fun cancel(): Boolean {
        if (!decided.compareAndSet(false, true)) return false
        onCancel()
        return true
    }
}

object WebViewSslHelper {

    fun decideBackgroundAction(strictSourceTls: Boolean): SslDecision {
        return if (strictSourceTls) SslDecision.CANCEL else SslDecision.PROCEED
    }

    @SuppressLint("WebViewClientOnReceivedSslError")
    fun handleBackgroundSslError(
        handler: SslErrorHandler?,
        strictSourceTls: Boolean = AppConfig.strictSourceTls
    ) {
        when (decideBackgroundAction(strictSourceTls)) {
            SslDecision.PROCEED -> handler?.proceed()
            SslDecision.CANCEL -> handler?.cancel()
        }
    }

    @SuppressLint("WebViewClientOnReceivedSslError")
    fun handleForegroundSslError(
        activity: AppCompatActivity?,
        handler: SslErrorHandler?,
        error: SslError?
    ) {
        handler ?: return
        if (activity == null || activity.isFinishing || activity.isDestroyed || activity.supportFragmentManager.isStateSaved) {
            handler.cancel()
            return
        }
        lateinit var observer: DefaultLifecycleObserver
        val oneShot = OneShotSslHandler(
            onProceed = {
                activity.lifecycle.removeObserver(observer)
                handler.proceed()
            },
            onCancel = {
                activity.lifecycle.removeObserver(observer)
                handler.cancel()
            }
        )
        observer = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                oneShot.cancel()
            }
        }
        activity.lifecycle.addObserver(observer)
        val targetUrl = error?.url?.takeIf { it.isNotBlank() } ?: "-"
        val reason = when (error?.primaryError) {
            SslError.SSL_EXPIRED -> "SSL_EXPIRED"
            SslError.SSL_NOTYETVALID -> "SSL_NOTYETVALID"
            SslError.SSL_IDMISMATCH -> "SSL_IDMISMATCH"
            SslError.SSL_UNTRUSTED -> "SSL_UNTRUSTED"
            SslError.SSL_DATE_INVALID -> "SSL_DATE_INVALID"
            else -> "SSL_INVALID"
        }
        runCatching {
            activity.showComposeConfirmDialog(
                title = activity.getString(R.string.ssl_error_dialog_title),
                message = activity.getString(R.string.ssl_error_dialog_message, targetUrl, reason),
                positiveText = activity.getString(R.string.ssl_error_continue_once),
                negativeText = activity.getString(R.string.cancel),
                dangerPositive = true,
                onPositive = { oneShot.proceed() },
                onNegative = { oneShot.cancel() },
                onDismissAction = { oneShot.cancel() }
            )
        }.onFailure {
            oneShot.cancel()
        }
    }
}
