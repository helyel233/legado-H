@file:Suppress("unused")

package io.legado.app.utils

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.cardview.widget.CardView
import androidx.fragment.app.Fragment
import io.legado.app.BuildConfig
import io.legado.app.R
import io.legado.app.data.repository.debug.DebugEventCenter
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.model.debug.DebugCategory
import io.legado.app.model.debug.DebugEvent
import io.legado.app.model.debug.DebugLevel
import io.legado.app.model.debug.DebugLogScope
import kotlinx.coroutines.launch

private var toast: Toast? = null

private var toastLegacy: Toast? = null

private val toastHandler by lazy { buildMainHandler() }

private const val SHORT_TOAST_CLEAN_DELAY = 3_000L

private const val LONG_TOAST_CLEAN_DELAY = 5_000L

private fun Toast?.releaseWhenDismissed(onDismiss: (Toast?) -> Unit) {
    @Suppress("DEPRECATION")
    val targetView = this?.view ?: return
    targetView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = Unit
        override fun onViewDetachedFromWindow(v: View) {
            v.removeOnAttachStateChangeListener(this)
            onDismiss(this@releaseWhenDismissed)
        }
    })
}

private fun cleanDelayFor(duration: Int): Long =
    if (duration == Toast.LENGTH_LONG) LONG_TOAST_CLEAN_DELAY else SHORT_TOAST_CLEAN_DELAY

@SuppressLint("InflateParams")
@Suppress("DEPRECATION")
private fun Context.showCustomToast(
    message: CharSequence?,
    duration: Int
) {
    message?.let {
        DebugLogScope.launch {
            runCatching {
                DebugEventCenter.emit(
                    DebugEvent(
                        level = DebugLevel.INFO,
                        category = DebugCategory.TOAST,
                        message = it.toString()
                    )
                )
            }
        }
    }
    runOnUI {
        kotlin.runCatching {
            toast?.cancel()
            val appContext = applicationContext
            val newToast = Toast(appContext)
            val isLight = ColorUtils.isColorLight(bottomBackground)
            val tvText = TextView(appContext).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                val padH = 16.dpToPx()
                setPadding(padH, 8.dpToPx(), padH, 10.dpToPx())
                setTextColor(getPrimaryTextColor(isLight))
                text = message
            }
            val cvToast = CardView(appContext).apply {
                radius = appContext.resources.getDimension(R.dimen.ui_panel_radius)
                cardElevation = 2f.dpToPx()
                useCompatPadding = true
                setCardBackgroundColor(bottomBackground)
                addView(
                    tvText,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }
            val root = LinearLayout(appContext).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                addView(
                    cvToast,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }
            newToast.view = root
            newToast.duration = duration
            newToast.releaseWhenDismissed { dismissed ->
                if (toast === dismissed) toast = null
            }
            toast = newToast
            newToast.show()
            toastHandler.postDelayed({
                if (toast === newToast) toast = null
            }, cleanDelayFor(duration))
        }
    }
}

fun Context.toastOnUi(message: Int, duration: Int = Toast.LENGTH_SHORT) {
    toastOnUi(getString(message), duration)
}

fun Context.toastOnUi(message: CharSequence?, duration: Int = Toast.LENGTH_SHORT) {
    showCustomToast(message, duration)
}

private fun Context.showLegacyToast(message: CharSequence, duration: Int) {
    runOnUI {
        kotlin.runCatching {
            val current = if (toastLegacy == null || BuildConfig.DEBUG || AppConfig.recordLog) {
                Toast.makeText(applicationContext, message, duration).also { newToast ->
                    newToast.releaseWhenDismissed { dismissed ->
                        if (toastLegacy === dismissed) toastLegacy = null
                    }
                    toastLegacy = newToast
                }
            } else {
                toastLegacy?.apply {
                    setText(message)
                    this.duration = duration
                }
            } ?: return@runCatching
            current.show()
            toastHandler.postDelayed({
                if (toastLegacy === current) toastLegacy = null
            }, cleanDelayFor(duration))
        }
    }
}

fun Context.toastOnUiLegacy(message: CharSequence) {
    showLegacyToast(message, Toast.LENGTH_SHORT)
}

fun Context.longToastOnUi(message: Int) {
    toastOnUi(message, Toast.LENGTH_LONG)
}

fun Context.longToastOnUi(message: CharSequence?) {
    toastOnUi(message, Toast.LENGTH_LONG)
}

fun Context.longToastOnUiLegacy(message: CharSequence) {
    showLegacyToast(message, Toast.LENGTH_LONG)
}

fun Fragment.toastOnUi(message: Int) = requireActivity().toastOnUi(message)

fun Fragment.toastOnUi(message: CharSequence) = requireActivity().toastOnUi(message)

fun Fragment.longToast(message: Int) = requireContext().longToastOnUi(message)

fun Fragment.longToast(message: CharSequence) = requireContext().longToastOnUi(message)
