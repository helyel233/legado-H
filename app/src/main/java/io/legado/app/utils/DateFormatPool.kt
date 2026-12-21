package io.legado.app.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Thread-safe per-thread [SimpleDateFormat] pool.
 * Caps each thread's cache at [MAX_CACHE_SIZE] to prevent unbounded growth from dynamic patterns.
 */
object DateFormatPool {

    private const val MAX_CACHE_SIZE = 64

    private fun newCache(): LinkedHashMap<String, SimpleDateFormat> =
        object : LinkedHashMap<String, SimpleDateFormat>(MAX_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SimpleDateFormat>?): Boolean =
                size > MAX_CACHE_SIZE
        }

    private val localCache = object : ThreadLocal<LinkedHashMap<String, SimpleDateFormat>>() {
        override fun initialValue(): LinkedHashMap<String, SimpleDateFormat> = newCache()
    }

    fun get(
        pattern: String,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
        lenient: Boolean = true
    ): SimpleDateFormat {
        val map = localCache.get() ?: newCache().also { localCache.set(it) }
        val key = "$pattern|${locale.toLanguageTag()}|${timeZone.id}:${timeZone.rawOffset}|$lenient"
        val existing = map[key]
        if (existing != null) return existing
        return SimpleDateFormat(pattern, locale).apply {
            this.timeZone = timeZone
            this.isLenient = lenient
        }.also { map[key] = it }
    }

    fun format(
        pattern: String,
        timeMillis: Long,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String = get(pattern, locale, timeZone).format(Date(timeMillis))

    fun format(
        pattern: String,
        date: Date,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String = get(pattern, locale, timeZone).format(date)

}
