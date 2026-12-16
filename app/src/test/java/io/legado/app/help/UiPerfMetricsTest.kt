package io.legado.app.help

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiPerfMetricsTest {

    @Test
    fun trackerComputesMinAvgP95MaxAndRingBufferEviction() {
        var nowNs = 1_000_000_000L
        val tracker = UiPerfTracker(maxSamplesPerMetric = 4, nanoClock = { nowNs })

        tracker.markStart("k1")
        nowNs += 10_000_000L // 10ms
        val e1 = tracker.markEnd("k1", "bg_apply", "miss")
        assertNotNull(e1)
        assertEquals(10.0, e1!!, 0.001)

        tracker.record("bg_apply", 2.0, "hit")
        tracker.record("bg_apply", 4.0, "hit")
        tracker.record("bg_apply", 20.0, "miss")
        tracker.record("bg_apply", 1.0, "hit") // evicts 10.0 from 4-slot window -> window=[2,4,20,1]

        val summary = tracker.snapshot("bg_apply")!!
        assertEquals(5L, summary.count)
        assertEquals(1.0, summary.minMs, 0.001)
        assertEquals(20.0, summary.maxMs, 0.001)
        assertEquals(7.4, summary.avgMs, 0.001)
        assertEquals(20.0, summary.p95Ms, 0.001)
        assertEquals(1.0, summary.lastMs, 0.001)
        assertEquals("hit", summary.lastTag)

        val dump = tracker.dumpSummary()
        assertTrue(dump.contains("bg_apply"))
        assertTrue(dump.contains("[hit]"))

        tracker.clear()
        assertNull(tracker.snapshot("bg_apply"))
    }

    @Test
    fun g3PerfMetricConstantsAreDistinctAndTraceable() {
        val metrics = listOf(
            UiPerfMetrics.METRIC_BOOK_INFO_OPEN,
            UiPerfMetrics.METRIC_SEARCH_OPEN,
            UiPerfMetrics.METRIC_CONFIG_OPEN,
            UiPerfMetrics.METRIC_THEME_TOKEN_COMPILE,
            UiPerfMetrics.METRIC_TXT_TOC_PARSE
        )
        assertEquals(metrics.size, metrics.toSet().size)
        metrics.forEach { assertTrue(it.isNotBlank()) }

        val value = UiPerfMetrics.trace(UiPerfMetrics.METRIC_THEME_TOKEN_COMPILE) { 42 }
        assertEquals(42, value)
        val summary = UiPerfMetrics.snapshot(UiPerfMetrics.METRIC_THEME_TOKEN_COMPILE)
        assertNotNull(summary)
        assertTrue(summary!!.count >= 1L)

        UiPerfMetrics.record(UiPerfMetrics.METRIC_TXT_TOC_PARSE, 12.5, "UTF-8|1024KB|42ch")
        val tocSummary = UiPerfMetrics.snapshot(UiPerfMetrics.METRIC_TXT_TOC_PARSE)
        assertNotNull(tocSummary)
        assertEquals("UTF-8|1024KB|42ch", tocSummary!!.lastTag)
    }

    @Test
    fun `BookInfoComposeActivity maps to the book info open metric`() {
        assertEquals(UiPerfMetrics.METRIC_BOOK_INFO_OPEN, UiPerfMetrics.perfOpenMetricNameFor("BookInfoComposeActivity"))
        assertEquals(UiPerfMetrics.METRIC_BOOK_INFO_OPEN, UiPerfMetrics.perfOpenMetricNameFor("BookInfoActivity"))
        assertEquals(UiPerfMetrics.METRIC_SEARCH_OPEN, UiPerfMetrics.perfOpenMetricNameFor("SearchActivity"))
        assertEquals(UiPerfMetrics.METRIC_CONFIG_OPEN, UiPerfMetrics.perfOpenMetricNameFor("ConfigActivity"))
        assertNull(UiPerfMetrics.perfOpenMetricNameFor("MainActivity"))
    }

    @Test
    fun `fast theme token compile skips per event logging only`() {
        assertFalse(UiPerfMetrics.shouldLogPerfMetric(UiPerfMetrics.METRIC_THEME_TOKEN_COMPILE, 0.35))
        assertTrue(UiPerfMetrics.shouldLogPerfMetric(UiPerfMetrics.METRIC_THEME_TOKEN_COMPILE, 2.0))
        assertTrue(UiPerfMetrics.shouldLogPerfMetric(UiPerfMetrics.METRIC_MAIN_TAB_SWITCH, 0.01))
    }

    @Test
    fun `wiring uses the pure decisions`() {
        val metrics = source("UiPerfMetrics.kt")
        assertTrue("if (!shouldLogPerfMetric(metric, durationMs)) return" in metrics)
        assertTrue("logMetric(METRIC_ACTIVITY_RECREATE, elapsedRecorded, tag)" in metrics)
        val base = source("BaseActivity.kt")
        assertTrue("perfOpenMetricNameFor(javaClass.simpleName)" in base)
        val upBg = base
            .substringAfter("open fun upBackgroundImage() {")
            .substringBefore("open fun setupSystemBar() {")
        assertTrue("ThemeConfig.resolveBgImageSpec(this, resources.displayMetrics)" in upBg)
        assertTrue("ThemeConfig.resolveBgImageSpec(this@BaseActivity, resources.displayMetrics)" in upBg)
        assertFalse("windowManager.windowSize" in upBg)
        val theme = source("ThemeConfig.kt")
        assertTrue("\"blur=\${spec.blurRadius}|\${spec.widthPixels}x\${spec.heightPixels}\"" in theme)
    }

    private fun source(name: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/legado/app/help/$name"),
            File("app/src/main/java/io/legado/app/help/config/$name"),
            File("app/src/main/java/io/legado/app/base/$name"),
            File("src/main/java/io/legado/app/help/$name"),
            File("src/main/java/io/legado/app/help/config/$name"),
            File("src/main/java/io/legado/app/base/$name"),
        )
        return candidates.firstOrNull(File::isFile)?.readText()?.replace("\r\n", "\n")
            ?: error("Missing source: $name")
    }
}
