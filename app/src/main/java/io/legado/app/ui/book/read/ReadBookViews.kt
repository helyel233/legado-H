package io.legado.app.ui.book.read

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.widget.ImageViewCompat
import androidx.viewbinding.ViewBinding
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.airbnb.lottie.RenderMode
import com.google.android.material.floatingactionbutton.FloatingActionButton
import io.legado.app.R
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.ui.book.read.epub.EpubReadView
import io.legado.app.ui.book.read.page.ContentTextView
import io.legado.app.ui.book.read.page.ReadView
import io.legado.app.ui.book.read.page.SelectionMagnifierView
import io.legado.app.ui.widget.BatteryView
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor

/**
 * 阅读页程序化根视图（替代 activity_book_read.xml）。
 * 保持完整 Z 序与 `R.id.read_view` / `R.id.cursor_left` 契约，确保选区放大镜及液态玻璃兄弟采样不变。
 */
class ReadBookViews private constructor(
    private val rootView: FrameLayout,
    val readView: ReadView,
    val epubReadView: EpubReadView,
    val llSourceRecoveryBar: LinearLayout,
    val tvRecoveryMessage: TextView,
    val tvRecoveryRevert: TextView,
    val tvRecoveryChangeSource: TextView,
    val tvRecoveryRetry: TextView,
    val tvRecoveryDismiss: TextView,
    val llJumpReturnChip: LinearLayout,
    val tvJumpReturnAction: TextView,
    val tvJumpReturnDismiss: TextView,
    val textMenuPosition: View,
    val cursorLeft: ImageView,
    val cursorRight: ImageView,
    val selectionMagnifier: SelectionMagnifierView,
    val readMenu: ReadMenu,
    val searchMenu: SearchMenu,
    val readAiPanel: ReadAiFloatingPanel,
    val readAiSummaryPanel: ReadAiSummaryPanel,
    val navigationBar: View,
    val readAloudPlayerPanel: ReadAloudPlayerPanel,
) : ViewBinding {

    override fun getRoot(): FrameLayout = rootView

    companion object {
        fun create(context: Context): ReadBookViews {
            val readView = ReadView(context).apply {
                id = R.id.read_view
            }
            val epubReadView = EpubReadView(context).apply {
                visibility = View.GONE
            }

            fun makeRecoveryAction(textRes: Int): TextView = TextView(context).apply {
                val padH = 10.dpToPx()
                val padV = 6.dpToPx()
                setPadding(padH, padV, padH, padV)
                setText(textRes)
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                visibility = View.GONE
            }

            val tvRecoveryMessage = TextView(context).apply {
                ellipsize = TextUtils.TruncateAt.END
                maxLines = 2
                textSize = 13f
            }
            val tvRecoveryRevert = makeRecoveryAction(R.string.ui_book_revert_source)
            val tvRecoveryChangeSource = makeRecoveryAction(R.string.change_origin)
            val tvRecoveryRetry = makeRecoveryAction(R.string.retry)
            val tvRecoveryDismiss = TextView(context).apply {
                val padH = 8.dpToPx()
                val padV = 6.dpToPx()
                setPadding(padH, padV, padH, padV)
                contentDescription = context.getString(R.string.close)
                setText(R.string.ui_book_recovery_dismiss_symbol)
                textSize = 13f
            }
            val llSourceRecoveryBar = LinearLayout(context).apply {
                isClickable = true
                elevation = 6f.dpToPx()
                isFocusable = true
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.HORIZONTAL
                setPaddingRelative(12.dpToPx(), 10.dpToPx(), 8.dpToPx(), 10.dpToPx())
                visibility = View.GONE
                addView(
                    tvRecoveryMessage,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                )
                addView(
                    tvRecoveryRevert,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = 8.dpToPx() }
                )
                addView(
                    tvRecoveryChangeSource,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = 6.dpToPx() }
                )
                addView(
                    tvRecoveryRetry,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = 6.dpToPx() }
                )
                addView(
                    tvRecoveryDismiss,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = 4.dpToPx() }
                )
            }

            val tvJumpReturnAction = TextView(context).apply {
                setText(R.string.jump_return_origin)
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
            }
            val tvJumpReturnDismiss = TextView(context).apply {
                contentDescription = context.getString(R.string.close)
                setPadding(6.dpToPx(), 2.dpToPx(), 6.dpToPx(), 2.dpToPx())
                setText(R.string.ui_book_recovery_dismiss_symbol)
                textSize = 12f
            }
            val llJumpReturnChip = LinearLayout(context).apply {
                isClickable = true
                elevation = 6f.dpToPx()
                isFocusable = true
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.HORIZONTAL
                setPaddingRelative(12.dpToPx(), 7.dpToPx(), 6.dpToPx(), 7.dpToPx())
                visibility = View.GONE
                addView(
                    tvJumpReturnAction,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(
                    tvJumpReturnDismiss,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = 6.dpToPx() }
                )
            }

            val textMenuPosition = View(context).apply {
                visibility = View.INVISIBLE
            }
            val cursorLeft = ImageView(context).apply {
                id = R.id.cursor_left
                contentDescription = context.getString(R.string.select_start)
                setImageResource(R.drawable.ic_cursor_left)
                visibility = View.INVISIBLE
            }
            val cursorRight = ImageView(context).apply {
                contentDescription = context.getString(R.string.select_end)
                setImageResource(R.drawable.ic_cursor_right)
                visibility = View.INVISIBLE
            }
            val selectionMagnifier = SelectionMagnifierView(context, null).apply {
                visibility = View.GONE
            }
            val readMenu = ReadMenu(context).apply {
                visibility = View.GONE
            }
            val searchMenu = SearchMenu(context).apply {
                visibility = View.GONE
            }
            val readAiPanel = ReadAiFloatingPanel(context).apply {
                visibility = View.GONE
            }
            val readAiSummaryPanel = ReadAiSummaryPanel(context).apply {
                visibility = View.GONE
            }
            val navigationBar = View(context).apply {
                setBackgroundColor(context.getCompatColor(R.color.background_menu))
            }
            val readAloudPlayerPanel = ReadAloudPlayerPanel(context).apply {
                visibility = View.GONE
            }

            val matchLp = {
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            val wrapLp = {
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val rootView = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                addView(readView, matchLp())
                addView(epubReadView, matchLp())
                addView(
                    llSourceRecoveryBar,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    ).apply {
                        marginStart = 14.dpToPx()
                        marginEnd = 14.dpToPx()
                        bottomMargin = 56.dpToPx()
                    }
                )
                addView(
                    llJumpReturnChip,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM or Gravity.END
                    ).apply {
                        marginEnd = 16.dpToPx()
                        bottomMargin = 64.dpToPx()
                    }
                )
                addView(textMenuPosition, FrameLayout.LayoutParams(0, 0))
                addView(cursorLeft, wrapLp())
                addView(cursorRight, wrapLp())
                addView(selectionMagnifier, matchLp())
                addView(readMenu, matchLp())
                addView(searchMenu, matchLp())
                addView(
                    readAiPanel,
                    FrameLayout.LayoutParams(320.dpToPx(), FrameLayout.LayoutParams.WRAP_CONTENT)
                )
                addView(readAiSummaryPanel, matchLp())
                addView(
                    navigationBar,
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 0, Gravity.BOTTOM)
                )
                addView(readAloudPlayerPanel, matchLp())
            }

            return ReadBookViews(
                rootView = rootView,
                readView = readView,
                epubReadView = epubReadView,
                llSourceRecoveryBar = llSourceRecoveryBar,
                tvRecoveryMessage = tvRecoveryMessage,
                tvRecoveryRevert = tvRecoveryRevert,
                tvRecoveryChangeSource = tvRecoveryChangeSource,
                tvRecoveryRetry = tvRecoveryRetry,
                tvRecoveryDismiss = tvRecoveryDismiss,
                llJumpReturnChip = llJumpReturnChip,
                tvJumpReturnAction = tvJumpReturnAction,
                tvJumpReturnDismiss = tvJumpReturnDismiss,
                textMenuPosition = textMenuPosition,
                cursorLeft = cursorLeft,
                cursorRight = cursorRight,
                selectionMagnifier = selectionMagnifier,
                readMenu = readMenu,
                searchMenu = searchMenu,
                readAiPanel = readAiPanel,
                readAiSummaryPanel = readAiSummaryPanel,
                navigationBar = navigationBar,
                readAloudPlayerPanel = readAloudPlayerPanel,
            )
        }
    }
}

/**
 * 阅读单页视图（替代 view_book_page.xml）。
 */
class BookPageViews private constructor(
    private val rootView: ConstraintLayout,
    val vwRoot: ConstraintLayout,
    val vwStatusBar: FrameLayout,
    val llHeader: ConstraintLayout,
    val tvHeaderLeft: BatteryView,
    val tvHeaderMiddle: BatteryView,
    val tvHeaderRight: BatteryView,
    val advancedHeaderLottie: LottieAnimationView,
    val vwTopDivider: View,
    val contentTextView: ContentTextView,
    val advancedTitleOverlay: FrameLayout,
    val advancedTitleLottie: LottieAnimationView,
    val advancedTitleFallback: TextView,
    val advancedTitleLottiePair: LottieAnimationView,
    val advancedTitleFallbackPair: TextView,
    val vwBottomDivider: View,
    val llFooter: ConstraintLayout,
    val tvFooterLeft: BatteryView,
    val tvFooterMiddle: BatteryView,
    val tvFooterRight: BatteryView,
    val advancedFooterLottie: LottieAnimationView,
    val vwNavigationBar: FrameLayout,
) : ViewBinding {

    override fun getRoot(): ConstraintLayout = rootView

    companion object {
        fun attachTo(parent: FrameLayout): BookPageViews {
            val context = parent.context
            val dividerColor = context.getCompatColor(R.color.divider)
            val dividerHeight = (0.5f * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)

            fun makeBatteryText(gone: Boolean = false): BatteryView = BatteryView(context).apply {
                id = View.generateViewId()
                ellipsize = TextUtils.TruncateAt.END
                isSingleLine = true
                textSize = 12f
                if (gone) visibility = View.GONE
            }

            fun makeLottie(hardware: Boolean = false): LottieAnimationView = LottieAnimationView(context).apply {
                visibility = View.GONE
                isClickable = false
                isFocusable = false
                repeatCount = LottieDrawable.INFINITE
                if (hardware) {
                    renderMode = RenderMode.HARDWARE
                }
            }

            fun makeTitleFallback(): TextView = TextView(context).apply {
                isClickable = false
                isFocusable = false
                gravity = Gravity.CENTER
                includeFontPadding = false
                visibility = View.GONE
            }

            val vwStatusBar = FrameLayout(context).apply {
                id = View.generateViewId()
            }

            val tvHeaderLeft = makeBatteryText()
            val tvHeaderMiddle = makeBatteryText(gone = true)
            val tvHeaderRight = makeBatteryText()
            val advancedHeaderLottie = makeLottie(hardware = true)
            val llHeader = ConstraintLayout(context).apply {
                id = View.generateViewId()
                elevation = 8f.dpToPx()
                addView(
                    tvHeaderLeft,
                    ConstraintLayout.LayoutParams(0, ConstraintLayout.LayoutParams.WRAP_CONTENT).apply {
                        horizontalWeight = 1f
                        leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                        rightToLeft = tvHeaderRight.id
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    tvHeaderMiddle,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                        rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    tvHeaderRight,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        leftMargin = 3.dpToPx()
                        rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    advancedHeaderLottie,
                    ConstraintLayout.LayoutParams(0, 72.dpToPx()).apply {
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                        startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                        endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
            }

            val vwTopDivider = View(context).apply {
                id = View.generateViewId()
                setBackgroundColor(dividerColor)
                visibility = View.INVISIBLE
            }
            val contentTextView = ContentTextView(context, null).apply {
                id = View.generateViewId()
            }

            val lottieW = 220.dpToPx()
            val titleH = 48.dpToPx()
            val advancedTitleLottie = makeLottie()
            val advancedTitleFallback = makeTitleFallback()
            val advancedTitleLottiePair = makeLottie()
            val advancedTitleFallbackPair = makeTitleFallback()
            val advancedTitleOverlay = FrameLayout(context).apply {
                isClickable = false
                clipChildren = true
                clipToPadding = true
                elevation = 0f
                isFocusable = false
                addView(
                    advancedTitleLottie,
                    FrameLayout.LayoutParams(lottieW, titleH, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                )
                addView(
                    advancedTitleFallback,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        titleH,
                        Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    )
                )
                addView(
                    advancedTitleLottiePair,
                    FrameLayout.LayoutParams(lottieW, titleH, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                )
                addView(
                    advancedTitleFallbackPair,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        titleH,
                        Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    )
                )
            }

            val vwBottomDivider = View(context).apply {
                id = View.generateViewId()
                setBackgroundColor(dividerColor)
                visibility = View.INVISIBLE
            }

            val tvFooterLeft = makeBatteryText()
            val tvFooterMiddle = makeBatteryText(gone = true)
            val tvFooterRight = makeBatteryText()
            val advancedFooterLottie = makeLottie(hardware = true)
            val llFooter = ConstraintLayout(context).apply {
                id = View.generateViewId()
                elevation = 8f.dpToPx()
                addView(
                    tvFooterLeft,
                    ConstraintLayout.LayoutParams(0, ConstraintLayout.LayoutParams.WRAP_CONTENT).apply {
                        horizontalWeight = 1f
                        leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                        rightToLeft = tvFooterRight.id
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    tvFooterMiddle,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
                        rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    tvFooterRight,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        leftMargin = 3.dpToPx()
                        rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    advancedFooterLottie,
                    ConstraintLayout.LayoutParams(0, 72.dpToPx()).apply {
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                        startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                        endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
            }

            val vwNavigationBar = FrameLayout(context).apply {
                id = View.generateViewId()
            }

            val vwRoot = ConstraintLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(context.getCompatColor(R.color.background))
                clipChildren = false
                addView(
                    vwStatusBar,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    llHeader,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topToBottom = vwStatusBar.id
                    }
                )
                addView(
                    vwTopDivider,
                    ConstraintLayout.LayoutParams(ConstraintLayout.LayoutParams.MATCH_PARENT, dividerHeight).apply {
                        topToBottom = llHeader.id
                    }
                )
                addView(
                    contentTextView,
                    ConstraintLayout.LayoutParams(ConstraintLayout.LayoutParams.MATCH_PARENT, 0).apply {
                        topToBottom = vwTopDivider.id
                        bottomToTop = vwBottomDivider.id
                    }
                )
                addView(
                    advancedTitleOverlay,
                    ConstraintLayout.LayoutParams(0, 0).apply {
                        topToTop = contentTextView.id
                        bottomToBottom = contentTextView.id
                        startToStart = contentTextView.id
                        endToEnd = contentTextView.id
                    }
                )
                addView(
                    vwBottomDivider,
                    ConstraintLayout.LayoutParams(ConstraintLayout.LayoutParams.MATCH_PARENT, dividerHeight).apply {
                        bottomToTop = llFooter.id
                    }
                )
                addView(
                    llFooter,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomToTop = vwNavigationBar.id
                    }
                )
                addView(
                    vwNavigationBar,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
            }
            parent.addView(vwRoot)

            return BookPageViews(
                rootView = vwRoot,
                vwRoot = vwRoot,
                vwStatusBar = vwStatusBar,
                llHeader = llHeader,
                tvHeaderLeft = tvHeaderLeft,
                tvHeaderMiddle = tvHeaderMiddle,
                tvHeaderRight = tvHeaderRight,
                advancedHeaderLottie = advancedHeaderLottie,
                vwTopDivider = vwTopDivider,
                contentTextView = contentTextView,
                advancedTitleOverlay = advancedTitleOverlay,
                advancedTitleLottie = advancedTitleLottie,
                advancedTitleFallback = advancedTitleFallback,
                advancedTitleLottiePair = advancedTitleLottiePair,
                advancedTitleFallbackPair = advancedTitleFallbackPair,
                vwBottomDivider = vwBottomDivider,
                llFooter = llFooter,
                tvFooterLeft = tvFooterLeft,
                tvFooterMiddle = tvFooterMiddle,
                tvFooterRight = tvFooterRight,
                advancedFooterLottie = advancedFooterLottie,
                vwNavigationBar = vwNavigationBar,
            )
        }
    }
}

/**
 * 阅读页内搜索菜单视图（替代 view_search_menu.xml）。
 */
class SearchMenuViews private constructor(
    private val rootView: ConstraintLayout,
    val vwMenuBg: View,
    val fabLeft: FloatingActionButton,
    val fabRight: FloatingActionButton,
    val flBottomMenu: FrameLayout,
    val llBottomMenu: LinearLayout,
    val llSearchBaseInfo: LinearLayout,
    val ivSearchContentUp: AppCompatImageView,
    val ivSearchContentDown: AppCompatImageView,
    val tvCurrentSearchInfo: TextView,
    val llBottomBg: LinearLayout,
    val llSearchResults: LinearLayout,
    val ivSearchResults: AppCompatImageView,
    val tvSearchResults: TextView,
    val llMainMenu: LinearLayout,
    val ivMainMenu: AppCompatImageView,
    val tvMainMenu: TextView,
    val llSearchExit: LinearLayout,
    val ivSearchExit: AppCompatImageView,
    val tvSearchExit: TextView,
) : ViewBinding {

    override fun getRoot(): ConstraintLayout = rootView

    companion object {
        fun attachTo(parent: FrameLayout): SearchMenuViews {
            val context = parent.context
            val primaryColor = context.primaryTextColor
            val primaryTint = ColorStateList.valueOf(primaryColor)
            val menuBgTint = ColorStateList.valueOf(context.getCompatColor(R.color.background_menu))
            val selectableBorderless = TypedValue().let { tv ->
                if (context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)) {
                    tv.resourceId
                } else {
                    0
                }
            }

            val vwMenuBg = View(context).apply {
                contentDescription = context.getString(R.string.content)
            }

            fun makeNavFab(desc: String, rotated: Boolean): FloatingActionButton =
                FloatingActionButton(context).apply {
                    contentDescription = desc
                    if (rotated) rotation = 180f
                    setImageResource(R.drawable.ic_arrow_right)
                    imageTintList = primaryTint
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        tooltipText = context.getString(R.string.search_content)
                    }
                    backgroundTintList = menuBgTint
                    compatElevation = 0f
                    size = FloatingActionButton.SIZE_MINI
                    compatPressedTranslationZ = 0f
                }

            val fabLeft = makeNavFab(context.getString(R.string.search_prev_result), rotated = true)
            val fabRight = makeNavFab(context.getString(R.string.search_next_result), rotated = false)

            fun makeArrowIcon(iconRes: Int, descRes: Int): AppCompatImageView =
                AppCompatImageView(context).apply {
                    if (selectableBorderless != 0) setBackgroundResource(selectableBorderless)
                    val desc = context.getString(descRes)
                    contentDescription = desc
                    setImageResource(iconRes)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        tooltipText = desc
                    }
                    ImageViewCompat.setImageTintList(this, primaryTint)
                }

            val ivSearchContentUp = makeArrowIcon(R.drawable.ic_arrow_drop_up, R.string.go_to_top)
            val ivSearchContentDown = makeArrowIcon(R.drawable.ic_arrow_drop_down, R.string.go_to_bottom)
            val tvCurrentSearchInfo = TextView(context).apply {
                if (selectableBorderless != 0) setBackgroundResource(selectableBorderless)
                ellipsize = TextUtils.TruncateAt.MIDDLE
                gravity = Gravity.CENTER_VERTICAL
                val padH = 10.dpToPx()
                setPadding(padH, 0, padH, 0)
                isSingleLine = true
                setTextColor(primaryColor)
                textSize = 12f
            }
            val pad8 = 8.dpToPx()
            val llSearchBaseInfo = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.HORIZONTAL
                setPadding(pad8, 0, pad8, 0)
                val iconW = 36.dpToPx()
                addView(ivSearchContentUp, LinearLayout.LayoutParams(iconW, LinearLayout.LayoutParams.MATCH_PARENT))
                addView(ivSearchContentDown, LinearLayout.LayoutParams(iconW, LinearLayout.LayoutParams.MATCH_PARENT))
                addView(
                    tvCurrentSearchInfo,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                )
            }

            fun makeActionButton(
                iconRes: Int,
                labelText: String,
            ): Triple<LinearLayout, AppCompatImageView, TextView> {
                val icon = AppCompatImageView(context).apply {
                    adjustViewBounds = true
                    contentDescription = labelText
                    maxHeight = 20.dpToPx()
                    setImageResource(iconRes)
                    ImageViewCompat.setImageTintList(this, primaryTint)
                }
                val label = TextView(context).apply {
                    maxLines = 1
                    text = labelText
                    setTextColor(primaryColor)
                    textSize = 12f
                }
                val container = LinearLayout(context).apply {
                    if (selectableBorderless != 0) setBackgroundResource(selectableBorderless)
                    isClickable = true
                    isFocusable = true
                    contentDescription = labelText
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, 0, 0, 6.dpToPx())
                    addView(icon, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
                    addView(
                        label,
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            gravity = Gravity.CENTER_HORIZONTAL
                            topMargin = 3.dpToPx()
                        }
                    )
                }
                return Triple(container, icon, label)
            }

            val (llSearchResults, ivSearchResults, tvSearchResults) = makeActionButton(
                R.drawable.ic_toc,
                context.getString(R.string.search_results_short)
            )
            val (llMainMenu, ivMainMenu, tvMainMenu) = makeActionButton(
                R.drawable.ic_menu,
                context.getString(R.string.main_menu)
            )
            val (llSearchExit, ivSearchExit, tvSearchExit) = makeActionButton(
                R.drawable.ic_auto_page_stop,
                context.getString(R.string.exit)
            )

            fun makeSpacer(weight: Float): View = View(context).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }

            val btnW = 64.dpToPx()
            val llBottomBg = LinearLayout(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                isBaselineAligned = false
                orientation = LinearLayout.HORIZONTAL
                addView(makeSpacer(1f), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
                addView(llSearchResults, LinearLayout.LayoutParams(btnW, LinearLayout.LayoutParams.WRAP_CONTENT))
                addView(makeSpacer(2f), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2f))
                addView(llMainMenu, LinearLayout.LayoutParams(btnW, LinearLayout.LayoutParams.WRAP_CONTENT))
                addView(makeSpacer(2f), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2f))
                addView(llSearchExit, LinearLayout.LayoutParams(btnW, LinearLayout.LayoutParams.WRAP_CONTENT))
                addView(makeSpacer(1f), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            }

            val llBottomMenu = LinearLayout(context).apply {
                setBackgroundResource(R.drawable.bg_read_menu_bottom_glass)
                orientation = LinearLayout.VERTICAL
                setPadding(0, pad8, 0, pad8)
                addView(
                    llSearchBaseInfo,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 40.dpToPx())
                )
                addView(
                    llBottomBg,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }
            val flBottomMenu = FrameLayout(context).apply {
                addView(
                    llBottomMenu,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            val fabMargin = 18.dpToPx()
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
                    fabLeft,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(fabMargin, fabMargin, fabMargin, fabMargin)
                        startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    fabRight,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.WRAP_CONTENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(fabMargin, fabMargin, fabMargin, fabMargin)
                        endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                        topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
                addView(
                    flBottomMenu,
                    ConstraintLayout.LayoutParams(
                        ConstraintLayout.LayoutParams.MATCH_PARENT,
                        ConstraintLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = 16.dpToPx()
                        marginEnd = 16.dpToPx()
                        bottomMargin = 10.dpToPx()
                        bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    }
                )
            }
            parent.addView(rootView)

            return SearchMenuViews(
                rootView = rootView,
                vwMenuBg = vwMenuBg,
                fabLeft = fabLeft,
                fabRight = fabRight,
                flBottomMenu = flBottomMenu,
                llBottomMenu = llBottomMenu,
                llSearchBaseInfo = llSearchBaseInfo,
                ivSearchContentUp = ivSearchContentUp,
                ivSearchContentDown = ivSearchContentDown,
                tvCurrentSearchInfo = tvCurrentSearchInfo,
                llBottomBg = llBottomBg,
                llSearchResults = llSearchResults,
                ivSearchResults = ivSearchResults,
                tvSearchResults = tvSearchResults,
                llMainMenu = llMainMenu,
                ivMainMenu = ivMainMenu,
                tvMainMenu = tvMainMenu,
                llSearchExit = llSearchExit,
                ivSearchExit = ivSearchExit,
                tvSearchExit = tvSearchExit,
            )
        }
    }
}
