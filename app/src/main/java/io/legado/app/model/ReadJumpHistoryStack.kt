package io.legado.app.model

data class ReadJumpAnchor(
    val chapterIndex: Int,
    val chapterPos: Int,
    val label: String = ""
)

class ReadJumpHistoryStack(private val maxSize: Int = 20) {

    private val entries = ArrayDeque<ReadJumpAnchor>()

    val size: Int
        get() = entries.size

    val isEmpty: Boolean
        get() = entries.isEmpty()

    fun push(anchor: ReadJumpAnchor): Boolean {
        if (maxSize <= 0) return false
        val top = entries.lastOrNull()
        if (top != null && top.chapterIndex == anchor.chapterIndex && top.chapterPos == anchor.chapterPos) {
            return false
        }
        while (entries.size >= maxSize) {
            entries.removeFirst()
        }
        entries.addLast(anchor)
        return true
    }

    fun pop(): ReadJumpAnchor? = entries.removeLastOrNull()

    fun peek(): ReadJumpAnchor? = entries.lastOrNull()

    fun clear() {
        entries.clear()
    }
}
