package io.legado.app.ui.main.explore

import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.data.entities.rule.ExploreKind.Type
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.ui.glass.GlassSurfaceCard
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.login.SourceLoginJsExtensions
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.utils.InfoMap
import io.legado.app.utils.activity
import io.legado.app.utils.showDialogFragment
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppStrokeTokens

internal data class ClassicExplorePalette(
    val cardSurface: Color,
    val controlSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val outline: Color,
)

@Composable
internal fun rememberClassicExplorePalette(): ClassicExplorePalette {
    val context = LocalContext.current
    val themePalette = rememberThemeUiPalette()
    return remember(context, themePalette.signature) {
        ClassicExplorePalette(
            cardSurface = Color(themePalette.cardColor),
            controlSurface = Color(context.themeMutedColorOrDefault()),
            primaryText = Color(context.primaryTextColor),
            secondaryText = Color(context.secondaryTextColor),
            accent = Color(context.accentColor),
            outline = Color(UiCorner.borderLineColor(context)),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExploreClassicScreen(
    sources: List<BookSourcePart>,
    expandedSourceUrl: String?,
    kindsCache: ExploreKindsCache,
    refreshEpoch: Int,
    scrollToTopSignal: Int,
    pendingRestorePosition: Int?,
    onPendingRestoreConsumed: () -> Unit,
    onToggleExpand: (BookSourcePart) -> Unit,
    onOpenExplore: (sourceUrl: String, title: String, exploreUrl: String?) -> Unit,
    onSourceLongClick: (BookSourcePart, onRefreshKinds: () -> Unit) -> Unit,
    onCanScrollBackwardChanged: (Boolean) -> Unit,
    onFirstVisibleIndexChanged: (Int) -> Unit,
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val palette = rememberClassicExplorePalette()
    val baseGlassSig = rememberGlassConfigSignature()
    val glassSig = remember(baseGlassSig, refreshEpoch) { "$baseGlassSig#$refreshEpoch" }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val extraBottom = remember(context) {
        (context.resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding) /
            context.resources.displayMetrics.density).dp
    }

    val canScrollBackward by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    LaunchedEffect(canScrollBackward) {
        onCanScrollBackwardChanged(canScrollBackward)
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { index ->
            onFirstVisibleIndexChanged(index)
        }
    }
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0 && listState.layoutInfo.totalItemsCount > 0) {
            if (AppConfig.isEInkMode) {
                listState.scrollToItem(0)
            } else {
                listState.animateScrollToItem(0)
            }
        }
    }
    LaunchedEffect(sources.size, pendingRestorePosition, expandedSourceUrl) {
        if (sources.isEmpty()) return@LaunchedEffect
        val restorePos = pendingRestorePosition
        if (restorePos != null) {
            val expandedIdx = expandedSourceUrl?.let { url ->
                sources.indexOfFirst { it.bookSourceUrl == url }.takeIf { it >= 0 }
            }
            val target = expandedIdx ?: restorePos.coerceIn(0, sources.lastIndex)
            if (target > 0) {
                listState.scrollToItem(target)
            }
            onPendingRestoreConsumed()
        }
    }

    val pageHorizontal = AppLayoutTokens.currentPageHorizontal()
    val cardGap = AppLayoutTokens.currentCardGap()
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = pageHorizontal,
            top = 12.dp,
            end = pageHorizontal,
            bottom = navBottom + extraBottom + 12.dp
        ),
        verticalArrangement = Arrangement.spacedBy(cardGap),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(
            items = sources,
            key = { _, item -> item.bookSourceUrl },
            contentType = { _, item -> if (item.bookSourceUrl == expandedSourceUrl) "explore_source_expanded" else "explore_source" }
        ) { index, sourcePart ->
            val expanded = sourcePart.bookSourceUrl == expandedSourceUrl
            var localRefreshTick by remember(sourcePart.bookSourceUrl) { mutableIntStateOf(0) }
            var consumedRefreshTick by remember(sourcePart.bookSourceUrl) { mutableIntStateOf(0) }
            var loading by remember(sourcePart.bookSourceUrl) { mutableStateOf(false) }
            var loadedPair by remember(sourcePart.bookSourceUrl) {
                mutableStateOf<Pair<BookSource?, List<ExploreKind>>?>(
                    kindsCache.getCached(sourcePart.bookSourceUrl)
                )
            }

            LaunchedEffect(expanded, refreshEpoch, localRefreshTick, sourcePart.lastUpdateTime) {
                if (!expanded) return@LaunchedEffect
                val forceRefresh = localRefreshTick != consumedRefreshTick
                loading = true
                loadedPair = try {
                    if (forceRefresh) {
                        consumedRefreshTick = localRefreshTick
                        kindsCache.refreshExploreKinds(sourcePart)
                    } else {
                        kindsCache.loadExploreKinds(sourcePart)
                    }
                } catch (_: Throwable) {
                    loadedPair ?: (null to emptyList())
                } finally {
                    loading = false
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                GlassSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                val willExpand = !expanded
                                onToggleExpand(sourcePart)
                                if (willExpand) {
                                    scope.launch {
                                        listState.animateScrollToItem(index)
                                    }
                                }
                            },
                            onLongClick = {
                                onSourceLongClick(sourcePart) {
                                    localRefreshTick += 1
                                }
                            }
                        ),
                    cornerRadius = 10.dp,
                    fillColor = palette.cardSurface,
                    contentColor = palette.primaryText,
                    insidePadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    configSignature = glassSig,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = sourcePart.bookSourceName,
                            color = palette.primaryText,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (loading) {
                            Spacer(modifier = Modifier.width(6.dp))
                            io.legado.app.ui.widget.compose.ListLoadingIndicator(
                                accentColor = palette.accent,
                                size = io.legado.app.ui.widget.compose.AppLoadingSize.Small
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_right),
                            contentDescription = null,
                            tint = palette.secondaryText,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (expanded) 90f else 0f),
                        )
                    }
                }

                if (expanded) {
                    val bookSource = loadedPair?.first
                    val kinds = loadedPair?.second
                    if (kinds != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        ExploreClassicKindsGrid(
                            sourceUrl = sourcePart.bookSourceUrl,
                            source = bookSource,
                            kinds = kinds,
                            kindsCache = kindsCache,
                            palette = palette,
                            glassSig = glassSig,
                            useGlassCards = true,
                            onUrlClick = { kind, url ->
                                if (kind.title.startsWith("ERROR:")) {
                                    hostView.activity?.showDialogFragment(TextDialog("ERROR", url))
                                } else {
                                    onOpenExplore(sourcePart.bookSourceUrl, kind.title, url)
                                }
                            },
                            onRequestRefresh = {
                                localRefreshTick += 1
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExploreClassicKindsGrid(
    sourceUrl: String,
    source: BookSource?,
    kinds: List<ExploreKind>,
    kindsCache: ExploreKindsCache,
    palette: ClassicExplorePalette,
    glassSig: String,
    useGlassCards: Boolean,
    onUrlClick: (ExploreKind, String) -> Unit,
    onRequestRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hostView = LocalView.current
    val scope = rememberCoroutineScope()

    if (kinds.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.explore_kinds_empty),
                color = palette.secondaryText.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val infoMap = remember(sourceUrl) { ExploreInfoMapStore.getOrCreate(sourceUrl) }
    var infoVersion by remember(sourceUrl, kinds) { mutableIntStateOf(0) }
    val reUiCount = remember(sourceUrl, kinds) { AtomicInteger(0) }
    val sourceJsExtensions = remember(source, reUiCount, onRequestRefresh) {
        val jsCallback = object : SourceLoginJsExtensions.Callback {
            override fun upUiData(data: Map<String, Any?>?) = Unit
            override fun reUiView(deltaUp: Boolean) {
                reUiCount.incrementAndGet()
                scope.launch {
                    onRequestRefresh()
                }
            }
        }
        SourceLoginJsExtensions(
            hostView.activity as? AppCompatActivity,
            source,
            callback = jsCallback,
        )
    }

    val rows = remember(kinds) { packExploreKindRows(kinds) }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        rows.forEach { row ->
            if (row.weighted) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    row.items.forEach { kind ->
                        val style = kind.style()
                        val weight = when {
                            style.layout_flexBasisPercent > 0f -> style.layout_flexBasisPercent
                            style.layout_flexGrow > 0f -> style.layout_flexGrow
                            else -> 1f
                        }.coerceAtLeast(0.05f)
                        Box(modifier = Modifier.weight(weight)) {
                            ExploreKindCell(
                                kind = kind,
                                source = source,
                                infoMap = infoMap,
                                infoVersion = infoVersion,
                                onInfoChanged = { infoVersion += 1 },
                                kindsCache = kindsCache,
                                sourceJsExtensions = sourceJsExtensions,
                                reUiCount = reUiCount,
                                palette = palette,
                                glassSig = glassSig,
                                useGlassCards = useGlassCards,
                                fillWidth = true,
                                onUrlClick = onUrlClick,
                                onRequestRefresh = onRequestRefresh,
                            )
                        }
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    row.items.forEach { kind ->
                        ExploreKindCell(
                            kind = kind,
                            source = source,
                            infoMap = infoMap,
                            infoVersion = infoVersion,
                            onInfoChanged = { infoVersion += 1 },
                            kindsCache = kindsCache,
                            sourceJsExtensions = sourceJsExtensions,
                            reUiCount = reUiCount,
                            palette = palette,
                            glassSig = glassSig,
                            useGlassCards = useGlassCards,
                            fillWidth = false,
                            onUrlClick = onUrlClick,
                            onRequestRefresh = onRequestRefresh,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreKindCell(
    kind: ExploreKind,
    source: BookSource?,
    infoMap: InfoMap,
    infoVersion: Int,
    onInfoChanged: () -> Unit,
    kindsCache: ExploreKindsCache,
    sourceJsExtensions: SourceLoginJsExtensions,
    reUiCount: AtomicInteger,
    palette: ClassicExplorePalette,
    glassSig: String,
    useGlassCards: Boolean,
    fillWidth: Boolean,
    onUrlClick: (ExploreKind, String) -> Unit,
    onRequestRefresh: () -> Unit,
) {
    val hostView = LocalView.current
    val scope = rememberCoroutineScope()
    val style = kind.style()
    val textAlign = when (style.layout_justifySelf) {
        "flex_start" -> TextAlign.Start
        "flex_end" -> TextAlign.End
        else -> TextAlign.Center
    }
    val resolvedLabel = rememberResolvedExploreKindLabel(kind, source, infoMap, infoVersion, kindsCache)
    val baseModifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier

    when (kind.type) {
        Type.url -> {
            ExploreControlPill(
                palette = palette,
                glassSig = glassSig,
                useGlassCards = useGlassCards,
                modifier = baseModifier.clickable {
                    val url = kind.url?.takeIf { it.isNotBlank() } ?: return@clickable
                    onUrlClick(kind, url)
                },
            ) {
                Text(
                    text = resolvedLabel,
                    color = palette.primaryText,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = textAlign,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                )
            }
        }

        Type.button -> {
            ExploreControlPill(
                palette = palette,
                glassSig = glassSig,
                useGlassCards = useGlassCards,
                modifier = baseModifier.clickable {
                    val action = kind.action?.takeIf { it.isNotBlank() } ?: return@clickable
                    scope.launch {
                        kindsCache.evalButtonClick(
                            jsStr = action,
                            source = source,
                            infoMap = infoMap,
                            name = kind.title,
                            java = sourceJsExtensions,
                            reUiCount = reUiCount,
                            onStateChanged = onRequestRefresh,
                        )
                        onInfoChanged()
                    }
                },
            ) {
                Text(
                    text = resolvedLabel,
                    color = palette.primaryText,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = textAlign,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                )
            }
        }

        Type.toggle -> {
            val chars = remember(kind) {
                kind.chars?.filterNotNull()?.takeIf { it.isNotEmpty() } ?: listOf("chars", "is null")
            }
            val left = style.layout_justifySelf != "right"
            var currentChar by remember(kind.title, chars, infoMap) {
                val existing = infoMap[kind.title]
                val initial = if (existing.isNullOrEmpty()) {
                    (kind.default ?: chars[0]).also { infoMap[kind.title] = it }
                } else {
                    existing
                }
                mutableStateOf(initial)
            }
            val displayText = if (left) "$currentChar$resolvedLabel" else "$resolvedLabel$currentChar"
            ExploreControlPill(
                palette = palette,
                glassSig = glassSig,
                useGlassCards = useGlassCards,
                modifier = baseModifier.clickable {
                    val nextIndex = (chars.indexOf(currentChar) + 1) % chars.size
                    val nextChar = chars.getOrNull(nextIndex).orEmpty()
                    currentChar = nextChar
                    infoMap[kind.title] = nextChar
                    onInfoChanged()
                    val action = kind.action?.takeIf { it.isNotBlank() } ?: return@clickable
                    scope.launch {
                        kindsCache.evalButtonClick(
                            jsStr = action,
                            source = source,
                            infoMap = infoMap,
                            name = kind.title,
                            java = sourceJsExtensions,
                            reUiCount = reUiCount,
                            onStateChanged = onRequestRefresh,
                        )
                    }
                },
            ) {
                Text(
                    text = displayText,
                    color = palette.primaryText,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = textAlign,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                )
            }
        }

        Type.select -> {
            val chars = remember(kind) {
                kind.chars?.filterNotNull()?.takeIf { it.isNotEmpty() } ?: listOf("chars", "is null")
            }
            var selectedValue by remember(kind.title, chars, infoMap) {
                val existing = infoMap[kind.title]
                val raw = if (existing.isNullOrEmpty()) {
                    (kind.default ?: chars[0]).also { infoMap[kind.title] = it }
                } else {
                    existing
                }
                val idx = chars.indexOf(raw).coerceIn(0, chars.lastIndex)
                val aligned = chars[idx]
                if (aligned != raw) infoMap[kind.title] = aligned
                mutableStateOf(aligned)
            }
            ExploreControlPill(
                palette = palette,
                glassSig = glassSig,
                useGlassCards = useGlassCards,
                modifier = baseModifier.clickable {
                    val selectedIndex = chars.indexOf(selectedValue).coerceAtLeast(0)
                    hostView.activity?.showComposeChoiceListDialog(
                        title = resolvedLabel,
                        labels = chars,
                        selectedIndex = selectedIndex,
                    ) { pos ->
                        val next = chars.getOrNull(pos) ?: return@showComposeChoiceListDialog
                        if (next == selectedValue) return@showComposeChoiceListDialog
                        selectedValue = next
                        infoMap[kind.title] = next
                        onInfoChanged()
                        scope.launch(IO) {
                            infoMap.saveNow()
                            val action = kind.action?.takeIf { it.isNotBlank() }
                            if (action != null) {
                                kindsCache.evalButtonClick(
                                    jsStr = action,
                                    source = source,
                                    infoMap = infoMap,
                                    name = kind.title,
                                    java = sourceJsExtensions,
                                    reUiCount = reUiCount,
                                    onStateChanged = onRequestRefresh,
                                    forceRefresh = true,
                                )
                            } else {
                                scope.launch { onRequestRefresh() }
                            }
                        }
                    }
                },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                ) {
                    Text(
                        text = resolvedLabel,
                        color = palette.accent,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = selectedValue,
                        color = palette.primaryText,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (fillWidth) Modifier.weight(1f) else Modifier,
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_down),
                        contentDescription = null,
                        tint = palette.secondaryText,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        Type.text -> {
            var textValue by remember(kind.title, infoMap) {
                mutableStateOf(infoMap[kind.title].orEmpty())
            }
            var debounceJob by remember { mutableStateOf<Job?>(null) }
            ExploreControlPill(
                palette = palette,
                glassSig = glassSig,
                useGlassCards = useGlassCards,
                modifier = baseModifier,
            ) {
                Box(modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier.defaultMinSize(minWidth = 88.dp)) {
                    if (textValue.isEmpty()) {
                        Text(
                            text = resolvedLabel,
                            color = palette.secondaryText,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = textValue,
                        onValueChange = { updated ->
                            val prev = textValue
                            textValue = updated
                            infoMap[kind.title] = updated
                            if (updated != prev) onInfoChanged()
                            val action = kind.action?.takeIf { it.isNotBlank() }
                            if (action != null && updated != prev) {
                                debounceJob?.cancel()
                                debounceJob = scope.launch {
                                    delay(600)
                                    kindsCache.evalButtonClick(
                                        jsStr = action,
                                        source = source,
                                        infoMap = infoMap,
                                        name = kind.title,
                                        java = sourceJsExtensions,
                                        reUiCount = reUiCount,
                                        onStateChanged = onRequestRefresh,
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelMedium.copy(
                            color = palette.primaryText,
                            textAlign = textAlign,
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                    )
                }
            }
        }

        else -> {
            ExploreControlPill(
                palette = palette,
                glassSig = glassSig,
                useGlassCards = useGlassCards,
                modifier = baseModifier,
            ) {
                Text(
                    text = resolvedLabel,
                    color = palette.secondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = textAlign,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                )
            }
        }
    }
}

@Composable
private fun rememberResolvedExploreKindLabel(
    kind: ExploreKind,
    source: BookSource?,
    infoMap: InfoMap,
    infoVersion: Int,
    kindsCache: ExploreKindsCache,
): String {
    val viewName = kind.viewName
    if (viewName == null) return kind.title
    if (viewName.length in 3..19 && viewName.first() == '\'' && viewName.last() == '\'') {
        return viewName.substring(1, viewName.length - 1)
    }
    var evaluated by remember(kind, source) { mutableStateOf(kind.title) }
    LaunchedEffect(viewName, source, infoVersion) {
        val result = kindsCache.evalUiJs(viewName, source, infoMap, infoVersion)
        evaluated = if (result.isNullOrEmpty()) "null" else result
    }
    return evaluated
}

@Composable
private fun ExploreControlPill(
    palette: ClassicExplorePalette,
    glassSig: String,
    useGlassCards: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (useGlassCards) {
        GlassSurfaceCard(
            modifier = modifier,
            cornerRadius = 8.dp,
            fillColor = palette.controlSurface,
            contentColor = palette.primaryText,
            insidePadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
            configSignature = glassSig,
        ) {
            content()
        }
    } else {
        val shape = MaterialTheme.shapes.small
        Box(
            modifier = modifier
                .clip(shape)
                .background(palette.controlSurface, shape)
                .border(AppStrokeTokens.current(AppStrokeTokens.Hairline), palette.outline, shape)
                .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            content()
        }
    }
}

/**
 * 发现套件管理页的经典分类预览（纯 Compose，替代原 `ItemFindBookBinding` + `FlexboxLayout` 预览）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClassicDiscoverPreviewGrid(
    sourceName: String,
    kinds: List<ExploreKind>,
    resolveTagTitle: (ExploreKind) -> String,
    resolveUrl: (ExploreKind) -> String?,
    isSelectedUrl: (String) -> Boolean,
    onUrlClick: (ExploreKind, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberClassicExplorePalette()
    val rows = remember(kinds) { packExploreKindRows(kinds) }
    val shape = MaterialTheme.shapes.small

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.controlSurface, shape)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = sourceName,
                color = palette.primaryText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            rows.forEach { row ->
                if (row.weighted) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        row.items.forEach { kind ->
                            val style = kind.style()
                            val weight = when {
                                style.layout_flexBasisPercent > 0f -> style.layout_flexBasisPercent
                                style.layout_flexGrow > 0f -> style.layout_flexGrow
                                else -> 1f
                            }.coerceAtLeast(0.05f)
                            Box(modifier = Modifier.weight(weight)) {
                                ClassicPreviewKindCell(
                                    kind = kind,
                                    palette = palette,
                                    fillWidth = true,
                                    resolveTagTitle = resolveTagTitle,
                                    resolveUrl = resolveUrl,
                                    isSelectedUrl = isSelectedUrl,
                                    onUrlClick = onUrlClick,
                                )
                            }
                        }
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        row.items.forEach { kind ->
                            ClassicPreviewKindCell(
                                kind = kind,
                                palette = palette,
                                fillWidth = false,
                                resolveTagTitle = resolveTagTitle,
                                resolveUrl = resolveUrl,
                                isSelectedUrl = isSelectedUrl,
                                onUrlClick = onUrlClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassicPreviewKindCell(
    kind: ExploreKind,
    palette: ClassicExplorePalette,
    fillWidth: Boolean,
    resolveTagTitle: (ExploreKind) -> String,
    resolveUrl: (ExploreKind) -> String?,
    isSelectedUrl: (String) -> Boolean,
    onUrlClick: (ExploreKind, String) -> Unit,
) {
    val shape = MaterialTheme.shapes.small
    val style = kind.style()
    val textAlign = when (style.layout_justifySelf) {
        "flex_start" -> TextAlign.Start
        "flex_end", "right" -> TextAlign.End
        else -> TextAlign.Center
    }
    val baseModifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier

    when (kind.type) {
        Type.url -> {
            val url = resolveUrl(kind)
            val selected = !url.isNullOrBlank() && isSelectedUrl(url)
            val label = resolveTagTitle(kind)
            val bg = if (selected) palette.accent.copy(alpha = 0.14f) else palette.controlSurface
            val borderColor = if (selected) palette.accent else palette.outline
            val textColor = when {
                selected -> palette.accent
                url.isNullOrBlank() -> palette.primaryText.copy(alpha = 0.65f)
                else -> palette.primaryText
            }
            Box(
                modifier = baseModifier
                    .clip(shape)
                    .background(bg, shape)
                    .border(if (selected) AppStrokeTokens.Standard else AppStrokeTokens.current(AppStrokeTokens.Hairline), borderColor, shape)
                    .then(
                        if (!url.isNullOrBlank()) {
                            Modifier.clickable { onUrlClick(kind, url) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (selected) "✓ $label" else label,
                    color = textColor,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                )
            }
        }

        Type.select -> {
            val chars = kind.chars?.filterNotNull().orEmpty()
            val chosen = kind.default?.takeIf { it in chars } ?: chars.firstOrNull().orEmpty()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = baseModifier
                    .background(palette.controlSurface, shape)
                    .border(AppStrokeTokens.current(AppStrokeTokens.Hairline), palette.outline, shape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = resolveTagTitle(kind),
                    color = palette.accent,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (chosen.isNotBlank()) {
                    Text(
                        text = chosen,
                        color = palette.primaryText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Type.text, "password" -> {
            val preview = kind.default.orEmpty().ifBlank { resolveTagTitle(kind) }
            Box(
                modifier = baseModifier
                    .background(palette.controlSurface, shape)
                    .border(AppStrokeTokens.current(AppStrokeTokens.Hairline), palette.outline, shape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = preview,
                    color = palette.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                )
            }
        }

        else -> {
            Box(
                modifier = baseModifier
                    .background(palette.controlSurface.copy(alpha = 0.78f), shape)
                    .border(AppStrokeTokens.current(AppStrokeTokens.Hairline), palette.outline, shape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = resolveTagTitle(kind),
                    color = palette.primaryText.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                )
            }
        }
    }
}
