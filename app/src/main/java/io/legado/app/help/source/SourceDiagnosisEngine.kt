package io.legado.app.help.source

enum class DebugStage {
    SEARCH,
    BOOK_INFO,
    TOC,
    CONTENT
}

enum class StageStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    FAILED,
    SKIPPED
}

enum class SourceFailureReason {
    NONE,
    TIMEOUT,
    HTTP_BLOCKED,
    EMPTY_RESULT,
    JS_ERROR,
    NETWORK_ERROR
}

data class StageDiagnostic(
    val stage: DebugStage,
    val status: StageStatus,
    val elapsedMs: Long? = null,
    val reason: SourceFailureReason = SourceFailureReason.NONE,
    val summary: String = ""
)

object SourceDiagnosisEngine {
    private val jsWordRegex = Regex("""\bjs\b""")

    fun initialStages(): List<StageDiagnostic> = listOf(
        StageDiagnostic(DebugStage.SEARCH, StageStatus.PENDING),
        StageDiagnostic(DebugStage.BOOK_INFO, StageStatus.PENDING),
        StageDiagnostic(DebugStage.TOC, StageStatus.PENDING),
        StageDiagnostic(DebugStage.CONTENT, StageStatus.PENDING)
    )

    fun parseStage(logLine: String, stateCode: Int): StageDiagnostic? {
        val text = logLine.trim()
        return when {
            text.contains("开始解析搜索页") || text.contains("开始解析发现页") || text.contains("开始搜索关键字") || text.contains("开始访问发现页") ->
                StageDiagnostic(DebugStage.SEARCH, StageStatus.RUNNING)

            text.contains("搜索页解析完成") || text.contains("发现页解析完成") ->
                StageDiagnostic(DebugStage.SEARCH, StageStatus.SUCCESS)

            text.contains("未获取到书籍") ->
                StageDiagnostic(DebugStage.SEARCH, StageStatus.FAILED, reason = SourceFailureReason.EMPTY_RESULT, summary = text)

            text.contains("开始解析详情页") || text.contains("开始访问详情页") ->
                StageDiagnostic(DebugStage.BOOK_INFO, StageStatus.RUNNING)

            text.contains("详情页解析完成") ->
                StageDiagnostic(DebugStage.BOOK_INFO, StageStatus.SUCCESS)

            text.contains("跳过详情页") ->
                StageDiagnostic(DebugStage.BOOK_INFO, StageStatus.SKIPPED)

            text.contains("开始解析目录页") || text.contains("开始访目录页") ->
                StageDiagnostic(DebugStage.TOC, StageStatus.RUNNING)

            text.contains("目录页解析完成") ->
                StageDiagnostic(DebugStage.TOC, StageStatus.SUCCESS)

            text.contains("跳过解析目录") ->
                StageDiagnostic(DebugStage.TOC, StageStatus.SKIPPED)

            text.contains("没有正文章节") ->
                StageDiagnostic(DebugStage.TOC, StageStatus.FAILED, reason = SourceFailureReason.EMPTY_RESULT, summary = text)

            text.contains("开始解析正文页") || text.contains("开始访正文页") ->
                StageDiagnostic(DebugStage.CONTENT, StageStatus.RUNNING)

            text.contains("正文页解析完成") ->
                StageDiagnostic(DebugStage.CONTENT, StageStatus.SUCCESS)

            else -> null
        }
    }

    fun applyLog(
        current: List<StageDiagnostic>,
        logLine: String,
        stateCode: Int,
        nowMs: Long,
        stageStartTimes: MutableMap<DebugStage, Long>
    ): List<StageDiagnostic> {
        val base = if (current.size == 4) current else initialStages()
        val parsed = parseStage(logLine, stateCode)
        if (parsed != null) {
            return base.map { item ->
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
                ?: DebugStage.SEARCH
            val reason = classifyError(logLine)
            val elapsed = stageStartTimes[targetStage]?.let { (nowMs - it).coerceAtLeast(0L) }
            val summary = logLine.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty().take(80)
            return base.map { item ->
                if (item.stage == targetStage) {
                    item.copy(
                        status = StageStatus.FAILED,
                        elapsedMs = elapsed,
                        reason = if (reason == SourceFailureReason.NONE) SourceFailureReason.NETWORK_ERROR else reason,
                        summary = summary
                    )
                } else {
                    item
                }
            }
        }
        return base
    }

    fun classifyError(message: String): SourceFailureReason {
        val lower = message.lowercase()
        return when {
            lower.contains("timeout") || lower.contains("timed out") || lower.contains("超时") ->
                SourceFailureReason.TIMEOUT

            lower.contains("scriptexception") ||
                lower.contains("rhino") ||
                lower.contains("javascript") ||
                lower.contains("referenceerror") ||
                lower.contains("typeerror") ||
                lower.contains("syntaxerror") ||
                lower.contains("wrappedexception") ||
                jsWordRegex.containsMatchIn(lower) ->
                SourceFailureReason.JS_ERROR

            lower.contains("403") ||
                lower.contains("401") ||
                lower.contains("429") ||
                lower.contains("cloudflare") ||
                lower.contains("captcha") ||
                lower.contains("forbidden") ||
                lower.contains("blocked") ->
                SourceFailureReason.HTTP_BLOCKED

            lower.contains("unknownhost") ||
                lower.contains("connectexception") ||
                lower.contains("ssl") ||
                lower.contains("socket") ||
                lower.contains("ioexception") ||
                lower.contains("eof") ||
                lower.contains("network") ||
                lower.contains("域名") ->
                SourceFailureReason.NETWORK_ERROR

            lower.contains("empty") ||
                lower.contains("未获取到") ||
                lower.contains("没有正文") ||
                lower.contains("为空") ||
                lower.contains("null") ->
                SourceFailureReason.EMPTY_RESULT

            else -> SourceFailureReason.NONE
        }
    }

    fun editTabFor(stage: DebugStage): Int = when (stage) {
        DebugStage.SEARCH -> 1
        DebugStage.BOOK_INFO -> 3
        DebugStage.TOC -> 4
        DebugStage.CONTENT -> 5
    }
}
