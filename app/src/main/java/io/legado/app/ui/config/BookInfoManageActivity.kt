package io.legado.app.ui.config

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.os.Bundle
import android.view.View
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.help.config.BookInfoComponentConfig
import io.legado.app.help.config.BookInfoComponentItem
import io.legado.app.help.config.BookInfoPageStyle
import io.legado.app.utils.toastOnUi

class BookInfoManageActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private val styleState = mutableStateOf(BookInfoPageStyle.CLASSIC)
    private val componentsState = mutableStateOf<List<BookInfoComponentItem>>(emptyList())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        styleState.value = BookInfoComponentConfig.loadStyle()
        componentsState.value = BookInfoComponentConfig.load()
        initComposeContent()
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                BookInfoManageScreen(
                    style = styleState.value,
                    components = componentsState.value,
                    onBack = ::supportFinishAfterTransition,
                    onStyleChanged = ::onStyleChanged,
                    onComponentToggle = ::onComponentToggle,
                    onReset = ::onReset,
                    onMoveBy = ::onMoveItemBy
                )
            }
        }
    }

    private fun onStyleChanged(style: BookInfoPageStyle) {
        BookInfoComponentConfig.saveStyle(style)
        styleState.value = style
    }

    private fun onComponentToggle(index: Int, checked: Boolean) {
        val current = componentsState.value.toMutableList()
        if (index !in current.indices) return
        if (!checked && current.count { it.enabled } <= 1) {
            toastOnUi(R.string.book_info_component_keep_one)
            return
        }
        current[index] = current[index].copy(enabled = checked)
        componentsState.value = current
        BookInfoComponentConfig.save(current)
    }

    private fun onReset() {
        BookInfoComponentConfig.reset()
        componentsState.value = BookInfoComponentConfig.load()
    }

    /**
     * 拖动排序：每次都从最新状态按条目身份解析索引，
     * 同一帧内连续多次移动也不会用到过期的列表快照。
     */
    private fun onMoveItemBy(item: BookInfoComponentItem, delta: Int) {
        val current = componentsState.value.toMutableList()
        val fromIndex = current.indexOfFirst { it.type == item.type }
        if (fromIndex < 0) return
        val toIndex = fromIndex + delta
        if (toIndex !in current.indices) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        componentsState.value = current
        BookInfoComponentConfig.save(current)
    }

    companion object : ActivitySearchSource {
        override fun searchEntries(context: android.content.Context): List<SettingsSearchIndex.Entry> = listOf(
            SettingsSearchIndex.Entry(
                ownerKey = ConfigTag.UI_LAYOUT_CONFIG,
                ownerConfigTag = "",
                key = "activity_book_info_manage",
                title = context.getString(R.string.book_info_manage),
                summary = context.getString(R.string.book_info_manage_summary),
                aliases = listOf("书籍详情", "详情页样式", "book info"),
                destination = SearchDestination.Activity(BookInfoManageActivity::class.java.name)
            )
        )
    }
}
