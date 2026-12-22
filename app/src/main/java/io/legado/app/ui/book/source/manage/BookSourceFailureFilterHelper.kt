package io.legado.app.ui.book.source.manage

import io.legado.app.R
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog

/**
 * 复用 [io.legado.app.service.CheckSourceService] 既有的 `R.string.misc_*` 故障分组标签，
 * 不额外制造第二套 `校验:*` 分组。
 */
internal fun BookSourceActivity.showBookSourceFailureFilterDialog(
    onSelectQuery: (String) -> Unit
) {
    val searchType = getString(R.string.action_search)
    val exploreType = getString(R.string.find_on_www)
    val options = listOf(
        getString(R.string.source_failure_filter_clear) to "",
        getString(R.string.misc_validation_timed_out) to "group:${getString(R.string.misc_validation_timed_out)}",
        getString(R.string.misc_js_broken) to "group:${getString(R.string.misc_js_broken)}",
        getString(R.string.misc_domain_broken) to "group:${getString(R.string.misc_domain_broken)}",
        getString(R.string.misc_search_broken) to "group:${getString(R.string.misc_search_broken)}",
        getString(R.string.misc_website_broken) to "group:${getString(R.string.misc_website_broken)}",
        getString(R.string.misc_discovery_broken) to "group:${getString(R.string.misc_discovery_broken)}",
        getString(R.string.misc_content_broken, searchType) to "group:${getString(R.string.misc_content_broken, searchType)}",
        getString(R.string.misc_table_contents_broken, searchType) to "group:${getString(R.string.misc_table_contents_broken, searchType)}",
        getString(R.string.misc_content_broken, exploreType) to "group:${getString(R.string.misc_content_broken, exploreType)}",
        getString(R.string.misc_table_contents_broken, exploreType) to "group:${getString(R.string.misc_table_contents_broken, exploreType)}",
    )
    showComposeChoiceListDialog(
        title = getString(R.string.source_failure_filter_title),
        labels = options.map { it.first }
    ) { index ->
        options.getOrNull(index)?.second?.let(onSelectQuery)
    }
}
