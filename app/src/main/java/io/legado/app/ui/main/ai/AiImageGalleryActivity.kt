package io.legado.app.ui.main.ai

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.bumptech.glide.Glide
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.entities.AiGeneratedImage
import io.legado.app.data.entities.AiImageGroup
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.ai.AiImageGalleryManager.GalleryFilter
import io.legado.app.help.glide.ImageLoader
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppPackageManageActionButton
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class AiImageGalleryActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var searchQuery by mutableStateOf("")
    private var groups by mutableStateOf<List<AiImageGroup>>(emptyList())
    private var images by mutableStateOf<List<AiGeneratedImage>>(emptyList())
    private var selectedIds by mutableStateOf<Set<String>>(emptySet())
    private var currentFilter by mutableStateOf<GalleryFilter>(GalleryFilter.ALL)
    private var fixedBookKey: String = ""
    private var fixedTitle: String = ""
    private var reloadJob: Job? = null
    @Volatile
    private var cleanedExpiredOnce = false

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        fixedBookKey = intent.getStringExtra(EXTRA_BOOK_KEY).orEmpty()
        fixedTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        if (fixedBookKey.isNotBlank()) {
            currentFilter = GalleryFilter.BOOK(fixedBookKey)
        }
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                AppManagementScaffold(
                    title = fixedTitle.ifBlank { getString(R.string.ai_image_gallery) },
                    selectedCount = selectedIds.size,
                    totalCount = images.size,
                    searchQuery = searchQuery,
                    searchHint = getString(R.string.search),
                    onSearchChange = {
                        searchQuery = it
                        reload(debounceMs = 150L)
                    },
                    bottomActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.ai_image_group),
                            onClick = ::showBatchGroupDialog
                        ),
                        AppManagementAction(
                            text = getString(R.string.cancel),
                            onClick = ::clearSelection
                        ),
                        AppManagementAction(
                            text = getString(R.string.delete),
                            danger = true,
                            onClick = ::confirmBatchDelete
                        )
                    ),
                    onBack = ::finish,
                    onSelectAll = ::selectAllVisibleImages,
                    onInvertSelection = ::invertSelection
                ) { palette ->
                    val badgeCorner = palette.miuix.actionRadius ?: 10.dp
                    val innerRadius = (with(LocalDensity.current) { palette.settings.panelRadiusPx.toDp() } - 4.dp)
                        .coerceAtLeast(6.dp)
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppPackageManageActionButton(
                                text = getString(R.string.ai_image_gallery_all),
                                palette = palette.miuix,
                                selected = currentFilter == GalleryFilter.ALL,
                                onClick = { selectFilter(GalleryFilter.ALL) }
                            )
                            AppPackageManageActionButton(
                                text = getString(R.string.ai_image_gallery_temporary),
                                palette = palette.miuix,
                                selected = currentFilter == GalleryFilter.TEMPORARY,
                                onClick = { selectFilter(GalleryFilter.TEMPORARY) }
                            )
                            AppPackageManageActionButton(
                                text = getString(R.string.favorites),
                                palette = palette.miuix,
                                selected = currentFilter == GalleryFilter.FAVORITE,
                                onClick = { selectFilter(GalleryFilter.FAVORITE) }
                            )
                            if (fixedBookKey.isNotBlank()) {
                                val bookFilter = GalleryFilter.BOOK(fixedBookKey)
                                AppPackageManageActionButton(
                                    text = appCtx.getString(R.string.ai_ui_this_book),
                                    palette = palette.miuix,
                                    selected = currentFilter == bookFilter,
                                    onClick = { selectFilter(bookFilter) }
                                )
                            }
                            val charFilter = GalleryFilter.SOURCE_TYPE(AiImageGalleryManager.SOURCE_TYPE_CHARACTER_AVATAR)
                            AppPackageManageActionButton(
                                text = appCtx.getString(R.string.ai_ui_character_images),
                                palette = palette.miuix,
                                selected = currentFilter == charFilter,
                                onClick = { selectFilter(charFilter) }
                            )
                            groups.forEach { group ->
                                val groupFilter = GalleryFilter.GROUP(group.id)
                                AppPackageManageActionButton(
                                    text = group.name,
                                    palette = palette.miuix,
                                    selected = currentFilter == groupFilter,
                                    onClick = { selectFilter(groupFilter) }
                                )
                            }
                        }
                        if (images.isEmpty()) {
                            ListStatePlaceholder(
                                text = getString(R.string.ai_image_gallery_empty),
                                textColor = palette.settings.secondaryText,
                                accentColor = palette.settings.accent,
                                fontFamily = palette.settings.bodyFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .navigationBarsPadding(),
                                contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(images, key = { it.id }) { item ->
                                    val selected = item.id in selectedIds
                                    AppManagementCard(
                                        palette = palette,
                                        insidePadding = PaddingValues(8.dp),
                                        onClick = {
                                            if (selectedIds.isNotEmpty()) {
                                                toggleSelection(item)
                                            } else {
                                                val dialog = AiImagePreviewDialog(item.id).apply {
                                                    setOnDismissListener { reload() }
                                                }
                                                showDialogFragment(dialog)
                                            }
                                        },
                                        onLongClick = { toggleSelection(item) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(174.dp)
                                                .clip(RoundedCornerShape(innerRadius))
                                        ) {
                                            AndroidView(
                                                factory = { ctx ->
                                                    ImageView(ctx).apply {
                                                        scaleType = ImageView.ScaleType.CENTER_CROP
                                                        contentDescription = item.name
                                                    }
                                                },
                                                update = { iv ->
                                                    if (iv.tag != item.localPath) {
                                                        iv.tag = item.localPath
                                                        ImageLoader.load(iv.context, item.localPath)
                                                            .error(R.drawable.image_loading_error)
                                                            .into(iv)
                                                    }
                                                },
                                                onRelease = { iv ->
                                                    runCatching { Glide.with(iv).clear(iv) }
                                                },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Surface(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp),
                                                shape = RoundedCornerShape(badgeCorner),
                                                color = Color(palette.settings.row).copy(alpha = 0.9f)
                                            ) {
                                                Text(
                                                    text = if (item.favorite) {
                                                        getString(R.string.in_favorites)
                                                    } else {
                                                        getString(R.string.ai_image_gallery_temporary)
                                                    },
                                                    color = if (item.favorite) palette.settings.accent else palette.settings.primaryText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = palette.settings.bodyFontFamily,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            if (selected) {
                                                Surface(
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(8.dp),
                                                    shape = RoundedCornerShape(badgeCorner),
                                                    color = Color(palette.settings.row).copy(alpha = 0.92f)
                                                ) {
                                                    Text(
                                                        text = "✓",
                                                        color = palette.settings.accent,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = item.name,
                                            color = palette.settings.primaryText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = palette.settings.bodyFontFamily,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = buildImageSubtitle(item),
                                            color = palette.settings.secondaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = palette.settings.bodyFontFamily,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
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

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun selectFilter(filter: GalleryFilter) {
        currentFilter = filter
        reload()
    }

    private fun reload(debounceMs: Long = 0L) {
        reloadJob?.cancel()
        val query = searchQuery.trim()
        val filter = currentFilter
        val shouldCleanup = !cleanedExpiredOnce
        reloadJob = lifecycleScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val data = withContext(Dispatchers.IO) {
                if (shouldCleanup) {
                    AiImageGalleryManager.cleanupExpiredTemporary()
                    cleanedExpiredOnce = true
                }
                val loadedGroups = AiImageGalleryManager.listGroups()
                val loadedImages = when {
                    query.isNotBlank() -> AiImageGalleryManager.listImages(GalleryFilter.SEARCH(query))
                        .let { list -> if (fixedBookKey.isBlank()) list else list.filter { it.bookKey == fixedBookKey } }
                    else -> AiImageGalleryManager.listImages(filter)
                }
                loadedGroups to loadedImages
            }
            groups = data.first
            images = data.second
            val validIds = data.second.mapTo(hashSetOf()) { it.id }
            selectedIds = selectedIds.filterTo(linkedSetOf()) { it in validIds }
        }
    }

    private fun toggleSelection(image: AiGeneratedImage) {
        selectedIds = if (image.id in selectedIds) {
            selectedIds - image.id
        } else {
            selectedIds + image.id
        }
    }

    private fun clearSelection() {
        selectedIds = emptySet()
    }

    private fun selectAllVisibleImages() {
        if (images.isEmpty()) return
        selectedIds = images.mapTo(linkedSetOf()) { it.id }
    }

    private fun invertSelection() {
        if (images.isEmpty()) return
        selectedIds = images.mapNotNullTo(linkedSetOf()) { item ->
            item.id.takeIf { it !in selectedIds }
        }
    }

    private fun showBatchGroupDialog() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) return
        lifecycleScope.launch {
            val currentGroups = withContext(Dispatchers.IO) { AiImageGalleryManager.listGroups() }
            val labels: List<CharSequence> = currentGroups.map { it.name } + getString(R.string.ai_image_new_group)
            showComposeChoiceListDialog(
                title = getString(R.string.ai_image_favorite_to),
                labels = labels
            ) { index ->
                val group = currentGroups.getOrNull(index)
                if (group != null) {
                    moveSelectedToGroup(ids, group.id)
                } else {
                    showCreateGroupDialog(ids)
                }
            }
        }
    }

    private fun showCreateGroupDialog(ids: List<String>) {
        showComposeTextInputDialog(
            title = getString(R.string.ai_image_new_group),
            hint = getString(R.string.ai_image_new_group),
            onPositive = { raw ->
                val name = raw.trim()
                if (name.isNotBlank()) {
                    lifecycleScope.launch {
                        val groupId = withContext(Dispatchers.IO) {
                            AiImageGalleryManager.createGroup(name).id
                        }
                        moveSelectedToGroup(ids, groupId)
                    }
                }
            }
        )
    }

    private fun moveSelectedToGroup(ids: List<String>, groupId: String?) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                AiImageGalleryManager.moveImagesToGroup(ids, groupId)
            }
            toastOnUi(appCtx.getString(R.string.ai_ui_moved_group))
            clearSelection()
            reload()
        }
    }

    private fun confirmBatchDelete() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) return
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = appCtx.getString(R.string.ai_ui_delete_selected_images, ids.size),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        AiImageGalleryManager.deleteImages(ids)
                    }
                    clearSelection()
                    reload()
                }
            }
        )
    }

    private fun buildImageSubtitle(item: AiGeneratedImage): String {
        return buildList {
            if (item.bookName.isNotBlank()) {
                add(item.bookName)
            }
            if (item.chapterTitle.isNotBlank()) {
                add(item.chapterTitle)
            }
            if (item.characterName.isNotBlank()) {
                add(item.characterName)
            }
            add(item.prompt.replace(Regex("\\s+"), " ").take(72))
        }.joinToString(" · ")
    }

    companion object {
        const val EXTRA_BOOK_KEY = "bookKey"
        const val EXTRA_TITLE = "title"
    }
}
