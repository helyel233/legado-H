package io.legado.app.ui.book.source.manage

import io.legado.app.data.entities.BookSourcePart
import java.util.Locale

internal data class DuplicateSourceResult(
    val orderedSources: List<BookSourcePart>,
    val headersByUrl: Map<String, String>,
    val redundantUrls: Set<String>
)

internal object BookSourceDuplicateFilter {

    private val priorityComparator = compareByDescending<BookSourcePart> { it.enabled }
        .thenByDescending { it.lastUpdateTime }
        .thenBy { if (it.respondTime > 0L) it.respondTime else Long.MAX_VALUE }
        .thenBy { it.bookSourceUrl }

    fun analyze(
        sources: List<BookSourcePart>,
        hostOf: (String) -> String?,
        hostHeaderFormatter: (host: String, count: Int) -> String,
        nameHeaderFormatter: (name: String, count: Int) -> String
    ): DuplicateSourceResult {
        if (sources.size < 2) {
            return DuplicateSourceResult(emptyList(), emptyMap(), emptySet())
        }

        val hostClusters = sources
            .mapNotNull { source ->
                val host = hostOf(source.bookSourceUrl)
                    ?.trim()
                    ?.lowercase(Locale.ROOT)
                    ?.takeIf { it.isNotEmpty() && it != "#" }
                    ?: return@mapNotNull null
                host to source
            }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.size >= 2 }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<BookSourcePart>>> { it.value.size }
                    .thenBy { it.key }
            )

        val clusteredUrls = hashSetOf<String>()
        hostClusters.forEach { (_, group) ->
            group.forEach { clusteredUrls.add(it.bookSourceUrl) }
        }

        val nameClusters = sources
            .asSequence()
            .filter { it.bookSourceUrl !in clusteredUrls }
            .mapNotNull { source ->
                val normalizedName = source.bookSourceName
                    .trim()
                    .lowercase(Locale.ROOT)
                    .takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                normalizedName to source
            }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.size >= 2 }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<BookSourcePart>>> { it.value.size }
                    .thenBy { it.key }
            )

        if (hostClusters.isEmpty() && nameClusters.isEmpty()) {
            return DuplicateSourceResult(emptyList(), emptyMap(), emptySet())
        }

        val orderedSources = ArrayList<BookSourcePart>()
        val headersByUrl = linkedMapOf<String, String>()
        val redundantUrls = linkedSetOf<String>()

        fun emitCluster(
            group: List<BookSourcePart>,
            markRedundant: Boolean = true,
            header: (List<BookSourcePart>) -> String
        ) {
            val sorted = group.sortedWith(priorityComparator)
            orderedSources.addAll(sorted)
            headersByUrl[sorted.first().bookSourceUrl] = header(sorted)
            if (markRedundant) {
                sorted.drop(1).forEach { redundantUrls.add(it.bookSourceUrl) }
            }
        }

        hostClusters.forEach { (host, group) ->
            emitCluster(group, markRedundant = false) { sorted ->
                hostHeaderFormatter(host, sorted.size)
            }
            group
                .groupBy { it.bookSourceName.trim().lowercase(Locale.ROOT) }
                .filterKeys { it.isNotEmpty() }
                .values
                .filter { it.size >= 2 }
                .forEach { sameName ->
                    sameName.sortedWith(priorityComparator)
                        .drop(1)
                        .forEach { redundantUrls.add(it.bookSourceUrl) }
                }
        }
        nameClusters.forEach { (_, group) ->
            emitCluster(group) { sorted ->
                nameHeaderFormatter(sorted.first().bookSourceName.trim(), sorted.size)
            }
        }

        return DuplicateSourceResult(
            orderedSources = orderedSources,
            headersByUrl = headersByUrl,
            redundantUrls = redundantUrls
        )
    }
}
