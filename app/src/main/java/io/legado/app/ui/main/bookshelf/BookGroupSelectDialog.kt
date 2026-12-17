package io.legado.app.ui.main.bookshelf

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookGroup
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.glass.BackdropCropGravity
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.postEvent
import io.legado.app.utils.setLayout
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

/**
 * 选择分组并把书籍加入该分组（自 legadoC 移植，剥离书架快捷方式相关逻辑）
 */
class BookGroupSelectDialog() : ComposeDialogFragment() {

    constructor(bookUrls: ArrayList<String>) : this() {
        arguments = Bundle().apply {
            putStringArrayList("bookUrls", bookUrls)
        }
    }

    override val dialogTheme: Int = R.style.Theme_Legado_ComposeDialog_Bottom
    override val dialogGravity: Int = Gravity.BOTTOM
    override val dialogWindowAnimations: Int = R.style.AnimDialogBottom

    private val bookUrls: List<String>
        get() = arguments?.getStringArrayList("bookUrls").orEmpty()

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
        val groupsFlow = rememberGroupFlow()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val groups by groupsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.SHEET,
                        corners = SurfaceCorners.TOP,
                        gravity = BackdropCropGravity.BOTTOM,
                        allowWallpaperGlass = false
                    )
                    val style = surfaceState.style
                    val palette = style.toMiuixPalette()
                    var showCreatePanel by remember { mutableStateOf(false) }
                    var newGroupName by remember { mutableStateOf("") }
                    val focusRequester = remember { FocusRequester() }

                    LaunchedEffect(showCreatePanel) {
                        if (showCreatePanel) {
                            runCatching { focusRequester.requestFocus() }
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
                                    text = stringResource(R.string.add_to_group),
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
                                        .clickable { showCreatePanel = true }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.add_group),
                                        color = style.accent,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = style.bodyFontFamily
                                    )
                                }
                            }

                            if (showCreatePanel) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppDialogTextField(
                                        value = newGroupName,
                                        onValueChange = { newGroupName = it },
                                        placeholder = stringResource(R.string.group_name),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(
                                            onDone = { createAndAddGroup(newGroupName) }
                                        ),
                                        focusRequester = focusRequester,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    LegadoMiuixActionButton(
                                        text = stringResource(android.R.string.ok),
                                        palette = palette,
                                        onClick = { createAndAddGroup(newGroupName) },
                                        primary = true,
                                        cornerRadius = style.actionRadius
                                    )
                                }
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(groups, key = { it.groupId }) { group ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = { addToGroup(group) },
                                                onLongClick = { renameGroup(group) }
                                            )
                                            .padding(horizontal = 24.dp, vertical = 14.dp)
                                    ) {
                                        Text(
                                            text = group.groupName,
                                            color = style.primaryText,
                                            style = MaterialTheme.typography.titleSmall,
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

    private fun rememberGroupFlow() = appDb.bookGroupDao.flowSelect()
        .map { groups -> groups.filter { it.groupId > 0 } }
        .conflate()

    private fun createAndAddGroup(rawName: String) {
        val name = rawName.trim()
        if (name.isBlank()) return
        lifecycleScope.launch(Dispatchers.IO) {
            if (!appDb.bookGroupDao.canAddGroup) {
                withContext(Dispatchers.Main) {
                    appCtx.toastOnUi(appCtx.getString(R.string.ui_main_group_limit_reached))
                }
                return@launch
            }
            val groupId = appDb.bookGroupDao.getUnusedId()
            val group = BookGroup(
                groupId = groupId,
                groupName = name,
                order = appDb.bookGroupDao.maxOrder + 1
            )
            appDb.bookGroupDao.getByID(groupId) ?: appDb.bookDao.removeGroup(groupId)
            appDb.bookGroupDao.insert(group)
            addBookUrlsToGroup(groupId)
        }
    }

    private fun addToGroup(group: BookGroup) {
        lifecycleScope.launch(Dispatchers.IO) {
            addBookUrlsToGroup(group.groupId)
        }
    }

    private suspend fun addBookUrlsToGroup(groupId: Long) {
        val books = bookUrls.mapNotNull { appDb.bookDao.getBook(it) }
        val updatedBooks = books.map { it.copy(group = it.group or groupId) }
        if (updatedBooks.isNotEmpty()) {
            appDb.bookDao.update(*updatedBooks.toTypedArray())
        }
        withContext(Dispatchers.Main) {
            postEvent(EventBus.BOOKSHELF_REFRESH, "")
            appCtx.toastOnUi(R.string.book_group_added)
            if (isAdded) dismissAllowingStateLoss()
        }
    }

    private fun renameGroup(group: BookGroup) {
        showComposeTextInputDialog(
            title = getString(R.string.rename),
            hint = getString(R.string.group_name),
            initialValue = group.groupName,
            onPositive = { raw ->
                val name = raw.trim()
                if (name.isBlank() || name == group.groupName) return@showComposeTextInputDialog
                lifecycleScope.launch(Dispatchers.IO) {
                    appDb.bookGroupDao.update(group.copy(groupName = name))
                    withContext(Dispatchers.Main) {
                        postEvent(EventBus.BOOKSHELF_REFRESH, "")
                        if (isAdded) dismissAllowingStateLoss()
                    }
                }
            }
        )
    }
}
