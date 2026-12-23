package io.legado.app.ui.rss.favorites

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import android.graphics.drawable.Drawable
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssStar
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.rss.read.ReadRss
import io.legado.app.utils.DateFormatPool
import io.legado.app.utils.FileUtils
import io.legado.app.utils.sendToClip
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementLazyColumn
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppPackageManageActionButton
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.undoSnackbar
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 收藏夹
 */
class RssFavoritesActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var groups by mutableStateOf<List<String>>(emptyList())
    private var currentGroup by mutableStateOf("")
    private var searchQuery by mutableStateOf("")

    private val exportMdResult = registerForActivityResult(HandleFileContract()) { result ->
        if (result.uri != null) {
            toastOnUi(R.string.ra_cfg_saved)
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val currentGroups = groups
                val pagerState = rememberPagerState(initialPage = 0, pageCount = { currentGroups.size })
                val scope = rememberCoroutineScope()
                val tabListState = rememberLazyListState()

                LaunchedEffect(currentGroups) {
                    if (currentGroups.isEmpty()) {
                        currentGroup = ""
                    } else {
                        val idx = if (currentGroup.isNotEmpty()) currentGroups.indexOf(currentGroup) else -1
                        val targetPage = if (idx >= 0) idx else pagerState.currentPage.coerceIn(0, currentGroups.lastIndex)
                        if (targetPage != pagerState.currentPage) {
                            pagerState.scrollToPage(targetPage)
                        }
                        currentGroup = currentGroups[targetPage]
                        if (currentGroups.size > 1) {
                            tabListState.animateScrollToItem(targetPage)
                        }
                    }
                }

                LaunchedEffect(pagerState.settledPage) {
                    val list = groups
                    if (list.isNotEmpty()) {
                        val safePage = pagerState.settledPage.coerceIn(0, list.lastIndex)
                        currentGroup = list[safePage]
                        if (list.size > 1) {
                            tabListState.animateScrollToItem(safePage)
                        }
                    }
                }

                AppManagementScaffold(
                    title = getString(R.string.favorites),
                    selectedCount = 0,
                    totalCount = 0,
                    searchQuery = searchQuery,
                    searchHint = getString(R.string.search),
                    onSearchChange = { searchQuery = it },
                    topActions = buildList {
                        if (currentGroups.isNotEmpty()) {
                            add(
                                AppManagementAction(
                                    text = getString(R.string.group),
                                    iconRes = R.drawable.ic_groups,
                                    menuActions = {
                                        currentGroups.mapIndexed { index, group ->
                                            AppManagementMenuAction(
                                                text = group,
                                                checked = index == pagerState.currentPage,
                                                onClick = {
                                                    scope.launch { pagerState.animateScrollToPage(index) }
                                                }
                                            )
                                        }
                                    }
                                )
                            )
                        }
                        add(
                            AppManagementAction(
                                text = getString(R.string.more_menu),
                                iconRes = R.drawable.ic_more_vert,
                                menuActions = {
                                    listOf(
                                        AppManagementMenuAction(
                                            text = getString(R.string.rss_favorites_copy_md),
                                            enabled = currentGroups.isNotEmpty(),
                                            onClick = { copyCurrentGroupMarkdown(currentGroups.getOrNull(pagerState.currentPage)) }
                                        ),
                                        AppManagementMenuAction(
                                            text = getString(R.string.export_md),
                                            enabled = currentGroups.isNotEmpty(),
                                            onClick = { exportCurrentGroupMarkdown(currentGroups.getOrNull(pagerState.currentPage)) }
                                        ),
                                        AppManagementMenuAction(
                                            text = getString(R.string.delete_select_group),
                                            enabled = currentGroups.isNotEmpty(),
                                            danger = true,
                                            onClick = {
                                                currentGroups.getOrNull(pagerState.currentPage)?.let(::deleteGroup)
                                            }
                                        ),
                                        AppManagementMenuAction(
                                            text = getString(R.string.delete_all),
                                            enabled = currentGroups.isNotEmpty(),
                                            danger = true,
                                            onClick = ::deleteAll
                                        )
                                    )
                                }
                            )
                        )
                    },
                    onBack = ::finish
                ) { palette ->
                    if (currentGroups.isEmpty()) {
                        ListStatePlaceholder(
                            text = getString(R.string.rss_favorites_empty),
                            textColor = palette.settings.secondaryText,
                            accentColor = palette.settings.accent,
                            fontFamily = palette.settings.bodyFontFamily
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (currentGroups.size > 1) {
                                LazyRow(
                                    state = tabListState,
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(currentGroups, key = { _, g -> g }) { index, group ->
                                        AppPackageManageActionButton(
                                            text = group,
                                            palette = palette.miuix,
                                            selected = index == pagerState.currentPage,
                                            onClick = {
                                                scope.launch { pagerState.animateScrollToPage(index) }
                                            }
                                        )
                                    }
                                }
                            }
                            HorizontalPager(
                                state = pagerState,
                                key = { page -> currentGroups.getOrNull(page) ?: page },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            ) { page ->
                                val group = currentGroups.getOrNull(page) ?: return@HorizontalPager
                                RssFavoriteGroupPage(
                                    group = group,
                                    searchQuery = searchQuery,
                                    palette = palette,
                                    onOpen = ::readRss,
                                    onDelete = ::delStar
                                )
                            }
                        }
                    }
                }
            }
        }
        observeGroups()
    }

    private fun observeGroups() {
        lifecycleScope.launch {
            appDb.rssStarDao.flowGroups().catch {
                AppLog.put("订阅分组数据获取失败\n${it.localizedMessage}", it)
            }.distinctUntilChanged().flowOn(IO).collect { loaded ->
                groups = loaded
            }
        }
    }

    @Composable
    private fun RssFavoriteGroupPage(
        group: String,
        searchQuery: String,
        palette: AppManagementPalette,
        onOpen: (RssStar) -> Unit,
        onDelete: (RssStar) -> Unit
    ) {
        val stars by produceState<List<RssStar>?>(initialValue = null, group) {
            appDb.rssStarDao.flowByGroup(group).catch {
                AppLog.put("订阅文章界面获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect { value = it }
        }

        val allStars = stars ?: return
        val currentStars = remember(allStars, searchQuery) {
            RssFavoritesHelper.filterStars(allStars, searchQuery)
        }
        if (currentStars.isEmpty()) {
            ListStatePlaceholder(
                text = if (allStars.isNotEmpty()) {
                    getString(R.string.rss_filter_empty)
                } else {
                    getString(R.string.rss_favorites_empty)
                },
                textColor = palette.settings.secondaryText,
                accentColor = palette.settings.accent,
                fontFamily = palette.settings.bodyFontFamily
            )
        } else {
            AppManagementLazyColumn(palette = palette) {
                items(currentStars, key = { "${it.origin}\u0000${it.link}" }) { star ->
                    AppManagementCard(
                        palette = palette,
                        onClick = { onOpen(star) },
                        onLongClick = { onDelete(star) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = star.title,
                                    color = palette.settings.primaryText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = palette.settings.bodyFontFamily,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val pubDate = star.pubDate
                                if (!pubDate.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = pubDate,
                                        color = palette.settings.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontStyle = FontStyle.Italic,
                                        fontFamily = palette.settings.bodyFontFamily,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            val imageUrl = star.image
                            if (!imageUrl.isNullOrBlank()) {
                                var loadFailed by remember(star.origin, star.link, imageUrl) {
                                    mutableStateOf(false)
                                }
                                if (!loadFailed) {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    AndroidView(
                                        factory = { ctx ->
                                            ImageView(ctx).apply {
                                                scaleType = ImageView.ScaleType.CENTER_CROP
                                                contentDescription = ctx.getString(R.string.img_cover)
                                            }
                                        },
                                        update = { iv ->
                                            val tagKey = "${star.origin}\u0000$imageUrl"
                                            if (iv.tag != tagKey) {
                                                iv.tag = tagKey
                                                val options = RequestOptions()
                                                    .set(OkHttpModelLoader.sourceOriginOption, star.origin)
                                                ImageLoader.load(iv.context, imageUrl)
                                                    .apply(options)
                                                    .addListener(object : RequestListener<Drawable> {
                                                        override fun onLoadFailed(
                                                            e: GlideException?,
                                                            model: Any?,
                                                            target: Target<Drawable>,
                                                            isFirstResource: Boolean
                                                        ): Boolean {
                                                            loadFailed = true
                                                            return false
                                                        }

                                                        override fun onResourceReady(
                                                            resource: Drawable,
                                                            model: Any,
                                                            target: Target<Drawable>?,
                                                            dataSource: DataSource,
                                                            isFirstResource: Boolean
                                                        ): Boolean = false
                                                    })
                                                    .into(iv)
                                            }
                                        },
                                        onRelease = { iv ->
                                            runCatching { Glide.with(iv).clear(iv) }
                                        },
                                        modifier = Modifier
                                            .width(96.dp)
                                            // ui-token-ignore: 96x68 Glide 封面缩略图，比例固定，非文本控件
                                            .height(68.dp)
                                            .clip(MaterialTheme.shapes.small)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun copyCurrentGroupMarkdown(group: String?) {
        val targetGroup = group ?: return
        val query = searchQuery
        lifecycleScope.launch {
            val md = withContext(IO) {
                val filtered = RssFavoritesHelper.filterStars(
                    appDb.rssStarDao.all.filter { it.group == targetGroup },
                    query
                )
                RssFavoritesHelper.exportToMarkdown(filtered, targetGroup)
            }
            sendToClip(md)
            toastOnUi(R.string.rss_favorites_copied_md)
        }
    }

    private fun exportCurrentGroupMarkdown(group: String?) {
        val targetGroup = group ?: return
        val query = searchQuery
        lifecycleScope.launch {
            val exported = withContext(IO) {
                val filtered = RssFavoritesHelper.filterStars(
                    appDb.rssStarDao.all.filter { it.group == targetGroup },
                    query
                )
                val md = RssFavoritesHelper.exportToMarkdown(filtered, targetGroup)
                val timestamp = DateFormatPool.format("yyyyMMddHHmm", Date(), Locale.getDefault())
                val fileName = "rss_favorites_$timestamp.md"
                val file = FileUtils.createFileWithReplace("$filesDir/exportRssFavorites.md")
                file.writeText(md)
                file to fileName
            }
            exportMdResult.launch {
                mode = HandleFileContract.EXPORT
                fileData = HandleFileContract.FileData(
                    exported.second,
                    exported.first,
                    "text/markdown"
                )
            }
        }
    }

    private fun readRss(rssStar: RssStar) {
        ReadRss.readRss(this, rssStar.toRssArticle())
    }

    private fun delStar(rssStar: RssStar) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n<" + rssStar.title + ">",
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch(IO) {
                    appDb.rssStarDao.delete(rssStar.origin, rssStar.link)
                }
                // 收藏删掉就找不回来了，给一个撤销窗口
                composeView.undoSnackbar(
                    getString(R.string.deleted_rss_favorites),
                    getString(R.string.undo)
                ) {
                    lifecycleScope.launch(IO) {
                        appDb.rssStarDao.insert(rssStar)
                    }
                }
            }
        )
    }

    private fun deleteGroup(group: String) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n<" + group + ">" + getString(R.string.group),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch(IO) {
                    appDb.rssStarDao.deleteByGroup(group)
                }
            }
        )
    }

    private fun deleteAll() {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n<" + getString(R.string.all) + ">" +
                getString(R.string.favorite),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch(IO) {
                    appDb.rssStarDao.deleteAll()
                }
            }
        )
    }
}
