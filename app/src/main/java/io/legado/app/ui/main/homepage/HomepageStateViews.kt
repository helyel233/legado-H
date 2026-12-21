package io.legado.app.ui.main.homepage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.domain.model.BookShelfState
import io.legado.app.domain.model.HomepageModuleType
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.glass.GlassSurfaceCard
import io.legado.app.ui.widget.compose.imageBgTextShadow
import kotlinx.coroutines.flow.distinctUntilChanged
import io.legado.app.ui.widget.compose.AppStrokeTokens

@Composable
internal fun HomepageShelfBadge(
    shelfState: BookShelfState,
    modifier: Modifier = Modifier,
) {
    if (shelfState == BookShelfState.NOT_IN_SHELF) return
    val isLight = !AppConfig.isNightTheme
    val bgColor = if (isLight) Color.White else Color.Black
    val iconTint = if (isLight) Color.Black else Color.White
    val iconRes = if (shelfState == BookShelfState.IN_SHELF) {
        R.drawable.ic_check
    } else {
        R.drawable.ic_homepage_shuffle
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(bgColor, RoundedCornerShape(4.dp))
            .padding(2.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = stringResource(R.string.homepage_add_to_shelf),
            tint = iconTint,
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
internal fun HomepageLoadMoreBar(
    hasMore: Boolean,
    isLoadingMore: Boolean,
    palette: HomepagePalette,
    onClick: () -> Unit,
) {
    val active = hasMore && !isLoadingMore
    val shape = MaterialTheme.shapes.small
    val textShadow = if (!active) imageBgTextShadow(palette.secondaryText) else null
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .clip(shape)
            .then(
                if (active) {
                    Modifier
                        .background(palette.accent.copy(alpha = 0.08f), shape)
                        .border(AppStrokeTokens.Standard, palette.outline, shape)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(vertical = 7.dp),
    ) {
        if (isLoadingMore) {
            io.legado.app.ui.widget.compose.ListLoadingIndicator(
                accentColor = palette.secondaryText,
                size = io.legado.app.ui.widget.compose.AppLoadingSize.Small
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = stringResource(
                if (isLoadingMore) R.string.homepage_loading else R.string.homepage_load_more
            ),
            style = MaterialTheme.typography.bodySmall.copy(
                color = if (active) palette.accent else palette.secondaryText,
                shadow = textShadow,
            ),
        )
    }
}

@Composable
internal fun HomepageErrorCard(
    palette: HomepagePalette,
    glassSignature: String,
    onRetry: () -> Unit,
) {
    GlassSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable(onClick = onRetry),
        cornerRadius = 12.dp,
        fillColor = palette.cardSurface,
        contentColor = palette.primaryText,
        insidePadding = PaddingValues(16.dp),
        configSignature = glassSignature,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.homepage_load_failed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.homepage_click_retry),
                color = palette.accent,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
internal fun HomepageEmptyState(
    autoSetupRunning: Boolean,
    palette: HomepagePalette,
    onAutoSetupClick: () -> Unit,
    onOpenManageClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textShadow = imageBgTextShadow(palette.secondaryText)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.homepage_empty_title),
            style = MaterialTheme.typography.titleSmall.copy(
                color = palette.secondaryText,
                shadow = textShadow,
            ),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.homepage_empty_desc),
            style = MaterialTheme.typography.bodySmall.copy(
                color = palette.secondaryText,
                shadow = textShadow,
            ),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .background(palette.cardSurface, MaterialTheme.shapes.small)
                .border(AppStrokeTokens.Standard, palette.outline, MaterialTheme.shapes.small)
                .clickable(onClick = onAutoSetupClick)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(
                text = stringResource(
                    if (autoSetupRunning) R.string.homepage_auto_setup_running
                    else R.string.homepage_auto_setup
                ),
                color = palette.accent,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.homepage_open_manage),
            style = MaterialTheme.typography.labelMedium.copy(
                color = palette.secondaryText,
                shadow = textShadow,
            ),
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onOpenManageClick)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
internal fun HomepageModuleSkeleton(
    type: HomepageModuleType,
    palette: HomepagePalette,
) {
    val placeholder = palette.secondaryText.copy(alpha = 0.14f)
    val shape = MaterialTheme.shapes.small
    when (type) {
        HomepageModuleType.Banner -> {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .aspectRatio(0.75f)
                            .background(placeholder, shape),
                    )
                }
            }
        }

        HomepageModuleType.Card -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) {
                    Column(modifier = Modifier.width(110.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.75f)
                                .background(placeholder, shape),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .background(placeholder, shape),
                        )
                    }
                }
            }
        }

        HomepageModuleType.Grid, HomepageModuleType.InfiniteGrid -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        repeat(3) {
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.75f)
                                        .background(placeholder, shape),
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(12.dp)
                                        .background(placeholder, shape),
                                )
                            }
                        }
                    }
                }
            }
        }

        HomepageModuleType.Ranking, HomepageModuleType.GridRanking -> {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.cardSurface.copy(alpha = 0.6f), MaterialTheme.shapes.medium)
                    .padding(12.dp),
            ) {
                repeat(if (type == HomepageModuleType.Ranking) 5 else 4) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .aspectRatio(0.75f)
                                .background(placeholder, shape),
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .background(placeholder, shape),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.6f)
                                    .height(10.dp)
                                    .background(placeholder, shape),
                            )
                        }
                    }
                }
            }
        }

        HomepageModuleType.Waterfall -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                repeat(2) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .background(palette.cardSurface.copy(alpha = 0.6f), MaterialTheme.shapes.small)
                            .padding(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.75f)
                                .background(placeholder, shape),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .background(placeholder, shape),
                        )
                    }
                }
            }
        }

        HomepageModuleType.ButtonGroup, HomepageModuleType.Unknown -> Unit
    }
}

@Composable
internal fun ObserveHorizontalLoadMore(
    rowState: LazyListState,
    itemCount: Int,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
) {
    LaunchedEffect(rowState, itemCount, hasMore, isLoadingMore) {
        if (!hasMore || isLoadingMore || itemCount == 0) return@LaunchedEffect
        snapshotFlow { rowState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { lastIndex ->
                if (lastIndex >= itemCount - 2) {
                    onLoadMore()
                }
            }
    }
}
