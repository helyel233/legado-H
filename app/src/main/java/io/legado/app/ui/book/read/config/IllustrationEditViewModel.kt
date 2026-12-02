package io.legado.app.ui.book.read.config

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.legado.app.base.BaseViewModel
import io.legado.app.data.entities.BookIllustration

/**
 * 插入媒体对话框的编辑状态。放在 ViewModel 里，转屏后已选媒体、高度、排版和逐条备注都还在。
 */
class IllustrationEditViewModel(application: Application) : BaseViewModel(application) {

    var selectedUris by mutableStateOf<List<Uri>>(emptyList())

    // 选择时统一读取字节并解析类型，保存与逐条备注分组共用这份结果
    var parsedMedia by mutableStateOf<List<Pair<ByteArray, String>>>(emptyList()) // bytes to ext

    var heightText by mutableStateOf("")
    var selectedLayout by mutableStateOf(BookIllustration.LAYOUT_SINGLE)
    var pageBreak by mutableStateOf(false)
    var unifiedNote by mutableStateOf(false)
    var unifiedNoteText by mutableStateOf("")

    // 媒体下标 -> 备注（排版只管显示分组，不管备注条数）
    val unitNotes = mutableStateMapOf<Int, String>()
    val expandedNotes = mutableStateMapOf<Int, Boolean>()

    var isSaving by mutableStateOf(false)

    /** 选择代际号：快速连续选择时丢弃过期结果 */
    var selectRequestId = 0L
}
