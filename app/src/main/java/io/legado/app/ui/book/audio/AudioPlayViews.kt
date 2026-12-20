package io.legado.app.ui.book.audio

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.core.widget.TextViewCompat
import androidx.viewbinding.ViewBinding
import com.dirror.lyricviewx.LyricViewX
import com.google.android.material.floatingactionbutton.FloatingActionButton
import io.legado.app.R
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.view.ThemeProgressBar
import io.legado.app.lib.theme.view.ThemeSeekBar
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import io.legado.app.ui.widget.image.CircleImageView
import io.legado.app.ui.widget.image.ImageButton
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor

/**
 * 听书播放页程序化根视图（替代 layout/activity_audio_play.xml 与 layout-land/activity_audio_play.xml）。
 */
class AudioPlayViews private constructor(
    private val rootView: ConstraintLayout,
    val ivBg: ImageView,
    val vwBg: View,
    val titleBar: ComposeView,
    val tvTimer: TextView,
    val tvSpeed: TextView,
    val ivCover: CircleImageView,
    val lyricViewX: LyricViewX,
    val tvSubTitle: TextView,
    val llPlayerProgress: LinearLayout,
    val tvDurTime: TextView,
    val playerProgress: ThemeSeekBar,
    val tvAllTime: TextView,
    val llPlayMenu: LinearLayout,
    val ivTimer: ImageButton,
    val ivSpeedControl: ImageButton,
    val ivSkipPrevious: ImageButton,
    val fabPlayStop: FloatingActionButton,
    val progressLoading: ThemeProgressBar,
    val ivSkipNext: ImageButton,
    val ivCache: ImageButton,
    val ivChapter: ImageButton,
) : ViewBinding {

    override fun getRoot(): ConstraintLayout = rootView

    companion object {
        fun create(context: Context): AudioPlayViews {
            val isLand = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val white = Color.WHITE
            val whiteTint = ColorStateList.valueOf(white)

            val ivBg = ImageView(context).apply {
                id = View.generateViewId()
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            val vwBg = View(context).apply {
                id = R.id.vw_bg
                setBackgroundColor(Color.parseColor("#90000000"))
            }
            val titleBar = ComposeView(context).apply {
                id = View.generateViewId()
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            }

            val pad6 = 6.dpToPx()
            val tvTimer = TextView(context).apply {
                id = View.generateViewId()
                setBackgroundResource(R.drawable.shape_fillet_btn_press)
                setPadding(pad6, 0, pad6, 0)
                setTextColor(white)
                visibility = View.INVISIBLE
                val icon = ContextCompat.getDrawable(context, R.drawable.ic_timer_black_24dp)
                setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
                TextViewCompat.setCompoundDrawableTintList(this, whiteTint)
            }
            val tvSpeed = TextView(context).apply {
                id = View.generateViewId()
                setBackgroundResource(R.drawable.shape_fillet_btn_press)
                setPadding(pad6, 0, pad6, 0)
                setTextColor(white)
                visibility = View.INVISIBLE
            }

            val ivCover = CircleImageView(context).apply {
                id = View.generateViewId()
                contentDescription = context.getString(R.string.img_cover)
                scaleType = ImageView.ScaleType.CENTER_CROP
                borderColor = context.accentColor
                borderWidth = 2.dpToPx()
            }
            val lyricViewX = LyricViewX(context).apply {
                id = View.generateViewId()
                visibility = View.GONE
                setCurrentColor(white)
            }

            val pad16 = 16.dpToPx()
            val tvSubTitle = TextView(context).apply {
                id = View.generateViewId()
                gravity = Gravity.CENTER
                setPaddingRelative(pad16, pad6, pad16, pad6)
                setTextColor(white)
            }

            val tvDurTime = TextView(context).apply {
                text = "00:00"
                setTextColor(white)
            }
            val playerProgress = ThemeSeekBar(context).apply {
                progressBackgroundTintList = ColorStateList.valueOf(
                    context.getCompatColor(R.color.md_dark_secondary)
                )
            }
            val tvAllTime = TextView(context).apply {
                text = "00:00"
                setTextColor(white)
            }
            val llPlayerProgress = LinearLayout(context).apply {
                id = View.generateViewId()
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.HORIZONTAL
                setPaddingRelative(pad16, 0, pad16, 0)
                addView(
                    tvDurTime,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(
                    playerProgress,
                    LinearLayout.LayoutParams(0, 25.dpToPx(), 1f).apply {
                        gravity = Gravity.CENTER_VERTICAL
                    }
                )
                addView(
                    tvAllTime,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            val btnSize = 46.dpToPx()
            val btnPad = 5.dpToPx()
            fun makeCircleBtn(descRes: Int, iconRes: Int): ImageButton = ImageButton(context).apply {
                setBackgroundResource(R.drawable.selector_circle_btn_bg)
                contentDescription = context.getString(descRes)
                setPadding(btnPad, btnPad, btnPad, btnPad)
                setImageResource(iconRes)
                ImageViewCompat.setImageTintList(this, whiteTint)
            }
            fun makeSpacer(): View = View(context)

            val ivTimer = makeCircleBtn(R.string.set_timer, R.drawable.ic_timer_black_24dp)
            val ivSpeedControl = makeCircleBtn(R.string.speed_control, R.drawable.ic_speed_control)
            val ivSkipPrevious = makeCircleBtn(R.string.skip_previous, R.drawable.ic_skip_previous)
            val fabPlayStop = FloatingActionButton(context).apply {
                contentDescription = context.getString(R.string.audio_play)
                setImageResource(R.drawable.ic_play_24dp)
                imageTintList = ColorStateList.valueOf(Color.BLACK)
                backgroundTintList = whiteTint
                compatElevation = 2f.dpToPx()
                size = FloatingActionButton.SIZE_NORMAL
                compatPressedTranslationZ = 2f.dpToPx()
            }
            val progressLoading = ThemeProgressBar(context).apply {
                visibility = View.INVISIBLE
            }
            val fabMargin = 10.dpToPx()
            val fabContainer = ConstraintLayout(context).apply {
                addView(
                    fabPlayStop,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(fabMargin, fabMargin, fabMargin, fabMargin)
                        startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                        endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    progressLoading,
                    ConstraintLayout.LayoutParams(0, 0).apply {
                        startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                        endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
            }
            val ivSkipNext = makeCircleBtn(R.string.skip_next, R.drawable.ic_skip_next)
            val ivCache = makeCircleBtn(R.string.offline_cache, R.drawable.ic_download_line)
            val ivChapter = makeCircleBtn(R.string.chapter_list, R.drawable.ic_chapter_list)

            val llPlayMenu = LinearLayout(context).apply {
                id = View.generateViewId()
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.HORIZONTAL
                setPadding(pad6, 0, pad6, 0)
                val btnLp = { LinearLayout.LayoutParams(btnSize, btnSize) }
                val spLp = { LinearLayout.LayoutParams(0, 1.dpToPx(), 1f) }
                addView(ivTimer, btnLp())
                addView(makeSpacer(), spLp())
                addView(ivSpeedControl, btnLp())
                addView(makeSpacer(), spLp())
                addView(ivSkipPrevious, btnLp())
                addView(
                    fabContainer,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(ivSkipNext, btnLp())
                addView(makeSpacer(), spLp())
                addView(ivCache, btnLp())
                addView(makeSpacer(), spLp())
                addView(ivChapter, btnLp())
            }

            val coverSize = 260.dpToPx()
            val rootView = ConstraintLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(context.getCompatColor(R.color.background))
                addView(
                    ivBg,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.MATCH_PARENT
                    )
                )
                addView(
                    vwBg,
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
                    tvTimer,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(pad16, pad16, pad16, pad16)
                        leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                        topToBottom = titleBar.id
                    }
                )
                addView(
                    tvSpeed,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(pad16, pad16, pad16, pad16)
                        rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
                        topToBottom = titleBar.id
                    }
                )
                if (isLand) {
                    addView(
                        ivCover,
                        ConstraintLayout.LayoutParams(coverSize, coverSize).apply {
                            topToBottom = titleBar.id
                            bottomToTop = llPlayerProgress.id
                            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                            endToStart = lyricViewX.id
                        }
                    )
                    addView(
                        lyricViewX,
                        ConstraintLayout.LayoutParams(0, 0).apply {
                            topToTop = ivBg.id
                            bottomToTop = tvSubTitle.id
                            startToEnd = ivCover.id
                            endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                            marginStart = pad16
                            marginEnd = pad16
                        }
                    )
                } else {
                    addView(
                        ivCover,
                        ConstraintLayout.LayoutParams(coverSize, coverSize).apply {
                            topToBottom = titleBar.id
                            bottomToTop = lyricViewX.id
                            leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                            rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
                        }
                    )
                    addView(
                        lyricViewX,
                        ConstraintLayout.LayoutParams(0, 0).apply {
                            topToBottom = ivCover.id
                            bottomToTop = tvSubTitle.id
                            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                            endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                            marginStart = pad16
                            marginEnd = pad16
                        }
                    )
                }
                addView(
                    tvSubTitle,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomToTop = llPlayerProgress.id
                    }
                )
                addView(
                    llPlayerProgress,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomToTop = llPlayMenu.id
                    }
                )
                addView(
                    llPlayMenu,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
            }

            return AudioPlayViews(
                rootView = rootView,
                ivBg = ivBg,
                vwBg = vwBg,
                titleBar = titleBar,
                tvTimer = tvTimer,
                tvSpeed = tvSpeed,
                ivCover = ivCover,
                lyricViewX = lyricViewX,
                tvSubTitle = tvSubTitle,
                llPlayerProgress = llPlayerProgress,
                tvDurTime = tvDurTime,
                playerProgress = playerProgress,
                tvAllTime = tvAllTime,
                llPlayMenu = llPlayMenu,
                ivTimer = ivTimer,
                ivSpeedControl = ivSpeedControl,
                ivSkipPrevious = ivSkipPrevious,
                fabPlayStop = fabPlayStop,
                progressLoading = progressLoading,
                ivSkipNext = ivSkipNext,
                ivCache = ivCache,
                ivChapter = ivChapter,
            )
        }
    }
}
