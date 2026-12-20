package io.legado.app.ui.book.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.SearchBook
import io.legado.app.data.entities.SearchKeyword
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementMoreActionButton
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.AppStrokeTokens

/**
 * 搜索页统一 Compose 屏幕：承接顶部搜索框 + 溢出菜单、进度条、
 * 书源分组快捷芯片条、输入帮助区与搜索结果区。
 */
@Composable
fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onBack: () -> Unit,
    menuActionsProvider: () -> List<AppManagementMenuAction>,
    showInputHelp: Boolean,
    onSearchFocusChanged: (Boolean) -> Unit,
    autoFocusSignal: Int,
    clearFocusSignal: Int,
    isSearching: Boolean,
    canResumeSearch: Boolean,
    onStartStopClick: () -> Unit,
    enabledGroups: List<String>,
    selectedScopeGroups: Set<String>,
    isSingleSourceScope: Boolean,
    onSelectGroupScope: (String) -> Unit,
    bookshelfHintBooks: List<Book>,
    historyKeywords: List<SearchKeyword>,
    onHistoryBookClick: (Book) -> Unit,
    onHistoryClick: (String) -> Unit,
    onHistoryDelete: (SearchKeyword) -> Unit,
    onClearHistory: () -> Unit,
    searchResults: List<SearchBook>,
    hasMore: Boolean,
    scrollToTopSignal: Int,
    bookshelfTick: Int,
    searchFinished: Boolean,
    isInBookshelf: (SearchBook) -> Boolean,
    lifecycle: Lifecycle,
    onResultBookClick: (SearchBook) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
        val palette = rememberAppManagementPalette()
        val dialogStyle = rememberAppDialogStyle()
        val glassSignature = rememberGlassConfigSignature()
        val density = LocalDensity.current
        val actionRadiusPx = with(density) { dialogStyle.actionRadius.toPx() }
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val searchFocusRequester = remember { FocusRequester() }
        val resultListState = rememberLazyListState()
        val imeVisible = WindowInsets.ime.getBottom(density) > 0

        LaunchedEffect(autoFocusSignal) {
            if (autoFocusSignal > 0) {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            }
        }
        LaunchedEffect(clearFocusSignal) {
            if (clearFocusSignal > 0) {
                focusManager.clearFocus()
                keyboardController?.hide()
            }
        }

        val showGroupBar = (imeVisible || showInputHelp) && enabledGroups.isNotEmpty()

        Column(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppManagementIconAction(
                    iconRes = R.drawable.ic_arrow_back,
                    contentDescription = stringResource(R.string.back),
                    tint = palette.settings.primaryText,
                    onClick = onBack
                )
                Spacer(modifier = Modifier.width(4.dp))
                GlassPanel(
                    domain = GlassSamplingDomain.WALLPAPER,
                    cornerRadiusPx = actionRadiusPx,
                    configSignature = glassSignature,
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { onSearchFocusChanged(it.hasFocus) },
                    fallback = Modifier.background(
                        dialogStyle.fieldSurface,
                        RoundedCornerShape(dialogStyle.actionRadius)
                    ),
                    requireWallpaperHost = true
                ) {
                    AppSearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        hint = stringResource(R.string.search_book_key),
                        palette = palette,
                        onSearch = { onSubmitSearch(query) },
                        containerColor = Color.Transparent,
                        outline = false,
                        focusRequester = searchFocusRequester
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                AppManagementMoreActionButton(
                    actionsProvider = menuActionsProvider,
                    palette = palette,
                    iconRes = R.drawable.ic_more_vert,
                    contentDescription = stringResource(R.string.menu),
                    tint = palette.settings.secondaryText
                )
            }

            if (isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = palette.settings.accent,
                    trackColor = Color.Transparent
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (showInputHelp) {
                    SearchInputHelpScreen(
                        bookshelfBooks = bookshelfHintBooks,
                        historyKeywords = historyKeywords,
                        onBookClick = onHistoryBookClick,
                        onHistoryClick = onHistoryClick,
                        onHistoryDelete = onHistoryDelete,
                        onClearHistory = onClearHistory,
                        modifier = if (showGroupBar) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                                .imePadding()
                        }
                    )
                } else {
                    SearchResultScreen(
                        books = searchResults,
                        isLoading = isSearching,
                        hasMore = hasMore,
                        scrollToTopSignal = scrollToTopSignal,
                        bookshelfTick = bookshelfTick,
                        searchFinished = searchFinished,
                        isInBookshelf = isInBookshelf,
                        lifecycle = lifecycle,
                        onBookClick = onResultBookClick,
                        onLoadMore = onLoadMore,
                        modifier = Modifier.fillMaxSize(),
                        listState = resultListState
                    )
                    if (isSearching || canResumeSearch) {
                        SmallFloatingActionButton(
                            onClick = onStartStopClick,
                            shape = CircleShape,
                            containerColor = palette.settings.accent,
                            contentColor = palette.settings.onAccent,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .then(
                                    if (showGroupBar) {
                                        Modifier
                                    } else {
                                        Modifier
                                            .navigationBarsPadding()
                                            .imePadding()
                                    }
                                )
                                .padding(16.dp)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isSearching) {
                                        R.drawable.ic_stop_black_24dp
                                    } else {
                                        R.drawable.ic_play_24dp
                                    }
                                ),
                                contentDescription = stringResource(
                                    if (isSearching) R.string.stop else R.string.search
                                )
                            )
                        }
                    }
                }
            }

            if (showGroupBar) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .heightIn(min = 46.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "__all__") {
                        SearchSourceGroupChip(
                            title = stringResource(R.string.all_source),
                            selected = !isSingleSourceScope && selectedScopeGroups.isEmpty(),
                            palette = palette,
                            cornerRadius = dialogStyle.actionRadius,
                            onClick = { onSelectGroupScope("") }
                        )
                    }
                    items(enabledGroups, key = { it }) { group ->
                        SearchSourceGroupChip(
                            title = group,
                            selected = !isSingleSourceScope && selectedScopeGroups.contains(group),
                            palette = palette,
                            cornerRadius = dialogStyle.actionRadius,
                            onClick = { onSelectGroupScope(group) }
                        )
                    }
                }
            }
        }
}

@Composable
private fun SearchSourceGroupChip(
    title: String,
    selected: Boolean,
    palette: AppManagementPalette,
    cornerRadius: Dp,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgColor = if (selected) {
        palette.settings.accent.copy(alpha = if (AppConfig.isNightTheme) 0.28f else 0.16f)
    } else {
        Color(palette.settings.row)
    }
    val borderColor = if (selected) {
        palette.settings.accent
    } else {
        palette.settings.border?.let(::Color) ?: palette.settings.divider
    }
    Box(
        modifier = Modifier
            .heightIn(min = 30.dp)
            .widthIn(min = 52.dp)
            .clip(shape)
            .background(bgColor, shape)
            .border(AppStrokeTokens.Standard, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = if (selected) palette.settings.accent else palette.settings.primaryText,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = palette.settings.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
