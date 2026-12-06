package io.legado.app.ui.book.read.page.provider

import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.text.Layout
import android.text.TextPaint
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.max

internal data class ZhLineBreakResult(
    val lineStart: IntArray,
    val lineWidth: FloatArray,
    val lineCount: Int
)

internal fun computeZhLineBreaks(
    words: List<String>,
    widths: List<Float>,
    width: Int,
    cnCharWidth: Float,
    indentSize: Int
): ZhLineBreakResult {
    val defaultCapacity = 10
    var lineStart = IntArray(defaultCapacity)
    var lineWidth = FloatArray(defaultCapacity)

    fun ensureLineCapacity(targetLine: Int) {
        if (lineStart.size <= targetLine + 1) {
            val newSize = maxOf(targetLine + 2, lineStart.size + defaultCapacity)
            lineStart = lineStart.copyOf(newSize)
            lineWidth = lineWidth.copyOf(newSize)
        }
    }

    fun inCompressible(charWidth: Float): Boolean = charWidth < cnCharWidth

    var indentWordCount = 0
    var indentChars = 0
    while (indentWordCount < words.size && indentChars < indentSize) {
        indentChars += words[indentWordCount].length
        indentWordCount++
    }

    var line = 0
    var lineW = 0f
    var cwPre = 0f
    var length = 0
    var lineStartWordIndex = 0

    words.forEachIndexed { index, s ->
        val cw = widths[index]
        var breakMod: ZhLayout.BreakMod
        var breakLine = false
        lineW += cw
        var offset = 0f
        var breakCharCnt = 0
        var nextLineStartWordIndex = lineStartWordIndex

        if (lineW > width) {
            if (index == lineStartWordIndex) {
                offset = 0f
                ensureLineCapacity(line)
                lineStart[line + 1] = length + s.length
                breakCharCnt = 0
                nextLineStartWordIndex = index + 1
            } else {
                /*禁止在行尾的标点处理*/
                breakMod = if (index >= 1 && ZhLayout.prePanc.contains(words[index - 1])) {
                    if (index >= 2 && ZhLayout.prePanc.contains(words[index - 2])) ZhLayout.BreakMod.CPS_2//如果后面还有一个禁首标点则异常
                    else ZhLayout.BreakMod.BREAK_ONE_CHAR //无异常场景
                }
                /*禁止在行首的标点处理*/
                else if (ZhLayout.postPanc.contains(words[index])) {
                    if (index >= 1 && ZhLayout.postPanc.contains(words[index - 1])) ZhLayout.BreakMod.CPS_1//如果后面还有一个禁首标点则异常，不过三个连续行尾标点的用法不通用
                    else if (index >= 2 && ZhLayout.prePanc.contains(words[index - 2])) ZhLayout.BreakMod.CPS_3//如果后面还有一个禁首标点则异常
                    else ZhLayout.BreakMod.BREAK_ONE_CHAR //无异常场景
                } else {
                    ZhLayout.BreakMod.NORMAL //无异常场景
                }

                /*判断上述逻辑解决不了的特殊情况*/
                var reCheck = false
                var breakIndex = 0
                if (breakMod == ZhLayout.BreakMod.CPS_1 &&
                    (inCompressible(widths[index]) || inCompressible(widths[index - 1]))
                ) reCheck = true
                if (breakMod == ZhLayout.BreakMod.CPS_2 &&
                    (inCompressible(widths[index - 1]) || inCompressible(widths[index - 2]))
                ) reCheck = true
                if (breakMod == ZhLayout.BreakMod.CPS_3 &&
                    (inCompressible(widths[index]) || inCompressible(widths[index - 2]))
                ) reCheck = true
                if (breakMod > ZhLayout.BreakMod.BREAK_MORE_CHAR
                    && index < words.lastIndex && ZhLayout.postPanc.contains(words[index + 1])
                ) reCheck = true

                /*特殊标点使用难保证显示效果，所以不考虑间隔，直接查找到能满足条件的分割字*/
                var breakLength = 0
                if (reCheck && index > 2) {
                    val startPos = if (line == 0) indentWordCount else lineStartWordIndex
                    breakMod = ZhLayout.BreakMod.NORMAL
                    for (i in index downTo (startPos + 1)) {
                        if (i == index) {
                            breakIndex = 0
                            cwPre = 0f
                        } else {
                            breakIndex++
                            breakLength += words[i].length
                            cwPre += widths[i]
                        }
                        if (!ZhLayout.postPanc.contains(words[i]) && !ZhLayout.prePanc.contains(words[i - 1])) {
                            breakMod = ZhLayout.BreakMod.BREAK_MORE_CHAR
                            break
                        }
                    }
                }
                if (breakMod == ZhLayout.BreakMod.BREAK_ONE_CHAR && index <= lineStartWordIndex) {
                    breakMod = ZhLayout.BreakMod.NORMAL
                }

                ensureLineCapacity(line)
                when (breakMod) {
                    ZhLayout.BreakMod.NORMAL -> {//模式0 正常断行
                        offset = cw
                        lineStart[line + 1] = length
                        breakCharCnt = 1
                        nextLineStartWordIndex = index
                    }

                    ZhLayout.BreakMod.BREAK_ONE_CHAR -> {//模式1 当前行下移一个字
                        offset = cw + cwPre
                        lineStart[line + 1] = length - words[index - 1].length
                        breakCharCnt = 2
                        nextLineStartWordIndex = index - 1
                    }

                    ZhLayout.BreakMod.BREAK_MORE_CHAR -> {//模式2 当前行下移多个字
                        offset = cw + cwPre
                        lineStart[line + 1] = length - breakLength
                        breakCharCnt = breakIndex + 1
                        nextLineStartWordIndex = index - breakIndex
                    }

                    ZhLayout.BreakMod.CPS_1 -> {//模式3 两个后置标点压缩
                        offset = 0f
                        lineStart[line + 1] = length + s.length
                        breakCharCnt = 0
                        nextLineStartWordIndex = index + 1
                    }

                    ZhLayout.BreakMod.CPS_2 -> { //模式4 前置标点压缩+前置标点压缩+字
                        offset = 0f
                        lineStart[line + 1] = length + s.length
                        breakCharCnt = 0
                        nextLineStartWordIndex = index + 1
                    }

                    ZhLayout.BreakMod.CPS_3 -> {//模式5 前置标点压缩+字+后置标点压缩
                        offset = 0f
                        lineStart[line + 1] = length + s.length
                        breakCharCnt = 0
                        nextLineStartWordIndex = index + 1
                    }
                }
            }
            breakLine = true
        }

        /*当前行写满情况下的断行*/
        if (breakLine) {
            ensureLineCapacity(line)
            lineWidth[line] = lineW - offset
            lineW = offset
            lineStartWordIndex = nextLineStartWordIndex
            ++line
        }
        /*已到最后一个字符*/
        if (words.lastIndex == index) {
            if (!breakLine) {
                offset = 0f
                ensureLineCapacity(line)
                lineStart[line + 1] = length + s.length
                lineWidth[line] = lineW - offset
                lineW = offset
                ++line
            }
            /*写满断行、段落末尾、且需要下移字符，这种特殊情况下要额外多一行*/
            else if (breakCharCnt > 0) {
                ensureLineCapacity(line)
                lineStart[line + 1] = length + s.length
                lineWidth[line] = lineW
                ++line
            }
        }
        length += s.length
        cwPre = cw
    }

    return ZhLineBreakResult(lineStart = lineStart, lineWidth = lineWidth, lineCount = line)
}

/**
 * 针对中文的断行排版处理-by hoodie13
 * 因为StaticLayout对标点处理不符合国人习惯，继承Layout
 * */
@Suppress("MemberVisibilityCanBePrivate", "unused")
class ZhLayout(
    text: CharSequence,
    textPaint: TextPaint,
    width: Int,
    words: List<String>,
    widths: List<Float>,
    indentSize: Int
) : Layout(text, textPaint, width, Alignment.ALIGN_NORMAL, 0f, 0f) {
    companion object {
        internal val postPanc = hashSetOf(
            "，", "。", "：", "？", "！", "、", "”", "’", "）", "》", "}",
            "】", ")", ">", "]", ",", ".", "?", "!", ":", "」", "；", ";",
            "…", "—", "·", "～", "〉", "』", "〕", "〗"
        )
        internal val prePanc = hashSetOf(
            "“", "（", "《", "【", "‘", "(", "<", "[", "{", "「",
            "〈", "『", "〔", "〖"
        )
        private val cnCharWidthCache = Collections.synchronizedMap(WeakHashMap<Paint, Float>())

        fun getCnCharWidth(paint: Paint): Float {
            synchronized(cnCharWidthCache) {
                cnCharWidthCache[paint]?.let { return it }
            }
            val measured = measureDesiredWidth("我", paint)
            return synchronized(cnCharWidthCache) {
                cnCharWidthCache.getOrPut(paint) { measured }
            }
        }

        private fun measureDesiredWidth(string: String, paint: Paint): Float {
            var width = paint.measureText(string)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                width += paint.letterSpacing * paint.textSize
            }
            return width
        }
    }

    var lineStart: IntArray
    var lineWidth: FloatArray
    private var lineCount: Int
    private val curPaint = textPaint
    private val cnCharWidth = getCnCharWidth(textPaint)

    enum class BreakMod { NORMAL, BREAK_ONE_CHAR, BREAK_MORE_CHAR, CPS_1, CPS_2, CPS_3, }
    class Locate {
        var start: Float = 0f
        var end: Float = 0f
    }

    class Interval {
        var total: Float = 0f
        var single: Float = 0f
    }

    init {
        val result = computeZhLineBreaks(words, widths, width, cnCharWidth, indentSize)
        lineStart = result.lineStart
        lineWidth = result.lineWidth
        lineCount = result.lineCount
    }

    private fun isPostPanc(string: String): Boolean {
        return postPanc.contains(string)
    }

    private fun isPrePanc(string: String): Boolean {
        return prePanc.contains(string)
    }

    private fun inCompressible(width: Float): Boolean {
        return width < cnCharWidth
    }

    private val gap = (cnCharWidth / 12.75).toFloat()


    fun getDesiredWidth(string: String, paint: TextPaint): Float {
        return measureDesiredWidth(string, paint)
    }

    override fun getLineCount(): Int {
        return lineCount
    }

    override fun getLineTop(line: Int): Int {
        return 0
    }

    override fun getLineDescent(line: Int): Int {
        return 0
    }

    override fun getLineStart(line: Int): Int {
        return lineStart[line]
    }

    override fun getParagraphDirection(line: Int): Int {
        return 0
    }

    override fun getLineContainsTab(line: Int): Boolean {
        return true
    }

    override fun getLineDirections(line: Int): Directions? {
        return null
    }

    override fun getTopPadding(): Int {
        return 0
    }

    override fun getBottomPadding(): Int {
        return 0
    }

    override fun getLineWidth(line: Int): Float {
        return lineWidth[line]
    }

    override fun getEllipsisStart(line: Int): Int {
        return 0
    }

    override fun getEllipsisCount(line: Int): Int {
        return 0
    }

}