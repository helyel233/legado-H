package io.legado.app.ui.common

import com.google.gson.JsonSyntaxException
import io.legado.app.exception.NoStackTraceException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * 纯 JVM 验证 UiErrorMapper 的分类优先级与重试策略（不触碰 appCtx）。
 */
class UiErrorMapperTest {

    @Test
    fun classify_timeoutTakesPrecedenceOverNetwork() {
        assertEquals(UiErrorType.TIMEOUT, UiErrorMapper.classify(SocketTimeoutException("connect timed out")))
        assertEquals(UiErrorType.TIMEOUT, UiErrorMapper.classify(RuntimeException("request timeout")))
    }

    @Test
    fun classify_fileNotFoundTakesPrecedenceOverIoException() {
        assertEquals(UiErrorType.FILE_IO, UiErrorMapper.classify(FileNotFoundException("/tmp/missing.txt")))
        assertEquals(UiErrorType.NETWORK, UiErrorMapper.classify(IOException("connection reset")))
    }

    @Test
    fun classify_sourceParseUnsupportedAndFallback() {
        assertEquals(UiErrorType.SOURCE_INVALID, UiErrorMapper.classify(NoStackTraceException("不是书源格式")))
        assertEquals(UiErrorType.SOURCE_INVALID, UiErrorMapper.classify(NoStackTraceException("ERROR: rule failed")))
        assertEquals(UiErrorType.PARSE_FORMAT, UiErrorMapper.classify(JsonSyntaxException("Expected BEGIN_OBJECT")))
        assertEquals(UiErrorType.FILE_UNSUPPORTED, UiErrorMapper.classify(IllegalArgumentException("格式不对")))
        assertEquals(UiErrorType.UNKNOWN, UiErrorMapper.classify(IllegalStateException("boom")))
    }

    @Test
    fun retryable_matchesDeterministicVsTransientErrors() {
        assertTrue(UiErrorMapper.retryable(UiErrorType.NETWORK))
        assertTrue(UiErrorMapper.retryable(UiErrorType.TIMEOUT))
        assertFalse(UiErrorMapper.retryable(UiErrorType.SOURCE_INVALID))
        assertFalse(UiErrorMapper.retryable(UiErrorType.FILE_UNSUPPORTED))
        assertFalse(UiErrorMapper.retryable(UiErrorType.NO_DATA))
    }
}
