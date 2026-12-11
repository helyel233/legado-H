package io.legado.app.ui.book.source.edit

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.legado.app.R
import io.legado.app.constant.BookSourceType
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.BookInfoRule
import io.legado.app.data.entities.rule.ContentRule
import io.legado.app.data.entities.rule.ExploreRule
import io.legado.app.data.entities.rule.ReviewRule
import io.legado.app.data.entities.rule.SearchRule
import io.legado.app.data.entities.rule.TocRule
import io.legado.app.ui.widget.compose.ComposeTextUndoStack

/** 书源编辑表单字段定义（Tab + 原始字段 key + 文案资源）。 */
internal data class BookSourceFieldSpec(
    val tab: Int,
    val rawKey: String,
    val labelRes: Int,
    val literalLabel: String? = null,
) {
    val id: String get() = BookSourceEditState.fieldId(tab, rawKey)
}

internal val bookSourceFieldSpecs: List<BookSourceFieldSpec> = listOf(
    // 基本信息
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "bookSourceUrl", R.string.source_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "bookSourceName", R.string.source_name),
    BookSourceFieldSpec(
        BookSourceEditState.TAB_BASE,
        "snapshotProtocol",
        R.string.review_download_protocol
    ),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "bookSourceGroup", R.string.source_group),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "bookSourceComment", R.string.comment),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "loginUrl", R.string.login_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "loginUi", R.string.login_ui),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "loginCheckJs", R.string.login_check_js),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "coverDecodeJs", R.string.cover_decode_js),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "bookUrlPattern", R.string.book_url_pattern),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "header", R.string.source_http_header),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "variableComment", R.string.variable_comment),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "concurrentRate", R.string.concurrent_rate),
    BookSourceFieldSpec(BookSourceEditState.TAB_BASE, "jsLib", 0, literalLabel = "jsLib"),

    // 搜索
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "searchUrl", R.string.r_search_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "checkKeyWord", R.string.check_key_word),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "bookList", R.string.r_book_list),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "name", R.string.r_book_name),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "author", R.string.r_author),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "kind", R.string.rule_book_kind),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "wordCount", R.string.rule_word_count),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "lastChapter", R.string.rule_last_chapter),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "intro", R.string.rule_book_intro),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "coverUrl", R.string.rule_cover_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_SEARCH, "bookUrl", R.string.r_book_url),

    // 发现
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "exploreUrl", R.string.r_find_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "bookList", R.string.r_book_list),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "name", R.string.r_book_name),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "author", R.string.r_author),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "kind", R.string.rule_book_kind),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "wordCount", R.string.rule_word_count),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "lastChapter", R.string.rule_last_chapter),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "intro", R.string.rule_book_intro),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "coverUrl", R.string.rule_cover_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_EXPLORE, "bookUrl", R.string.r_book_url),

    // 详情页
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "init", R.string.rule_book_info_init),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "name", R.string.r_book_name),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "author", R.string.r_author),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "kind", R.string.rule_book_kind),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "wordCount", R.string.rule_word_count),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "lastChapter", R.string.rule_last_chapter),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "intro", R.string.rule_book_intro),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "coverUrl", R.string.rule_cover_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "tocUrl", R.string.rule_toc_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "canReName", R.string.rule_can_re_name),
    BookSourceFieldSpec(BookSourceEditState.TAB_INFO, "downloadUrls", R.string.download_url_rule),

    // 目录页
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "preUpdateJs", R.string.pre_update_js),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "chapterList", R.string.rule_chapter_list),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "chapterName", R.string.rule_chapter_name),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "chapterUrl", R.string.rule_chapter_url),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "formatJs", R.string.format_js_rule),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "isVolume", R.string.rule_is_volume),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "updateTime", R.string.rule_update_time),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "isVip", R.string.rule_is_vip),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "isPay", R.string.rule_is_pay),
    BookSourceFieldSpec(BookSourceEditState.TAB_TOC, "nextTocUrl", R.string.rule_next_toc_url),

    // 正文页
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "content", R.string.rule_book_content),
    BookSourceFieldSpec(
        BookSourceEditState.TAB_CONTENT,
        "nextContentUrl",
        R.string.rule_next_content
    ),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "subContent", R.string.rule_sub_content),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "replaceRegex", R.string.rule_replace_regex),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "title", R.string.rule_chapter_name),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "sourceRegex", R.string.rule_source_regex),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "imageStyle", R.string.rule_image_style),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "imageDecode", R.string.rule_image_decode),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "webJs", R.string.rule_web_js),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "payAction", R.string.rule_pay_action),
    BookSourceFieldSpec(BookSourceEditState.TAB_CONTENT, "callBackJs", R.string.rule_call_back),
)

/**
 * 书源编辑表单的纯状态层（无 Android Context 依赖，便于单元测试直接校验）。
 *
 * 使用 `$tab:$rawKey` 作为字段唯一键，避免搜索/发现/详情三个 Tab 的同名规则键互相覆盖。
 */
internal data class BookSourceEditState(
    val fields: Map<String, TextFieldValue> = emptyMap(),
    val undo: ComposeTextUndoStack = ComposeTextUndoStack(),
    val enabled: Boolean = true,
    val enabledExplore: Boolean = true,
    val enabledCookieJar: Boolean = true,
    val bookSourceType: Int = BookSourceType.default,
    val eventListener: Boolean = false,
    val customButton: Boolean = false,
    val selectedTab: Int = TAB_BASE,
    val focusedFieldKey: String? = null,
) {

    fun text(fieldId: String): String = fields[fieldId]?.text.orEmpty()

    fun text(tab: Int, rawKey: String): String = text(fieldId(tab, rawKey))

    fun focus(fieldId: String?): BookSourceEditState = copy(focusedFieldKey = fieldId)

    fun selectTab(index: Int): BookSourceEditState = copy(
        selectedTab = index,
        focusedFieldKey = null
    )

    fun updateField(fieldId: String, value: TextFieldValue): BookSourceEditState {
        val previous = fields[fieldId] ?: TextFieldValue("")
        if (previous.text == value.text) {
            return copy(fields = fields + (fieldId to value), focusedFieldKey = fieldId)
        }
        return copy(
            fields = fields + (fieldId to value),
            undo = undo.push(fieldId, previous),
            focusedFieldKey = fieldId
        )
    }

    /** 在当前字段光标/选区处插入文本（快捷符号条、帮助动作共用）。 */
    fun insertTextAtFocus(fieldId: String, insert: String): BookSourceEditState {
        val current = fields[fieldId] ?: TextFieldValue("")
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(start, current.text.length)
        val text = current.text.replaceRange(start, end, insert)
        return updateField(fieldId, TextFieldValue(text, selection = TextRange(start + insert.length)))
    }

    fun canUndoFocused(): Boolean = focusedFieldKey?.let { undo.canUndo(it) } == true

    fun canRedoFocused(): Boolean = focusedFieldKey?.let { undo.canRedo(it) } == true

    fun undoFocused(): BookSourceEditState {
        val key = focusedFieldKey ?: return this
        val (stack, restored) = undo.undo(key, fields[key] ?: TextFieldValue(""))
        if (restored == null) return this
        return copy(fields = fields + (key to restored), undo = stack)
    }

    fun redoFocused(): BookSourceEditState {
        val key = focusedFieldKey ?: return this
        val (stack, restored) = undo.redo(key, fields[key] ?: TextFieldValue(""))
        if (restored == null) return this
        return copy(fields = fields + (key to restored), undo = stack)
    }

    fun toBookSource(
        base: BookSource,
        ruleComplete: (rule: String?, preRule: String?, type: Int) -> String?,
    ): BookSource {
        val source = base.copy()
        source.enabled = enabled
        source.enabledExplore = enabledExplore
        source.enabledCookieJar = enabledCookieJar
        source.bookSourceType = bookSourceType
        source.eventListener = eventListener
        source.customButton = customButton

        fun value(tab: Int, rawKey: String): String? =
            text(tab, rawKey).takeIf { it.isNotBlank() }

        // 基本信息
        source.bookSourceUrl = value(TAB_BASE, "bookSourceUrl") ?: ""
        source.bookSourceName = value(TAB_BASE, "bookSourceName") ?: ""
        val protocol = value(TAB_BASE, "snapshotProtocol")?.trim().orEmpty()
        require(protocol.isEmpty() || protocol == "idea_comment") { "未知评论数据协议：$protocol" }
        source.ruleReview = (source.ruleReview ?: ReviewRule()).copy(snapshotProtocol = protocol)
        source.bookSourceGroup = value(TAB_BASE, "bookSourceGroup")
        source.bookSourceComment = value(TAB_BASE, "bookSourceComment")
        source.loginUrl = value(TAB_BASE, "loginUrl")
        source.loginUi = value(TAB_BASE, "loginUi")
        source.loginCheckJs = value(TAB_BASE, "loginCheckJs")
        source.coverDecodeJs = value(TAB_BASE, "coverDecodeJs")
        source.bookUrlPattern = value(TAB_BASE, "bookUrlPattern")
        source.header = value(TAB_BASE, "header")
        source.variableComment = value(TAB_BASE, "variableComment")
        source.concurrentRate = value(TAB_BASE, "concurrentRate")
        source.jsLib = value(TAB_BASE, "jsLib")

        // 搜索
        val searchList = value(TAB_SEARCH, "bookList")
        source.searchUrl = value(TAB_SEARCH, "searchUrl")
        source.ruleSearch = SearchRule(
            checkKeyWord = value(TAB_SEARCH, "checkKeyWord"),
            bookList = searchList,
            name = ruleComplete(value(TAB_SEARCH, "name"), searchList, 1),
            author = ruleComplete(value(TAB_SEARCH, "author"), searchList, 1),
            kind = ruleComplete(value(TAB_SEARCH, "kind"), searchList, 1),
            wordCount = ruleComplete(value(TAB_SEARCH, "wordCount"), searchList, 1),
            lastChapter = ruleComplete(value(TAB_SEARCH, "lastChapter"), searchList, 1),
            intro = ruleComplete(value(TAB_SEARCH, "intro"), searchList, 1),
            coverUrl = ruleComplete(value(TAB_SEARCH, "coverUrl"), searchList, 3),
            bookUrl = ruleComplete(value(TAB_SEARCH, "bookUrl"), searchList, 2),
        )

        // 发现
        val exploreList = value(TAB_EXPLORE, "bookList")
        source.exploreUrl = value(TAB_EXPLORE, "exploreUrl")
        source.ruleExplore = ExploreRule(
            bookList = exploreList,
            name = ruleComplete(value(TAB_EXPLORE, "name"), exploreList, 1),
            author = ruleComplete(value(TAB_EXPLORE, "author"), exploreList, 1),
            kind = ruleComplete(value(TAB_EXPLORE, "kind"), exploreList, 1),
            wordCount = ruleComplete(value(TAB_EXPLORE, "wordCount"), exploreList, 1),
            lastChapter = ruleComplete(value(TAB_EXPLORE, "lastChapter"), exploreList, 1),
            intro = ruleComplete(value(TAB_EXPLORE, "intro"), exploreList, 1),
            coverUrl = ruleComplete(value(TAB_EXPLORE, "coverUrl"), exploreList, 3),
            bookUrl = ruleComplete(value(TAB_EXPLORE, "bookUrl"), exploreList, 2),
        )

        // 详情页
        val initRule = value(TAB_INFO, "init")
        source.ruleBookInfo = BookInfoRule(
            init = initRule,
            name = ruleComplete(value(TAB_INFO, "name"), initRule, 1),
            author = ruleComplete(value(TAB_INFO, "author"), initRule, 1),
            kind = ruleComplete(value(TAB_INFO, "kind"), initRule, 1),
            wordCount = ruleComplete(value(TAB_INFO, "wordCount"), initRule, 1),
            lastChapter = ruleComplete(value(TAB_INFO, "lastChapter"), initRule, 1),
            intro = ruleComplete(value(TAB_INFO, "intro"), initRule, 1),
            coverUrl = ruleComplete(value(TAB_INFO, "coverUrl"), initRule, 3),
            tocUrl = ruleComplete(value(TAB_INFO, "tocUrl"), initRule, 2),
            canReName = value(TAB_INFO, "canReName"),
            downloadUrls = ruleComplete(value(TAB_INFO, "downloadUrls"), initRule, 1),
        )

        // 目录页
        val chapterList = value(TAB_TOC, "chapterList")
        source.ruleToc = TocRule(
            preUpdateJs = value(TAB_TOC, "preUpdateJs"),
            chapterList = chapterList,
            chapterName = ruleComplete(value(TAB_TOC, "chapterName"), chapterList, 1),
            chapterUrl = ruleComplete(value(TAB_TOC, "chapterUrl"), chapterList, 2),
            formatJs = value(TAB_TOC, "formatJs"),
            isVolume = value(TAB_TOC, "isVolume"),
            updateTime = value(TAB_TOC, "updateTime"),
            isVip = value(TAB_TOC, "isVip"),
            isPay = value(TAB_TOC, "isPay"),
            nextTocUrl = ruleComplete(value(TAB_TOC, "nextTocUrl"), chapterList, 2),
        )

        // 正文页
        source.ruleContent = ContentRule(
            content = ruleComplete(value(TAB_CONTENT, "content"), null, 1),
            nextContentUrl = ruleComplete(value(TAB_CONTENT, "nextContentUrl"), null, 2),
            subContent = ruleComplete(value(TAB_CONTENT, "subContent"), null, 1),
            replaceRegex = value(TAB_CONTENT, "replaceRegex"),
            title = ruleComplete(value(TAB_CONTENT, "title"), null, 1),
            sourceRegex = value(TAB_CONTENT, "sourceRegex"),
            imageStyle = value(TAB_CONTENT, "imageStyle"),
            imageDecode = value(TAB_CONTENT, "imageDecode"),
            webJs = value(TAB_CONTENT, "webJs"),
            payAction = value(TAB_CONTENT, "payAction"),
            callBackJs = value(TAB_CONTENT, "callBackJs"),
        )

        return source
    }

    companion object {
        const val TAB_BASE = 0
        const val TAB_SEARCH = 1
        const val TAB_EXPLORE = 2
        const val TAB_INFO = 3
        const val TAB_TOC = 4
        const val TAB_CONTENT = 5

        fun fieldId(tab: Int, rawKey: String): String = "$tab:$rawKey"

        fun fromSource(source: BookSource): BookSourceEditState {
            val sr = source.getSearchRule()
            val er = source.getExploreRule()
            val ir = source.getBookInfoRule()
            val tr = source.getTocRule()
            val cr = source.getContentRule()
            val normalizedType = when (source.bookSourceType) {
                BookSourceType.video,
                BookSourceType.file,
                BookSourceType.image,
                BookSourceType.audio,
                -> source.bookSourceType

                else -> BookSourceType.default
            }
            return BookSourceEditState(
                fields = mapOf(
                    // 基本信息
                    fieldId(TAB_BASE, "bookSourceUrl") to of(source.bookSourceUrl),
                    fieldId(TAB_BASE, "bookSourceName") to of(source.bookSourceName),
                    fieldId(TAB_BASE, "snapshotProtocol") to of(source.ruleReview?.snapshotProtocol),
                    fieldId(TAB_BASE, "bookSourceGroup") to of(source.bookSourceGroup),
                    fieldId(TAB_BASE, "bookSourceComment") to of(source.bookSourceComment),
                    fieldId(TAB_BASE, "loginUrl") to of(source.loginUrl),
                    fieldId(TAB_BASE, "loginUi") to of(source.loginUi),
                    fieldId(TAB_BASE, "loginCheckJs") to of(source.loginCheckJs),
                    fieldId(TAB_BASE, "coverDecodeJs") to of(source.coverDecodeJs),
                    fieldId(TAB_BASE, "bookUrlPattern") to of(source.bookUrlPattern),
                    fieldId(TAB_BASE, "header") to of(source.header),
                    fieldId(TAB_BASE, "variableComment") to of(source.variableComment),
                    fieldId(TAB_BASE, "concurrentRate") to of(source.concurrentRate),
                    fieldId(TAB_BASE, "jsLib") to of(source.jsLib),

                    // 搜索
                    fieldId(TAB_SEARCH, "searchUrl") to of(source.searchUrl),
                    fieldId(TAB_SEARCH, "checkKeyWord") to of(sr.checkKeyWord),
                    fieldId(TAB_SEARCH, "bookList") to of(sr.bookList),
                    fieldId(TAB_SEARCH, "name") to of(sr.name),
                    fieldId(TAB_SEARCH, "author") to of(sr.author),
                    fieldId(TAB_SEARCH, "kind") to of(sr.kind),
                    fieldId(TAB_SEARCH, "wordCount") to of(sr.wordCount),
                    fieldId(TAB_SEARCH, "lastChapter") to of(sr.lastChapter),
                    fieldId(TAB_SEARCH, "intro") to of(sr.intro),
                    fieldId(TAB_SEARCH, "coverUrl") to of(sr.coverUrl),
                    fieldId(TAB_SEARCH, "bookUrl") to of(sr.bookUrl),

                    // 发现
                    fieldId(TAB_EXPLORE, "exploreUrl") to of(source.exploreUrl),
                    fieldId(TAB_EXPLORE, "bookList") to of(er.bookList),
                    fieldId(TAB_EXPLORE, "name") to of(er.name),
                    fieldId(TAB_EXPLORE, "author") to of(er.author),
                    fieldId(TAB_EXPLORE, "kind") to of(er.kind),
                    fieldId(TAB_EXPLORE, "wordCount") to of(er.wordCount),
                    fieldId(TAB_EXPLORE, "lastChapter") to of(er.lastChapter),
                    fieldId(TAB_EXPLORE, "intro") to of(er.intro),
                    fieldId(TAB_EXPLORE, "coverUrl") to of(er.coverUrl),
                    fieldId(TAB_EXPLORE, "bookUrl") to of(er.bookUrl),

                    // 详情页
                    fieldId(TAB_INFO, "init") to of(ir.init),
                    fieldId(TAB_INFO, "name") to of(ir.name),
                    fieldId(TAB_INFO, "author") to of(ir.author),
                    fieldId(TAB_INFO, "kind") to of(ir.kind),
                    fieldId(TAB_INFO, "wordCount") to of(ir.wordCount),
                    fieldId(TAB_INFO, "lastChapter") to of(ir.lastChapter),
                    fieldId(TAB_INFO, "intro") to of(ir.intro),
                    fieldId(TAB_INFO, "coverUrl") to of(ir.coverUrl),
                    fieldId(TAB_INFO, "tocUrl") to of(ir.tocUrl),
                    fieldId(TAB_INFO, "canReName") to of(ir.canReName),
                    fieldId(TAB_INFO, "downloadUrls") to of(ir.downloadUrls),

                    // 目录页
                    fieldId(TAB_TOC, "preUpdateJs") to of(tr.preUpdateJs),
                    fieldId(TAB_TOC, "chapterList") to of(tr.chapterList),
                    fieldId(TAB_TOC, "chapterName") to of(tr.chapterName),
                    fieldId(TAB_TOC, "chapterUrl") to of(tr.chapterUrl),
                    fieldId(TAB_TOC, "formatJs") to of(tr.formatJs),
                    fieldId(TAB_TOC, "isVolume") to of(tr.isVolume),
                    fieldId(TAB_TOC, "updateTime") to of(tr.updateTime),
                    fieldId(TAB_TOC, "isVip") to of(tr.isVip),
                    fieldId(TAB_TOC, "isPay") to of(tr.isPay),
                    fieldId(TAB_TOC, "nextTocUrl") to of(tr.nextTocUrl),

                    // 正文页
                    fieldId(TAB_CONTENT, "content") to of(cr.content),
                    fieldId(TAB_CONTENT, "nextContentUrl") to of(cr.nextContentUrl),
                    fieldId(TAB_CONTENT, "subContent") to of(cr.subContent),
                    fieldId(TAB_CONTENT, "replaceRegex") to of(cr.replaceRegex),
                    fieldId(TAB_CONTENT, "title") to of(cr.title),
                    fieldId(TAB_CONTENT, "sourceRegex") to of(cr.sourceRegex),
                    fieldId(TAB_CONTENT, "imageStyle") to of(cr.imageStyle),
                    fieldId(TAB_CONTENT, "imageDecode") to of(cr.imageDecode),
                    fieldId(TAB_CONTENT, "webJs") to of(cr.webJs),
                    fieldId(TAB_CONTENT, "payAction") to of(cr.payAction),
                    fieldId(TAB_CONTENT, "callBackJs") to of(cr.callBackJs),
                ),
                enabled = source.enabled,
                enabledExplore = source.enabledExplore,
                enabledCookieJar = source.enabledCookieJar ?: false,
                bookSourceType = normalizedType,
                eventListener = source.eventListener,
                customButton = source.customButton,
            )
        }

        private fun of(value: String?): TextFieldValue = TextFieldValue(value.orEmpty())
    }
}
