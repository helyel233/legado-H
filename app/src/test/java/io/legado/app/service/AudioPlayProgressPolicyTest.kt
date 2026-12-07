package io.legado.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioPlayProgressPolicyTest {

    @Test
    fun `unknown or out of range durations are not saved as chapter positions`() {
        assertNull(AudioPlayProgressPolicy.validDurationMs(-9223372036854775807L))
        assertNull(AudioPlayProgressPolicy.validDurationMs(0))
        assertNull(AudioPlayProgressPolicy.validDurationMs(Int.MAX_VALUE.toLong() + 1))
        assertEquals(12_000, AudioPlayProgressPolicy.validDurationMs(12_000))
    }

    @Test
    fun `unseekable media does not accept a seek position`() {
        assertNull(AudioPlayProgressPolicy.seekPosition(5_000, false))
        assertEquals(5_000, AudioPlayProgressPolicy.seekPosition(5_000, true))
    }
}
