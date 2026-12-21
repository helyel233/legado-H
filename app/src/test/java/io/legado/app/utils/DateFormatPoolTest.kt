package io.legado.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.ParseException
import java.util.Locale
import java.util.TimeZone

/**
 * [DateFormatPool] 的缓存键、时区与容量。
 */
class DateFormatPoolTest {

    @Test
    fun `same key returns the same formatter and another zone does not`() {
        val utc = TimeZone.getTimeZone("UTC")
        val gmt8 = TimeZone.getTimeZone("GMT+08:00")
        val a = DateFormatPool.get("yyyy-MM-dd HH:mm", Locale.US, utc)
        assertSame(a, DateFormatPool.get("yyyy-MM-dd HH:mm", Locale.US, utc))
        assertNotSame(a, DateFormatPool.get("yyyy-MM-dd HH:mm", Locale.US, gmt8))
    }

    @Test
    fun `format uses the requested zone`() {
        val utc = TimeZone.getTimeZone("UTC")
        assertEquals(
            "1970-01-01 00:00",
            DateFormatPool.format("yyyy-MM-dd HH:mm", 0L, Locale.US, utc)
        )
        assertEquals(
            "1970-01-01 08:00",
            DateFormatPool.format("yyyy-MM-dd HH:mm", 0L, Locale.US, TimeZone.getTimeZone("GMT+08:00"))
        )
    }

    @Test
    fun `lenient flag is part of the key`() {
        val utc = TimeZone.getTimeZone("UTC")
        val strict = DateFormatPool.get("yyyy-MM-dd", Locale.US, utc, lenient = false)
        val lenient = DateFormatPool.get("yyyy-MM-dd", Locale.US, utc, lenient = true)
        assertNotSame(strict, lenient)
        try {
            strict.parse("2020-13-99")
            org.junit.Assert.fail("strict formatter must reject month 13")
        } catch (_: ParseException) {
        }
        assertTrue(runCatching { lenient.parse("2020-13-99") }.isSuccess)
    }

    @Test
    fun `cache evicts after 64 entries`() {
        val utc = TimeZone.getTimeZone("UTC")
        val patterns = (0 until 65).map { "yyyy '$it'" }
        val first = DateFormatPool.get(patterns[0], Locale.US, utc)
        for (i in 1 until 65) DateFormatPool.get(patterns[i], Locale.US, utc)
        assertNotSame(first, DateFormatPool.get(patterns[0], Locale.US, utc))
    }
}
