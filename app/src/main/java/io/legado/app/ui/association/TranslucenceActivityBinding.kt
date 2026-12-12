package io.legado.app.ui.association

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.widget.anima.RotateLoading
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor

/**
 * 透明中转 Activity 的轻量程序化根视图（替代 activity_translucence.xml）。
 */
class TranslucenceActivityBinding private constructor(
    private val rootView: FrameLayout,
    val rotateLoading: RotateLoading,
) : ViewBinding {

    override fun getRoot(): FrameLayout = rootView

    companion object {
        fun create(context: Context): TranslucenceActivityBinding {
            val loading = RotateLoading(context).apply {
                setLoadingWidthPx(2.dpToPx())
                visibility = View.GONE
            }
            val size = 36.dpToPx()
            val margin = 6.dpToPx()
            val root = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(context.getCompatColor(R.color.transparent50))
                addView(
                    loading,
                    FrameLayout.LayoutParams(size, size, Gravity.CENTER).apply {
                        setMargins(margin, margin, margin, margin)
                    }
                )
            }
            return TranslucenceActivityBinding(root, loading)
        }
    }
}
