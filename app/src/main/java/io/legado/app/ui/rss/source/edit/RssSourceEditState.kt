package io.legado.app.ui.rss.source.edit

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.legado.app.data.entities.RssSource
import io.legado.app.ui.widget.compose.ComposeTextUndoStack

/**
 * 订阅源编辑表单的纯状态层。
 *
 * 字段键与原 `RssSourceEditActivity` 的 `EditEntity.key` 一一对应，映射语义完全照搬
 * `upSourceView` / `getRssSource`：空白串写回实体时归 `null`，只有
 * `sourceName` / `sourceUrl` / `sourceIcon` 归 `""`（这三个是实体的必填列）。
 */
internal data class RssSourceEditState(
    val fields: Map<String, TextFieldValue> = emptyMap(),
    val undo: ComposeTextUndoStack = ComposeTextUndoStack(),
    val enabled: Boolean = true,
    val singleUrl: Boolean = false,
    val enabledCookieJar: Boolean = false,
    val preload: Boolean = false,
    val type: Int = 0,
    val articleStyle: Int = 0,
    val enableJs: Boolean = true,
    val loadWithBaseUrl: Boolean = true,
    val showWebLog: Boolean = false,
    val cacheFirst: Boolean = false,
    val selectedTab: Int = 0,
    val focusedFieldKey: String? = null,
) {

    fun text(key: String): String = fields[key]?.text.orEmpty()

    fun focus(key: String?): RssSourceEditState = copy(focusedFieldKey = key)

    fun selectTab(index: Int): RssSourceEditState = copy(
        selectedTab = index,
        // 切 Tab 时原页面会清焦点，撤销/重做按钮随之禁用
        focusedFieldKey = null
    )

    fun updateField(key: String, value: TextFieldValue): RssSourceEditState {
        val previous = fields[key] ?: TextFieldValue("")
        if (previous.text == value.text) {
            return copy(fields = fields + (key to value), focusedFieldKey = key)
        }
        return copy(
            fields = fields + (key to value),
            undo = undo.push(key, previous),
            focusedFieldKey = key
        )
    }

    /** 在光标/选区处插入文本（快捷符号条与全屏编辑回写共用）。 */
    fun insertTextAtFocus(key: String, insert: String): RssSourceEditState {
        val current = fields[key] ?: TextFieldValue("")
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(start, current.text.length)
        val text = current.text.replaceRange(start, end, insert)
        return updateField(key, TextFieldValue(text, selection = TextRange(start + insert.length)))
    }

    fun canUndoFocused(): Boolean = focusedFieldKey?.let { undo.canUndo(it) } == true

    fun canRedoFocused(): Boolean = focusedFieldKey?.let { undo.canRedo(it) } == true

    fun undoFocused(): RssSourceEditState {
        val key = focusedFieldKey ?: return this
        val (stack, restored) = undo.undo(key, fields[key] ?: TextFieldValue(""))
        if (restored == null) return this
        return copy(fields = fields + (key to restored), undo = stack)
    }

    fun redoFocused(): RssSourceEditState {
        val key = focusedFieldKey ?: return this
        val (stack, restored) = undo.redo(key, fields[key] ?: TextFieldValue(""))
        if (restored == null) return this
        return copy(fields = fields + (key to restored), undo = stack)
    }

    fun checkBoxValue(key: String): Boolean = when (key) {
        "enableJs" -> enableJs
        "loadWithBaseUrl" -> loadWithBaseUrl
        "showWebLog" -> showWebLog
        "cacheFirst" -> cacheFirst
        else -> false
    }

    fun withCheckBox(key: String, value: Boolean): RssSourceEditState = when (key) {
        "enableJs" -> copy(enableJs = value)
        "loadWithBaseUrl" -> copy(loadWithBaseUrl = value)
        "showWebLog" -> copy(showWebLog = value)
        "cacheFirst" -> copy(cacheFirst = value)
        else -> this
    }

    fun toRssSource(
        base: RssSource,
        ruleComplete: (String?, String?, Int) -> String?,
    ): RssSource {
        val source = base.copy()
        source.enabled = enabled
        source.singleUrl = singleUrl
        source.enabledCookieJar = enabledCookieJar
        source.preload = preload
        source.type = type
        source.articleStyle = articleStyle

        fun value(key: String): String? = text(key).takeIf { it.isNotBlank() }

        source.sourceName = value("sourceName") ?: ""
        source.sourceUrl = value("sourceUrl") ?: ""
        source.sourceIcon = value("sourceIcon") ?: ""
        source.sourceGroup = value("sourceGroup")
        source.sourceComment = value("sourceComment")
        source.searchUrl = value("searchUrl")
        source.sortUrl = value("sortUrl")
        source.loginUrl = value("loginUrl")
        source.loginUi = value("loginUi")
        source.loginCheckJs = value("loginCheckJs")
        source.coverDecodeJs = value("coverDecodeJs")
        source.header = value("header")
        source.variableComment = value("variableComment")
        source.concurrentRate = value("concurrentRate")
        source.jsLib = value("jsLib")

        source.startHtml = value("startHtml")
        source.startStyle = value("startStyle")
        source.startJs = value("startJs")
        source.preloadJs = value("preloadJs")

        val articles = value("ruleArticles")
        source.ruleArticles = articles
        source.ruleNextPage = ruleComplete(value("ruleNextPage"), articles, 2)
        source.ruleTitle = ruleComplete(value("ruleTitle"), articles, 1)
        source.rulePubDate = ruleComplete(value("rulePubDate"), articles, 1)
        source.ruleDescription = ruleComplete(value("ruleDescription"), articles, 1)
        source.ruleImage = ruleComplete(value("ruleImage"), articles, 3)
        source.ruleLink = ruleComplete(value("ruleLink"), articles, 1)

        source.enableJs = enableJs
        source.loadWithBaseUrl = loadWithBaseUrl
        source.showWebLog = showWebLog
        source.cacheFirst = cacheFirst
        source.ruleContent = ruleComplete(value("ruleContent"), articles, 1)
        source.style = value("style")
        source.injectJs = value("injectJs")
        source.contentWhitelist = value("contentWhitelist")
        source.contentBlacklist = value("contentBlacklist")
        source.shouldOverrideUrlLoading = value("shouldOverrideUrlLoading")
        return source
    }

    companion object {
        const val DEFAULT_TYPE_COUNT = 3
        const val DEFAULT_ARTICLE_STYLE_COUNT = 5

        fun fromSource(
            source: RssSource,
            typeCount: Int = DEFAULT_TYPE_COUNT,
            articleStyleCount: Int = DEFAULT_ARTICLE_STYLE_COUNT,
        ): RssSourceEditState = RssSourceEditState(
            fields = mapOf(
                "sourceName" to of(source.sourceName),
                "sourceUrl" to of(source.sourceUrl),
                "sourceIcon" to of(source.sourceIcon),
                "sourceGroup" to of(source.sourceGroup),
                "sourceComment" to of(source.sourceComment),
                "searchUrl" to of(source.searchUrl),
                "sortUrl" to of(source.sortUrl),
                "loginUrl" to of(source.loginUrl),
                "loginUi" to of(source.loginUi),
                "loginCheckJs" to of(source.loginCheckJs),
                "coverDecodeJs" to of(source.coverDecodeJs),
                "header" to of(source.header),
                "variableComment" to of(source.variableComment),
                "concurrentRate" to of(source.concurrentRate),
                "jsLib" to of(source.jsLib),
                "startHtml" to of(source.startHtml),
                "startStyle" to of(source.startStyle),
                "startJs" to of(source.startJs),
                "preloadJs" to of(source.preloadJs),
                "ruleArticles" to of(source.ruleArticles),
                "ruleNextPage" to of(source.ruleNextPage),
                "ruleTitle" to of(source.ruleTitle),
                "rulePubDate" to of(source.rulePubDate),
                "ruleDescription" to of(source.ruleDescription),
                "ruleImage" to of(source.ruleImage),
                "ruleLink" to of(source.ruleLink),
                "ruleContent" to of(source.ruleContent),
                "style" to of(source.style),
                "injectJs" to of(source.injectJs),
                "contentWhitelist" to of(source.contentWhitelist),
                "contentBlacklist" to of(source.contentBlacklist),
                "shouldOverrideUrlLoading" to of(source.shouldOverrideUrlLoading),
            ),
            enabled = source.enabled,
            singleUrl = source.singleUrl,
            enabledCookieJar = source.enabledCookieJar == true,
            preload = source.preload,
            type = if (source.type in 0 until typeCount) source.type else 0,
            articleStyle = if (source.articleStyle in 0 until articleStyleCount) source.articleStyle else 0,
            enableJs = source.enableJs,
            loadWithBaseUrl = source.loadWithBaseUrl,
            showWebLog = source.showWebLog,
            cacheFirst = source.cacheFirst,
        )

        private fun of(text: String?) = TextFieldValue(text.orEmpty())
    }
}
