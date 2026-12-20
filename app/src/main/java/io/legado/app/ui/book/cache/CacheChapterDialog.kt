package io.legado.app.ui.book.cache

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.bundleOf
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.book.isAudio
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.legado.app.ui.widget.compose.AppStrokeTokens

class CacheChapterDialog : ComposeDialogFragment() {

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val viewModel by activityViewModels<CacheManageViewModel>()
    private val book: Book by lazy {
        requireArguments().getParcelable<Book>("book") ?: Book()
    }
    private val callback: Callback?
        get() = activity as? Callback

    private var chapterLoadJob: Job? = null
    private var searchQuery by mutableStateOf("")
    private var filter by mutableStateOf(CacheChapterFilter.ALL)
    private var items by mutableStateOf<List<CacheChapterItem>>(emptyList())
    private var selectionMode by mutableStateOf(false)
    private var selectedKeys by mutableStateOf<Set<String>>(emptySet())
    private var isLoading by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)

    @OptIn(ExperimentalFoundationApi::class)
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.DIALOG,
                        corners = SurfaceCorners.ALL
                    )
                    val style = surfaceState.style
                    val palette = style.toMiuixPalette()
                    val mgmtPalette = rememberAppManagementPalette()
                    val selectedCount = selectedItems().size
                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.cache_manage_chapters),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.close),
                                    palette = palette,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { dismissAllowingStateLoss() }
                                )
                            }
                            AppSearchField(
                                query = searchQuery,
                                onQueryChange = { next ->
                                    searchQuery = next
                                    loadChapters(next)
                                },
                                hint = stringResource(R.string.cache_manage_search_chapter),
                                palette = mgmtPalette,
                                onSearch = { loadChapters(searchQuery) },
                                containerColor = style.fieldSurface
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FILTER_OPTIONS.forEach { (itemFilter, labelRes) ->
                                    val selected = filter == itemFilter
                                    Surface(
                                        onClick = { switchFilter(itemFilter) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 40.dp),
                                        shape = RoundedCornerShape(style.actionRadius),
                                        color = if (selected) style.accent.copy(alpha = 0.14f) else style.fieldSurface,
                                        border = BorderStroke(
                                            AppStrokeTokens.Standard,
                                            if (selected) style.accent else style.stroke
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(labelRes),
                                                color = if (selected) style.accent else style.primaryText,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (!selectionMode) {
                                Text(
                                    text = stringResource(R.string.cache_manage_long_press_hint),
                                    color = style.secondaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                if (items.isNotEmpty()) {
                                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                                        items(items, key = { it.key }) { item ->
                                            val checked = selectedKeys.contains(item.key)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(style.actionRadius))
                                                    .background(
                                                        if (checked) style.accent.copy(alpha = 0.10f)
                                                        else Color.Transparent
                                                    )
                                                    .combinedClickable(
                                                        onClick = { onChapterClick(item) },
                                                        onLongClick = { onChapterLongClick(item) }
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (selectionMode) {
                                                    Checkbox(
                                                        checked = checked,
                                                        onCheckedChange = { onChapterClick(item) },
                                                        colors = CheckboxDefaults.colors(
                                                            checkedColor = style.accent,
                                                            uncheckedColor = style.secondaryText
                                                        )
                                                    )
                                                }
                                                Text(
                                                    text = "${item.chapter.index + 1}. ${item.chapter.title}",
                                                    color = style.primaryText,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp)
                                                )
                                                Text(
                                                    text = stringResource(
                                                        if (item.cached) R.string.cache_manage_cached
                                                        else R.string.cache_manage_not_cached
                                                    ),
                                                    color = if (item.cached) style.accent else style.secondaryText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1
                                                )
                                            }
                                            HorizontalDivider(color = style.stroke.copy(alpha = 0.55f))
                                        }
                                    }
                                }
                                if (!message.isNullOrBlank() && items.isEmpty() && !isLoading) {
                                    Text(
                                        text = message.orEmpty(),
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(16.dp)
                                    )
                                }
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = style.accent,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                            if (selectionMode) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.cache_manage_selected_count,
                                            selectedCount
                                        ),
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LegadoMiuixActionButton(
                                            text = stringResource(R.string.select_all),
                                            palette = palette,
                                            minWidth = 60.dp,
                                            insidePadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                            cornerRadius = style.actionRadius,
                                            onClick = { selectedKeys = items.map { it.key }.toSet() }
                                        )
                                        LegadoMiuixActionButton(
                                            text = stringResource(R.string.cancel),
                                            palette = palette,
                                            minWidth = 58.dp,
                                            insidePadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                            cornerRadius = style.actionRadius,
                                            onClick = { clearSelectionMode() }
                                        )
                                        LegadoMiuixActionButton(
                                            text = stringResource(R.string.cache_manage_cache_selected),
                                            palette = palette,
                                            primary = true,
                                            enabled = selectedCount > 0,
                                            minWidth = 64.dp,
                                            insidePadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                            cornerRadius = style.actionRadius,
                                            onClick = ::cacheSelectedChapters
                                        )
                                        LegadoMiuixActionButton(
                                            text = stringResource(R.string.delete),
                                            palette = palette,
                                            danger = true,
                                            enabled = selectedCount > 0,
                                            minWidth = 58.dp,
                                            insidePadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                            cornerRadius = style.actionRadius,
                                            onClick = ::deleteSelectedChapters
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (book.bookUrl.isEmpty()) { //参数缺失（如异常重建）时直接关闭，避免空书引发后续错乱
            dismissAllowingStateLoss()
            return
        }
        loadChapters(searchQuery)
    }

    private fun onChapterClick(item: CacheChapterItem) {
        if (!selectionMode) {
            callback?.openCacheChapter(book, item.chapter)
            return
        }
        toggleSelection(item)
    }

    private fun onChapterLongClick(item: CacheChapterItem) {
        if (!selectionMode) {
            selectionMode = true
        }
        toggleSelection(item)
    }

    private fun toggleSelection(item: CacheChapterItem) {
        val next = selectedKeys.toMutableSet()
        if (!next.add(item.key)) {
            next.remove(item.key)
        }
        selectedKeys = next
    }

    private fun clearSelectionMode() {
        selectionMode = false
        selectedKeys = emptySet()
    }

    private fun switchFilter(newFilter: CacheChapterFilter) {
        if (filter == newFilter) return
        filter = newFilter
        clearSelectionMode()
        loadChapters(searchQuery)
    }

    private fun selectedItems(): List<CacheChapterItem> {
        if (selectedKeys.isEmpty()) return emptyList()
        return items.filter { selectedKeys.contains(it.key) }
    }

    private fun loadChapters(key: String? = null) {
        chapterLoadJob?.cancel()
        val searchKey = key?.trim()
        val shouldDebounce = !searchKey.isNullOrBlank()
        if (!shouldDebounce) {
            isLoading = true
        }
        lateinit var job: Job
        job = viewLifecycleOwner.lifecycleScope.launch(start = CoroutineStart.LAZY) {
            try {
                if (shouldDebounce) {
                    delay(SEARCH_DEBOUNCE_MS)
                    if (chapterLoadJob !== job) return@launch
                    isLoading = true
                }
                val loaded = viewModel.getChapterItems(book, searchKey, filter)
                if (chapterLoadJob !== job) return@launch
                items = loaded
                message = if (loaded.isEmpty()) getString(R.string.chapter_list_empty) else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (chapterLoadJob !== job) return@launch
                message = e.localizedMessage
            } finally {
                if (chapterLoadJob === job) {
                    isLoading = false
                }
            }
        }
        chapterLoadJob = job
        job.start()
    }

    private fun cacheSelectedChapters() {
        val selected = selectedItems().filterNot { it.cached }
        if (selected.isEmpty()) {
            toastOnUi(R.string.cache_manage_batch_empty)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            kotlin.runCatching {
                if (book.isAudio) {
                    viewModel.cacheAudioChapters(book, selected.map { it.chapter })
                } else {
                    viewModel.cacheBookChapters(book, selected.map { it.chapter })
                }
            }.onSuccess { count ->
                callback?.onCacheChanged()
                clearSelectionMode()
                if (book.isAudio && count > 0) {
                    toastOnUi(getString(R.string.cache_manage_audio_cache_started, count))
                    dismissAllowingStateLoss()
                } else {
                    loadChapters(searchQuery)
                    toastOnUi(getString(R.string.cache_manage_cache_selected_done, count))
                }
            }.onFailure {
                if (it is CancellationException) throw it
                toastOnUi(getString(R.string.cache_manage_cache_failed, it.localizedMessage))
            }
        }
    }

    private fun deleteSelectedChapters() {
        val selected = selectedItems().filter { it.cached }
        if (selected.isEmpty()) {
            toastOnUi(R.string.cache_manage_batch_empty)
            return
        }
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.cache_manage_delete_selected_confirm, selected.size),
            dangerPositive = true,
            onPositive = {
                isLoading = true
                viewLifecycleOwner.lifecycleScope.launch {
                    kotlin.runCatching {
                        viewModel.deleteChapterCaches(book, selected.map { it.chapter })
                    }.onSuccess {
                        callback?.onCacheChanged()
                        clearSelectionMode()
                        loadChapters(searchQuery)
                        toastOnUi(R.string.delete_success)
                    }.onFailure {
                        if (it is CancellationException) throw it
                        isLoading = false
                        toastOnUi(
                            getString(
                                R.string.cache_manage_delete_chapter_failed,
                                it.localizedMessage
                            )
                        )
                    }
                }
            }
        )
    }

    interface Callback {
        fun onCacheChanged()
        fun openCacheChapter(book: Book, chapter: BookChapter) {}
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 180L
        private val FILTER_OPTIONS = listOf(
            CacheChapterFilter.ALL to R.string.cache_manage_all_chapters,
            CacheChapterFilter.CACHED to R.string.cache_manage_cached,
            CacheChapterFilter.UNCACHED to R.string.cache_manage_not_cached
        )

        fun newInstance(book: Book): CacheChapterDialog {
            return CacheChapterDialog().apply {
                arguments = bundleOf("book" to book)
            }
        }
    }
}

private val CacheChapterItem.key: String
    get() = "${chapter.bookUrl}\u0000${chapter.index}\u0000${chapter.url}"
