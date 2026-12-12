package io.legado.app.ui.browser

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.anima.RefreshProgressBar
import io.legado.app.utils.dpToPx

/**
 * WebView 宿主页面共用程序化根视图（替代 activity_web_view.xml / activity_rss_read.xml / fragment_web_view_login.xml）。
 */
class WebViewShellBinding private constructor(
    private val rootView: ViewGroup,
    val llView: ConstraintLayout,
    val titleBar: TitleBar,
    val webViewContainer: FrameLayout,
    val progressBar: RefreshProgressBar,
    val customWebView: FrameLayout,
) : ViewBinding {

    override fun getRoot(): ViewGroup = rootView

    companion object {
        fun create(
            context: Context,
            attachToActivity: Boolean = true,
            titleRes: Int = 0,
            withFullscreenOverlay: Boolean = true,
        ): WebViewShellBinding {
            val titleBar = TitleBar(context).apply {
                id = R.id.title_bar
                if (!attachToActivity) {
                    this.attachToActivity = false
                }
                if (titleRes != 0) {
                    setTitle(titleRes)
                }
                setOpaqueMode(true)
            }
            val webViewContainer = FrameLayout(context).apply {
                id = View.generateViewId()
            }
            val progressBar = RefreshProgressBar(context).apply {
                maxProgress = 100
            }
            val llView = ConstraintLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                addView(
                    titleBar,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    webViewContainer,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        0
                    ).apply {
                        topToBottom = titleBar.id
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    progressBar,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        1.dpToPx()
                    ).apply {
                        topToTop = webViewContainer.id
                    }
                )
            }
            val customWebView = FrameLayout(context)
            val rootView: ViewGroup = if (withFullscreenOverlay) {
                FrameLayout(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    addView(
                        llView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                    addView(
                        customWebView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            } else {
                llView
            }
            return WebViewShellBinding(
                rootView = rootView,
                llView = llView,
                titleBar = titleBar,
                webViewContainer = webViewContainer,
                progressBar = progressBar,
                customWebView = customWebView,
            )
        }
    }
}
