package io.legado.app.help.update

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTimeoutTest {

    @Test
    fun `times out into user-facing message instead of raw TimeoutCancellationException`() = runBlocking {
        val result = AppUpdate.runWithUpdateTimeout(50, "正式版更新检查超时") {
            delay(5_000)
            "never"
        }
        assertTrue(result.isFailure)
        assertEquals("正式版更新检查超时", result.exceptionOrNull()?.message)
    }

    @Test
    fun `returns value when block finishes in time`() = runBlocking {
        val result = AppUpdate.runWithUpdateTimeout(5_000, "正式版更新检查超时") { "ok" }
        assertEquals("ok", result.getOrThrow())
    }

    @Test
    fun `block exception is kept as failure`() = runBlocking {
        val result = AppUpdate.runWithUpdateTimeout(5_000, "x") { error("boom") }
        assertEquals("boom", result.exceptionOrNull()?.message)
    }
}
