package io.legado.app.help.replace

import io.legado.app.data.entities.ReplaceRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplaceRuleBenchmarkTest {

    @Test
    fun preview_literalReplacement_countsHits() {
        val result = ReplaceRuleBenchmark.preview(
            sample = "abc foo def foo",
            pattern = "foo",
            replacement = "bar",
            isRegex = false
        )
        assertEquals("abc bar def bar", result.output)
        assertEquals(2, result.hitCount)
        assertFalse(result.timedOut)
        assertNull(result.error)
    }

    @Test
    fun preview_invalidRegex_returnsError() {
        val result = ReplaceRuleBenchmark.preview(
            sample = "hello",
            pattern = "[unclosed",
            replacement = "",
            isRegex = true
        )
        assertFalse(result.timedOut)
        assertNotNull(result.error)
        assertEquals(0, result.hitCount)
    }

    @Test
    fun auditAll_ordersTimeoutBeforeErrorBeforeSlow() {
        val rules = listOf(
            ReplaceRule(id = 1, name = "ok", pattern = "a", replacement = "b"),
            ReplaceRule(id = 2, name = "bad", pattern = "[", replacement = ""),
            ReplaceRule(id = 3, name = "slow", pattern = "timeout", replacement = "")
        )
        val items = ReplaceRuleBenchmark.auditAll(
            sample = "a",
            rules = rules,
            executor = { sample, pattern, _, _, _ ->
                when (pattern) {
                    "timeout" -> throw ReplaceSandboxTimeoutException("boom")
                    "[" -> throw IllegalArgumentException("bad regex")
                    else -> sample to 1
                }
            }
        )
        assertEquals(listOf(3L, 2L, 1L), items.map { it.ruleId })
        assertTrue(items[0].timedOut)
        assertTrue(items[0].isSlow)
        assertNotNull(items[1].error)
    }
}
