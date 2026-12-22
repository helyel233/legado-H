package io.legado.app.ui.association

import io.legado.app.data.entities.BookSource

enum class SourceDiffSection(val displayName: String) {
    BASIC("基础信息"),
    GROUP("分组"),
    HEADER("请求头"),
    LOGIN("登录规则"),
    EXPLORE("发现规则"),
    SEARCH("搜索规则"),
    BOOK_INFO("详情规则"),
    TOC("目录规则"),
    CONTENT("正文规则")
}

data class SourceFieldChange(
    val fieldName: String,
    val oldValue: String?,
    val newValue: String?
)

data class SourceSectionDiff(
    val section: SourceDiffSection,
    val fieldChanges: List<SourceFieldChange>
)

enum class SourceMergePolicy {
    OVERWRITE_ALL,
    KEEP_LOCAL_RULES_UPDATE_META,
    SELECTIVE_SECTIONS
}

object BookSourceDiffEngine {

    private fun norm(v: String?): String? = v?.takeIf { it.isNotEmpty() }

    private fun MutableList<SourceFieldChange>.addIfChanged(
        name: String,
        oldVal: String?,
        newVal: String?
    ) {
        val a = norm(oldVal)
        val b = norm(newVal)
        if (a != b) {
            add(SourceFieldChange(name, a, b))
        }
    }

    private fun MutableList<SourceFieldChange>.addIfChangedAny(
        name: String,
        oldVal: Any?,
        newVal: Any?
    ) {
        if (oldVal != newVal) {
            add(SourceFieldChange(name, oldVal?.toString(), newVal?.toString()))
        }
    }

    fun diff(local: BookSource, incoming: BookSource): List<SourceSectionDiff> {
        val sections = mutableListOf<SourceSectionDiff>()

        val basic = mutableListOf<SourceFieldChange>().apply {
            addIfChanged("bookSourceName", local.bookSourceName, incoming.bookSourceName)
            addIfChangedAny("bookSourceType", local.bookSourceType, incoming.bookSourceType)
            addIfChanged("bookUrlPattern", local.bookUrlPattern, incoming.bookUrlPattern)
            addIfChangedAny("enabled", local.enabled, incoming.enabled)
            addIfChangedAny("enabledExplore", local.enabledExplore, incoming.enabledExplore)
            addIfChangedAny("enabledCookieJar", local.enabledCookieJar, incoming.enabledCookieJar)
            addIfChanged("concurrentRate", local.concurrentRate, incoming.concurrentRate)
            addIfChanged("jsLib", local.jsLib, incoming.jsLib)
            addIfChanged("coverDecodeJs", local.coverDecodeJs, incoming.coverDecodeJs)
            addIfChanged("bookSourceComment", local.bookSourceComment, incoming.bookSourceComment)
            addIfChanged("variableComment", local.variableComment, incoming.variableComment)
        }
        if (basic.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.BASIC, basic))

        val group = mutableListOf<SourceFieldChange>().apply {
            addIfChanged("bookSourceGroup", local.bookSourceGroup, incoming.bookSourceGroup)
        }
        if (group.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.GROUP, group))

        val header = mutableListOf<SourceFieldChange>().apply {
            addIfChanged("header", local.header, incoming.header)
        }
        if (header.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.HEADER, header))

        val login = mutableListOf<SourceFieldChange>().apply {
            addIfChanged("loginUrl", local.loginUrl, incoming.loginUrl)
            addIfChanged("loginUi", local.loginUi, incoming.loginUi)
            addIfChanged("loginCheckJs", local.loginCheckJs, incoming.loginCheckJs)
        }
        if (login.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.LOGIN, login))

        val explore = mutableListOf<SourceFieldChange>().apply {
            addIfChanged("exploreUrl", local.exploreUrl, incoming.exploreUrl)
            addIfChanged("exploreScreen", local.exploreScreen, incoming.exploreScreen)
            val a = local.ruleExplore
            val b = incoming.ruleExplore
            addIfChanged("ruleExplore.bookList", a?.bookList, b?.bookList)
            addIfChanged("ruleExplore.name", a?.name, b?.name)
            addIfChanged("ruleExplore.author", a?.author, b?.author)
            addIfChanged("ruleExplore.intro", a?.intro, b?.intro)
            addIfChanged("ruleExplore.kind", a?.kind, b?.kind)
            addIfChanged("ruleExplore.lastChapter", a?.lastChapter, b?.lastChapter)
            addIfChanged("ruleExplore.updateTime", a?.updateTime, b?.updateTime)
            addIfChanged("ruleExplore.bookUrl", a?.bookUrl, b?.bookUrl)
            addIfChanged("ruleExplore.coverUrl", a?.coverUrl, b?.coverUrl)
            addIfChanged("ruleExplore.wordCount", a?.wordCount, b?.wordCount)
        }
        if (explore.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.EXPLORE, explore))

        val search = mutableListOf<SourceFieldChange>().apply {
            addIfChanged("searchUrl", local.searchUrl, incoming.searchUrl)
            val a = local.ruleSearch
            val b = incoming.ruleSearch
            addIfChanged("ruleSearch.checkKeyWord", a?.checkKeyWord, b?.checkKeyWord)
            addIfChanged("ruleSearch.bookList", a?.bookList, b?.bookList)
            addIfChanged("ruleSearch.name", a?.name, b?.name)
            addIfChanged("ruleSearch.author", a?.author, b?.author)
            addIfChanged("ruleSearch.intro", a?.intro, b?.intro)
            addIfChanged("ruleSearch.kind", a?.kind, b?.kind)
            addIfChanged("ruleSearch.lastChapter", a?.lastChapter, b?.lastChapter)
            addIfChanged("ruleSearch.updateTime", a?.updateTime, b?.updateTime)
            addIfChanged("ruleSearch.bookUrl", a?.bookUrl, b?.bookUrl)
            addIfChanged("ruleSearch.coverUrl", a?.coverUrl, b?.coverUrl)
            addIfChanged("ruleSearch.wordCount", a?.wordCount, b?.wordCount)
        }
        if (search.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.SEARCH, search))

        val info = mutableListOf<SourceFieldChange>().apply {
            val a = local.ruleBookInfo
            val b = incoming.ruleBookInfo
            addIfChanged("ruleBookInfo.init", a?.init, b?.init)
            addIfChanged("ruleBookInfo.name", a?.name, b?.name)
            addIfChanged("ruleBookInfo.author", a?.author, b?.author)
            addIfChanged("ruleBookInfo.intro", a?.intro, b?.intro)
            addIfChanged("ruleBookInfo.kind", a?.kind, b?.kind)
            addIfChanged("ruleBookInfo.lastChapter", a?.lastChapter, b?.lastChapter)
            addIfChanged("ruleBookInfo.updateTime", a?.updateTime, b?.updateTime)
            addIfChanged("ruleBookInfo.coverUrl", a?.coverUrl, b?.coverUrl)
            addIfChanged("ruleBookInfo.tocUrl", a?.tocUrl, b?.tocUrl)
            addIfChanged("ruleBookInfo.wordCount", a?.wordCount, b?.wordCount)
            addIfChanged("ruleBookInfo.canReName", a?.canReName, b?.canReName)
            addIfChanged("ruleBookInfo.downloadUrls", a?.downloadUrls, b?.downloadUrls)
        }
        if (info.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.BOOK_INFO, info))

        val toc = mutableListOf<SourceFieldChange>().apply {
            val a = local.ruleToc
            val b = incoming.ruleToc
            addIfChanged("ruleToc.preUpdateJs", a?.preUpdateJs, b?.preUpdateJs)
            addIfChanged("ruleToc.chapterList", a?.chapterList, b?.chapterList)
            addIfChanged("ruleToc.chapterName", a?.chapterName, b?.chapterName)
            addIfChanged("ruleToc.chapterUrl", a?.chapterUrl, b?.chapterUrl)
            addIfChanged("ruleToc.formatJs", a?.formatJs, b?.formatJs)
            addIfChanged("ruleToc.isVolume", a?.isVolume, b?.isVolume)
            addIfChanged("ruleToc.isVip", a?.isVip, b?.isVip)
            addIfChanged("ruleToc.isPay", a?.isPay, b?.isPay)
            addIfChanged("ruleToc.updateTime", a?.updateTime, b?.updateTime)
            addIfChanged("ruleToc.nextTocUrl", a?.nextTocUrl, b?.nextTocUrl)
        }
        if (toc.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.TOC, toc))

        val content = mutableListOf<SourceFieldChange>().apply {
            val a = local.ruleContent
            val b = incoming.ruleContent
            addIfChanged("ruleContent.content", a?.content, b?.content)
            addIfChanged("ruleContent.title", a?.title, b?.title)
            addIfChanged("ruleContent.nextContentUrl", a?.nextContentUrl, b?.nextContentUrl)
            addIfChanged("ruleContent.webJs", a?.webJs, b?.webJs)
            addIfChanged("ruleContent.sourceRegex", a?.sourceRegex, b?.sourceRegex)
            addIfChanged("ruleContent.replaceRegex", a?.replaceRegex, b?.replaceRegex)
            addIfChanged("ruleContent.imageStyle", a?.imageStyle, b?.imageStyle)
            addIfChanged("ruleContent.imageDecode", a?.imageDecode, b?.imageDecode)
            addIfChanged("ruleContent.payAction", a?.payAction, b?.payAction)
        }
        if (content.isNotEmpty()) sections.add(SourceSectionDiff(SourceDiffSection.CONTENT, content))

        return sections
    }

    fun merge(
        local: BookSource,
        incoming: BookSource,
        policy: SourceMergePolicy,
        selectedSections: Set<SourceDiffSection> = emptySet()
    ): BookSource {
        return when (policy) {
            SourceMergePolicy.OVERWRITE_ALL -> incoming.copy(bookSourceUrl = local.bookSourceUrl)
            SourceMergePolicy.KEEP_LOCAL_RULES_UPDATE_META -> merge(
                local = local,
                incoming = incoming,
                policy = SourceMergePolicy.SELECTIVE_SECTIONS,
                selectedSections = setOf(
                    SourceDiffSection.BASIC,
                    SourceDiffSection.GROUP,
                    SourceDiffSection.HEADER
                )
            ).copy(lastUpdateTime = incoming.lastUpdateTime)

            SourceMergePolicy.SELECTIVE_SECTIONS -> {
                val merged = local.copy(bookSourceUrl = local.bookSourceUrl)
                if (SourceDiffSection.BASIC in selectedSections) {
                    merged.bookSourceName = incoming.bookSourceName
                    merged.bookSourceType = incoming.bookSourceType
                    merged.bookUrlPattern = incoming.bookUrlPattern
                    merged.enabled = incoming.enabled
                    merged.enabledExplore = incoming.enabledExplore
                    merged.enabledCookieJar = incoming.enabledCookieJar
                    merged.concurrentRate = incoming.concurrentRate
                    merged.jsLib = incoming.jsLib
                    merged.coverDecodeJs = incoming.coverDecodeJs
                    merged.bookSourceComment = incoming.bookSourceComment
                    merged.variableComment = incoming.variableComment
                }
                if (SourceDiffSection.GROUP in selectedSections) {
                    merged.bookSourceGroup = incoming.bookSourceGroup
                }
                if (SourceDiffSection.HEADER in selectedSections) {
                    merged.header = incoming.header
                }
                if (SourceDiffSection.LOGIN in selectedSections) {
                    merged.loginUrl = incoming.loginUrl
                    merged.loginUi = incoming.loginUi
                    merged.loginCheckJs = incoming.loginCheckJs
                }
                if (SourceDiffSection.EXPLORE in selectedSections) {
                    merged.exploreUrl = incoming.exploreUrl
                    merged.exploreScreen = incoming.exploreScreen
                    merged.ruleExplore = incoming.ruleExplore?.copy()
                }
                if (SourceDiffSection.SEARCH in selectedSections) {
                    merged.searchUrl = incoming.searchUrl
                    merged.ruleSearch = incoming.ruleSearch?.copy()
                }
                if (SourceDiffSection.BOOK_INFO in selectedSections) {
                    merged.ruleBookInfo = incoming.ruleBookInfo?.copy()
                }
                if (SourceDiffSection.TOC in selectedSections) {
                    merged.ruleToc = incoming.ruleToc?.copy()
                }
                if (SourceDiffSection.CONTENT in selectedSections) {
                    merged.ruleContent = incoming.ruleContent?.copy()
                }
                merged
            }
        }
    }
}
