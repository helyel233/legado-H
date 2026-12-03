package io.legado.app.help.review

/**
 * 已读评论缓存自动清理的纯判定逻辑（无 Android / AppConfig 依赖）。
 */
object ReviewPrunePolicy {

    const val KEEP_BEHIND_CHAPTERS = 2
    const val DELETE_CHUNK_SIZE = 500

    /** 仅在连续两次顺序前进（每次步进 1..2 章）且当前章 > 2 时触发清理，防止跳章误删。 */
    fun shouldPrune(prevPrev: Int?, prev: Int?, cur: Int): Boolean {
        if (cur <= KEEP_BEHIND_CHAPTERS || prev == null || prevPrev == null) return false
        return (cur - prev) in 1..2 && (prev - prevPrev) in 1..2
    }

    fun keepFrom(cur: Int): Int = (cur - KEEP_BEHIND_CHAPTERS).coerceAtLeast(0)

    /** 基于当前目录保留集合求待删章 URL，始终豁免书评伪章节。 */
    fun selectUrlsToDelete(
        cachedUrls: Collection<String>,
        keepUrlSet: Set<String>,
        bookTabUrl: String,
    ): List<String> {
        if (cachedUrls.isEmpty() || keepUrlSet.isEmpty()) return emptyList()
        return cachedUrls.filter { it != bookTabUrl && it !in keepUrlSet }
    }
}
