package io.legado.app.help.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RssSourceDiagnosisEngineTest {

    @Test
    fun parseDebugLogIgnoresUnrelatedStartParseLines() {
        assertNull(RssSourceDiagnosisEngine.parseDebugLog("开始解析自定义变量", 1))
        assertEquals(
            RssDebugStage.LIST_REQUEST,
            RssSourceDiagnosisEngine.parseDebugLog("开始解析分类页", 1)?.stage
        )
        assertEquals(
            RssDebugStage.CONTENT_PARSE,
            RssSourceDiagnosisEngine.parseDebugLog("开始解析内容页", 1)?.stage
        )
    }

    @Test
    fun applyLogTracksStagesAndDoesNotResetListRequest() {
        val starts = mutableMapOf<RssDebugStage, Long>()
        var stages = RssSourceDiagnosisEngine.initialStages()
        stages = RssSourceDiagnosisEngine.applyLog(stages, "开始访问分类页", 1, 100L, starts)
        stages = RssSourceDiagnosisEngine.applyLog(stages, "获取成功: 200", 1, 250L, starts)
        stages = RssSourceDiagnosisEngine.applyLog(stages, "开始解析某种扩展字段", 1, 260L, starts)
        val listStage = stages.first { it.stage == RssDebugStage.LIST_REQUEST }
        assertEquals(StageStatus.SUCCESS, listStage.status)
        assertEquals(150L, listStage.elapsedMs)
    }

    @Test
    fun applyLogMarksRunningStageFailedOnErrorCode() {
        val starts = mutableMapOf<RssDebugStage, Long>()
        var stages = RssSourceDiagnosisEngine.initialStages()
        stages = RssSourceDiagnosisEngine.applyLog(stages, "获取列表", 1, 100L, starts)
        stages = RssSourceDiagnosisEngine.applyLog(stages, "timeout reading body", -1, 400L, starts)
        val parseStage = stages.first { it.stage == RssDebugStage.ARTICLE_PARSE }
        assertEquals(StageStatus.FAILED, parseStage.status)
        assertEquals(300L, parseStage.elapsedMs)
    }

    @Test
    fun formatCheckMessageFormatsSuccessAndFailure() {
        assertEquals(
            "OK · 120ms",
            RssSourceDiagnosisEngine.formatCheckMessage(true, 120L, SourceFailureReason.NONE)
        )
        assertEquals(
            "FAIL(TIMEOUT) · 0ms",
            RssSourceDiagnosisEngine.formatCheckMessage(false, -5L, SourceFailureReason.TIMEOUT)
        )
    }
}
