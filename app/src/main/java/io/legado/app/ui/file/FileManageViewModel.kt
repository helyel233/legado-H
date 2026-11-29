package io.legado.app.ui.file

import android.app.Application
import androidx.lifecycle.MutableLiveData
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.ui.common.UiErrorMapper
import io.legado.app.utils.toastOnUi
import java.io.File

class FileManageViewModel(application: Application) : BaseViewModel(application) {

    var rootDoc: File? = context.getExternalFilesDir(null)?.parentFile
        private set
    var subDocs = mutableListOf<File>()
    val filesLiveData = MutableLiveData<List<File>>()

    val lastDir: File? get() = subDocs.lastOrNull() ?: rootDoc

    fun setRoot(file: File?) {
        rootDoc = file ?: context.getExternalFilesDir(null)?.parentFile
        subDocs.clear()
    }

    fun upFiles(parentFile: File?) {
        execute {
            parentFile ?: return@execute emptyList()
            parentFile.listFiles()
                ?.filterNot { it.isHiddenWorkspaceBackupDir() }
                ?.sortedWith(compareBy({ it.isFile }, { it.name }))
        }.onStart {
            filesLiveData.postValue(emptyList())
        }.onSuccess {
            filesLiveData.postValue(it ?: emptyList())
        }.onError {
            AppLog.put("读取文件列表失败\n${it.localizedMessage}", it)
            context.toastOnUi(UiErrorMapper.messageFor(it).text)
        }
    }

    fun delFile(file: File) {
        execute {
            file.delete()
        }.onSuccess {
            upFiles(lastDir)
        }.onError {
            AppLog.put("删除文件失败\n${it.localizedMessage}", it)
            context.toastOnUi(UiErrorMapper.messageFor(it).text)
        }
    }

}

private fun File.isHiddenWorkspaceBackupDir(): Boolean {
    return isDirectory && name.lowercase() in setOf(".backup", ".backups")
}
