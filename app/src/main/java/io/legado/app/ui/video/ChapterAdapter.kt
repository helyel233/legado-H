package io.legado.app.ui.video

import android.annotation.SuppressLint
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.data.entities.BookChapter
import io.legado.app.lib.theme.ThemeStore.Companion.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.utils.dpToPx

class ChapterAdapter(
    private var chapters: List<BookChapter>,
    private var selectedPosition: Int = -1,
    private val isVolume: Boolean = false,
    private val onChapterClick: (BookChapter, Int) -> Unit
) : RecyclerView.Adapter<ChapterAdapter.ChapterViewHolder>() {

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ChapterViewHolder {
        val ctx = parent.context
        val tv = TextView(ctx).apply {
            includeFontPadding = false
            if (isVolume) {
                setBackgroundResource(R.drawable.bg_bookshelf_tag_item)
                gravity = Gravity.CENTER
                val pad = 4.dpToPx()
                setPadding(pad, pad, pad, pad)
                textSize = 11f
            } else {
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
                val padV = 9.dpToPx()
                setPadding(0, padV, 0, padV)
                isSingleLine = true
                textSize = 14f
            }
        }
        val root = FrameLayout(ctx).apply {
            if (isVolume) {
                layoutParams = RecyclerView.LayoutParams(80.dpToPx(), 40.dpToPx()).apply {
                    marginEnd = 6.dpToPx()
                }
                addView(
                    tv,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            } else {
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT
                )
                addView(
                    tv,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }
        }
        return ChapterViewHolder(root, tv)
    }

    override fun onBindViewHolder(holder: ChapterViewHolder, position: Int) {
        if (position >= 0 && position < chapters.size) {
            holder.bind(chapters[position], position == selectedPosition)
        }
    }

    override fun getItemCount(): Int = chapters.size

    fun updateSelectedPosition(newPosition: Int) {
        if (newPosition < 0 || newPosition >= chapters.size) {
            return
        }
        val oldPosition = selectedPosition
        selectedPosition = newPosition
        if (oldPosition >= 0 && oldPosition < chapters.size) {
            notifyItemChanged(oldPosition)
        }
        notifyItemChanged(newPosition)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateData(newToc: List<BookChapter>?) {
        this.chapters = newToc ?: return
        notifyDataSetChanged() //全量更新
    }

    inner class ChapterViewHolder(
        itemView: View,
        private val tvChapterName: TextView
    ) : RecyclerView.ViewHolder(itemView) {

        fun bind(chapter: BookChapter, isSelected: Boolean) {
            tvChapterName.text = chapter.title
            tvChapterName.textSize = if (isVolume) 12f else if (isSelected) 14.5f else 13.5f
            if (isSelected) {
                tvChapterName.setTextColor(accentColor)
            } else {
                tvChapterName.setTextColor(itemView.context.primaryTextColor)
            }
            itemView.setOnClickListener {
                val previousPosition = selectedPosition
                selectedPosition = bindingAdapterPosition
                if (previousPosition >= 0) {
                    notifyItemChanged(previousPosition) //更新之前的
                }
                if (selectedPosition >= 0) {
                    notifyItemChanged(selectedPosition) //更新当前选中的
                }
                onChapterClick(chapter, selectedPosition)
            }
        }
    }
}
