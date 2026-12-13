package io.legado.app.ui.main.explore

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.SearchView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.ComposeView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import io.legado.app.R
import io.legado.app.ui.widget.MainTopBarView
import io.legado.app.ui.widget.TitleBar
import io.legado.app.utils.dpToPx

internal class ExploreViews(
    val root: ConstraintLayout,
    val titleBar: TitleBar,
    val searchView: SearchView,
    val swipeRefreshLayout: SwipeRefreshLayout,
    val llModernDiscovery: FrameLayout,
    val flDiscoverBooks: FrameLayout,
    val composeDiscoverBooks: ComposeView,
    val tvDiscoverEmpty: TextView,
    val pbDiscoverLoading: ProgressBar,
    val topBar: MainTopBarView,
    val rvFind: ComposeView,
    val composeDiscoverySuite: ComposeView,
    val tvEmptyMsg: TextView,
) {
    companion object {
        fun inflate(inflater: LayoutInflater, context: Context): ExploreViews {
            val root = ConstraintLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            val titleBar = TitleBar(context).apply {
                id = R.id.title_bar
                attachToActivity = false
                setTitle(R.string.discovery)
            }
            // 复用 view_search 共享布局（与 MyFragment befae9ee9 保持单一真相，避免手抄主题/间距属性）
            val searchBar = inflater.inflate(R.layout.view_search, titleBar, false) as SearchView
            titleBar.addView(searchBar)
            root.addView(
                titleBar,
                ConstraintLayout.LayoutParams(
                    ConstraintLayout.LayoutParams.MATCH_PARENT,
                    ConstraintLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                }
            )

            val flDiscoverBooks = FrameLayout(context).apply {
                clipToPadding = false
            }
            val composeDiscoverBooks = ComposeView(context).apply {
                visibility = View.GONE
            }
            val tvDiscoverEmpty = TextView(context).apply {
                gravity = Gravity.CENTER
                setPadding(24.dpToPx(), 24.dpToPx(), 24.dpToPx(), 24.dpToPx())
                setText(R.string.explore_empty)
                setTextColor(ContextCompat.getColor(context, R.color.secondaryText))
                textSize = 14f
                visibility = View.GONE
            }
            val pbDiscoverLoading = ProgressBar(context).apply {
                visibility = View.GONE
            }
            flDiscoverBooks.addView(
                composeDiscoverBooks,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            flDiscoverBooks.addView(
                tvDiscoverEmpty,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
            )
            flDiscoverBooks.addView(
                pbDiscoverLoading,
                FrameLayout.LayoutParams(28.dpToPx(), 28.dpToPx(), Gravity.CENTER)
            )

            val topBar = MainTopBarView(context)
            // 原生 FrameLayout 下 flDiscoverBooks 与 topBar 为平级兄弟，
            // 满足 MainTopBarView.setBackdropBlur(flDiscoverBooks) 兄弟子树采样红线。
            val llModernDiscovery = FrameLayout(context).apply {
                clipChildren = false
                clipToPadding = false
                visibility = View.GONE
                addView(
                    flDiscoverBooks,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    ).apply {
                        marginStart = 8.dpToPx()
                        marginEnd = 8.dpToPx()
                    }
                )
                addView(
                    topBar,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            val rvFind = ComposeView(context)
            val composeDiscoverySuite = ComposeView(context).apply {
                visibility = View.GONE
            }
            val tvEmptyMsg = TextView(context).apply {
                setText(R.string.explore_empty)
                visibility = View.GONE
            }

            val contentStack = FrameLayout(context).apply {
                addView(
                    llModernDiscovery,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    rvFind,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    composeDiscoverySuite,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    tvEmptyMsg,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    ).apply {
                        val m = 16.dpToPx()
                        setMargins(m, m, m, m)
                    }
                )
            }
            val swipeRefreshLayout = SwipeRefreshLayout(context).apply {
                addView(
                    contentStack,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
            root.addView(
                swipeRefreshLayout,
                ConstraintLayout.LayoutParams(0, 0).apply {
                    topToBottom = titleBar.id
                    bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                    endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                }
            )
            return ExploreViews(
                root = root,
                titleBar = titleBar,
                searchView = searchBar,
                swipeRefreshLayout = swipeRefreshLayout,
                llModernDiscovery = llModernDiscovery,
                flDiscoverBooks = flDiscoverBooks,
                composeDiscoverBooks = composeDiscoverBooks,
                tvDiscoverEmpty = tvDiscoverEmpty,
                pbDiscoverLoading = pbDiscoverLoading,
                topBar = topBar,
                rvFind = rvFind,
                composeDiscoverySuite = composeDiscoverySuite,
                tvEmptyMsg = tvEmptyMsg,
            )
        }
    }
}
