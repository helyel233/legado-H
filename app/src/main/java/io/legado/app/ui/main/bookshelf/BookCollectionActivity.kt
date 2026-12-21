package io.legado.app.ui.main.bookshelf

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookCollectionWithItems
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isNotShelf
import io.legado.app.help.book.shelfKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.ui.book.info.BookInfoActivity
import io.legado.app.ui.book.manage.BookshelfManageViewModel
import io.legado.app.ui.main.bookshelf.compose.BookshelfCollectionItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfComposeCover
import io.legado.app.ui.main.bookshelf.compose.LocalBookshelfAppearanceVersion
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.cnCompare
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

class BookCollectionActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private val collectionId by lazy { intent.getLongExtra("collectionId", 0L) }
    private val manageViewModel: BookshelfManageViewModel by viewModels()

    private var collectionName by mutableStateOf("")
    private var itemsState by mutableStateOf<List<Any>>(emptyList())
    private var selectedBookKeys by mutableStateOf<Set<String>>(emptySet())
    private var selectedCollectionIds by mutableStateOf<Set<Long>>(emptySet())
    private var appearanceVersion by mutableIntStateOf(0)

    // 拖拽状态：锚点卡片跟随手指平移，落点由 itemBounds 命中判定（空白=移回书架根）
    private var dragAnchorKey by mutableStateOf<String?>(null)
    private var dragOffset by mutableStateOf(Offset.Zero)
    private var dropTargetKey by mutableStateOf<String?>(null)
    private var dropTargetIsRoot by mutableStateOf(false)
    private val itemBounds = mutableStateMapOf<String, Rect>()

    override fun onResume() {
        super.onResume()
        appearanceVersion++
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        collectionName = getString(R.string.book_collection)
        onBackPressedDispatcher.addCallback(this) {
            if (hasSelection()) {
                clearSelection()
            } else {
                finish()
            }
        }

        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val items = itemsState
                val selectedBooks = selectedBookList()
                val selectedCollections = selectedCollectionList()
                val totalSelected = selectedBooks.size + selectedCollections.size
                val spanCount = AppConfig.bookshelfLayout.takeIf { it >= 2 } ?: 3

                // 列表刷新后清理失效的命中区域，避免拖到已被删除的卡片
                LaunchedEffect(items) {
                    itemBounds.keys.retainAll(items.mapTo(hashSetOf()) { itemKey(it) })
                }

                val bottomActions = buildList {
                    if (selectedBooks.size == 1 && selectedCollections.isEmpty()) {
                        add(
                            AppManagementAction(
                                text = getString(R.string.book_info_action),
                                onClick = {
                                    selectedBooks.singleOrNull()?.let {
                                        openBookInfo(it)
                                        clearSelection()
                                    }
                                }
                            )
                        )
                    }
                    add(
                        AppManagementAction(
                            text = getString(R.string.add_to_collection),
                            onClick = {
                                val urls = selectedBooks.map { it.bookUrl }
                                val collectionIds = selectedCollections.map { it.id }.toLongArray()
                                if (urls.isNotEmpty() || collectionIds.isNotEmpty()) {
                                    showDialogFragment(
                                        BookCollectionSelectDialog(
                                            ArrayList(urls),
                                            collectionIds,
                                            parentCollectionId = collectionId
                                        )
                                    )
                                    clearSelection()
                                }
                            }
                        )
                    )
                    if (selectedBooks.isNotEmpty() && selectedCollections.isEmpty()) {
                        add(
                            AppManagementAction(
                                text = getString(R.string.add_to_group),
                                onClick = {
                                    val urls = selectedBooks.map { it.bookUrl }
                                    if (urls.isNotEmpty()) {
                                        showDialogFragment(BookGroupSelectDialog(ArrayList(urls)))
                                        clearSelection()
                                    }
                                }
                            )
                        )
                    }
                    add(
                        AppManagementAction(
                            text = getString(R.string.book_drop_target_back_home),
                            onClick = { moveItemsToRoot(selectedBooks, selectedCollections) }
                        )
                    )
                    if (selectedCollections.isNotEmpty() && selectedBooks.isEmpty()) {
                        add(
                            AppManagementAction(
                                text = getString(R.string.delete_book_collection),
                                danger = true,
                                onClick = ::deleteSelectedCollections
                            )
                        )
                    } else if (selectedBooks.isNotEmpty() && selectedCollections.isEmpty()) {
                        add(
                            AppManagementAction(
                                text = getString(R.string.remove_from_bookshelf),
                                danger = true,
                                onClick = ::alertDeleteSelectedBooks
                            )
                        )
                    }
                }

                AppManagementScaffold(
                    title = "$collectionName (${items.size})",
                    selectedCount = totalSelected,
                    totalCount = items.size,
                    topActions = if (collectionId > 0L) {
                        listOf(
                            AppManagementAction(
                                text = getString(R.string.rename),
                                iconRes = R.drawable.ic_edit,
                                onClick = ::showRenameCollectionDialog
                            )
                        )
                    } else {
                        emptyList()
                    },
                    bottomActions = bottomActions,
                    onBack = { if (hasSelection()) clearSelection() else finish() },
                    onSelectAll = ::selectAllCurrentPage,
                    onInvertSelection = ::invertSelection
                ) { palette ->
                    val badgeCorner = palette.miuix.actionRadius ?: 10.dp
                    val innerRadius = (with(LocalDensity.current) { palette.settings.panelRadiusPx.toDp() } - 4.dp)
                        .coerceAtLeast(6.dp)
                    if (items.isEmpty()) {
                        ListStatePlaceholder(
                            text = getString(R.string.book_collection_empty),
                            textColor = palette.settings.secondaryText,
                            accentColor = palette.settings.accent,
                            fontFamily = palette.settings.bodyFontFamily
                        )
                    } else {
                        CompositionLocalProvider(LocalBookshelfAppearanceVersion provides appearanceVersion) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(spanCount),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding(),
                                contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    items = items,
                                    key = { item -> itemKey(item) },
                                    contentType = { item -> if (item is BookCollectionShelfItem) "collection" else "book" }
                                ) { item ->
                                    val itemKeyValue = itemKey(item)
                                    when (item) {
                                        is BookCollectionShelfItem -> {
                                            val selected = item.id in selectedCollectionIds
                                            AppManagementCard(
                                                palette = palette,
                                                modifier = Modifier.collectionDragHandle(
                                                    item = item,
                                                    key = itemKeyValue,
                                                    accent = palette.settings.accent
                                                ),
                                                insidePadding = PaddingValues(6.dp),
                                                onClick = {
                                                    if (hasSelection()) toggleSelection(item)
                                                    else openCollection(item)
                                                },
                                                // 长按只负责选中（与原行为一致），拖动由 collectionDragHandle 接管
                                                onLongClick = { if (!selected) toggleSelection(item) }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(0.75f)
                                                        .clip(RoundedCornerShape(innerRadius))
                                                ) {
                                                    BookshelfComposeCover(
                                                        item = BookshelfCollectionItemUi(
                                                            collection = item.collection,
                                                            bookCount = item.books.size,
                                                            previewBooks = item.previewBooks
                                                        ),
                                                        modifier = Modifier.fillMaxSize(),
                                                        lifecycle = lifecycle,
                                                        fillBounds = true
                                                    )
                                                    Surface(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(6.dp),
                                                        shape = RoundedCornerShape(badgeCorner),
                                                        color = Color(palette.settings.row).copy(alpha = 0.9f)
                                                    ) {
                                                        Text(
                                                            text = item.count.toString(),
                                                            color = palette.settings.primaryText,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    if (selected) {
                                                        Surface(
                                                            modifier = Modifier
                                                                .align(Alignment.TopStart)
                                                                .padding(6.dp),
                                                            shape = RoundedCornerShape(badgeCorner),
                                                            color = Color(palette.settings.row).copy(alpha = 0.92f)
                                                        ) {
                                                            Text(
                                                                text = "✓",
                                                                color = palette.settings.accent,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = item.name,
                                                    color = palette.settings.primaryText,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    fontFamily = palette.settings.bodyFontFamily,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        is Book -> {
                                            val selected = item.shelfKey in selectedBookKeys
                                            AppManagementCard(
                                                palette = palette,
                                                modifier = Modifier.collectionDragHandle(
                                                    item = item,
                                                    key = itemKeyValue,
                                                    accent = palette.settings.accent
                                                ),
                                                insidePadding = PaddingValues(6.dp),
                                                onClick = {
                                                    if (hasSelection()) toggleSelection(item)
                                                    else open(item)
                                                },
                                                // 长按只负责选中（与原行为一致），拖动由 collectionDragHandle 接管
                                                onLongClick = { if (!selected) toggleSelection(item) }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(0.75f)
                                                        .clip(RoundedCornerShape(innerRadius))
                                                ) {
                                                    BookCoverImage(
                                                        book = item,
                                                        modifier = Modifier.fillMaxSize(),
                                                        style = CoverImageView.CoverStyle.GRID,
                                                        lifecycle = lifecycle,
                                                        fillBounds = true,
                                                        appearanceVersion = appearanceVersion
                                                    )
                                                    if (selected) {
                                                        Surface(
                                                            modifier = Modifier
                                                                .align(Alignment.TopStart)
                                                                .padding(6.dp),
                                                            shape = RoundedCornerShape(badgeCorner),
                                                            color = Color(palette.settings.row).copy(alpha = 0.92f)
                                                        ) {
                                                            Text(
                                                                text = "✓",
                                                                color = palette.settings.accent,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = item.name,
                                                    color = palette.settings.primaryText,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Medium,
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
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val collection = appDb.bookCollectionDao.getCollection(collectionId)
            withContext(Dispatchers.Main) {
                collectionName = collection?.name ?: getString(R.string.book_collection)
            }
        }
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                appDb.bookCollectionDao.normalizeLocations()
            }
            combine(
                appDb.bookCollectionDao.flowBooks(collectionId),
                appDb.bookCollectionDao.flowChildCollections(collectionId)
            ) { list, childCollections ->
                val sortedBooks = sortBooks(list.filterNot { it.isNotShelf })
                val visibleBookUrls = sortedBooks.mapTo(hashSetOf()) { it.bookUrl }
                val childItems = buildCollectionShelfItems(
                    childCollections,
                    visibleBookUrls
                )
                childItems + sortedBooks
            }.catch {
                AppLog.put("合集详情更新出错", it)
            }.flowOn(Dispatchers.IO).conflate().collect { loadedItems ->
                itemsState = loadedItems
                val validBookKeys = loadedItems.filterIsInstance<Book>().mapTo(hashSetOf()) { it.shelfKey }
                val validColIds = loadedItems.filterIsInstance<BookCollectionShelfItem>().mapTo(hashSetOf()) { it.id }
                selectedBookKeys = selectedBookKeys.filterTo(linkedSetOf()) { it in validBookKeys }
                selectedCollectionIds = selectedCollectionIds.filterTo(linkedSetOf()) { it in validColIds }
                // collect 体在主线程执行，flowOn 只影响上游：这里查库必须自己切 IO
                val name = withContext(Dispatchers.IO) {
                    appDb.bookCollectionDao.getCollection(collectionId)?.name
                } ?: getString(R.string.book_collection)
                collectionName = name
            }
        }
    }

    private fun showRenameCollectionDialog() {
        if (collectionId <= 0L) return
        lifecycleScope.launch {
            val collection = withContext(Dispatchers.IO) {
                appDb.bookCollectionDao.getCollection(collectionId)
            } ?: return@launch
            showComposeTextInputDialog(
                title = getString(R.string.rename),
                hint = getString(R.string.book_collection_name_hint),
                initialValue = collection.name,
                onPositive = { raw ->
                    val name = raw.trim()
                    if (name.isBlank() || name == collection.name) return@showComposeTextInputDialog
                    lifecycleScope.launch(Dispatchers.IO) {
                        appDb.bookCollectionDao.update(collection.copy(name = name))
                        withContext(Dispatchers.Main) {
                            collectionName = name
                            postEvent(EventBus.BOOKSHELF_REFRESH, "")
                        }
                    }
                }
            )
        }
    }

    private fun sortBooks(books: List<Book>): List<Book> {
        return when (AppConfig.bookshelfSort) {
            1 -> books.sortedByDescending { it.latestChapterTime }
            2 -> books.sortedWith { o1, o2 -> o1.name.cnCompare(o2.name) }
            3 -> books.sortedBy { it.order }
            4 -> books.sortedByDescending { max(it.latestChapterTime, it.durChapterTime) }
            5 -> books.sortedWith { o1, o2 -> o1.author.cnCompare(o2.author) }
            else -> books
        }
    }

    private fun buildCollectionShelfItems(
        collections: List<BookCollectionWithItems>,
        visibleBookUrls: Set<String>
    ): List<BookCollectionShelfItem> {
        val visibleBooksByCollectionId = collections.associate { item ->
            item.collection.collectionId to
                item.books.filter { it.bookUrl in visibleBookUrls || !it.isNotShelf }
        }
        return collections.mapNotNull { item ->
            val visibleBooks = visibleBooksByCollectionId[item.collection.collectionId].orEmpty()
            if (visibleBooks.isEmpty() && item.childCollections.isEmpty()) {
                null
            } else {
                BookCollectionShelfItem(
                    collection = item.collection,
                    books = visibleBooks,
                    childCollections = item.childCollections,
                    previewBooks = (
                        visibleBooks + appDb.bookCollectionDao.previewBooksInCollection(
                            item.collection.collectionId,
                            4
                        )
                        ).distinctBy { it.shelfKey }.take(4)
                )
            }
        }
    }

    private fun selectedBookList(): List<Book> {
        return itemsState.filterIsInstance<Book>().filter { it.shelfKey in selectedBookKeys }
    }

    private fun selectedCollectionList(): List<BookCollectionShelfItem> {
        return itemsState.filterIsInstance<BookCollectionShelfItem>().filter { it.id in selectedCollectionIds }
    }

    private fun hasSelection(): Boolean {
        return selectedBookKeys.isNotEmpty() || selectedCollectionIds.isNotEmpty()
    }

    private fun clearSelection() {
        selectedBookKeys = emptySet()
        selectedCollectionIds = emptySet()
    }

    private fun toggleSelection(book: Book) {
        selectedBookKeys = if (book.shelfKey in selectedBookKeys) {
            selectedBookKeys - book.shelfKey
        } else {
            selectedBookKeys + book.shelfKey
        }
    }

    private fun toggleSelection(collection: BookCollectionShelfItem) {
        selectedCollectionIds = if (collection.id in selectedCollectionIds) {
            selectedCollectionIds - collection.id
        } else {
            selectedCollectionIds + collection.id
        }
    }

    private fun selectAllCurrentPage() {
        if (itemsState.isEmpty()) return
        val allBookKeys = itemsState.filterIsInstance<Book>().mapTo(linkedSetOf()) { it.shelfKey }
        val allColIds = itemsState.filterIsInstance<BookCollectionShelfItem>().mapTo(linkedSetOf()) { it.id }
        if (selectedBookKeys.containsAll(allBookKeys) && selectedCollectionIds.containsAll(allColIds)) {
            clearSelection()
        } else {
            selectedBookKeys = allBookKeys
            selectedCollectionIds = allColIds
        }
    }

    private fun invertSelection() {
        if (itemsState.isEmpty()) return
        val allBookKeys = itemsState.filterIsInstance<Book>().mapTo(linkedSetOf()) { it.shelfKey }
        val allColIds = itemsState.filterIsInstance<BookCollectionShelfItem>().mapTo(linkedSetOf()) { it.id }
        selectedBookKeys = allBookKeys.filterTo(linkedSetOf()) { it !in selectedBookKeys }
        selectedCollectionIds = allColIds.filterTo(linkedSetOf()) { it !in selectedCollectionIds }
    }

    private fun alertDeleteSelectedBooks() {
        val books = selectedBookList()
        if (books.isEmpty()) return
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            // 没有本地书就没有原文件可删，不渲染复选框，回调拿到的是 advancedCheckboxDefault
            advancedCheckboxLabel = getString(R.string.delete_book_file)
                .takeIf { books.any { book -> book.isLocal } },
            advancedCheckboxDefault = LocalConfig.deleteBookOriginal,
            directCheckbox = true,
            onPositiveWithCheck = { deleteOriginal ->
                LocalConfig.deleteBookOriginal = deleteOriginal
                manageViewModel.deleteBook(books, deleteOriginal)
                clearSelection()
            }
        )
    }

    private fun deleteSelectedCollections() {
        val collectionIds = selectedCollectionList().map { it.id }
        if (collectionIds.isEmpty()) return
        lifecycleScope.launch(Dispatchers.IO) {
            appDb.bookCollectionDao.deleteCollectionsAndRelease(collectionIds)
            withContext(Dispatchers.Main) {
                clearSelection()
                postEvent(EventBus.BOOKSHELF_REFRESH, "")
            }
        }
    }

    private fun itemKey(item: Any): String = when (item) {
        is BookCollectionShelfItem -> "collection:${item.id}"
        is Book -> "book:${item.shelfKey}"
        else -> item.hashCode().toString()
    }

    /**
     * 合集详情页的拖拽入口：长按后移动即开始拖拽，落点由 [findCollectionDropTarget] 判定。
     * shortcut: 多选时只平移锚点卡片、不画原实现的堆叠卡片，也没有拖到边缘自动滚屏；
     * 需要堆叠视觉或跨屏拖拽时再补
     */
    private fun Modifier.collectionDragHandle(
        item: Any,
        key: String,
        accent: Color
    ): Modifier = this
        .onGloballyPositioned { itemBounds[key] = it.boundsInRoot() }
        .graphicsLayer {
            if (key == dragAnchorKey) {
                translationX = dragOffset.x
                translationY = dragOffset.y
                scaleX = 1.04f
                scaleY = 1.04f
            }
        }
        .drawBehind {
            if (key == dropTargetKey) {
                drawRoundRect(
                    color = accent,
                    style = Stroke(width = 3.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
                )
            }
        }
        .pointerInput(key) {
            detectDragGesturesAfterLongPress(
                onDragStart = { dragStart(item, key) },
                onDrag = { change, amount ->
                    dragOffset += amount
                    change.consume()
                    updateDropTarget(key, change.position)
                },
                onDragEnd = { finishDrag() },
                onDragCancel = { resetDrag() }
            )
        }

    private fun dragStart(item: Any, key: String) {
        // 拖拽集合 = 当前选中集；长按只选不取消，这里再做一次兜底补齐
        when (item) {
            is Book -> if (item.shelfKey !in selectedBookKeys) toggleSelection(item)
            is BookCollectionShelfItem -> if (item.id !in selectedCollectionIds) toggleSelection(item)
        }
        dragAnchorKey = key
        dragOffset = Offset.Zero
        dropTargetKey = null
        dropTargetIsRoot = false
    }

    private fun updateDropTarget(anchorKey: String, position: Offset) {
        val origin = itemBounds[anchorKey]?.topLeft ?: return
        val excluded = buildSet {
            selectedBookKeys.forEach { add("book:$it") }
            selectedCollectionIds.forEach { add("collection:$it") }
        }
        val hit = findCollectionDropTarget(origin + position, itemBounds, excluded)
        dropTargetIsRoot = hit == COLLECTION_DROP_ROOT
        dropTargetKey = hit.takeUnless { it == COLLECTION_DROP_ROOT }
    }

    private fun finishDrag() {
        val target = dropTargetKey
        val isRoot = dropTargetIsRoot
        resetDrag()
        val books = selectedBookList()
        val collections = selectedCollectionList()
        if (books.isEmpty() && collections.isEmpty()) return
        when {
            target != null && target.startsWith("collection:") -> {
                val targetId = target.removePrefix("collection:").toLongOrNull() ?: return
                // 拖回自己所在的合集没有意义
                if (targetId == collectionId) return
                addItemsToCollection(books, collections, targetId)
            }
            target != null && target.startsWith("book:") -> {
                // 拖到书上：打开合集选择器，顺手可新建合集（与原拖拽语义一致）
                showDialogFragment(
                    BookCollectionSelectDialog(
                        ArrayList(books.map { it.bookUrl }),
                        collections.map { it.id }.toLongArray(),
                        openCreate = true,
                        parentCollectionId = collectionId
                    )
                )
                clearSelection()
            }
            isRoot -> moveItemsToRoot(books, collections)
        }
    }

    private fun resetDrag() {
        dragAnchorKey = null
        dragOffset = Offset.Zero
        dropTargetKey = null
        dropTargetIsRoot = false
    }

    private fun addItemsToCollection(
        books: List<Book>,
        collections: List<BookCollectionShelfItem>,
        targetId: Long
    ) {
        lifecycleScope.launch(Dispatchers.IO) {
            appDb.bookCollectionDao.addBookUrls(targetId, books.map { it.bookUrl })
            appDb.bookCollectionDao.addChildCollectionIds(targetId, collections.map { it.id })
            withContext(Dispatchers.Main) {
                toastOnUi(R.string.book_collection_added)
                clearSelection()
                postEvent(EventBus.BOOKSHELF_REFRESH, "")
            }
        }
    }

    private fun moveItemsToRoot(
        books: List<Book>,
        collections: List<BookCollectionShelfItem>
    ) {
        if (books.isEmpty() && collections.isEmpty()) return
        lifecycleScope.launch(Dispatchers.IO) {
            val bookUrls = books.map { it.bookUrl }
            val collectionIds = collections.map { it.id }
            appDb.bookCollectionDao.moveItemsToRoot(bookUrls, collectionIds)
            withContext(Dispatchers.Main) {
                clearSelection()
                postEvent(EventBus.BOOKSHELF_REFRESH, "")
            }
        }
    }

    private fun open(book: Book) {
        startActivityForBook(book)
    }

    private fun openCollection(collection: BookCollectionShelfItem) {
        startActivity(
            Intent(this, BookCollectionActivity::class.java).putExtra(
                "collectionId",
                collection.id
            )
        )
    }

    private fun openBookInfo(book: Book) {
        startActivity<BookInfoActivity> {
            putExtra("name", book.name)
            putExtra("author", book.author)
            putExtra("bookUrl", book.bookUrl)
        }
    }
}

/** 拖到空白处 = 移回书架根 */
internal const val COLLECTION_DROP_ROOT = "root"

/**
 * 命中判定：返回落点条目 key（"collection:<id>" / "book:<shelfKey>"），
 * 点在空白处返回 [COLLECTION_DROP_ROOT]，[excludeKeys] 用于排除被拖动项自身。
 */
internal fun findCollectionDropTarget(
    point: Offset,
    bounds: Map<String, Rect>,
    excludeKeys: Set<String>
): String {
    for ((key, rect) in bounds) {
        if (key in excludeKeys) continue
        if (rect.contains(point)) return key
    }
    return COLLECTION_DROP_ROOT
}
