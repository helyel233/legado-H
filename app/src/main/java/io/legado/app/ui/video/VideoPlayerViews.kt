package io.legado.app.ui.video

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.ImageViewCompat
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.help.gsyVideo.VideoPlayer
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.image.ImageButton
import io.legado.app.ui.widget.text.AccentBgTextView
import io.legado.app.ui.widget.text.ScrollTextView
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor

/**
 * 视频播放页程序化根视图（替代 activity_video_player.xml 及竖横 view_book_intro.xml）。
 */
class VideoPlayerViews private constructor(
    private val rootView: LinearLayout,
    val titleBar: TitleBar,
    val playerView: VideoPlayer,
    val bottomPanel: LinearLayout,
    val tabIntro: TextView,
    val tabToc: TextView,
    val tabInfo: TextView,
    val panelIntro: LinearLayout,
    val data: LinearLayout,
    val tvName: TextView,
    val tvAuthor: TextView,
    val tvIntroContainer: FrameLayout,
    val chaptersContainer: LinearLayout,
    val volumes: RecyclerView,
    val chapters: RecyclerView,
    val ivChapter: ImageButton,
    val panelInfo: LinearLayout,
    val tvVideoSource: TextView,
    val btnChangeSource: AccentBgTextView,
    val tvVideoOrigin: TextView,
    val btnEditSource: AccentBgTextView,
    val llLoginSource: LinearLayout,
    val btnLoginSource: AccentBgTextView,
) : ViewBinding {

    override fun getRoot(): LinearLayout = rootView

    companion object {
        fun createBookIntroView(context: Context): ScrollTextView {
            val isLand = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val padH = 12.dpToPx()
            val padV = 10.dpToPx()
            return ScrollTextView(context, null).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    if (isLand) FrameLayout.LayoutParams.WRAP_CONTENT else FrameLayout.LayoutParams.MATCH_PARENT
                ).apply {
                    if (isLand) {
                        val m = 8.dpToPx()
                        marginStart = m
                        topMargin = m
                        marginEnd = m
                    }
                }
                if (isLand) {
                    setBackgroundResource(R.drawable.bg_book_info_intro_panel)
                } else {
                    setBackgroundColor(Color.TRANSPARENT)
                    minHeight = 48.dpToPx()
                }
                isClickable = true
                isFocusable = true
                setLineSpacing(3f.dpToPx(), 1f)
                setPaddingRelative(padH, padV, padH, padV)
                setText(R.string.book_intro)
                setTextColor(context.secondaryTextColor)
                setTextIsSelectable(true)
                textSize = 13.5f
            }
        }

        fun create(context: Context): VideoPlayerViews {
            val summaryColor = context.getCompatColor(R.color.tv_text_summary)
            val summaryTint = ColorStateList.valueOf(summaryColor)
            val primaryColor = context.primaryTextColor
            val dividerColor = context.getCompatColor(R.color.bg_divider_line)

            val titleBar = TitleBar(context).apply {
                id = R.id.title_bar
            }
            val playerView = VideoPlayer(context)

            fun makeTab(textRes: Int, color: Int): TextView = TextView(context).apply {
                setBackgroundResource(R.drawable.bg_bookshelf_tag_item)
                gravity = Gravity.CENTER
                includeFontPadding = false
                setText(textRes)
                setTextColor(color)
                textSize = 14f
            }

            val tabIntro = makeTab(R.string.book_info_tab_intro, primaryColor)
            val tabToc = makeTab(R.string.chapter_list, summaryColor)
            val tabInfo = makeTab(R.string.book_info_tab_info, summaryColor)
            val detailTabs = LinearLayout(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                gravity = Gravity.CENTER
                orientation = LinearLayout.HORIZONTAL
                val p = 3.dpToPx()
                setPadding(p, p, p, p)
                val tabLp = {
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                }
                addView(tabIntro, tabLp())
                addView(tabToc, tabLp())
                addView(tabInfo, tabLp())
            }

            val tvName = TextView(context).apply {
                ellipsize = TextUtils.TruncateAt.END
                includeFontPadding = false
                isSingleLine = true
                setText(R.string.book_name)
                setTextColor(primaryColor)
                textSize = 18f
            }
            val tvAuthor = TextView(context).apply {
                ellipsize = TextUtils.TruncateAt.END
                includeFontPadding = false
                isSingleLine = true
                setText(R.string.author)
                setTextColor(summaryColor)
                textSize = 13f
            }
            val tvIntroContainer = FrameLayout(context)
            val scrollViewR = NestedScrollView(context).apply {
                addView(
                    tvIntroContainer,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }
            val data = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(
                    tvName,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(
                    tvAuthor,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = 6.dpToPx()
                    }
                )
                addView(
                    scrollViewR,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                        topMargin = 8.dpToPx()
                    }
                )
            }
            val panelIntro = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(
                    data,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }

            val volumes = RecyclerView(context).apply {
                layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)
            }
            val chapters = RecyclerView(context).apply {
                layoutManager = LinearLayoutManager(context, RecyclerView.VERTICAL, false)
            }
            val ivChapter = ImageButton(context).apply {
                setBackgroundResource(R.drawable.bg_more_icon_button_clear)
                contentDescription = context.getString(R.string.chapter_list)
                val p = 8.dpToPx()
                setPadding(p, p, p, p)
                setImageResource(R.drawable.ic_chapter_list)
                ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(primaryColor))
            }
            val chaptersInner = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.VERTICAL
                addView(chapters, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
                addView(ivChapter, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 42.dpToPx()))
            }
            val chaptersContainer = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
                addView(volumes, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 40.dpToPx()))
                addView(chaptersInner, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            }

            fun makeActionButton(textRes: Int): AccentBgTextView = AccentBgTextView(context).apply {
                setRadius(5)
                val padH = 10.dpToPx()
                val padV = 4.dpToPx()
                setPaddingRelative(padH, padV, padH, padV)
                setText(textRes)
                textSize = 12f
            }

            fun makeInfoRow(
                iconRes: Int,
                iconDescRes: Int,
                labelView: TextView,
                button: AccentBgTextView,
            ): LinearLayout {
                val iconSize = 17.dpToPx()
                val icon = ImageView(context).apply {
                    contentDescription = context.getString(iconDescRes)
                    setImageResource(iconRes)
                    ImageViewCompat.setImageTintList(this, summaryTint)
                }
                return LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    orientation = LinearLayout.HORIZONTAL
                    addView(icon, LinearLayout.LayoutParams(iconSize, iconSize))
                    addView(
                        labelView,
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginStart = 10.dpToPx()
                        }
                    )
                    addView(
                        button,
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginStart = 10.dpToPx()
                        }
                    )
                }
            }

            fun makeInfoLabel(textRes: Int = 0): TextView = TextView(context).apply {
                ellipsize = TextUtils.TruncateAt.END
                includeFontPadding = false
                maxLines = 1
                if (textRes != 0) setText(textRes)
                setTextColor(summaryColor)
                textSize = 13.5f
            }

            fun makeDivider(): View = View(context).apply {
                setBackgroundColor(dividerColor)
            }

            val tvVideoSource = makeInfoLabel()
            val btnChangeSource = makeActionButton(R.string.change_book_source_action)
            val tvVideoOrigin = makeInfoLabel()
            val btnEditSource = makeActionButton(R.string.edit_source)
            val tvLoginLabel = makeInfoLabel(R.string.login)
            val btnLoginSource = makeActionButton(R.string.login)
            val llLoginSource = makeInfoRow(R.drawable.ic_web_outline, R.string.login, tvLoginLabel, btnLoginSource)

            val divMargin = 11.dpToPx()
            val divLp = {
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                    topMargin = divMargin
                    bottomMargin = divMargin
                }
            }
            val rowLp = {
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val panelInfo = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
                addView(
                    makeInfoRow(R.drawable.ic_exchange, R.string.change_origin, tvVideoSource, btnChangeSource),
                    rowLp()
                )
                addView(makeDivider(), divLp())
                addView(
                    makeInfoRow(R.drawable.ic_edit, R.string.edit_source, tvVideoOrigin, btnEditSource),
                    rowLp()
                )
                addView(makeDivider(), divLp())
                addView(llLoginSource, rowLp())
            }

            val bottomPanel = LinearLayout(context).apply {
                setBackgroundResource(R.drawable.bg_book_info_intro_panel)
                orientation = LinearLayout.VERTICAL
                val padH = 14.dpToPx()
                val padV = 12.dpToPx()
                setPaddingRelative(padH, padV, padH, padV)
                addView(detailTabs, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 38.dpToPx()))
                addView(
                    panelIntro,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                        topMargin = 10.dpToPx()
                    }
                )
                addView(
                    chaptersContainer,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                        topMargin = 12.dpToPx()
                    }
                )
                addView(
                    panelInfo,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                        topMargin = 12.dpToPx()
                    }
                )
            }

            val rootView = LinearLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                orientation = LinearLayout.VERTICAL
                addView(
                    titleBar,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(
                    playerView,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(
                    bottomPanel,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                        marginStart = 12.dpToPx()
                        topMargin = 10.dpToPx()
                        marginEnd = 12.dpToPx()
                        bottomMargin = 14.dpToPx()
                    }
                )
            }

            return VideoPlayerViews(
                rootView = rootView,
                titleBar = titleBar,
                playerView = playerView,
                bottomPanel = bottomPanel,
                tabIntro = tabIntro,
                tabToc = tabToc,
                tabInfo = tabInfo,
                panelIntro = panelIntro,
                data = data,
                tvName = tvName,
                tvAuthor = tvAuthor,
                tvIntroContainer = tvIntroContainer,
                chaptersContainer = chaptersContainer,
                volumes = volumes,
                chapters = chapters,
                ivChapter = ivChapter,
                panelInfo = panelInfo,
                tvVideoSource = tvVideoSource,
                btnChangeSource = btnChangeSource,
                tvVideoOrigin = tvVideoOrigin,
                btnEditSource = btnEditSource,
                llLoginSource = llLoginSource,
                btnLoginSource = btnLoginSource,
            )
        }
    }
}
