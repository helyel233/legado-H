package io.legado.app.help.source

import kotlinx.coroutines.TimeoutCancellationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeoutException

enum class RssDebugStage {
    LIST_REQUEST,
    ARTICLE_PARSE,
    CONTENT_PARSE
}

data class RssStageDiagnostic(
    val stage: RssDebugStage,
    val status: StageStatus,
    val elapsedMs: Long? = null,
    val reason: SourceFailureReason = SourceFailureReason.NONE,
    val summary: String = ""
)

object RssSourceDiagnosisEngine {

    fun initialStages(): List<RssStageDiagnostic> = listOf(
        RssStageDiagnostic(RssDebugStage.LIST_REQUEST, StageStatus.PENDING),
        RssStageDiagnostic(RssDebugStage.ARTICLE_PARSE, StageStatus.PENDING),
        RssStageDiagnostic(RssDebugStage.CONTENT_PARSE, StageStatus.PENDING)
    )

    fun classifyThrowable(t: Throwable): SourceFailureReason {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 6) {
            when (cur) {
                is TimeoutCancellationException,
                is SocketTimeoutException,
                is TimeoutException -> return SourceFailureReason.TIMEOUT
                is IOException -> {
                    val msg = cur.message.orEmpty()
                    val byMsg = SourceDiagnosisEngine.classifyError(msg)
                    if (byMsg != SourceFailureReason.NONE) return byMsg
                    return SourceFailureReason.NETWORK_ERROR
                }
            }
            val className = cur.javaClass.name.lowercase()
            if (className.contains("rhino") || className.contains("scriptexception") || className.contains("mozilla.javascript")) {
                return SourceFailureReason.JS_ERROR
            }
            val byMsg = SourceDiagnosisEngine.classifyError(cur.message.orEmpty())
            if (byMsg != SourceFailureReason.NONE) return byMsg
            cur = cur.cause
            depth++
        }
        return SourceFailureReason.NETWORK_ERROR
    }

    fun formatCheckMessage(
        success: Boolean,
        elapsedMs: Long,
        reason: SourceFailureReason
    ): String {
        val ms = elapsedMs.coerceAtLeast(0L)
        return if (success) {
            "OK · ${ms}ms"
        } else {
            val tag = when (reason) {
                SourceFailureReason.TIMEOUT -> "TIMEOUT"
                SourceFailureReason.HTTP_BLOCKED -> "HTTP_BLOCKED"
                SourceFailureReason.EMPTY_RESULT -> "EMPTY"
                SourceFailureReason.JS_ERROR -> "JS_ERROR"
                SourceFailureReason.NETWORK_ERROR -> "NETWORK"
                SourceFailureReason.NONE -> "ERROR"
            }
            "FAIL($tag) · ${ms}ms"
        }
    }

    fun parseDebugLog(logLine: String, stateCode: Int): RssStageDiagnostic? {
        val text = logLine.trim()
        return when {
            text.contains("开始访问分类页") || text.contains("开始搜索关键字") || text.contains("开始解析分类页") || text.contains("开始解析搜索页") ->
                RssStageDiagnostic(RssDebugStage.LIST_REQUEST, StageStatus.RUNNING)

            text.contains("获取成功:") ->
                RssStageDiagnostic(RssDebugStage.LIST_REQUEST, StageStatus.SUCCESS)

            text.contains("获取列表") || text.contains("使用默认规则解析") ->
                RssStageDiagnostic(RssDebugStage.ARTICLE_PARSE, StageStatus.RUNNING)

            text.contains("列表页解析完成") ->
                RssStageDiagnostic(RssDebugStage.ARTICLE_PARSE, StageStatus.SUCCESS)

            text.contains("列表页解析成功，为空") ->
                RssStageDiagnostic(
                    RssDebugStage.ARTICLE_PARSE,
                    StageStatus.FAILED,
                    reason = SourceFailureReason.EMPTY_RESULT,
                    summary = text
                )

            text.contains("开始解析内容页") || text.contains("开始访问内容页") ->
                RssStageDiagnostic(RssDebugStage.CONTENT_PARSE, StageStatus.RUNNING)

            text.contains("内容页解析完成") ->
                RssStageDiagnostic(RssDebugStage.CONTENT_PARSE, StageStatus.SUCCESS)

            text.contains("存在描述规则，不解析内容页") || text.contains("内容规则为空") ->
                RssStageDiagnostic(RssDebugStage.CONTENT_PARSE, StageStatus.SKIPPED)

            else -> null
        }
    }

    fun applyLog(
        current: List<RssStageDiagnostic>,
        logLine: String,
        stateCode: Int,
        nowMs: Long,
        stageStartTimes: MutableMap<RssDebugStage, Long>
    ): List<RssStageDiagnostic> {
        val base = if (current.size == 3) current else initialStages()
        val parsed = parseDebugLog(logLine, stateCode)
        if (parsed != null) {
            if (parsed.stage == RssDebugStage.LIST_REQUEST && parsed.status == StageStatus.SUCCESS) {
                val listAlreadyDone = base.firstOrNull { it.stage == RssDebugStage.LIST_REQUEST }?.status == StageStatus.SUCCESS
                val contentRunning = base.firstOrNull { it.stage == RssDebugStage.CONTENT_PARSE }?.status == StageStatus.RUNNING
                if (listAlreadyDone || contentRunning) return base
            }
            return base.map { item ->
                if (item.stage == RssDebugStage.LIST_REQUEST && parsed.stage == RssDebugStage.ARTICLE_PARSE && item.status == StageStatus.RUNNING) {
                    val elapsed = stageStartTimes[item.stage]?.let { (nowMs - it).coerceAtLeast(0L) }
                    return@map item.copy(status = StageStatus.SUCCESS, elapsedMs = elapsed)
                }
                if (item.stage == RssDebugStage.ARTICLE_PARSE &&
                    parsed.stage == RssDebugStage.CONTENT_PARSE &&
                    parsed.status == StageStatus.SKIPPED &&
                    (item.status == StageStatus.PENDING || item.status == StageStatus.RUNNING)
                ) {
                    val elapsed = stageStartTimes[item.stage]?.let { (nowMs - it).coerceAtLeast(0L) }
                    return@map item.copy(status = StageStatus.SUCCESS, elapsedMs = elapsed)
                }
                if (item.stage != parsed.stage) return@map item
                when (parsed.status) {
                    StageStatus.RUNNING -> {
                        stageStartTimes[item.stage] = nowMs
                        parsed.copy(elapsedMs = null, reason = SourceFailureReason.NONE, summary = "")
                    }
                    StageStatus.SUCCESS, StageStatus.FAILED -> {
                        val elapsed = stageStartTimes[item.stage]?.let { (nowMs - it).coerceAtLeast(0L) }
                        parsed.copy(elapsedMs = elapsed)
                    }
                    else -> parsed
                }
            }
        }
        if (stateCode == -1) {
            val targetStage = base.firstOrNull { it.status == StageStatus.RUNNING }?.stage
                ?: base.lastOrNull { it.status != StageStatus.PENDING }?.stage
                ?: RssDebugStage.LIST_REQUEST
            val reason = SourceDiagnosisEngine.classifyError(logLine)
                .let { if (it == SourceFailureReason.NONE) SourceFailureReason.NETWORK_ERROR else it }
            val elapsed = stageStartTimes[targetStage]?.let { (nowMs - it).coerceAtLeast(0L) }
            val summary = logLine.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty().take(80)
            return base.map { item ->
                if (item.stage == targetStage) {
                    item.copy(status = StageStatus.FAILED, elapsedMs = elapsed, reason = reason, summary = summary)
                } else {
                    item
                }
            }
        }
        if (stateCode == 1000) {
            return base.map { item ->
                if (item.status == StageStatus.RUNNING) {
                    val elapsed = stageStartTimes[item.stage]?.let { (nowMs - it).coerceAtLeast(0L) }
                    item.copy(status = StageStatus.SUCCESS, elapsedMs = elapsed)
                } else {
                    item
                }
            }
        }
        return base
    }
}
