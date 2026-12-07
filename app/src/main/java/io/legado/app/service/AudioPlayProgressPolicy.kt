package io.legado.app.service

internal object AudioPlayProgressPolicy {

    fun validDurationMs(duration: Long): Int? =
        duration.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt()

    fun seekPosition(position: Int, isSeekable: Boolean): Int? =
        position.takeIf { isSeekable }
}
