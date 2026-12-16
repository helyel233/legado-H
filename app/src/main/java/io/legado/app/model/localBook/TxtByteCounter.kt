package io.legado.app.model.localBook

import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CharsetDecoder
import java.nio.charset.CharsetEncoder
import java.nio.charset.CoderResult
import java.nio.charset.CodingErrorAction

/**
 * 计算文本切片编码后的字节数或字节切片解码后的 UTF-16 字符数，避免分章热路径上的临时对象分配。
 * 同一实例不线程安全，由单次分章流程串行复用。
 */
internal class TxtByteCounter(private val charset: Charset) {

    private var encoder: CharsetEncoder? = null
    private var byteBuffer: ByteBuffer? = null
    private var decoder: CharsetDecoder? = null
    private var charBuffer: CharBuffer? = null

    /** 等于 source.subSequence(start, end).toString().toByteArray(charset).size */
    fun byteLength(source: CharSequence, start: Int = 0, end: Int = source.length): Long {
        if (start >= end) return 0L
        return when (charset) {
            Charsets.UTF_8 -> utf8ByteLength(source, start, end)
            Charsets.UTF_16LE, Charsets.UTF_16BE -> (end - start).toLong() * 2L
            else -> encodeByteLength(source, start, end)
        }
    }

    /** 等于 String(bytes, offset, length, charset).length */
    fun charCount(bytes: ByteArray, offset: Int, length: Int): Int {
        if (length <= 0) return 0
        val dec = decoder ?: charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
            .also { decoder = it }
        dec.reset()
        val inBuf = ByteBuffer.wrap(bytes, offset, length)
        val outBuf = charBuffer ?: CharBuffer.allocate(BUFFER_SIZE).also { charBuffer = it }
        return (drain(outBuf) { dec.decode(inBuf, outBuf, true) } +
            drain(outBuf) { dec.flush(outBuf) }).toInt()
    }

    private fun utf8ByteLength(source: CharSequence, start: Int, end: Int): Long {
        var bytes = 0L
        var i = start
        while (i < end) {
            val c = source[i]
            val code = c.code
            when {
                code < 0x80 -> bytes += 1L
                code < 0x800 -> bytes += 2L
                c.isHighSurrogate() -> {
                    if (i + 1 < end && source[i + 1].isLowSurrogate()) {
                        bytes += 4L
                        i++
                    } else {
                        return encodeByteLength(source, start, end)
                    }
                }
                c.isLowSurrogate() -> return encodeByteLength(source, start, end)
                else -> bytes += 3L
            }
            i++
        }
        return bytes
    }

    private fun encodeByteLength(source: CharSequence, start: Int, end: Int): Long {
        val enc = encoder ?: charset.newEncoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
            .also { encoder = it }
        enc.reset()
        val inBuf = CharBuffer.wrap(source, start, end)
        val outBuf = byteBuffer ?: ByteBuffer.allocate(BUFFER_SIZE).also { byteBuffer = it }
        return drain(outBuf) { enc.encode(inBuf, outBuf, true) } +
            drain(outBuf) { enc.flush(outBuf) }
    }

    private inline fun drain(outBuf: Buffer, step: () -> CoderResult): Long {
        var total = 0L
        while (true) {
            outBuf.clear()
            val result = step()
            total += outBuf.position()
            if (result.isUnderflow) return total
            if (!result.isOverflow) result.throwException()
        }
    }

    private companion object {
        const val BUFFER_SIZE = 4096
    }
}

/** 等于 source.subSequence(start, end).isBlank()，但不建 substring */
internal fun CharSequence.isRangeBlank(start: Int, end: Int): Boolean {
    for (i in start until end) {
        if (!this[i].isWhitespace()) return false
    }
    return true
}
