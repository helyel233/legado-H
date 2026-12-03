package io.legado.app.ui.book.info

import android.app.Activity
import io.legado.app.R
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.LocalConfig
import io.legado.app.model.SourceCallBack
import io.legado.app.ui.widget.compose.showComposeConfirmDialog

/**
 * 书籍详情页删除确认弹窗的公共实现。
 * 旧 View 版(BookInfoActivity)与 Compose 版(BookInfoComposeActivity)共用。
 */
fun Activity.confirmDeleteBook(
    viewModel: BookInfoViewModel,
    onDeleted: Activity.() -> Unit
) {
    val book = viewModel.getBook() ?: return
    if (LocalConfig.bookInfoDeleteAlert) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            // 非本地书没有原文件可删，不渲染复选框，回调拿到的是 advancedCheckboxDefault
            advancedCheckboxLabel = getString(R.string.delete_book_file).takeIf { book.isLocal },
            advancedCheckboxDefault = LocalConfig.deleteBookOriginal,
            directCheckbox = true,
            onPositiveWithCheck = { deleteOriginal ->
                LocalConfig.deleteBookOriginal = deleteOriginal
                SourceCallBack.callBackBook(SourceCallBack.DEL_BOOK_SHELF, viewModel.bookSource, book)
                viewModel.delBook(deleteOriginal) {
                    onDeleted()
                }
            }
        )
    } else {
        SourceCallBack.callBackBook(SourceCallBack.DEL_BOOK_SHELF, viewModel.bookSource, book)
        viewModel.delBook(LocalConfig.deleteBookOriginal) {
            onDeleted()
        }
    }
}
