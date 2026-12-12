package io.legado.app.help.gsyVideo

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import io.legado.app.R
import io.legado.app.utils.dpToPx

class ChoiceSpeedDialog(private val mContext: Context) : Dialog(
    mContext, R.style.dialog_style
) {
    private var listView: ListView? = null

    private var adapter: ArrayAdapter<Float>? = null

    private var onItemClickListener: OnListItemClickListener? = null

    private var data: List<Float>? = null

    interface OnListItemClickListener {
        fun onItemClick(value: Float)
        fun finishDialog()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onStop() {
        onItemClickListener!!.finishDialog()
        super.onStop()
    }

    @SuppressLint("SetTextI18n")
    fun initList(
        data: List<Float>,
        onItemClickListener: OnListItemClickListener
    ) {
        this.onItemClickListener = onItemClickListener
        this.data = data
        val lv = ListView(mContext).apply {
            background = null
            cacheColorHint = Color.TRANSPARENT
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = 4.dpToPx()
            selector = ColorDrawable(Color.TRANSPARENT)
        }
        listView = lv
        val padV = 8.dpToPx()
        val view = LinearLayout(mContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#80121212"))
            orientation = LinearLayout.VERTICAL
            setPadding(0, padV, 0, padV)
            addView(
                View(mContext),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            )
            addView(
                lv,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = 4.dpToPx()
                    marginEnd = 16.dpToPx()
                }
            )
        }
        setContentView(view)
        adapter = SwitchVideoAdapter(mContext, data) { item -> item.toString() + "X" }
        listView!!.setAdapter(adapter)
        listView!!.onItemClickListener = this@ChoiceSpeedDialog.OnItemClickListener()
        val dialogWindow = window
        val lp = dialogWindow!!.attributes
        val d = mContext.resources.displayMetrics // 获取屏幕宽、高用
        lp.width = (d.widthPixels * 0.3).toInt() // 宽度设置为屏幕的0.3
        lp.height = d.heightPixels
        lp.gravity = Gravity.END // 设置靠右对齐
        dialogWindow.setAttributes(lp)
    }

    private inner class OnItemClickListener : AdapterView.OnItemClickListener {
        override fun onItemClick(
            adapterView: AdapterView<*>?,
            view: View?,
            position: Int,
            id: Long
        ) {
            dismiss()
            onItemClickListener!!.onItemClick(data?.get(position) ?: 1.0f)
        }
    }
}