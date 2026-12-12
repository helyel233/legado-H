package io.legado.app.ui.widget.keyboard

import android.animation.AnimatorInflater
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.widget.PopupWindow
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.KeyboardAssist
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.lib.theme.filletControlBackground
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.utils.activity
import io.legado.app.utils.dpToPx
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.windowSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import splitties.systemservices.windowManager
import kotlin.math.abs

/**
 * 键盘帮助浮窗
 */
class KeyboardToolPop(
    private val context: Context,
    private val scope: CoroutineScope,
    private val rootView: View,
    private val callBack: CallBack
) : PopupWindow(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
    ViewTreeObserver.OnGlobalLayoutListener,
    KeyboardAssistsConfig.CallBack {

    private val helpChar = "❓"

    class FilletTextBinding(val textView: TextView) : ViewBinding {
        override fun getRoot(): TextView = textView
    }

    private fun createFilletTextBinding(): FilletTextBinding {
        val margin = 3.dpToPx()
        val padH = 12.dpToPx()
        val padV = 4.dpToPx()
        val tv = TextView(context).apply {
            layoutParams = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(margin, margin, margin, margin)
            }
            background = context.filletControlBackground()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                stateListAnimator = AnimatorInflater.loadStateListAnimator(
                    context,
                    R.animator.button_scale_animator
                )
            }
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(padH, padV, padH, padV)
            maxLines = 1
            setTextColor(context.primaryTextColor)
            textSize = 14f
        }
        return FilletTextBinding(tv)
    }

    private val recyclerView = RecyclerView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        val pad = 5.dpToPx()
        setPadding(pad, pad, pad, pad)
        layoutManager = GridLayoutManager(context, AppConfig.showBoardLine, RecyclerView.HORIZONTAL, false)
    }
    private val adapter = Adapter(context)
    private var mIsSoftKeyBoardShowing = false
    var initialPadding = 0
    private var attachedDecorView: View? = null

    init {
        contentView = recyclerView

        isTouchable = true
        isOutsideTouchable = false
        isFocusable = false
        inputMethodMode = INPUT_METHOD_NEEDED //解决遮盖输入法
        initRecyclerView()
        upAdapterData()
    }

    fun attachToWindow(window: Window) {
        //先移除残留的旧监听，避免重复 attach 时在同一实例上累积监听
        attachedDecorView?.viewTreeObserver?.removeOnGlobalLayoutListener(this)
        attachedDecorView = window.decorView
        window.decorView.viewTreeObserver.addOnGlobalLayoutListener(this)
        contentView.measure(
            View.MeasureSpec.UNSPECIFIED,
            View.MeasureSpec.UNSPECIFIED,
        )
    }

    override fun dismiss() {
        //移除注册在 decorView 上的全局布局监听，避免 Popup 与 Activity 互相滞留
        attachedDecorView?.viewTreeObserver?.removeOnGlobalLayoutListener(this)
        attachedDecorView = null
        super.dismiss()
    }

    override fun onGlobalLayout() {
        val rect = Rect()
        // 获取当前页面窗口的显示范围
        rootView.getWindowVisibleDisplayFrame(rect)
        val screenHeight = windowManager.windowSize.heightPixels
        val keyboardHeight = screenHeight - rect.bottom // 输入法的高度
        val preShowing = mIsSoftKeyBoardShowing
        if (abs(keyboardHeight) > screenHeight / 5) {
            mIsSoftKeyBoardShowing = true // 超过屏幕五分之一则表示弹出了输入法
            rootView.setPadding(0, 0, 0, initialPadding + contentView.measuredHeight)
            if (!isShowing) {
                showAtLocation(rootView, Gravity.BOTTOM, 0, 0)
            }
        } else {
            mIsSoftKeyBoardShowing = false
            rootView.setPadding(0, 0, 0, 0)
            if (preShowing) {
                dismiss()
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun initRecyclerView() {
        (recyclerView.layoutManager as GridLayoutManager).spanCount = AppConfig.showBoardLine
        recyclerView.setBackgroundColor(context.themeCardColorOrDefault())
        recyclerView.adapter = adapter
        adapter.addHeaderView {
            createFilletTextBinding().apply {
                textView.text = helpChar
                root.setOnClickListener {
                    helpAlert()
                }
            }
        }
        // 安卓6以上支持撤销重做
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            adapter.addHeaderView {
                createFilletTextBinding().apply {
                    textView.text = "↩\uFE0F"
                    root.setOnClickListener {
                        callBack.onUndoClicked()
                    }
                }
            }
            adapter.addHeaderView {
                createFilletTextBinding().apply {
                    textView.text = "↪\uFE0F"
                    root.setOnClickListener {
                        callBack.onRedoClicked()
                    }
                }
            }
        }
    }

    @Suppress("MemberVisibilityCanBePrivate")
    fun upAdapterData() {
        scope.launch {
            appDb.keyboardAssistsDao.flowByType(0).catch {
                AppLog.put("键盘帮助浮窗获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                adapter.setItems(it)
            }
        }
    }

    private fun helpAlert() {
        val items = arrayListOf(
            SelectItem(context.getString(R.string.assists_key_config), "keyConfig")
        )
        items.addAll(callBack.helpActions())
        context.showComposeChoiceListDialog(
            title = context.getString(R.string.help),
            labels = items.map { it.toString() }
        ) { index ->
            val selectItem = items[index]
            when (selectItem.value) {
                "keyConfig" -> config()
                else -> callBack.onHelpActionSelect(selectItem.value)
            }
        }
    }

    private fun config() {
        contentView.activity?.showDialogFragment(KeyboardAssistsConfig(this))
    }

    override fun requestLayout() {
        (recyclerView.layoutManager as GridLayoutManager).spanCount = AppConfig.showBoardLine
        recyclerView.layoutManager?.requestLayout()
    }

    inner class Adapter(context: Context) :
        RecyclerAdapter<KeyboardAssist, FilletTextBinding>(context) {

        private val itemClickListener = View.OnClickListener { view ->
            val holder = view.tag as? ItemViewHolder
            holder?.let {
                val position = holder.layoutPosition
                if (position != RecyclerView.NO_POSITION) {
                    getItemByLayoutPosition(position)?.let { item ->
                        callBack.sendText(item.value)
                    }
                }
            }
        }

        override fun getViewBinding(parent: ViewGroup): FilletTextBinding {
            return createFilletTextBinding()
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: FilletTextBinding,
            item: KeyboardAssist,
            payloads: MutableList<Any>
        ) {
            binding.run {
                textView.text = item.key
                textView.typeface = context.uiTypeface()
            }
        }

        override fun registerListener(holder: ItemViewHolder, binding: FilletTextBinding) {
            holder.itemView.tag = holder
            holder.itemView.setOnClickListener(itemClickListener)
        }
    }

    interface CallBack {

        fun helpActions(): List<SelectItem<String>> = arrayListOf()

        fun onHelpActionSelect(action: String)

        fun sendText(text: String)

        fun onUndoClicked()
        fun onRedoClicked()
    }

}
