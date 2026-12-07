package io.legado.app.help.book

import io.legado.app.utils.StringUtils
import org.apache.commons.text.similarity.JaccardSimilarity
import java.util.regex.Pattern

/**
 * 章节标题归一化与相似度，供目录刷新定位当前章节与跨书源缓存匹配共用。
 */
internal object ChapterTitleMatcher {

    private val jaccardSimilarity by lazy {
        JaccardSimilarity()
    }

    private val chapterNamePattern1 by lazy {
        Pattern.compile(
            ".*?第([\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)[章节篇回集话]",
        )
    }

    @Suppress("RegExpSimplifiable")
    private val chapterNamePattern2 by lazy {
        Pattern.compile(
            "^(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+[,:、])*([\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)(?:[,:、]|\\.[^\\d])",
        )
    }

    private val regexA by lazy {
        "\\s".toRegex()
    }

    private val regexOther by lazy {
        // 所有非字母数字中日韩文字 CJK区+扩展A-F区
        @Suppress("RegExpDuplicateCharacterInClass")
        "[^\\w\\u4E00-\\u9FEF〇\\u3400-\\u4DBF\\u20000-\\u2A6DF\\u2A700-\\u2EBEF]".toRegex()
    }

    @Suppress("RegExpUnnecessaryNonCapturingGroup", "RegExpSimplifiable")
    private val regexB by lazy {
        // 章节序号，排除处于结尾的状况，避免将章节名替换为空字串
        "^.*?第(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)[章节篇回集话](?!$)|^(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+[,:、])*(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)(?:[,:、](?!$)|\\.(?=[^\\d]))".toRegex()
    }

    private val regexC by lazy {
        // 前后附加内容，整个章节名都在括号中时只剔除首尾括号，避免将章节名替换为空字串
        "(?!^)(?:[〖【《〔\\[{(][^〖【《〔\\[{()〕》】〗\\]}]+)?[)〕》】〗\\]}]$|^[〖【《〔\\[{(](?:[^〖【《〔\\[{()〕》】〗\\]}]+[〕》】〗\\]})])?(?!$)".toRegex()
    }

    /** 解析章节序号，无法解析时返回 -1 */
    fun chapterNum(chapterName: String?): Int {
        chapterName ?: return -1
        val chapterName1 = StringUtils.fullToHalf(chapterName).replace(regexA, "")
        return StringUtils.stringToInt(
            (
                chapterNamePattern1.matcher(chapterName1).takeIf { it.find() }
                    ?: chapterNamePattern2.matcher(chapterName1).takeIf { it.find() }
                )?.group(1)
                ?: "-1",
        )
    }

    /** 去掉序号与括号附加内容后的章节名，已转为半角并剔除标点 */
    fun pureName(chapterName: String?): String = if (chapterName == null) {
        ""
    } else {
        StringUtils.fullToHalf(chapterName)
            .replace(regexA, "")
            .replace(regexB, "")
            .replace(regexC, "")
            .replace(regexOther, "")
    }

    /** 两个标题的相似度（0~1），按纯章节名做 Jaccard 比较 */
    fun similarity(chapterNameA: String?, chapterNameB: String?): Double =
        pureSimilarity(pureName(chapterNameA), pureName(chapterNameB))

    /** 两个已归一化纯章节名的相似度（0~1） */
    fun pureSimilarity(pureNameA: String, pureNameB: String): Double =
        jaccardSimilarity.apply(pureNameA, pureNameB)
}
