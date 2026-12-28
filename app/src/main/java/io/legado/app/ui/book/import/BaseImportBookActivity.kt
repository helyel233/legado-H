package io.legado.app.ui.book.import

import android.view.View
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppPattern
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.help.config.AppConfig
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.ArchiveUtils
import io.legado.app.utils.FileDoc
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

abstract class BaseImportBookActivity<VM : ViewModel> :
    VMBaseActivity<ViewBinding, VM>() {

    protected lateinit var composeView: ComposeView
    final override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var localBookTreeSelectListener: ((Boolean) -> Unit)? = null

    val localBookTreeSelect = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { treeUri ->
            AppConfig.defaultBookTreeUri = treeUri.toString()
            localBookTreeSelectListener?.invoke(true)
        } ?: localBookTreeSelectListener?.invoke(false)
    }

    /**
     * 设置书籍保存位置
     */
    protected suspend fun setBookStorage() = suspendCancellableCoroutine sc@{ block ->
        localBookTreeSelectListener = {
            localBookTreeSelectListener = null
            if (block.isActive) block.resume(it)
        }
        //测试书籍保存位置是否设置
        if (!AppConfig.defaultBookTreeUri.isNullOrBlank()) {
            localBookTreeSelectListener = null
            if (block.isActive) block.resume(true)
            return@sc
        }
        //测试读写??
        val storageHelp = String(assets.open("storageHelp.md").readBytes())
        val hint = getString(R.string.select_book_folder)
        showComposeConfirmDialog(
            title = hint,
            message = storageHelp,
            messageInContent = true,
            onPositive = {
                localBookTreeSelect.launch {
                    title = hint
                }
            },
            onNegative = {
                localBookTreeSelectListener = null
                if (block.isActive) block.resume(false)
            },
            onDismissAction = {
                localBookTreeSelectListener = null
                if (block.isActive) block.resume(false)
            }
        )
    }

    abstract fun onSearchTextChange(newText: String?)

    protected fun startReadBook(book: Book) {
        startActivityForBook(book)
    }

    protected fun onArchiveFileClick(fileDoc: FileDoc) {
        lifecycleScope.launch {
            val fileNames = withContext(Dispatchers.IO) {
                ArchiveUtils.getArchiveFilesName(fileDoc) {
                    it.matches(AppPattern.bookFileRegex)
                }
            }
            if (isFinishing || isDestroyed) return@launch
            if (fileNames.size == 1) {
                val name = fileNames[0]
                val book = withContext(Dispatchers.IO) { appDb.bookDao.getBookByFileName(name) }
                if (isFinishing || isDestroyed) return@launch
                book?.let { startReadBook(it) } ?: showImportAlert(fileDoc, name)
            } else {
                showSelectBookReadAlert(fileDoc, fileNames)
            }
        }
    }

    private fun showSelectBookReadAlert(fileDoc: FileDoc, fileNames: List<String>) {
        if (fileNames.isEmpty()) {
            toastOnUi(R.string.unsupport_archivefile_entry)
            return
        }
        showComposeChoiceListDialog(
            title = getString(R.string.start_read),
            labels = fileNames
        ) { index ->
            val name = fileNames[index]
            lifecycleScope.launch {
                val book = withContext(Dispatchers.IO) { appDb.bookDao.getBookByFileName(name) }
                if (isFinishing || isDestroyed) return@launch
                book?.let { startReadBook(it) } ?: showImportAlert(fileDoc, name)
            }
        }
    }

    /* 添加压缩包内指定文件到书架 */
    private inline fun addArchiveToBookShelf(
        fileDoc: FileDoc,
        fileName: String,
        onSuccess: (Book) -> Unit
    ) {
        LocalBook.importArchiveFile(fileDoc.uri, fileName) {
            it.contains(fileName)
        }.firstOrNull()?.run {
            onSuccess.invoke(this)
        }
    }

    /* 提示是否重新导入所点击的压缩文件 */
    private fun showImportAlert(fileDoc: FileDoc, fileName: String) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.no_book_found_bookshelf),
            positiveText = getString(R.string.ok),
            negativeText = getString(R.string.no),
            onPositive = {
                addArchiveToBookShelf(fileDoc, fileName) {
                    startReadBook(it)
                }
            }
        )
    }
}
