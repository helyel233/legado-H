package io.legado.app.ui.main.bookshelf

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookCollectionWithItems
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.glass.BackdropCropGravity
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.postEvent
import io.legado.app.utils.setLayout
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class BookCollectionSelectDialog() : ComposeDialogFragment() {

    constructor(bookUrls: ArrayList<String>) : this() {
        arguments = Bundle().apply {
            putStringArrayList("bookUrls", bookUrls)
        }
    }

    constructor(bookUrls: ArrayList<String>, openCreate: Boolean) : this() {
        arguments = Bundle().apply {
            putStringArrayList("bookUrls", bookUrls)
            putBoolean("openCreate", openCreate)
        }
    }

    constructor(
        bookUrls: ArrayList<String>,
        collectionIds: LongArray,
        openCreate: Boolean = false,
        parentCollectionId: Long = 0L
    ) : this() {
        arguments = Bundle().apply {
            putStringArrayList("bookUrls", bookUrls)
            putLongArray("collectionIds", collectionIds)
            putBoolean("openCreate", openCreate)
            putLong("parentCollectionId", parentCollectionId)
        }
    }

    override val dialogTheme: Int = R.style.Theme_Legado_ComposeDialog_Bottom
    override val dialogGravity: Int = Gravity.BOTTOM
    override val dialogWindowAnimations: Int = R.style.AnimDialogBottom

    private val bookUrls: List<String>
        get() = arguments?.getStringArrayList("bookUrls").orEmpty()
    private val collectionIds: List<Long>
        get() = arguments?.getLongArray("collectionIds")?.toList().orEmpty()
    private val parentCollectionId: Long
        get() = arguments?.getLong("parentCollectionId") ?: 0L

    private data class CollectionSelectItem(
        val source: BookCollectionWithItems,
        val previewBooks: List<Book>
    )

    override fun onStart() {
        super.onStart()
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, 0.58f)
    }

    @OptIn(ExperimentalFoundationApi::class)
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val collectionsFlow = appDb.bookCollectionDao.flowCollections()
            .map { collections ->
                collections
                    .filter { item -> item.collection.collectionId !in collectionIds }
                    .map { item ->
                        CollectionSelectItem(
                            source = item,
                            previewBooks = appDb.bookCollectionDao.previewBooksInCollection(
                                item.collection.collectionId,
                                4
                            )
                        )
                    }
            }
            .flowOn(Dispatchers.IO)
            .conflate()

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val items by collectionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.SHEET,
                        corners = SurfaceCorners.TOP,
                        gravity = BackdropCropGravity.BOTTOM,
                        allowWallpaperGlass = false
                    )
                    val style = surfaceState.style

                    LaunchedEffect(Unit) {
                        if (arguments?.getBoolean("openCreate") == true) {
                            arguments?.putBoolean("openCreate", false)
                            showNewCollectionDialog()
                        }
                    }

                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                                .imePadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppManagementIconAction(
                                    iconRes = R.drawable.ic_expand_more,
                                    contentDescription = stringResource(R.string.back),
                                    tint = style.primaryText,
                                    onClick = ::dismissAllowingStateLoss
                                )
                                Text(
                                    text = stringResource(R.string.add_to_collection),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = style.titleFontFamily,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(style.actionRadius))
                                        .clickable { showNewCollectionDialog() }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.new_book_collection),
                                        color = style.accent,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = style.bodyFontFamily
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = ::moveToRoot
                                    )
                            ) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(items, key = { it.source.collection.collectionId }) { item ->
                                        val collection = item.source.collection
                                        val dismissState = rememberSwipeToDismissBoxState(
                                            confirmValueChange = { value ->
                                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                                    deleteCollection(item)
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                        )
                                        SwipeToDismissBox(
                                            state = dismissState,
                                            enableDismissFromStartToEnd = false,
                                            backgroundContent = {
                                                if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(horizontal = 24.dp),
                                                        contentAlignment = Alignment.CenterEnd
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_outline_delete),
                                                            contentDescription = stringResource(R.string.delete),
                                                            tint = style.danger
                                                        )
                                                    }
                                                }
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .combinedClickable(
                                                        onClick = { addToCollection(item) },
                                                        onLongClick = { renameCollection(item) }
                                                    )
                                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                val previews = item.previewBooks.take(4)
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 48.dp, height = 64.dp)
                                                        .clip(MaterialTheme.shapes.small)
                                                        .background(style.fieldSurface)
                                                ) {
                                                    if (previews.isEmpty()) {
                                                        BookCoverImage(
                                                            book = Book(name = collection.name),
                                                            modifier = Modifier.fillMaxSize(),
                                                            style = CoverImageView.CoverStyle.GRID,
                                                            fragment = this@BookCollectionSelectDialog,
                                                            lifecycle = viewLifecycleOwner.lifecycle,
                                                            fillBounds = true
                                                        )
                                                    } else {
                                                        Column(modifier = Modifier.fillMaxSize()) {
                                                            previews.chunked(2).forEach { rowBooks ->
                                                                Row(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .weight(1f)
                                                                ) {
                                                                    rowBooks.forEach { preview ->
                                                                        BookCoverImage(
                                                                            book = preview,
                                                                            modifier = Modifier
                                                                                .weight(1f)
                                                                                .fillMaxHeight(),
                                                                            style = CoverImageView.CoverStyle.GRID,
                                                                            fragment = this@BookCollectionSelectDialog,
                                                                            lifecycle = viewLifecycleOwner.lifecycle,
                                                                            fillBounds = true
                                                                        )
                                                                    }
                                                                    if (rowBooks.size == 1) {
                                                                        Spacer(modifier = Modifier.weight(1f))
                                                                    }
                                                                }
                                                            }
                                                            if (previews.size <= 2) {
                                                                Spacer(modifier = Modifier.weight(1f))
                                                            }
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(14.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = collection.name,
                                                        color = style.primaryText,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Medium,
                                                        fontFamily = style.bodyFontFamily,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = stringResource(
                                                            R.string.book_collection_count,
                                                            item.source.books.size + item.source.childCollections.size
                                                        ),
                                                        color = style.secondaryText,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontFamily = style.bodyFontFamily,
                                                        maxLines = 1,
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
        }
    }

    private fun moveToRoot() {
        if (bookUrls.isEmpty() && collectionIds.isEmpty()) return
        lifecycleScope.launch(Dispatchers.IO) {
            appDb.bookCollectionDao.moveItemsToRoot(bookUrls, collectionIds)
            withContext(Dispatchers.Main) {
                postEvent(EventBus.BOOKSHELF_REFRESH, "")
                if (isAdded) dismissAllowingStateLoss()
            }
        }
    }

    private fun deleteCollection(item: CollectionSelectItem) {
        lifecycleScope.launch(Dispatchers.IO) {
            appDb.bookCollectionDao.deleteCollectionsAndRelease(
                listOf(item.source.collection.collectionId)
            )
            withContext(Dispatchers.Main) {
                postEvent(EventBus.BOOKSHELF_REFRESH, "")
            }
        }
    }

    private fun showNewCollectionDialog() {
        showComposeTextInputDialog(
            title = getString(R.string.new_book_collection),
            hint = getString(R.string.book_collection_name_hint),
            onPositive = { raw ->
                val name = raw.trim()
                if (name.isBlank()) return@showComposeTextInputDialog
                lifecycleScope.launch(Dispatchers.IO) {
                    val collectionId = appDb.bookCollectionDao.createCollection(name)
                    appDb.bookCollectionDao.addBookUrls(collectionId, bookUrls)
                    appDb.bookCollectionDao.addChildCollectionIds(collectionId, collectionIds)
                    if (parentCollectionId > 0) {
                        appDb.bookCollectionDao.addChildCollectionIds(
                            parentCollectionId,
                            listOf(collectionId)
                        )
                    }
                    withContext(Dispatchers.Main) {
                        postEvent(EventBus.BOOKSHELF_REFRESH, "")
                        appCtx.toastOnUi(R.string.book_collection_added)
                        if (isAdded) dismissAllowingStateLoss()
                    }
                }
            }
        )
    }

    private fun renameCollection(item: CollectionSelectItem) {
        val collection = item.source.collection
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
                        postEvent(EventBus.BOOKSHELF_REFRESH, "")
                        if (isAdded) dismissAllowingStateLoss()
                    }
                }
            }
        )
    }

    private fun addToCollection(item: CollectionSelectItem) {
        if (bookUrls.isEmpty() && collectionIds.isEmpty()) {
            // 无待加入条目时作为合集管理入口，点击直接打开合集详情
            startActivity<BookCollectionActivity> {
                putExtra("collectionId", item.source.collection.collectionId)
            }
            dismissAllowingStateLoss()
            return
        }
        lifecycleScope.launch(Dispatchers.IO) {
            appDb.bookCollectionDao.addBookUrls(item.source.collection.collectionId, bookUrls)
            appDb.bookCollectionDao.addChildCollectionIds(
                item.source.collection.collectionId,
                collectionIds
            )
            withContext(Dispatchers.Main) {
                postEvent(EventBus.BOOKSHELF_REFRESH, "")
                toastOnUi(R.string.book_collection_added)
                dismissAllowingStateLoss()
            }
        }
    }
}
