package io.legado.app.ui.book.read

import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BubblePackageManager
import io.legado.app.help.config.PackageSvgResourceResolver
import io.legado.app.model.ImageProvider
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementListRow
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.utils.SvgUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import splitties.init.appCtx

class BubbleQuickSwitchDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var onSelected: ((BubblePackageManager.Entry) -> Unit)? = null
    private var onManage: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val context = LocalContext.current
                val palette = rememberAppManagementPalette()
                var entries by remember { mutableStateOf<List<BubblePackageManager.Entry>>(emptyList()) }
                var forceSoftwareBubble by remember {
                    mutableStateOf(AppConfig.forceSoftwareParagraphBubble)
                }
                val previews = remember { mutableStateMapOf<String, Bitmap>() }
                val activeDirName = BubblePackageManager.activeDirName()
                LaunchedEffect(Unit) {
                    // Local + cached remote only; no network round-trip on dialog open.
                    val loaded = BubblePackageManager.loadEntrySnapshot().mergedEntries
                    entries = loaded
                    loaded.forEach { entry ->
                        withContext(Dispatchers.Default) {
                            bubblePreviewBitmap(context.resources.displayMetrics.density, entry)
                        }?.let { bitmap ->
                            previews[entry.dirName] = bitmap
                        }
                    }
                }
                AppDialogFrame(
                    title = appCtx.getString(R.string.ui_book_select_paragraph_comment_bubble),
                    scrollContent = false,
                    content = {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 460.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item(key = "forceSoftwareBubble") {
                                AppManagementListRow(
                                    title = appCtx.getString(R.string.bubble_force_software),
                                    subtitle = appCtx.getString(R.string.ui_book_detect_paragraph_comment_entries_embedded),
                                    palette = palette,
                                    switchChecked = forceSoftwareBubble,
                                    onSwitchChange = { checked ->
                                        forceSoftwareBubble = checked
                                        AppConfig.forceSoftwareParagraphBubble = checked
                                        ImageProvider.clear()
                                        (activity as? ReadBookActivity)?.refreshParagraphRuleLayout()
                                    },
                                    onClick = {
                                        val checked = !forceSoftwareBubble
                                        forceSoftwareBubble = checked
                                        AppConfig.forceSoftwareParagraphBubble = checked
                                        ImageProvider.clear()
                                        (activity as? ReadBookActivity)?.refreshParagraphRuleLayout()
                                    },
                                    outerPadding = PaddingValues(0.dp)
                                )
                            }
                            items(entries, key = { it.dirName }) { entry ->
                                val active = entry.dirName == activeDirName
                                AppManagementCard(
                                    palette = palette,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            dismissAllowingStateLoss()
                                            onSelected?.invoke(entry)
                                        },
                                    insidePadding = PaddingValues(10.dp),
                                    outerPadding = PaddingValues(0.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BubblePreview(bitmap = previews[entry.dirName])
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.config.name,
                                                color = if (active) palette.settings.accent else palette.settings.primaryText,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (active) appCtx.getString(R.string.theme_applied_state) else bubbleSourceText(entry.source),
                                                color = palette.settings.secondaryText,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        val dialogPalette = rememberAppManagementPalette().miuix
                        LegadoMiuixActionButton(
                            text = appCtx.getString(R.string.bubble_manage),
                            palette = dialogPalette,
                            onClick = {
                                dismissAllowingStateLoss()
                                onManage?.invoke()
                            }
                        )
                        LegadoMiuixActionButton(
                            text = getString(R.string.cancel),
                            palette = dialogPalette,
                            onClick = { dismissAllowingStateLoss() }
                        )
                    }
                )
            }
        }
    }

    companion object {
        fun create(
            onSelected: (BubblePackageManager.Entry) -> Unit,
            onManage: () -> Unit
        ): BubbleQuickSwitchDialog {
            return BubbleQuickSwitchDialog().apply {
                this.onSelected = onSelected
                this.onManage = onManage
            }
        }
    }
}

@Composable
private fun BubblePreview(bitmap: Bitmap?) {
    val palette = rememberAppManagementPalette()
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(MaterialTheme.shapes.small)
            .background(palette.miuix.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(text = appCtx.getString(R.string.package_sync_task_type_bubble), color = palette.settings.secondaryText, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun bubblePreviewBitmap(density: Float, entry: BubblePackageManager.Entry): Bitmap? {
    return runCatching {
        val config = entry.config
        val color = when {
            AppConfig.isNightTheme -> config.nightNormalColor
            else -> config.dayNormalColor
        }?.takeIf { it.isNotBlank() } ?: BubblePackageManager.DEFAULT_NORMAL_COLOR
        val svg = config.svgTemplate
            .replace("\${color}", color)
            .replace("\${num}", "12")
        val sidePx = (58 * density).toInt()
        ByteArrayInputStream(svg.toByteArray()).use { input ->
            val root = entry.localDir
            if (root == null) {
                SvgUtils.createBitmap(input, sidePx, sidePx)
            } else {
                SvgUtils.createBitmap(
                    input,
                    sidePx,
                    sidePx,
                    PackageSvgResourceResolver(root, config.resources, sidePx, sidePx)
                )
            }
        }
    }.getOrNull()
}

private fun bubbleSourceText(source: BubblePackageManager.Source): String {
    return when (source) {
        BubblePackageManager.Source.BUILTIN -> appCtx.getString(R.string.epub_loading_builtin)
        BubblePackageManager.Source.LOCAL -> appCtx.getString(R.string.local)
        BubblePackageManager.Source.REMOTE -> appCtx.getString(R.string.theme_source_remote)
        BubblePackageManager.Source.BOTH -> appCtx.getString(R.string.bubble_source_both)
    }
}
