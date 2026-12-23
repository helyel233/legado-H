package io.legado.app.ui.rss.source.debug

import android.app.Application
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.source.RssDebugStage
import io.legado.app.help.source.RssSourceDiagnosisEngine
import io.legado.app.help.source.RssStageDiagnostic
import io.legado.app.model.Debug
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RssSourceDebugModel(application: Application) : BaseViewModel(application),
    Debug.Callback {
    var rssSource: RssSource? = null
    private var callback: ((Int, String) -> Unit)? = null
    var listSrc: String? = null
    var contentSrc: String? = null

    private val stageLock = Any()
    private val stageStartTimes = mutableMapOf<RssDebugStage, Long>()
    private val _stages = MutableStateFlow(RssSourceDiagnosisEngine.initialStages())
    val stages: StateFlow<List<RssStageDiagnostic>> = _stages.asStateFlow()

    fun initData(sourceUrl: String?, finally: () -> Unit) {
        sourceUrl?.let {
            execute {
                rssSource = appDb.rssSourceDao.getByKey(sourceUrl)
            }.onFinally {
                finally()
            }
        }
    }

    fun observe(callback: ((Int, String) -> Unit)?) {
        this.callback = callback
    }

    fun startDebug(key: String, start: (() -> Unit)? = null, error: (() -> Unit)? = null) {
        synchronized(stageLock) {
            stageStartTimes.clear()
            _stages.value = RssSourceDiagnosisEngine.initialStages()
        }
        execute {
            Debug.callback = this@RssSourceDebugModel
            // 源不存在时给出明确原因，而不是 !! 的裸 NPE
            Debug.startDebug(this, rssSource ?: throw NoStackTraceException("订阅源不存在"), key)
        }.onStart {
            start?.invoke()
        }.onError {
            error?.invoke()
        }
    }

    override fun printLog(state: Int, msg: String) {
        when (state) {
            10 -> listSrc = msg
            20 -> contentSrc = msg
            else -> {
                synchronized(stageLock) {
                    _stages.value = RssSourceDiagnosisEngine.applyLog(
                        current = _stages.value,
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
