package io.legado.app.ui.book.source.debug

import android.app.Application
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.source.DebugStage
import io.legado.app.help.source.SourceDiagnosisEngine
import io.legado.app.help.source.StageDiagnostic
import io.legado.app.model.Debug
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class BookSourceDebugModel(application: Application) : BaseViewModel(application),
    Debug.Callback {

    var bookSource: BookSource? = null
    private var callback: ((Int, String) -> Unit)? = null
    var searchSrc: String? = null
    var bookSrc: String? = null
    var tocSrc: String? = null
    var contentSrc: String? = null
    private val stageLock = Any()
    private val stageStartTimes = mutableMapOf<DebugStage, Long>()
    private val _stageDiagnostics = MutableStateFlow(SourceDiagnosisEngine.initialStages())
    val stageDiagnostics = _stageDiagnostics.asStateFlow()

    fun init(sourceUrl: String?, finally: () -> Unit) {
        sourceUrl?.let {
            //优先使用这个，不会抛出异常
            execute {
                bookSource = appDb.bookSourceDao.getBookSource(sourceUrl)
            }.onFinally {
                finally.invoke()
            }
        }
    }

    fun observe(callback: ((Int, String) -> Unit)?) {
        this.callback = callback
    }

    fun startDebug(key: String, start: (() -> Unit)? = null, error: (() -> Unit)? = null) {
        synchronized(stageLock) {
            stageStartTimes.clear()
            _stageDiagnostics.value = SourceDiagnosisEngine.initialStages()
        }
        execute {
            Debug.callback = this@BookSourceDebugModel
            Debug.startDebug(this, bookSource ?: throw NoStackTraceException("书源不存在"), key)
        }.onStart {
            start?.invoke()
        }.onError {
            error?.invoke()
        }
    }

    override fun printLog(state: Int, msg: String) {
        when (state) {
            10 -> searchSrc = msg
            20 -> bookSrc = msg
            30 -> tocSrc = msg
            40 -> contentSrc = msg
            else -> {
                synchronized(stageLock) {
                    _stageDiagnostics.value = SourceDiagnosisEngine.applyLog(
                        current = _stageDiagnostics.value,
                        logLine = msg,
                        stateCode = state,
                        nowMs = System.currentTimeMillis(),
                        stageStartTimes = stageStartTimes
                    )
                }
                callback?.invoke(state, msg)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        Debug.cancelDebug(true)
    }

}
