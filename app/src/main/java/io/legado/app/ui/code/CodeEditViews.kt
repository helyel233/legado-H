package io.legado.app.ui.code

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.viewbinding.ViewBinding
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.github.rosemoe.sora.widget.CodeEditor
import io.legado.app.R
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor

/**
 * 代码编辑页程序化根视图（替代 activity_code_edit.xml）。
 */
class CodeEditViews private constructor(
    private val rootView: LinearLayout,
    val titleBar: ComposeView,
    val editText: CodeEditor,
    val searchGroup: LinearLayout,
    val tvSearchResult: TextView,
    val switchRegex: SwitchCompat,
    val etFind: TextInputEditText,
    val btnCloseFind: ImageView,
    val replaceGroup: LinearLayout,
    val etReplace: TextInputEditText,
    val btnCloseReplace: ImageView,
    val btnPrevious: Button,
    val btnNext: Button,
    val btnReplace: Button,
    val btnReplaceAll: Button,
) : ViewBinding {

    override fun getRoot(): LinearLayout = rootView

    companion object {
        fun create(context: Context): CodeEditViews {
            val primaryColor = context.primaryTextColor
            val titleBar = ComposeView(context).apply {
                id = View.generateViewId()
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            }
            val editText = CodeEditor(context).apply {
                setTextSize(18f)
            }

            val tvSearchResultLabel = TextView(context).apply {
                setText(R.string.search_result)
                textSize = 14f
            }
            val tvSearchResult = TextView(context).apply {
                text = "0"
                textSize = 14f
            }
            val switchRegex = SwitchCompat(context).apply {
                isChecked = true
                setText(R.string.regex)
            }
            val resultRow = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.HORIZONTAL
                addView(
                    tvSearchResultLabel,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(
                    tvSearchResult,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = 8.dpToPx()
                    }
                )
                addView(Space(context), LinearLayout.LayoutParams(0, 0, 1f))
                addView(
                    switchRegex,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            fun makeFieldRow(
                labelRes: Int,
                edit: TextInputEditText,
                closeBtn: ImageView,
                clipOff: Boolean = false,
            ): LinearLayout {
                val label = TextView(context).apply {
                    setText(labelRes)
                    setTextColor(primaryColor)
                    textSize = 14f
                }
                val inputLayout = TextInputLayout(context).apply {
                    boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_NONE
                    addView(
                        edit,
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    )
                }
                return LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    orientation = LinearLayout.HORIZONTAL
                    if (clipOff) {
                        clipChildren = false
                        clipToPadding = false
                    }
                    addView(
                        label,
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    )
                    addView(
                        inputLayout,
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    )
                    addView(
                        closeBtn,
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    )
                }
            }

            fun makeCloseIcon(): ImageView = ImageView(context).apply {
                contentDescription = context.getString(R.string.close)
                val p = 8.dpToPx()
                setPadding(p, p, p, p)
                setImageResource(R.drawable.ic_baseline_close)
            }

            val etFind = TextInputEditText(context)
            val btnCloseFind = makeCloseIcon()
            val findRow = makeFieldRow(R.string.find, etFind, btnCloseFind, clipOff = true)

            val etReplace = TextInputEditText(context)
            val btnCloseReplace = makeCloseIcon()
            val replaceGroup = makeFieldRow(R.string.replace, etReplace, btnCloseReplace).apply {
                visibility = View.GONE
            }

            fun makeBarButton(textRes: Int, enabled: Boolean = true, selectorColor: Boolean = false): Button =
                AppCompatButton(context, null, android.R.attr.buttonBarButtonStyle).apply {
                    setText(textRes)
                    if (selectorColor) {
                        setTextColor(ContextCompat.getColorStateList(context, R.color.selector_btn_text_color))
                    } else {
                        setTextColor(primaryColor)
                    }
                    textSize = 14f
                    isEnabled = enabled
                }

            val btnPrevious = makeBarButton(R.string.btn_previous)
            val btnNext = makeBarButton(R.string.btn_next)
            val btnReplace = makeBarButton(R.string.replace)
            val btnReplaceAll = makeBarButton(R.string.replace_all, enabled = false, selectorColor = true)

            val buttonBar = LinearLayout(context, null, android.R.attr.buttonBarStyle).apply {
                orientation = LinearLayout.HORIZONTAL
                val lp = { LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
                addView(btnPrevious, lp())
                addView(btnNext, lp())
                addView(btnReplace, lp())
                addView(btnReplaceAll, lp())
            }

            val padH = 12.dpToPx()
            val searchGroup = LinearLayout(context).apply {
                setBackgroundColor(context.getCompatColor(R.color.background_card))
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(padH, 0, padH, 0)
                visibility = View.GONE
                val wrapLp = {
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                addView(resultRow, wrapLp())
                addView(findRow, wrapLp())
                addView(replaceGroup, wrapLp())
                addView(buttonBar, wrapLp())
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
                addView(editText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
                addView(
                    searchGroup,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        gravity = Gravity.BOTTOM
                    }
                )
            }

            return CodeEditViews(
                rootView = rootView,
                titleBar = titleBar,
                editText = editText,
                searchGroup = searchGroup,
                tvSearchResult = tvSearchResult,
                switchRegex = switchRegex,
                etFind = etFind,
                btnCloseFind = btnCloseFind,
                replaceGroup = replaceGroup,
                etReplace = etReplace,
                btnCloseReplace = btnCloseReplace,
                btnPrevious = btnPrevious,
                btnNext = btnNext,
                btnReplace = btnReplace,
                btnReplaceAll = btnReplaceAll,
            )
        }
    }
}
