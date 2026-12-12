package io.legado.app.ui.widget.text

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatAutoCompleteTextView
import androidx.core.widget.ImageViewCompat
import io.legado.app.R
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.utils.applyTint
import io.legado.app.utils.dpToPx
import io.legado.app.utils.gone
import io.legado.app.utils.visible


@Suppress("unused")
class AutoCompleteTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatAutoCompleteTextView(context, attrs) {

    var delCallBack: ((value: String) -> Unit)? = null

    init {
        applyTint(context.accentColor)
        if (!isInEditMode) {
            typeface = context.uiTypeface()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            isLocalePreferredLineHeightForMinimumUsed = false
        }
    }

    override fun enoughToFilter(): Boolean {
        return true
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean {
        if (event?.action == MotionEvent.ACTION_DOWN) {
            showDropDown()
        }
        return super.onTouchEvent(event)
    }

    fun setFilterValues(values: List<String>?) {
        values?.let {
            setAdapter(MyAdapter(context, values))
        }
    }

    fun setFilterValues(vararg value: String) {
        setAdapter(MyAdapter(context, value.toMutableList()))
    }

    private class DropdownRowHolder(
        val textView: TextView,
        val ivDelete: ImageView,
    )

    inner class MyAdapter(context: Context, values: List<String>) :
        ArrayAdapter<String>(context, android.R.layout.simple_dropdown_item_1line, values) {

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view: View
            val holder: DropdownRowHolder
            if (convertView != null && convertView.tag is DropdownRowHolder) {
                view = convertView
                holder = convertView.tag as DropdownRowHolder
            } else {
                val textView = TextView(context).apply {
                    isSingleLine = true
                    setTextColor(context.primaryTextColor)
                }
                val iconSize = 24.dpToPx()
                val ivDelete = ImageView(context).apply {
                    contentDescription = context.getString(R.string.delete)
                    setImageResource(R.drawable.ic_clear_all)
                    visibility = View.GONE
                    ImageViewCompat.setImageTintList(
                        this,
                        ColorStateList.valueOf(context.primaryTextColor)
                    )
                }
                val pad = 6.dpToPx()
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(pad, pad, pad, pad)
                    addView(
                        textView,
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    )
                    addView(ivDelete, LinearLayout.LayoutParams(iconSize, iconSize))
                }
                holder = DropdownRowHolder(textView, ivDelete)
                row.tag = holder
                view = row
            }
            holder.textView.text = getItem(position)
            if (!holder.textView.isInEditMode) {
                holder.textView.typeface = context.uiTypeface()
            }
            if (delCallBack != null) holder.ivDelete.visible() else holder.ivDelete.gone()
            holder.ivDelete.setOnClickListener {
                getItem(position)?.let {
                    remove(it)
                    delCallBack?.invoke(it)
                    showDropDown()
                }
            }
            return view
        }
    }

}
