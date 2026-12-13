package io.legado.app.ui.book.manga

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.view.ThemeSeekBar
import io.legado.app.ui.book.manga.recyclerview.WebtoonFrame
import io.legado.app.ui.book.manga.recyclerview.WebtoonRecyclerView
import io.legado.app.ui.book.read.MangaMenu
import io.legado.app.ui.widget.ReaderInfoBarView
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.text.AccentBgTextView
import io.legado.app.ui.widget.text.AccentTextView
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor

/**
 * 漫画阅读页程序化根视图（替代 activity_manga.xml）。
 * 保持 webtoon_frame（R.id.webtoon_frame）与 manga_menu 为同级兄弟子树，满足液态玻璃采样契约。
 */
class ReadMangaViews private constructor(
    private val rootView: FrameLayout,
    val webtoonFrame: WebtoonFrame,
    val recyclerView: WebtoonRecyclerView,
    val infobar: ReaderInfoBarView,
    val mangaMenu: MangaMenu,
    val flLoading: FrameLayout,
    val llLoading: LinearLayout,
    val pbLoading: ProgressBar,
    val tvLoadingMessage: TextView,
    val llRetry: LinearLayout,
    val tvMsg: TextView,
    val tvRetry: AccentTextView,
) : ViewBinding {

    override fun getRoot(): FrameLayout = rootView

    companion object {
        fun create(context: Context): ReadMangaViews {
            val recyclerView = WebtoonRecyclerView(context)
            val webtoonFrame = WebtoonFrame(context).apply {
                id = R.id.webtoon_frame
                addView(
                    recyclerView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }
            val infobar = ReaderInfoBarView(context).apply {
                val padH = 10.dpToPx()
                setPaddingRelative(padH, 0, padH, 0)
                visibility = View.GONE
            }
            val mangaMenu = MangaMenu(context).apply {
                visibility = View.GONE
            }

            val pbSize = 36.dpToPx()
            val pbLoading = ProgressBar(context).apply {
                isIndeterminate = true
                indeterminateTintList = ColorStateList.valueOf(Color.WHITE)
            }
            val tvLoadingMessage = TextView(context).apply {
                setText(R.string.loading)
                setTextColor(context.primaryTextColor)
            }
            val llLoading = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                orientation = LinearLayout.VERTICAL
                addView(pbLoading, LinearLayout.LayoutParams(pbSize, pbSize))
                addView(
                    tvLoadingMessage,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = 10.dpToPx()
                    }
                )
            }

            val tvMsg = TextView(context).apply {
                setTextColor(context.primaryTextColor)
            }
            val tvRetry = AccentTextView(context, null).apply {
                setText(R.string.reload)
                textSize = 18f
            }
            val retryMargin = 16.dpToPx()
            val llRetry = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
                addView(
                    tvMsg,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(
                    tvRetry,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(retryMargin, retryMargin, retryMargin, retryMargin)
                    }
                )
            }

            val flLoading = FrameLayout(context).apply {
                setBackgroundColor(context.getCompatColor(R.color.background))
                addView(
                    llLoading,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                )
                addView(
                    llRetry,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }

            val rootView = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                addView(
                    webtoonFrame,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    infobar,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        20.dpToPx(),
                        Gravity.BOTTOM
                    ).apply {
                        bottomMargin = 10.dpToPx()
                    }
                )
                addView(
                    mangaMenu,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    flLoading,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }

            return ReadMangaViews(
                rootView = rootView,
                webtoonFrame = webtoonFrame,
                recyclerView = recyclerView,
                infobar = infobar,
                mangaMenu = mangaMenu,
                flLoading = flLoading,
                llLoading = llLoading,
                pbLoading = pbLoading,
                tvLoadingMessage = tvLoadingMessage,
                llRetry = llRetry,
                tvMsg = tvMsg,
                tvRetry = tvRetry,
            )
        }
    }
}

/**
 * 漫画菜单程序化视图（替代 view_manga_menu.xml）。
 */
class MangaMenuViews private constructor(
    private val rootView: ConstraintLayout,
    val vwMenuRoot: ConstraintLayout,
    val vwMenuBg: View,
    val titleBar: TitleBar,
    val titleBarAddition: ConstraintLayout,
    val tvChapterName: TextView,
    val tvChapterUrl: TextView,
    val tvSourceAction: AccentBgTextView,
    val bottomMenu: LinearLayout,
    val flMangaControlPill: FrameLayout,
    val llMangaControlPill: LinearLayout,
    val tvPre: TextView,
    val seekReadPage: ThemeSeekBar,
    val tvNext: TextView,
) : ViewBinding {

    override fun getRoot(): ConstraintLayout = rootView

    companion object {
        fun attachTo(parent: FrameLayout): MangaMenuViews {
            val context = parent.context
            val res = context.resources

            val vwMenuBg = View(context).apply {
                contentDescription = context.getString(R.string.content)
            }

            val tvSourceAction = AccentBgTextView(context).apply {
                id = View.generateViewId()
                setRadius(2)
                gravity = Gravity.CENTER
                maxWidth = 120.dpToPx()
                val padH = 6.dpToPx()
                setPadding(padH, 0, padH, 0)
                setText(R.string.book_source)
            }
            val tvChapterName = TextView(context).apply {
                id = View.generateViewId()
                val padH = 10.dpToPx()
                setPadding(padH, 0, padH, 0)
                isSingleLine = true
                visibility = View.GONE
            }
            val tvChapterUrl = TextView(context).apply {
                id = View.generateViewId()
                val padH = 10.dpToPx()
                setPadding(padH, 0, padH, 0)
                isSingleLine = true
                visibility = View.GONE
            }
            val titleBarAddition = ConstraintLayout(context).apply {
                addView(
                    tvChapterName,
                    ConstraintLayout.LayoutParams(0, ConstraintLayout.LayoutParams.WRAP_CONTENT).apply {
                        leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                        rightToLeft = tvSourceAction.id
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    tvChapterUrl,
                    ConstraintLayout.LayoutParams(0, ConstraintLayout.LayoutParams.WRAP_CONTENT).apply {
                        leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                        rightToLeft = tvSourceAction.id
                        topToBottom = tvChapterName.id
                    }
                )
                val m1 = 1.dpToPx()
                addView(
                    tvSourceAction,
                    ConstraintLayout.LayoutParams(ConstraintLayout.LayoutParams.WRAP_CONTENT, 0).apply {
                        setMargins(m1, m1, m1, m1)
                        bottomToBottom = tvChapterUrl.id
                        rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
            }
            val titleBar = TitleBar(context).apply {
                id = R.id.title_bar
                setOpaqueMode(true)
                addView(
                    titleBarAddition,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            fun makeControlButton(textRes: Int): TextView = TextView(context).apply {
                setBackgroundResource(R.drawable.bg_read_menu_quick_action_button)
                isClickable = true
                isFocusable = true
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                includeFontPadding = false
                maxLines = 1
                minWidth = res.getDimensionPixelSize(R.dimen.manga_control_button_min_width)
                val padH = res.getDimensionPixelSize(R.dimen.manga_control_button_padding_horizontal)
                setPaddingRelative(padH, 0, padH, 0)
                setTextColor(context.primaryTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.manga_control_button_text_size))
                setText(textRes)
            }

            val tvPre = makeControlButton(R.string.previous_chapter)
            val seekReadPage = ThemeSeekBar(context)
            val tvNext = makeControlButton(R.string.next_chapter)

            val barPadH = res.getDimensionPixelSize(R.dimen.manga_control_bar_padding_horizontal)
            val seekMarginH = res.getDimensionPixelSize(R.dimen.manga_control_seek_margin_horizontal)
            val seekHeight = res.getDimensionPixelSize(R.dimen.manga_control_seek_height)
            val llMangaControlPill = LinearLayout(context).apply {
                setBackgroundResource(R.drawable.bg_manga_control_pill)
                gravity = Gravity.CENTER_VERTICAL
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                orientation = LinearLayout.HORIZONTAL
                setPaddingRelative(barPadH, 0, barPadH, 0)
                addView(
                    tvPre,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    seekReadPage,
                    LinearLayout.LayoutParams(0, seekHeight, 1f).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        marginStart = seekMarginH
                        marginEnd = seekMarginH
                    }
                )
                addView(
                    tvNext,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }
            val barHeight = res.getDimensionPixelSize(R.dimen.manga_control_bar_height)
            val flMangaControlPill = FrameLayout(context).apply {
                addView(
                    llMangaControlPill,
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, barHeight)
                )
            }
            val outerMarginH = res.getDimensionPixelSize(R.dimen.manga_control_outer_margin_horizontal)
            val outerMarginV = res.getDimensionPixelSize(R.dimen.manga_control_outer_margin_vertical)
            val bottomMenu = LinearLayout(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                orientation = LinearLayout.VERTICAL
                addView(
                    flMangaControlPill,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = outerMarginH
                        topMargin = outerMarginV
                        marginEnd = outerMarginH
                        bottomMargin = outerMarginV
                    }
                )
            }

            val rootView = ConstraintLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                addView(
                    vwMenuBg,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.MATCH_PARENT
                    )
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
                    bottomMenu,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
            }
            parent.addView(rootView)

            return MangaMenuViews(
                rootView = rootView,
                vwMenuRoot = rootView,
                vwMenuBg = vwMenuBg,
                titleBar = titleBar,
                titleBarAddition = titleBarAddition,
                tvChapterName = tvChapterName,
                tvChapterUrl = tvChapterUrl,
                tvSourceAction = tvSourceAction,
                bottomMenu = bottomMenu,
                flMangaControlPill = flMangaControlPill,
                llMangaControlPill = llMangaControlPill,
                tvPre = tvPre,
                seekReadPage = seekReadPage,
                tvNext = tvNext,
            )
        }
    }
}

/**
 * 漫画分页边缘提示项（替代 item_book_manga_edge.xml）。
 */
class MangaEdgeItemViews private constructor(
    private val rootView: FrameLayout,
    val text: TextView,
) : ViewBinding {

    override fun getRoot(): FrameLayout = rootView

    companion object {
        fun create(context: Context): MangaEdgeItemViews {
            val text = TextView(context).apply {
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
            }
            val root = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    96.dpToPx()
                )
                setBackgroundColor(context.getCompatColor(R.color.book_ant_10))
                addView(
                    text,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                )
            }
            return MangaEdgeItemViews(root, text)
        }
    }
}

/**
 * 漫画单页项（替代 item_book_manga_page.xml）。
 */
class MangaPageItemViews private constructor(
    private val rootView: FrameLayout,
    val image: AppCompatImageView,
    val flProgress: FrameLayout,
    val loading: ProgressBar,
    val retry: Button,
    val progress: TextView,
) : ViewBinding {

    override fun getRoot(): FrameLayout = rootView

    companion object {
        fun create(context: Context): MangaPageItemViews {
            val antBg = context.getCompatColor(R.color.book_ant_10)
            val image = AppCompatImageView(context).apply {
                adjustViewBounds = true
                scaleType = ImageView.ScaleType.FIT_XY
            }
            val pbSize = 36.dpToPx()
            val loading = ProgressBar(context).apply {
                isIndeterminate = true
                indeterminateTintList = ColorStateList.valueOf(Color.WHITE)
                progressTintList = ColorStateList.valueOf(Color.WHITE)
            }
            val retry = AppCompatButton(context).apply {
                setText(R.string.reload)
                setTextColor(Color.WHITE)
                textSize = 18f
                visibility = View.GONE
                val padH = 20.dpToPx()
                val padV = 10.dpToPx()
                setPadding(padH, padV, padH, padV)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#33FFFFFF"))
                    cornerRadius = 10.dpToPx().toFloat()
                }
            }
            val progress = TextView(context).apply {
                text = "0%"
                setTextColor(Color.WHITE)
                visibility = View.GONE
            }
            val flProgress = FrameLayout(context).apply {
                setBackgroundColor(antBg)
                addView(loading, FrameLayout.LayoutParams(pbSize, pbSize, Gravity.CENTER))
                addView(
                    retry,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                )
                addView(
                    progress,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                )
            }
            val root = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(antBg)
                contentDescription = null
                addView(
                    image,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    flProgress,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }
            return MangaPageItemViews(root, image, flProgress, loading, retry, progress)
        }
    }
}
