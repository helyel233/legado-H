package io.legado.app.help.source

import io.legado.app.data.entities.RssSource
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

object OpmlCodec {

    private const val PROCESS_DOCDECL_FEATURE = "http://xmlpull.org/v1/doc/features.html#process-docdecl"

    fun looksLikeOpml(text: String): Boolean {
        val head = text.trimStart('\uFEFF').trimStart().take(2048)
        return head.contains("<opml", ignoreCase = true)
    }

    fun parse(xml: String): List<RssSource> {
        val cleaned = xml.trimStart('\uFEFF')
        if (cleaned.isBlank()) return emptyList()
        if (cleaned.contains("<!DOCTYPE", ignoreCase = true) || cleaned.contains("<!ENTITY", ignoreCase = true)) {
            throw IllegalArgumentException("Unsupported XML DOCTYPE or ENTITY declaration")
        }
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature(PROCESS_DOCDECL_FEATURE, false) }
        }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(cleaned))

        val sourcesByUrl = LinkedHashMap<String, RssSource>()
        val folderStack = ArrayDeque<String>()
        val pushedStack = ArrayDeque<Boolean>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.equals("outline", ignoreCase = true)) {
                val xmlUrl = parser.attrIgnoreCase("xmlUrl")?.trim().orEmpty()
                val title = parser.attrIgnoreCase("title")?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: parser.attrIgnoreCase("text")?.trim().orEmpty()
                if (xmlUrl.isNotBlank()) {
                    if (!sourcesByUrl.containsKey(xmlUrl)) {
                        val group = parser.attrIgnoreCase("category")?.trim()?.takeIf { it.isNotBlank() }
                            ?: folderStack.joinToString(",").takeIf { it.isNotBlank() }
                        sourcesByUrl[xmlUrl] = RssSource(
                            sourceUrl = xmlUrl,
                            sourceName = title.ifBlank { xmlUrl },
                            sourceGroup = group,
                            enabled = true
                        )
                    }
                    pushedStack.addLast(false)
                } else if (title.isNotBlank()) {
                    folderStack.addLast(title)
                    pushedStack.addLast(true)
                } else {
                    pushedStack.addLast(false)
                }
            } else if (event == XmlPullParser.END_TAG && parser.name.equals("outline", ignoreCase = true)) {
                if (pushedStack.isNotEmpty()) {
                    val pushed = pushedStack.removeLast()
                    if (pushed && folderStack.isNotEmpty()) {
                        folderStack.removeLast()
                    }
                }
            }
            event = parser.next()
        }
        return sourcesByUrl.values.toList()
    }

    fun encode(
        sources: List<RssSource>,
        title: String = "Legado RSS Subscriptions"
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("""<opml version="2.0">""").append('\n')
        sb.append("  <head>\n")
        sb.append("    <title>").append(escapeXml(title)).append("</title>\n")
        sb.append("  </head>\n")
        sb.append("  <body>\n")

        val grouped = LinkedHashMap<String, MutableList<RssSource>>()
        sources.forEach { src ->
            val group = src.sourceGroup?.substringBefore(",")?.trim().orEmpty()
            grouped.getOrPut(group) { mutableListOf() }.add(src)
        }

        grouped.forEach { (group, list) ->
            if (group.isBlank()) {
                list.forEach { appendFeedOutline(sb, it, "    ") }
            } else {
                val escapedGroup = escapeXml(group)
                sb.append("    <outline text=\"").append(escapedGroup)
                    .append("\" title=\"").append(escapedGroup).append("\">\n")
                list.forEach { appendFeedOutline(sb, it, "      ") }
                sb.append("    </outline>\n")
            }
        }

        sb.append("  </body>\n")
        sb.append("</opml>\n")
        return sb.toString()
    }

    private fun appendFeedOutline(sb: StringBuilder, source: RssSource, indent: String) {
        val name = escapeXml(source.sourceName.ifBlank { source.sourceUrl })
        val url = escapeXml(source.sourceUrl)
        val allGroups = source.sourceGroup?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        sb.append(indent)
            .append("<outline type=\"rss\" text=\"").append(name)
            .append("\" title=\"").append(name)
            .append("\" xmlUrl=\"").append(url).append("\"")
        if (allGroups.size > 1) {
            sb.append(" category=\"").append(escapeXml(allGroups.joinToString(","))).append("\"")
        }
        sb.append("/>\n")
    }

    private fun XmlPullParser.attrIgnoreCase(name: String): String? {
        for (i in 0 until attributeCount) {
            if (getAttributeName(i).equals(name, ignoreCase = true)) {
                return getAttributeValue(i)
            }
        }
        return null
    }

    private fun escapeXml(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }
}
