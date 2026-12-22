package io.legado.app.ui.book.bookmark

import android.app.Application
import android.net.Uri
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Bookmark
import io.legado.app.help.export.BookmarkMarkdownExporter
import io.legado.app.utils.FileDoc
import io.legado.app.utils.GSON
import io.legado.app.utils.createFileIfNotExist
import io.legado.app.utils.openOutputStream
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.writeToOutputStream
import io.legado.app.utils.DateFormatPool
import java.util.Date
import java.util.Locale
import io.legado.app.R
import splitties.init.appCtx

class AllBookmarkViewModel(application: Application) : BaseViewModel(application) {


    /**
     * 导出书签
     */
    fun exportBookmark(treeUri: Uri) {
        execute {
            val fileName = "bookmark-${DateFormatPool.format("yyMMddHHmmss", Date(), Locale.getDefault())}.json"
            val dirDoc = FileDoc.fromUri(treeUri, true)
            dirDoc.createFileIfNotExist(fileName).openOutputStream().getOrThrow().use {
                GSON.writeToOutputStream(it, appDb.bookmarkDao.all)
            }
        }.onError {
            AppLog.put("导出失败\n${it.localizedMessage}", it, true)
        }.onSuccess {
            context.toastOnUi(appCtx.getString(R.string.export_success))
        }
    }


    fun exportBookmarkMd(treeUri: Uri, bookmarks: List<Bookmark>? = null) {
        execute {
            val target = bookmarks ?: appDb.bookmarkDao.all
            val bytes = BookmarkMarkdownExporter.exportBookmarks(target)
                ?: throw IllegalStateException(appCtx.getString(R.string.empty))
            val fileName = "bookmark-${DateFormatPool.format("yyMMddHHmmss", Date(), Locale.getDefault())}.md"
            val dirDoc = FileDoc.fromUri(treeUri, true)
            dirDoc.createFileIfNotExist(fileName).openOutputStream().getOrThrow().use { outputStream ->
                outputStream.write(bytes)
            }
        }.onError {
            AppLog.put("导出失败\n${it.localizedMessage}", it, true)
        }.onSuccess {
            context.toastOnUi(appCtx.getString(R.string.export_success))
        }
    }

}