package io.legado.app.ui.rss.favorites

import io.legado.app.data.entities.RssStar
import io.legado.app.utils.DateFormatPool
import java.util.Date
import java.util.Locale

object RssFavoritesHelper {

    private val tokenSplitRegex = Regex("""\s+""")

    fun filterStars(stars: List<RssStar>, query: String): List<RssStar> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return stars
        val tokens = trimmed.split(tokenSplitRegex).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return stars
        return stars.filter { star ->
            val desc = star.description.orEmpty()
            tokens.all { token ->
                star.title.contains(token, ignoreCase = true) ||
                    star.origin.contains(token, ignoreCase = true) ||
                    star.link.contains(token, ignoreCase = true) ||
                    star.group.contains(token, ignoreCase = true) ||
                    desc.contains(token, ignoreCase = true)
            }
        }
    }

    fun exportToMarkdown(stars: List<RssStar>, heading: String): String {
        val sb = StringBuilder()
        sb.append("# ").append(heading.ifBlank { "RSS Favorites" }).append("\n")
        if (stars.isEmpty()) {
            return sb.toString()
        }
        sb.append("\n")
        stars.forEach { star ->
            val safeTitle = star.title.ifBlank { star.link }
                .replace("[", "\\[")
                .replace("]", "\\]")
            val dateText = if (star.starTime > 0L) {
                DateFormatPool.format("yyyy-MM-dd HH:mm", Date(star.starTime), Locale.getDefault())
            } else {
                star.pubDate.orEmpty()
            }
            val safeLink = star.link
                .replace(" ", "%20")
                .replace("(", "%28")
                .replace(")", "%29")
            sb.append("- [").append(safeTitle).append("](").append(safeLink).append(")")
            val meta = buildList {
                if (star.group.isNotBlank()) add(star.group)
                if (star.origin.isNotBlank()) add(star.origin)
                if (dateText.isNotBlank()) add(dateText)
            }
            if (meta.isNotEmpty()) {
                sb.append(" — ").append(meta.joinToString(" · "))
            }
            sb.append("\n")
        }
        return sb.toString()
    }
}
