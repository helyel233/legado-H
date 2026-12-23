package io.legado.app.model.rss

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.legado.app.data.entities.RssArticle
import io.legado.app.model.Debug
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.IOException
import java.io.StringReader
import java.util.regex.Pattern

@Suppress("unused")
object RssParserDefault {

    private val imgTagPattern: Pattern = Pattern.compile("(<img\\s[^>]*>)", Pattern.CASE_INSENSITIVE)
    private val imgSrcPattern: Pattern = Pattern.compile("src\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE)
    private val imageExtRegex = Regex("""\.(png|jpe?g|webp|gif|bmp)(\?.*)?$""", RegexOption.IGNORE_CASE)

    fun parseAuto(
        sortName: String,
        body: String,
        sourceUrl: String
    ): Pair<MutableList<RssArticle>, String?> {
        val trimmed = body.trimStart('\uFEFF').trimStart()
        if (trimmed.isEmpty()) {
            return Pair(mutableListOf(), null)
        }
        return if (trimmed.startsWith("{")) {
            parseJsonFeed(sortName, trimmed, sourceUrl)
        } else {
            parseXML(sortName, trimmed, sourceUrl)
        }
    }

    fun parseJsonFeed(
        sortName: String,
        json: String,
        sourceUrl: String
    ): Pair<MutableList<RssArticle>, String?> {
        val articleList = mutableListOf<RssArticle>()
        val root = runCatching { JsonParser.parseString(json) }.getOrNull()
        if (root == null || !root.isJsonObject) {
            return Pair(articleList, null)
        }
        val rootObj = root.asJsonObject
        val nextUrl = rootObj.stringOrNull("next_url")?.takeIf { it.isNotBlank() }
        val items = rootObj.get("items")?.takeIf { it.isJsonArray }?.asJsonArray
            ?: return Pair(articleList, nextUrl)

        for (element in items) {
            if (!element.isJsonObject) continue
            val obj = element.asJsonObject
            val contentHtml = obj.stringOrNull("content_html")
            val contentText = obj.stringOrNull("content_text")
            val summary = obj.stringOrNull("summary")
            val title = obj.stringOrNull("title")
                ?.takeIf { it.isNotBlank() }
                ?: summary?.takeIf { it.isNotBlank() }
                ?: obj.stringOrNull("id")?.takeIf { it.isNotBlank() }
                ?: ""
            val link = obj.stringOrNull("url")
                ?.takeIf { it.isNotBlank() }
                ?: obj.stringOrNull("external_url")?.takeIf { it.isNotBlank() }
                ?: obj.stringOrNull("id")?.takeIf { it.isNotBlank() }
                ?: ""
            if (title.isBlank() && link.isBlank()) continue

            val content = contentHtml ?: contentText
            val description = summary ?: contentHtml ?: contentText
            var image = obj.stringOrNull("image")?.takeIf { it.isNotBlank() }
                ?: obj.stringOrNull("banner_image")?.takeIf { it.isNotBlank() }
                ?: extractJsonAttachmentImage(obj.get("attachments")?.takeIf { it.isJsonArray }?.asJsonArray)
            if (image == null && !content.isNullOrBlank()) {
                image = getImageUrl(content)
            }
            if (image == null && !description.isNullOrBlank()) {
                image = getImageUrl(description)
            }

            articleList.add(
                RssArticle(
                    origin = sourceUrl,
                    sort = sortName,
                    title = title.trim(),
                    link = link.trim(),
                    pubDate = (obj.stringOrNull("date_published") ?: obj.stringOrNull("date_modified"))?.trim(),
                    description = description?.trim(),
                    content = content?.trim(),
                    image = image?.trim()
                )
            )
        }
        logFirstArticle(sourceUrl, articleList)
        return Pair(articleList, nextUrl)
    }

    @Throws(XmlPullParserException::class, IOException::class)
    fun parseXML(
        sortName: String,
        xml: String,
        sourceUrl: String
    ): Pair<MutableList<RssArticle>, String?> {
        val articleList = mutableListOf<RssArticle>()
        if (xml.isBlank()) {
            return Pair(articleList, null)
        }
        var currentArticle = RssArticle()

        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false

        val xmlPullParser = factory.newPullParser()
        xmlPullParser.setInput(StringReader(xml.trimStart('\uFEFF')))

        var insideItem = false
        var insideAtomEntry = false
        var hasPreferredAtomLink = false
        var hasExplicitAlternate = false
        var atomIdFallback: String? = null

        var eventType = xmlPullParser.eventType

        loop@ while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                val tagName = xmlPullParser.name
                when {
                    tagName.equals(RSS_ITEM, true) -> {
                        insideItem = true
                        insideAtomEntry = false
                        currentArticle = RssArticle()
                    }
                    tagName.equals(ATOM_ENTRY, true) -> {
                        insideAtomEntry = true
                        insideItem = false
                        hasPreferredAtomLink = false
                        hasExplicitAlternate = false
                        atomIdFallback = null
                        currentArticle = RssArticle()
                    }
                    tagName.equals(RSS_ITEM_TITLE, true) -> {
                        if (insideItem || insideAtomEntry) {
                            currentArticle.title = xmlPullParser.nextText().trim()
                        }
                    }
                    tagName.equals(RSS_ITEM_LINK, true) -> {
                        if (insideItem) {
                            currentArticle.link = xmlPullParser.nextText().trim()
                        } else if (insideAtomEntry) {
                            val rel = xmlPullParser.getAttributeValue(null, ATOM_ATTR_REL)?.trim().orEmpty()
                            val type = xmlPullParser.getAttributeValue(null, RSS_ITEM_TYPE)?.trim().orEmpty()
                            val href = xmlPullParser.getAttributeValue(null, ATOM_ATTR_HREF)?.trim()
                            val text = if (href.isNullOrBlank()) xmlPullParser.nextText().trim() else href
                            when {
                                rel.equals("enclosure", true) && type.startsWith("image/", true) -> {
                                    if (currentArticle.image.isNullOrBlank() && text.isNotBlank()) {
                                        currentArticle.image = text
                                    }
                                }
                                rel.isEmpty() || rel.equals("alternate", true) -> {
                                    val isExplicitAlt = rel.equals("alternate", true)
                                    if (text.isNotBlank() && (!hasPreferredAtomLink || (isExplicitAlt && !hasExplicitAlternate))) {
                                        currentArticle.link = text
                                        hasPreferredAtomLink = true
                                        if (isExplicitAlt) hasExplicitAlternate = true
                                    }
                                }
                                currentArticle.link.isBlank() && text.isNotBlank() && !rel.equals("self", true) -> {
                                    currentArticle.link = text
                                }
                            }
                        }
                    }
                    tagName.equals(ATOM_ID, true) -> {
                        if (insideAtomEntry) {
                            atomIdFallback = xmlPullParser.nextText().trim().takeIf { it.isNotBlank() }
                        }
                    }
                    tagName.equals(RSS_ITEM_THUMBNAIL, true) -> {
                        if (insideItem || insideAtomEntry) {
                            val url = xmlPullParser.getAttributeValue(null, RSS_ITEM_URL)
                            if (!url.isNullOrBlank()) {
                                currentArticle.image = url.trim()
                            }
                        }
                    }
                    tagName.equals(MEDIA_CONTENT, true) -> {
                        if ((insideItem || insideAtomEntry) && currentArticle.image.isNullOrBlank()) {
                            val url = xmlPullParser.getAttributeValue(null, RSS_ITEM_URL)?.trim()
                            val medium = xmlPullParser.getAttributeValue(null, "medium")?.trim().orEmpty()
                            val type = xmlPullParser.getAttributeValue(null, RSS_ITEM_TYPE)?.trim().orEmpty()
                            if (!url.isNullOrBlank() && (
                                    medium.equals("image", true) ||
                                        type.startsWith("image/", true) ||
                                        imageExtRegex.containsMatchIn(url)
                                    )
                            ) {
                                currentArticle.image = url
                            }
                        }
                    }
                    tagName.equals(RSS_ITEM_ENCLOSURE, true) -> {
                        if (insideItem || insideAtomEntry) {
                            val type = xmlPullParser.getAttributeValue(null, RSS_ITEM_TYPE)
                            if (type != null && type.contains("image/")) {
                                currentArticle.image = xmlPullParser.getAttributeValue(null, RSS_ITEM_URL)
                            }
                        }
                    }
                    tagName.equals(RSS_ITEM_DESCRIPTION, true) || tagName.equals(ATOM_SUMMARY, true) -> {
                        if (insideItem || insideAtomEntry) {
                            val description = xmlPullParser.nextText()
                            currentArticle.description = description.trim()
                            if (currentArticle.image == null) {
                                currentArticle.image = getImageUrl(description)
                            }
                        }
                    }
                    tagName.equals(RSS_ITEM_CONTENT, true) || (insideAtomEntry && tagName.equals(ATOM_CONTENT, true)) -> {
                        if (insideItem || insideAtomEntry) {
                            val content = xmlPullParser.nextText().trim()
                            currentArticle.content = content
                            if (insideAtomEntry && currentArticle.description.isNullOrBlank()) {
                                currentArticle.description = content
                            }
                            if (currentArticle.image == null) {
                                currentArticle.image = getImageUrl(content)
                            }
                        }
                    }
                    tagName.equals(RSS_ITEM_PUB_DATE, true) -> {
                        if (insideItem || insideAtomEntry) {
                            val nextTokenType = xmlPullParser.next()
                            if (nextTokenType == XmlPullParser.TEXT) {
                                currentArticle.pubDate = xmlPullParser.text.trim()
                            }
                            continue@loop
                        }
                    }
                    tagName.equals(RSS_ITEM_TIME, true) -> {
                        if (insideItem || insideAtomEntry) {
                            currentArticle.pubDate = xmlPullParser.nextText()
                        }
                    }
                    tagName.equals(ATOM_UPDATED, true) || tagName.equals(ATOM_PUBLISHED, true) -> {
                        if (insideAtomEntry) {
                            val date = xmlPullParser.nextText().trim()
                            if (date.isNotBlank() && (currentArticle.pubDate.isNullOrBlank() || tagName.equals(ATOM_PUBLISHED, true))) {
                                currentArticle.pubDate = date
                            }
                        }
                    }
                }
            } else if (eventType == XmlPullParser.END_TAG) {
                val tagName = xmlPullParser.name
                if (insideItem && tagName.equals(RSS_ITEM, true)) {
                    insideItem = false
                    currentArticle.origin = sourceUrl
                    currentArticle.sort = sortName
                    articleList.add(currentArticle)
                    currentArticle = RssArticle()
                } else if (insideAtomEntry && tagName.equals(ATOM_ENTRY, true)) {
                    insideAtomEntry = false
                    if (currentArticle.link.isBlank() && !atomIdFallback.isNullOrBlank()) {
                        currentArticle.link = atomIdFallback!!
                    }
                    currentArticle.origin = sourceUrl
                    currentArticle.sort = sortName
                    articleList.add(currentArticle)
                    currentArticle = RssArticle()
                }
            }
            eventType = xmlPullParser.next()
        }
        logFirstArticle(sourceUrl, articleList)
        return Pair(articleList, null)
    }

    private fun logFirstArticle(sourceUrl: String, articleList: List<RssArticle>) {
        articleList.firstOrNull()?.let {
            Debug.log(sourceUrl, "┌获取标题")
            Debug.log(sourceUrl, "└${it.title}")
            Debug.log(sourceUrl, "┌获取时间")
            Debug.log(sourceUrl, "└${it.pubDate}")
            Debug.log(sourceUrl, "┌获取描述")
            Debug.log(sourceUrl, "└${it.description}")
            Debug.log(sourceUrl, "┌获取图片url")
            Debug.log(sourceUrl, "└${it.image}")
            Debug.log(sourceUrl, "┌获取文章链接")
            Debug.log(sourceUrl, "└${it.link}")
        }
    }

    private fun extractJsonAttachmentImage(attachments: JsonArray?): String? {
        if (attachments == null) return null
        for (el in attachments) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val mime = obj.stringOrNull("mime_type").orEmpty()
            val url = obj.stringOrNull("url")?.takeIf { it.isNotBlank() } ?: continue
            if (mime.startsWith("image/", true) || imageExtRegex.containsMatchIn(url)) {
                return url
            }
        }
        return null
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asString }.getOrNull()
    }

    /**
     * Finds the first img tag and get the src as featured image
     */
    private fun getImageUrl(input: String): String? {
        val matcherImg = imgTagPattern.matcher(input)
        if (matcherImg.find()) {
            val imgTag = matcherImg.group(1) ?: return null
            val matcherLink = imgSrcPattern.matcher(imgTag)
            if (matcherLink.find()) {
                return matcherLink.group(1)?.trim()
            }
        }
        return null
    }

    private const val RSS_ITEM = "item"
    private const val RSS_ITEM_TITLE = "title"
    private const val RSS_ITEM_LINK = "link"
    private const val RSS_ITEM_CATEGORY = "category"
    private const val RSS_ITEM_THUMBNAIL = "media:thumbnail"
    private const val MEDIA_CONTENT = "media:content"
    private const val RSS_ITEM_ENCLOSURE = "enclosure"
    private const val RSS_ITEM_DESCRIPTION = "description"
    private const val RSS_ITEM_CONTENT = "content:encoded"
    private const val RSS_ITEM_PUB_DATE = "pubDate"
    private const val RSS_ITEM_TIME = "time"
    private const val RSS_ITEM_URL = "url"
    private const val RSS_ITEM_TYPE = "type"

    private const val ATOM_ENTRY = "entry"
    private const val ATOM_ID = "id"
    private const val ATOM_SUMMARY = "summary"
    private const val ATOM_CONTENT = "content"
    private const val ATOM_UPDATED = "updated"
    private const val ATOM_PUBLISHED = "published"
    private const val ATOM_ATTR_REL = "rel"
    private const val ATOM_ATTR_HREF = "href"
}
