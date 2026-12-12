package io.legado.app.help.gsyVideo

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import io.legado.app.R
import io.legado.app.utils.dpToPx

class SwitchVideoAdapter<T>(
    context: Context,
    private val dataList: List<T>,
    private val titleProvider: (T) -> String = { it.toString() }
) : ArrayAdapter<T>(context, 0, dataList) {

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val textView = (convertView as? TextView) ?: TextView(context).apply {
            setBackgroundResource(R.drawable.card_video_background)
            gravity = Gravity.CENTER_VERTICAL
            val padH = 15.dpToPx()
            val padV = 10.dpToPx()
            setPadding(padH, padV, padH, padV)
            setTextColor(Color.WHITE)
            textSize = 15f
        }
        val item = dataList[position]
        textView.text = titleProvider(item)
        return textView
    }
}