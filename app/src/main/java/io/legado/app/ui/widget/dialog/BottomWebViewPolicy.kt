package io.legado.app.ui.widget.dialog

internal object BottomWebViewPolicy {

    enum class UrlLoadAction {
        OPEN_IN_APP,
        IMPORT_LEGADO_URI,
        ASK_EXTERNAL
    }

    fun decideUrlLoad(scheme: String?): UrlLoadAction = when (scheme) {
        "http", "https" -> UrlLoadAction.OPEN_IN_APP
        "legado", "yuedu" -> UrlLoadAction.IMPORT_LEGADO_URI
        else -> UrlLoadAction.ASK_EXTERNAL
    }

    fun shouldBlockOfflineRequest(scheme: String?, offlineMode: Boolean): Boolean =
        offlineMode && (scheme == "http" || scheme == "https")
}
