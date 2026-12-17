package io.legado.app.ui.config

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.config.pkg.ArtPackagePayload
import io.legado.app.help.config.pkg.ArtTypographySpec
import io.legado.app.help.config.pkg.ArtWallpapersSpec
import io.legado.app.help.config.pkg.CoverSlotApplyMode
import io.legado.app.help.config.pkg.CoverSlotApplyTarget
import io.legado.app.help.config.pkg.CoverSlotPackagePayload
import io.legado.app.help.config.pkg.LayoutParams
import io.legado.app.help.config.pkg.ParamPackagePayload
import io.legado.app.help.config.pkg.ParamStylePreset
import io.legado.app.help.config.pkg.SurfaceGlobalParams
import io.legado.app.help.config.pkg.SurfaceScopeOverride
import io.legado.app.help.config.pkg.SurfaceScopesParams
import io.legado.app.help.config.pkg.UiScope
import io.legado.app.help.config.pkg.UnifiedPackageDraftStore
import io.legado.app.help.config.pkg.UnifiedPackageRepository
import io.legado.app.help.config.pkg.WallpaperScaleMode
import io.legado.app.help.config.pkg.WallpaperTransform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppThemedStepperSlider
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixPalette
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.LegadoSegmentedControl
import io.legado.app.ui.widget.compose.SegmentedControlTone
import io.legado.app.ui.widget.compose.SegmentedOption
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.toMiuixPalette
import java.util.Locale

@Composable
internal fun PackageNamePromptDialog(
    title: String,
    subtitle: String? = null,
    initialName: String,
    existingNames: List<String>,
    confirmText: String = "确认",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    var draftName by remember(initialName) { mutableStateOf(initialName) }
    val trimmed = draftName.trim()
    val isDuplicate = trimmed.isNotBlank() &&
        !UnifiedPackageRepository.isPackageNameUnique(existingNames, trimmed)
    val isValid = trimmed.isNotBlank() && !isDuplicate

    Dialog(onDismissRequest = onDismiss) {
        AppDialogFrame(
            title = title,
            message = subtitle,
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppDialogTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        label = "包名称（同类型内严禁重复）",
                        singleLine = true,
                        isError = isDuplicate || trimmed.isBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isDuplicate) {
                        Text(
                            text = "包名称「$trimmed」已存在，请修改为不重复的名称",
                            color = style.danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            actions = {
                LegadoMiuixActionButton(
                    text = "取消",
                    palette = palette,
                    onClick = onDismiss
                )
                Spacer(modifier = Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = confirmText,
                    palette = palette,
                    primary = true,
                    enabled = isValid,
                    onClick = { if (isValid) onConfirm(trimmed) }
                )
            }
        )
    }
}

@Composable
internal fun DeletePackageConfirmDialog(
    packageName: String,
    mountedSlots: List<String>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    val message = if (mountedSlots.isEmpty()) {
        "确定要删除「$packageName」吗？此操作不可撤销。"
    } else {
        "「$packageName」当前正被 [${mountedSlots.joinToString("、")}] 使用。\n确认删除后，对应槽位将自动安全回退至默认包。"
    }
    Dialog(onDismissRequest = onDismiss) {
        AppDialogFrame(
            title = "删除包确认",
            message = message,
            content = {},
            actions = {
                LegadoMiuixActionButton(
                    text = "取消",
                    palette = palette,
                    onClick = onDismiss
                )
                Spacer(modifier = Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = "确认删除",
                    palette = palette,
                    danger = true,
                    onClick = onConfirm
                )
            }
        )
    }
}

/**
 * 二级《美术资源包编辑器》：内聚包名（唯一校验）、12 项色板、7 处壁纸与启动图、字体。
 */
@Composable
internal fun ArtPackageEditorDialog(
    entry: UnifiedPackageRepository.StoredEntry,
    existingNames: List<String>,
    preferNightSlot: Boolean = false,
    baseDir: File? = null,
    onPickAssetFile: ((currentPath: String?, onPicked: (String) -> Unit) -> Unit)? = null,
    onPickFontFile: ((onPicked: (String) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (newName: String, updatedArt: ArtPackagePayload) -> Unit
) {
    val style = rememberAppDialogStyle()
    val dialogPalette = style.toMiuixPalette()
    val mgmtPalette = rememberAppManagementPalette()
    val initialArt = entry.manifest.art ?: ArtPackagePayload()
    val editSeed = remember(entry.manifest.id, preferNightSlot) {
        ColorPaletteHelper.resolveArtSlotForEdit(initialArt, preferNightSlot)
    }
    val basePalette = editSeed.palette
    val baseWallpapers = editSeed.wallpapers
    val baseTypography = editSeed.typography

    var nameDraft by remember(entry.manifest.id) { mutableStateOf(entry.manifest.name) }
    var activeTab by remember { mutableIntStateOf(0) }

    // 12 Palette Colors
    var primaryColor by remember { mutableStateOf(basePalette.primaryColor.orEmpty()) }
    var accentColor by remember { mutableStateOf(basePalette.accentColor.orEmpty()) }
    var backgroundColor by remember { mutableStateOf(basePalette.backgroundColor.orEmpty()) }
    var bottomBackground by remember { mutableStateOf(basePalette.bottomBackground.orEmpty()) }
    var cardColor by remember { mutableStateOf(basePalette.cardColor.orEmpty()) }
    var mutedColor by remember { mutableStateOf(basePalette.mutedColor.orEmpty()) }
    var searchFieldBg by remember { mutableStateOf(basePalette.searchFieldBackgroundColor.orEmpty()) }
    var tabBg by remember { mutableStateOf(basePalette.tabBackgroundColor.orEmpty()) }
    var shelfColor by remember { mutableStateOf(basePalette.shelfColor.orEmpty()) }
    var panelBorderColor by remember { mutableStateOf(basePalette.panelBorderColor.orEmpty()) }
    var uiFontColor by remember { mutableStateOf(basePalette.uiFontColor.orEmpty()) }
    var titleFontColor by remember { mutableStateOf(basePalette.titleFontColor.orEmpty()) }

    // 7 Wallpapers + Welcome
    var mainWallpaper by remember { mutableStateOf(baseWallpapers.main.orEmpty()) }
    var topBarWallpaper by remember { mutableStateOf(baseWallpapers.topBar.orEmpty()) }
    var topBarAlpha by remember { mutableIntStateOf((baseWallpapers.topBarAlpha ?: 100).coerceIn(0, 100)) }
    var bottomBarWallpaper by remember { mutableStateOf(baseWallpapers.bottomBar.orEmpty()) }
    var bookInfoWallpaper by remember { mutableStateOf(baseWallpapers.bookInfo.orEmpty()) }
    var panelWallpaper by remember { mutableStateOf(baseWallpapers.panel.orEmpty()) }
    var welcomeWallpaper by remember { mutableStateOf(baseWallpapers.welcome.orEmpty()) }
    var wallpaperTransforms by remember(entry.manifest.id, preferNightSlot) {
        mutableStateOf(
            mapOf(
                WallpaperTransform.SLOT_MAIN to baseWallpapers.transformFor(WallpaperTransform.SLOT_MAIN),
                WallpaperTransform.SLOT_TOP_BAR to baseWallpapers.transformFor(WallpaperTransform.SLOT_TOP_BAR),
                WallpaperTransform.SLOT_BOTTOM_BAR to baseWallpapers.transformFor(WallpaperTransform.SLOT_BOTTOM_BAR),
                WallpaperTransform.SLOT_BOOK_INFO to baseWallpapers.transformFor(WallpaperTransform.SLOT_BOOK_INFO),
                WallpaperTransform.SLOT_PANEL to baseWallpapers.transformFor(WallpaperTransform.SLOT_PANEL),
                WallpaperTransform.SLOT_WELCOME to baseWallpapers.transformFor(WallpaperTransform.SLOT_WELCOME)
            )
        )
    }
    var previewingWallpaperSlot by remember { mutableStateOf<ArtWallpaperSlotMeta?>(null) }

    // Fonts
    var uiFontPath by remember { mutableStateOf(baseTypography.uiFontPath.orEmpty()) }
    var titleFontPath by remember { mutableStateOf(baseTypography.titleFontPath.orEmpty()) }
    var pickingFontSlot by remember { mutableStateOf<String?>(null) }
    val resolvedBaseDir = remember(entry.manifest.id, entry.manifest.basePackageId, baseDir) {
        baseDir ?: entry.manifest.basePackageId?.takeIf { it.isNotBlank() }?.let { baseId ->
            entry.dir.parentFile?.listFiles()?.firstOrNull { dir ->
                dir.isDirectory && File(dir, "manifest.json").let { mf ->
                    mf.isFile && runCatching { mf.readText().contains("\"id\": \"$baseId\"") }.getOrDefault(false)
                }
            }
        }
    }

    val otherNames = remember(existingNames, entry.manifest.name) {
        existingNames.filterNot {
            UnifiedPackageRepository.normalizePackageName(it) ==
                UnifiedPackageRepository.normalizePackageName(entry.manifest.name)
        }
    }
    val trimmedName = nameDraft.trim()
    val isDuplicateName = trimmedName.isNotBlank() &&
        !UnifiedPackageRepository.isPackageNameUnique(otherNames, trimmedName)
    val canSave = trimmedName.isNotBlank() && !isDuplicateName

    val tabs = remember {
        listOf(
            SegmentedOption(0, "配色(12项)"),
            SegmentedOption(1, "壁纸与启动图"),
            SegmentedOption(2, "字体")
        )
    }

    var syncBothSlots by remember(entry.manifest.id, preferNightSlot) { mutableStateOf(false) }

    val referenceColors = remember(
        primaryColor,
        accentColor,
        backgroundColor,
        bottomBackground,
        cardColor,
        mutedColor,
        panelBorderColor,
        uiFontColor,
        titleFontColor
    ) {
        listOf(
            "主色" to primaryColor,
            "强调" to accentColor,
            "背景" to backgroundColor,
            "底栏" to bottomBackground,
            "卡片" to cardColor,
            "凹槽" to mutedColor,
            "边框" to panelBorderColor,
            "正文" to uiFontColor,
            "标题" to titleFontColor
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
        ) {
            AppDialogFrame(
                title = "编辑美术资源包",
                content = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (entry.manifest.basePackageId != null) {
                            Text(
                                text = "写时复制派生包（基底 ID: ${entry.manifest.basePackageId}）· 仅存储增量替换文件，导出时自动物化为完整独立整包",
                                color = style.secondaryText,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        AppDialogTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            label = "美术包名称（严禁重名）",
                            singleLine = true,
                            isError = !canSave,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (isDuplicateName) {
                            Text(
                                text = "包名称「$trimmedName」已存在，请更换名称",
                                color = style.danger,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { syncBothSlots = !syncBothSlots }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (preferNightSlot) {
                                    "当前编辑夜间槽 · 同时同步到日间槽"
                                } else {
                                    "当前编辑日间槽 · 同时同步到夜间槽"
                                },
                                color = style.secondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                            LegadoMiuixSwitch(
                                checked = syncBothSlots,
                                onCheckedChange = { syncBothSlots = it },
                                palette = dialogPalette
                            )
                        }
                        LegadoSegmentedControl(
                            options = tabs,
                            selectedValue = activeTab,
                            palette = dialogPalette,
                            onSelected = { activeTab = it },
                            tone = SegmentedControlTone.AccentThumb,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize
                        )
                        when (activeTab) {
                            0 -> {
                                ColorFieldRow("主色 (Primary)", primaryColor, style, dialogPalette, referenceColors = referenceColors) { primaryColor = it }
                                ColorFieldRow("强调色 (Accent)", accentColor, style, dialogPalette, referenceColors = referenceColors) { accentColor = it }
                                ColorFieldRow("背景色 (Background)", backgroundColor, style, dialogPalette, referenceColors = referenceColors) { backgroundColor = it }
                                ColorFieldRow("底栏背景 (BottomBar)", bottomBackground, style, dialogPalette, referenceColors = referenceColors) { bottomBackground = it }
                                ColorFieldRow("一级卡片色 (Card)", cardColor, style, dialogPalette, referenceColors = referenceColors) { cardColor = it }
                                ColorFieldRow("二级凹槽色 (Muted/Slot)", mutedColor, style, dialogPalette, referenceColors = referenceColors) { mutedColor = it }
                                ColorFieldRow("搜索框底色 (Search)", searchFieldBg, style, dialogPalette, referenceColors = referenceColors) { searchFieldBg = it }
                                ColorFieldRow("标签栏底色 (Tab)", tabBg, style, dialogPalette, referenceColors = referenceColors) { tabBg = it }
                                ColorFieldRow("书架隔板色 (Shelf)", shelfColor, style, dialogPalette, referenceColors = referenceColors) { shelfColor = it }
                                ColorFieldRow("边框线颜色 (Border)", panelBorderColor, style, dialogPalette, referenceColors = referenceColors) { panelBorderColor = it }
                                ColorFieldRow("正文字体色 (UI Text)", uiFontColor, style, dialogPalette, referenceColors = referenceColors) { uiFontColor = it }
                                ColorFieldRow("标题字体色 (Title Text)", titleFontColor, style, dialogPalette, referenceColors = referenceColors) { titleFontColor = it }
                            }
                            1 -> {
                                fun parseFallbackColor(raw: String, defaultColor: Color): Color =
                                    ColorPaletteHelper.parseColorInput(raw)
                                        ?.let { Color(it or 0xFF000000.toInt()) }
                                        ?: defaultColor
                                fun slotPath(meta: ArtWallpaperSlotMeta): String = when (meta) {
                                    ArtWallpaperSlotMeta.MAIN -> mainWallpaper
                                    ArtWallpaperSlotMeta.TOP_BAR -> topBarWallpaper
                                    ArtWallpaperSlotMeta.BOTTOM_BAR -> bottomBarWallpaper
                                    ArtWallpaperSlotMeta.BOOK_INFO -> bookInfoWallpaper
                                    ArtWallpaperSlotMeta.PANEL -> panelWallpaper
                                    ArtWallpaperSlotMeta.WELCOME -> welcomeWallpaper
                                }
                                fun setSlotPath(meta: ArtWallpaperSlotMeta, next: String) {
                                    when (meta) {
                                        ArtWallpaperSlotMeta.MAIN -> mainWallpaper = next
                                        ArtWallpaperSlotMeta.TOP_BAR -> topBarWallpaper = next
                                        ArtWallpaperSlotMeta.BOTTOM_BAR -> bottomBarWallpaper = next
                                        ArtWallpaperSlotMeta.BOOK_INFO -> bookInfoWallpaper = next
                                        ArtWallpaperSlotMeta.PANEL -> panelWallpaper = next
                                        ArtWallpaperSlotMeta.WELCOME -> welcomeWallpaper = next
                                    }
                                }
                                fun slotFallback(meta: ArtWallpaperSlotMeta): Color = when (meta) {
                                    ArtWallpaperSlotMeta.MAIN,
                                    ArtWallpaperSlotMeta.BOOK_INFO,
                                    ArtWallpaperSlotMeta.WELCOME -> parseFallbackColor(backgroundColor, style.surface)
                                    ArtWallpaperSlotMeta.TOP_BAR -> parseFallbackColor(primaryColor, style.surface)
                                    ArtWallpaperSlotMeta.BOTTOM_BAR -> parseFallbackColor(bottomBackground, style.surface)
                                    ArtWallpaperSlotMeta.PANEL -> parseFallbackColor(cardColor, style.surface)
                                }
                                @Composable
                                fun renderWallpaperSlot(meta: ArtWallpaperSlotMeta, alpha: Float = 1f) {
                                    ArtWallpaperSlotRow(
                                        slotMeta = meta,
                                        value = slotPath(meta),
                                        transform = wallpaperTransforms[meta.slotId] ?: WallpaperTransform.DEFAULT,
                                        packageDir = entry.dir,
                                        baseDir = resolvedBaseDir,
                                        fallbackColor = slotFallback(meta),
                                        alpha = alpha,
                                        style = style,
                                        palette = dialogPalette,
                                        onPickFile = onPickAssetFile,
                                        onValueChange = { setSlotPath(meta, it) },
                                        onClear = {
                                            setSlotPath(meta, "")
                                            wallpaperTransforms = wallpaperTransforms + (meta.slotId to WallpaperTransform.DEFAULT)
                                        },
                                        onOpenPreview = { previewingWallpaperSlot = meta }
                                    )
                                }
                                renderWallpaperSlot(ArtWallpaperSlotMeta.MAIN)
                                renderWallpaperSlot(ArtWallpaperSlotMeta.TOP_BAR, alpha = topBarAlpha / 100f)
                                EditorSliderRow(
                                    title = "顶栏壁纸不透明度",
                                    valueText = "${topBarAlpha}%",
                                    value = topBarAlpha,
                                    range = 0..100,
                                    palette = mgmtPalette,
                                    onValueChange = { topBarAlpha = it }
                                )
                                renderWallpaperSlot(ArtWallpaperSlotMeta.BOTTOM_BAR)
                                renderWallpaperSlot(ArtWallpaperSlotMeta.BOOK_INFO)
                                renderWallpaperSlot(ArtWallpaperSlotMeta.PANEL)
                                renderWallpaperSlot(ArtWallpaperSlotMeta.WELCOME)
                            }
                            2 -> {
                                ArtFontSlotSelectorRow(
                                    label = "界面正文字体",
                                    path = uiFontPath,
                                    style = style,
                                    palette = dialogPalette,
                                    onSelectClick = { pickingFontSlot = "ui" },
                                    onClearClick = { uiFontPath = "" }
                                )
                                ArtFontSlotSelectorRow(
                                    label = "标题字体",
                                    path = titleFontPath,
                                    style = style,
                                    palette = dialogPalette,
                                    onSelectClick = { pickingFontSlot = "title" },
                                    onClearClick = { titleFontPath = "" }
                                )
                                val previewColors = remember(
                                    backgroundColor,
                                    cardColor,
                                    primaryColor,
                                    accentColor,
                                    uiFontColor,
                                    titleFontColor,
                                    bottomBackground
                                ) {
                                    fun toComposeColor(raw: String): Color? =
                                        ColorPaletteHelper.parseColorInput(raw)?.let { Color(it or 0xFF000000.toInt()) }
                                    ArtTypographyPreviewColors(
                                        pageBg = toComposeColor(backgroundColor),
                                        cardBg = toComposeColor(cardColor),
                                        primaryColor = toComposeColor(primaryColor),
                                        accentColor = toComposeColor(accentColor),
                                        uiTextColor = toComposeColor(uiFontColor),
                                        titleTextColor = toComposeColor(titleFontColor),
                                        bottomBarBg = toComposeColor(bottomBackground)
                                    )
                                }
                                ArtTypographyPreviewCard(
                                    uiFontPath = uiFontPath,
                                    titleFontPath = titleFontPath,
                                    isNightPreview = preferNightSlot,
                                    packageDir = entry.dir,
                                    baseDir = resolvedBaseDir,
                                    previewColors = previewColors
                                )
                                Text(
                                    text = "包内已含底栏图标 ${initialArt.icons.size} 项。",
                                    color = style.secondaryText,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                },
                actions = {
                    LegadoMiuixActionButton(
                        text = "取消",
                        palette = dialogPalette,
                        onClick = onDismiss
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    LegadoMiuixActionButton(
                        text = "保存美术包",
                        palette = dialogPalette,
                        primary = true,
                        enabled = canSave,
                        onClick = {
                            if (!canSave) return@LegadoMiuixActionButton
                            val updatedPalette = basePalette.copy(
                                primaryColor = primaryColor.trim().ifBlank { null },
                                accentColor = accentColor.trim().ifBlank { null },
                                backgroundColor = backgroundColor.trim().ifBlank { null },
                                bottomBackground = bottomBackground.trim().ifBlank { null },
                                cardColor = cardColor.trim().ifBlank { null },
                                mutedColor = mutedColor.trim().ifBlank { null },
                                searchFieldBackgroundColor = searchFieldBg.trim().ifBlank { null },
                                tabBackgroundColor = tabBg.trim().ifBlank { null },
                                shelfColor = shelfColor.trim().ifBlank { null },
                                panelBorderColor = panelBorderColor.trim().ifBlank { null },
                                uiFontColor = uiFontColor.trim().ifBlank { null },
                                titleFontColor = titleFontColor.trim().ifBlank { null }
                            )
                            val slotHasPath = mapOf(
                                WallpaperTransform.SLOT_MAIN to mainWallpaper.isNotBlank(),
                                WallpaperTransform.SLOT_TOP_BAR to topBarWallpaper.isNotBlank(),
                                WallpaperTransform.SLOT_BOTTOM_BAR to bottomBarWallpaper.isNotBlank(),
                                WallpaperTransform.SLOT_BOOK_INFO to bookInfoWallpaper.isNotBlank(),
                                WallpaperTransform.SLOT_PANEL to panelWallpaper.isNotBlank(),
                                WallpaperTransform.SLOT_WELCOME to welcomeWallpaper.isNotBlank()
                            )
                            val cleanedTransforms = wallpaperTransforms
                                .filter { (slot, _) -> slotHasPath[slot] == true }
                                .mapValues { it.value.normalized() }
                                .filterValues { !it.isDefault }
                            val panelMode = wallpaperTransforms[WallpaperTransform.SLOT_PANEL]?.mode
                            val updatedPanelScaleType = if (panelMode == WallpaperScaleMode.FIT) {
                                ThemeConfig.PANEL_BG_FIT
                            } else {
                                ThemeConfig.PANEL_BG_CROP
                            }
                            val updatedWallpapers = baseWallpapers.copy(
                                main = mainWallpaper.trim().ifBlank { null },
                                topBar = topBarWallpaper.trim().ifBlank { null },
                                topBarAlpha = topBarAlpha,
                                bottomBar = bottomBarWallpaper.trim().ifBlank { null },
                                bookInfo = bookInfoWallpaper.trim().ifBlank { null },
                                panel = panelWallpaper.trim().ifBlank { null },
                                panelScaleType = updatedPanelScaleType,
                                welcome = welcomeWallpaper.trim().ifBlank { null },
                                transforms = cleanedTransforms
                            )
                            val updatedTypography = baseTypography.copy(
                                uiFontPath = uiFontPath.trim().ifBlank { null },
                                titleFontPath = titleFontPath.trim().ifBlank { null }
                            )
                            val newArt = ColorPaletteHelper.applyArtSlotEdit(
                                original = initialArt,
                                preferNightSlot = preferNightSlot,
                                updatedPalette = updatedPalette,
                                updatedWallpapers = updatedWallpapers,
                                updatedTypography = updatedTypography,
                                defaultCoverPath = initialArt.defaultCoverPath,
                                syncBothSlots = syncBothSlots
                            )
                            onSave(trimmedName, newArt)
                        }
                    )
                }
            )
        }
    }

    pickingFontSlot?.let { slot ->
        val isUiSlot = slot == "ui"
        val currentPath = if (isUiSlot) uiFontPath else titleFontPath
        val packageAssetFonts = remember(initialArt, uiFontPath, titleFontPath) {
            listOfNotNull(
                initialArt.dayTypography?.uiFontPath,
                initialArt.dayTypography?.titleFontPath,
                initialArt.nightTypography?.uiFontPath,
                initialArt.nightTypography?.titleFontPath,
                uiFontPath.takeIf { it.isNotBlank() },
                titleFontPath.takeIf { it.isNotBlank() }
            ).distinct()
        }
        ArtFontPickerSheet(
            currentFontPath = currentPath,
            title = if (isUiSlot) "选择界面正文字体" else "选择标题字体",
            packageDir = entry.dir,
            baseDir = resolvedBaseDir,
            packageAssetsFonts = packageAssetFonts,
            onImportLocalFont = if (onPickFontFile != null || onPickAssetFile != null) {
                {
                    val applyPicked: (String) -> Unit = { picked ->
                        if (isUiSlot) uiFontPath = picked else titleFontPath = picked
                        pickingFontSlot = null
                    }
                    if (onPickFontFile != null) {
                        onPickFontFile(applyPicked)
                    } else {
                        onPickAssetFile?.invoke(currentPath, applyPicked)
                    }
                }
            } else {
                null
            },
            onDismiss = { pickingFontSlot = null },
            onSelectFont = { selected ->
                if (isUiSlot) uiFontPath = selected else titleFontPath = selected
                pickingFontSlot = null
            }
        )
    }

    previewingWallpaperSlot?.let { slotMeta ->
        val rawPath = when (slotMeta) {
            ArtWallpaperSlotMeta.MAIN -> mainWallpaper
            ArtWallpaperSlotMeta.TOP_BAR -> topBarWallpaper
            ArtWallpaperSlotMeta.BOTTOM_BAR -> bottomBarWallpaper
            ArtWallpaperSlotMeta.BOOK_INFO -> bookInfoWallpaper
            ArtWallpaperSlotMeta.PANEL -> panelWallpaper
            ArtWallpaperSlotMeta.WELCOME -> welcomeWallpaper
        }
        fun parseSlotBg(raw: String): Color =
            ColorPaletteHelper.parseColorInput(raw)
                ?.let { Color(it or 0xFF000000.toInt()) }
                ?: style.surface
        val fallbackColor = when (slotMeta) {
            ArtWallpaperSlotMeta.MAIN,
            ArtWallpaperSlotMeta.BOOK_INFO,
            ArtWallpaperSlotMeta.WELCOME -> parseSlotBg(backgroundColor)
            ArtWallpaperSlotMeta.TOP_BAR -> parseSlotBg(primaryColor)
            ArtWallpaperSlotMeta.BOTTOM_BAR -> parseSlotBg(bottomBackground)
            ArtWallpaperSlotMeta.PANEL -> parseSlotBg(cardColor)
        }
        val slotAlpha = if (slotMeta == ArtWallpaperSlotMeta.TOP_BAR) topBarAlpha / 100f else 1f
        ArtWallpaperPreviewDialog(
            slotMeta = slotMeta,
            rawPath = rawPath,
            packageDir = entry.dir,
            baseDir = resolvedBaseDir,
            fallbackColor = fallbackColor,
            alpha = slotAlpha,
            initialTransform = wallpaperTransforms[slotMeta.slotId] ?: WallpaperTransform.DEFAULT,
            onDismiss = { previewingWallpaperSlot = null },
            onApply = { updated ->
                wallpaperTransforms = wallpaperTransforms + (slotMeta.slotId to updated.normalized())
                previewingWallpaperSlot = null
            }
        )
    }
}

@Composable
private fun ArtFontSlotSelectorRow(
    label: String,
    path: String,
    style: AppDialogStyle,
    palette: LegadoMiuixPalette,
    onSelectClick: () -> Unit,
    onClearClick: () -> Unit
) {
    val trimmed = path.trim()
    val displayValue = when {
        trimmed.isEmpty() -> "默认（未指定）"
        FontProtocolResolver.normalizeSystemProtocol(trimmed) != null ->
            FontProtocolResolver.systemDisplayLabel(FontProtocolResolver.normalizeSystemProtocol(trimmed)!!)
        trimmed.startsWith("@font:", ignoreCase = true) -> "字体库引用：${trimmed.substring(6)}"
        else -> File(trimmed).name.ifBlank { trimmed }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(style.fieldSurface)
            .border(0.75.dp, style.stroke, MaterialTheme.shapes.small)
            .clickable(onClick = onSelectClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                color = style.primaryText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = displayValue,
                color = style.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LegadoMiuixActionButton(
            text = "选字体",
            palette = palette,
            primary = true,
            minHeight = 32.dp,
            onClick = onSelectClick
        )
        if (trimmed.isNotEmpty()) {
            LegadoMiuixActionButton(
                text = "默认",
                palette = palette,
                minHeight = 32.dp,
                onClick = onClearClick
            )
        }
    }
}

/**
 * 二级《参数设置包编辑器》：
 * - Tab 0：`@atmosphere`（4 档材质 solid/clear/frosted/glass + 强度 + 4 倍率 + 透明度 + 壁纸模糊，随日/夜槽切换）
 * - Tab 1：`@geometry`（全局圆角倍率 / 阴影 / 空间密度 densityScale，全局单份不随日夜跳变）
 * - Tab 2：`@surfaceScopes`（顶栏 / 底栏 / 书架卡 / 弹窗 4 大区域独立覆写）
 */
private fun summarizeLiveVsSavedDiff(
    live: ParamPackagePayload,
    saved: ParamPackagePayload
): List<String> {
    val diffs = ArrayList<String>(8)
    val lg = live.surfaceGlobal ?: SurfaceGlobalParams()
    val sg = normalizeParamGlobalDraft(saved.surfaceGlobal ?: SurfaceGlobalParams())
    if (lg.materialMode != sg.materialMode) {
        val liveLabel = ParamStylePreset.labelOf(lg.materialMode) ?: lg.materialMode.orEmpty()
        val savedLabel = ParamStylePreset.labelOf(sg.materialMode) ?: sg.materialMode.orEmpty()
        diffs += "材质 $liveLabel(当前) vs $savedLabel(包内)"
    }
    if (lg.frostedLevel != sg.frostedLevel) diffs += "磨砂强度 ${lg.frostedLevel ?: "-"} vs ${sg.frostedLevel ?: "-"}"
    if (lg.liquidLevel != sg.liquidLevel) diffs += "液态强度 ${lg.liquidLevel ?: "-"} vs ${sg.liquidLevel ?: "-"}"
    if (lg.surfaceAlpha != sg.surfaceAlpha) diffs += "表面不透明度 ${lg.surfaceAlpha ?: "-"}% vs ${sg.surfaceAlpha ?: "-"}%"
    if (lg.dialogAlpha != sg.dialogAlpha) diffs += "弹窗不透明度 ${lg.dialogAlpha ?: "-"}% vs ${sg.dialogAlpha ?: "-"}%"
    if (lg.panelBorderAlpha != sg.panelBorderAlpha) diffs += "边框不透明度 ${lg.panelBorderAlpha ?: "-"}% vs ${sg.panelBorderAlpha ?: "-"}%"
    if (lg.cornerBaseScale != sg.cornerBaseScale) diffs += "圆角倍率 ${lg.cornerBaseScale ?: "-"} vs ${sg.cornerBaseScale ?: "-"}"
    val liveDensity = live.layout?.densityScale
    val savedDensity = saved.layout?.densityScale ?: 1f
    if (liveDensity != null && liveDensity != savedDensity) diffs += "密度 ${liveDensity}x vs ${savedDensity}x"
    return diffs
}

private fun normalizeParamGlobalDraft(g: SurfaceGlobalParams): SurfaceGlobalParams = g.copy(
    materialMode = g.materialMode?.takeIf { it.isNotBlank() } ?: GlassMaterialPreset.FROSTED,
    frostedLevel = (g.frostedLevel ?: 68).coerceIn(0, 100),
    liquidLevel = (g.liquidLevel ?: 68).coerceIn(0, 100),
    blurScale = (g.blurScale ?: 100).coerceIn(0, 200),
    tintScale = (g.tintScale ?: 100).coerceIn(0, 200),
    shellScale = (g.shellScale ?: 100).coerceIn(0, 200),
    strokeScale = (g.strokeScale ?: 100).coerceIn(0, 200),
    surfaceAlpha = (g.surfaceAlpha ?: 100).coerceIn(0, 100),
    dialogAlpha = (g.dialogAlpha ?: 100).coerceIn(0, 100),
    panelBorderAlpha = (g.panelBorderAlpha ?: 100).coerceIn(0, 100),
    wallpaperBlurDay = (g.wallpaperBlurDay ?: g.wallpaperBlurNight ?: 0).coerceIn(0, 25),
    wallpaperBlurNight = (g.wallpaperBlurNight ?: g.wallpaperBlurDay ?: 0).coerceIn(0, 25),
    cornerBaseScale = (g.cornerBaseScale ?: 1f).coerceIn(0f, 3f),
    cardShadow = (g.cardShadow ?: 0).coerceIn(0, 24),
    uiCornerSearchFollow = g.uiCornerSearchFollow ?: true,
    uiCornerReplyFollow = g.uiCornerReplyFollow ?: true
)

private fun formatStrokeColorDraft(rawStroke: String?): String =
    ColorPaletteHelper.parseColorInput(rawStroke, allowDecimalArgb = true)
        ?.let { ColorPaletteHelper.formatHex6(it) }
        ?: rawStroke.orEmpty()

private fun buildScopeDraftMap(scopes: SurfaceScopesParams?): Map<UiScope, SurfaceScopeOverride> = mapOf(
    UiScope.TOP_BAR to (scopes?.topBar ?: SurfaceScopeOverride()),
    UiScope.BOTTOM_BAR to (scopes?.bottomBar ?: SurfaceScopeOverride()),
    UiScope.BOOKSHELF_CARD to (scopes?.bookshelfCard ?: SurfaceScopeOverride()),
    UiScope.DIALOG to (scopes?.dialog ?: SurfaceScopeOverride())
)

/**
 * Pure draft payload builder anchored strictly on [savedParam].
 * Preserves all non-edited fields (layout flags, `unknownFields`, etc.) and explicit
 * `presetMatched` / `stylePresetId` without letting runtime LIVE snapshots contaminate the package.
 */
internal fun buildParamDraftPayload(
    savedParam: ParamPackagePayload,
    globalDraft: SurfaceGlobalParams,
    strokeColorInput: String,
    densityStep: Int,
    scopeMap: Map<UiScope, SurfaceScopeOverride>
): ParamPackagePayload {
    val updatedGlobal = globalDraft.copy(
        blurScale = (globalDraft.blurScale ?: 100).coerceIn(0, 200),
        tintScale = (globalDraft.tintScale ?: 100).coerceIn(0, 200),
        shellScale = (globalDraft.shellScale ?: 100).coerceIn(0, 200),
        strokeScale = (globalDraft.strokeScale ?: 100).coerceIn(0, 200),
        strokeColor = strokeColorInput.trim().takeIf { it.isNotBlank() }?.let { raw ->
            ColorPaletteHelper.parseColorInput(raw, allowDecimalArgb = true)?.toString()
        }
    )
    val updatedScopes = SurfaceScopesParams(
        topBar = scopeMap[UiScope.TOP_BAR]?.takeUnless { it.isEmpty() },
        bottomBar = scopeMap[UiScope.BOTTOM_BAR]?.takeUnless { it.isEmpty() },
        bookshelfCard = scopeMap[UiScope.BOOKSHELF_CARD]?.takeUnless { it.isEmpty() },
        dialog = scopeMap[UiScope.DIALOG]?.takeUnless { it.isEmpty() }
    )
    val baseLayout = savedParam.layout ?: LayoutParams()
    val updatedLayout = baseLayout.copy(
        densityScale = densityStep / 10f
    )
    return savedParam.copy(
        surfaceGlobal = updatedGlobal,
        surfaceScopes = updatedScopes,
        layout = updatedLayout
    )
}

/**
 * 二级《参数设置包编辑器》：材质档位（实底/透明/磨砂/液态 + 折叠光学微调）、几何手感与 4 区域覆写。
 * 支持实时预览、取消完整回滚（覆盖日夜双套键）、未保存退出三选确认以及安全保存基线隔离。
 */
@Composable
internal fun ParamPackageEditorDialog(
    entry: UnifiedPackageRepository.StoredEntry,
    existingNames: List<String>,
    isMountedActive: Boolean = false,
    isParamDirty: Boolean = false,
    recoveredDraft: Pair<String, ParamPackagePayload>? = null,
    onLiveRuntimeChanged: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (newName: String, updatedParam: ParamPackagePayload) -> Unit
) {
    val context = LocalContext.current
    val style = rememberAppDialogStyle()
    val dialogPalette = style.toMiuixPalette()
    val mgmtPalette = rememberAppManagementPalette()
    val savedParam = remember(entry.manifest.id) { entry.manifest.param ?: ParamPackagePayload() }
    val draftSeedParam = remember(entry.manifest.id, recoveredDraft) {
        recoveredDraft?.second ?: savedParam
    }
    val runtimeSnapshot = remember(entry.manifest.id) {
        UnifiedPackageRepository.captureParamRuntimeSnapshot(context)
    }
    val showDirtyBaselineBanner = isMountedActive && isParamDirty
    val liveDiffSummary = remember(entry.manifest.id, showDirtyBaselineBanner) {
        if (showDirtyBaselineBanner) {
            summarizeLiveVsSavedDiff(
                live = UnifiedPackageRepository.captureParamPayloadSnapshot(context, AppConfig.isNightTheme),
                saved = savedParam
            )
        } else {
            emptyList()
        }
    }
    var previewPreEditRuntime by remember(entry.manifest.id) {
        mutableStateOf(showDirtyBaselineBanner && recoveredDraft == null)
    }

    var nameDraft by remember(entry.manifest.id, recoveredDraft) {
        mutableStateOf(recoveredDraft?.first?.takeIf { it.isNotBlank() } ?: entry.manifest.name)
    }
    var activeTab by remember(entry.manifest.id) { mutableIntStateOf(0) }
    var advancedExpanded by remember(entry.manifest.id) { mutableStateOf(false) }
    var liveApplyEnabled by remember(entry.manifest.id) { mutableStateOf(isMountedActive) }
    var hasAppliedLive by remember(entry.manifest.id) { mutableStateOf(false) }
    var skipInitialLiveSync by remember(entry.manifest.id) {
        mutableStateOf(isMountedActive && !showDirtyBaselineBanner && recoveredDraft == null)
    }
    var showDiscardConfirm by remember(entry.manifest.id) { mutableStateOf(false) }

    var globalDraft by remember(entry.manifest.id, recoveredDraft) {
        mutableStateOf(normalizeParamGlobalDraft(draftSeedParam.surfaceGlobal ?: SurfaceGlobalParams()))
    }
    var strokeColorInput by remember(entry.manifest.id, recoveredDraft) {
        mutableStateOf(formatStrokeColorDraft(draftSeedParam.surfaceGlobal?.strokeColor))
    }
    var densityStep by remember(entry.manifest.id, recoveredDraft) {
        mutableIntStateOf(((draftSeedParam.layout?.densityScale ?: 1f) * 10f).toInt().coerceIn(8, 13))
    }

    // @surfaceScopes (4 Scopes)
    var selectedScope by remember(entry.manifest.id) { mutableStateOf(UiScope.TOP_BAR) }
    var scopeMap by remember(entry.manifest.id, recoveredDraft) {
        mutableStateOf(buildScopeDraftMap(draftSeedParam.surfaceScopes))
    }

    val initialDraftPayload = remember(entry.manifest.id) {
        buildParamDraftPayload(
            savedParam = savedParam,
            globalDraft = normalizeParamGlobalDraft(savedParam.surfaceGlobal ?: SurfaceGlobalParams()),
            strokeColorInput = formatStrokeColorDraft(savedParam.surfaceGlobal?.strokeColor),
            densityStep = ((savedParam.layout?.densityScale ?: 1f) * 10f).toInt().coerceIn(8, 13),
            scopeMap = buildScopeDraftMap(savedParam.surfaceScopes)
        )
    }

    val deviation = remember(globalDraft) {
        ParamStylePreset.inspectDeviation(globalDraft)
    }
    val materialMode = globalDraft.materialMode ?: GlassMaterialPreset.FROSTED
    val frostedLevel = (globalDraft.frostedLevel ?: 68).coerceIn(0, 100)
    val liquidLevel = (globalDraft.liquidLevel ?: 68).coerceIn(0, 100)
    val blurScale = (globalDraft.blurScale ?: 100).coerceIn(0, 200)
    val tintScale = (globalDraft.tintScale ?: 100).coerceIn(0, 200)
    val shellScale = (globalDraft.shellScale ?: 100).coerceIn(0, 200)
    val strokeScale = (globalDraft.strokeScale ?: 100).coerceIn(0, 200)
    val surfaceAlpha = (globalDraft.surfaceAlpha ?: 100).coerceIn(0, 100)
    val dialogAlpha = (globalDraft.dialogAlpha ?: 100).coerceIn(0, 100)
    val borderAlpha = (globalDraft.panelBorderAlpha ?: 100).coerceIn(0, 100)
    val wallpaperBlur = (globalDraft.wallpaperBlurDay ?: globalDraft.wallpaperBlurNight ?: 0).coerceIn(0, 25)
    val cornerStep = ((globalDraft.cornerBaseScale ?: 1f) * 10f).toInt().coerceIn(0, 30)
    val cardShadow = (globalDraft.cardShadow ?: 0).coerceIn(0, 24)
    val searchCornerFollow = globalDraft.uiCornerSearchFollow ?: true
    val replyCornerFollow = globalDraft.uiCornerReplyFollow ?: true

    val buildDraftPayload: () -> ParamPackagePayload = {
        buildParamDraftPayload(
            savedParam = savedParam,
            globalDraft = globalDraft,
            strokeColorInput = strokeColorInput,
            densityStep = densityStep,
            scopeMap = scopeMap
        )
    }
    val currentDraftPayload = buildDraftPayload()
    val hasUnsavedChanges = nameDraft.trim() != entry.manifest.name.trim() ||
        currentDraftPayload != initialDraftPayload

    val exitPreEditRuntimePreview: () -> Unit = {
        if (previewPreEditRuntime) {
            previewPreEditRuntime = false
        }
        skipInitialLiveSync = false
    }

    val updateGlobalDraft: ((SurfaceGlobalParams) -> SurfaceGlobalParams) -> Unit = { transform ->
        exitPreEditRuntimePreview()
        globalDraft = transform(globalDraft)
    }

    LaunchedEffect(liveApplyEnabled, previewPreEditRuntime, globalDraft, strokeColorInput, densityStep, scopeMap) {
        if (!liveApplyEnabled || previewPreEditRuntime) {
            if (hasAppliedLive) {
                UnifiedPackageRepository.restoreParamRuntimeSnapshot(context, runtimeSnapshot)
                hasAppliedLive = false
                onLiveRuntimeChanged()
            }
            return@LaunchedEffect
        }
        if (skipInitialLiveSync) {
            skipInitialLiveSync = false
            return@LaunchedEffect
        }
        UnifiedPackageRepository.applyParamDraftLive(
            context = context,
            payload = buildDraftPayload(),
            isNight = AppConfig.isNightTheme,
            markDirty = true
        )
        hasAppliedLive = true
        onLiveRuntimeChanged()
    }

    LaunchedEffect(entry.manifest.id, nameDraft, currentDraftPayload, hasUnsavedChanges) {
        if (!hasUnsavedChanges) return@LaunchedEffect
        delay(250)
        UnifiedPackageDraftStore.saveParamDraft(
            context = context,
            packageId = entry.manifest.id,
            packageName = nameDraft,
            isNight = AppConfig.isNightTheme,
            payload = currentDraftPayload
        )
    }

    val performDiscardAndClose: () -> Unit = {
        UnifiedPackageDraftStore.clearParamDraft(context)
        if (hasAppliedLive) {
            UnifiedPackageRepository.restoreParamRuntimeSnapshot(context, runtimeSnapshot)
            onLiveRuntimeChanged()
        }
        onDismiss()
    }

    val handleDismiss: () -> Unit = {
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            performDiscardAndClose()
        }
    }

    val otherNames = remember(existingNames, entry.manifest.name) {
        existingNames.filterNot {
            UnifiedPackageRepository.normalizePackageName(it) ==
                UnifiedPackageRepository.normalizePackageName(entry.manifest.name)
        }
    }
    val trimmedName = nameDraft.trim()
    val isDuplicateName = trimmedName.isNotBlank() &&
        !UnifiedPackageRepository.isPackageNameUnique(otherNames, trimmedName)
    val canSave = trimmedName.isNotBlank() && !isDuplicateName

    val tabs = remember {
        listOf(
            SegmentedOption(0, "材质(随日夜)"),
            SegmentedOption(1, "几何手感(全局)"),
            SegmentedOption(2, "4区域覆写")
        )
    }
    val scopeMaterialOptions = remember {
        listOf(
            SegmentedOption("", "继承"),
            SegmentedOption(GlassMaterialPreset.SOLID, "实底"),
            SegmentedOption(GlassMaterialPreset.CLEAR, "透明"),
            SegmentedOption(GlassMaterialPreset.FROSTED, "磨砂"),
            SegmentedOption(GlassMaterialPreset.GLASS, "液态")
        )
    }
    val scopeOptions = remember {
        listOf(
            SegmentedOption(UiScope.TOP_BAR, "顶栏"),
            SegmentedOption(UiScope.BOTTOM_BAR, "底栏"),
            SegmentedOption(UiScope.BOOKSHELF_CARD, "书架卡"),
            SegmentedOption(UiScope.DIALOG, "弹窗")
        )
    }

    Dialog(
        onDismissRequest = handleDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
        ) {
            AppDialogFrame(
            title = "编辑参数设置包",
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppDialogTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = "参数包名称（严禁重名）",
                        singleLine = true,
                        isError = !canSave,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isDuplicateName) {
                        Text(
                            text = "包名称「$trimmedName」已存在，请更换名称",
                            color = style.danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (showDirtyBaselineBanner) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = dialogPalette.accent.copy(alpha = 0.08f),
                            border = BorderStroke(0.75.dp, dialogPalette.accent.copy(alpha = 0.42f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "当前屏幕存在未保存的运行时微调",
                                    color = dialogPalette.accent,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "编辑与保存始终基于包内保存值（不混入运行时覆写）。" +
                                        if (liveDiffSummary.isNotEmpty()) {
                                            "差异：${liveDiffSummary.take(4).joinToString("；")}"
                                        } else {
                                            ""
                                        },
                                    color = style.secondaryText,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (previewPreEditRuntime) {
                                            "屏幕正展示：打开前微调态"
                                        } else {
                                            "屏幕正展示：当前编辑草稿"
                                        },
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    LegadoMiuixActionButton(
                                        text = if (previewPreEditRuntime) "预览编辑草稿" else "看打开前微调态",
                                        palette = dialogPalette,
                                        minHeight = 28.dp,
                                        onClick = {
                                            if (previewPreEditRuntime) {
                                                exitPreEditRuntimePreview()
                                            } else {
                                                previewPreEditRuntime = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else if (!isMountedActive) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = Color(mgmtPalette.settings.slot),
                            border = BorderStroke(0.75.dp, mgmtPalette.settings.divider)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { liveApplyEnabled = !liveApplyEnabled }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "临时套用到界面",
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (liveApplyEnabled) {
                                            "实时预览中：取消或关闭将自动恢复当前挂载包"
                                        } else {
                                            "当前未挂载本包：仅写草稿，不影响当前屏幕画面"
                                        },
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                LegadoMiuixSwitch(
                                    checked = liveApplyEnabled,
                                    onCheckedChange = { liveApplyEnabled = it },
                                    palette = dialogPalette
                                )
                            }
                        }
                    }
                    LegadoSegmentedControl(
                        options = tabs,
                        selectedValue = activeTab,
                        palette = dialogPalette,
                        onSelected = { activeTab = it },
                        tone = SegmentedControlTone.AccentThumb,
                        fontSize = MaterialTheme.typography.labelSmall.fontSize
                    )
                    when (activeTab) {
                        0 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "材质档位",
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                val isExplicitMatched = globalDraft.presetMatched != false
                                if (isExplicitMatched && deviation.isExactMatch) {
                                    Text(
                                        text = "${deviation.tierSpec.label}（原样）",
                                        color = dialogPalette.accent,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = dialogPalette.accent.copy(alpha = 0.12f),
                                        border = BorderStroke(0.75.dp, dialogPalette.accent.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                val resetDraft = ParamStylePreset.applyToSurfaceGlobal(
                                                    globalDraft,
                                                    deviation.tierSpec.id
                                                )
                                                updateGlobalDraft { resetDraft }
                                                strokeColorInput = resetDraft.strokeColor.orEmpty()
                                            }
                                    ) {
                                        Text(
                                            text = if (deviation.isExactMatch) {
                                                "自定义 · 恢复${deviation.tierSpec.label}"
                                            } else {
                                                "已微调 ${deviation.diffCount} 项 · 回到${deviation.tierSpec.label}"
                                            },
                                            color = dialogPalette.accent,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ParamStylePreset.all.forEach { spec ->
                                    val isSelected = materialMode == spec.id
                                    val capsuleShape = RoundedCornerShape(dialogPalette.actionRadius ?: 10.dp)
                                    val swatchFill = when (spec.id) {
                                        GlassMaterialPreset.SOLID -> style.primaryText.copy(alpha = 0.78f)
                                        GlassMaterialPreset.CLEAR -> dialogPalette.accent.copy(alpha = 0.24f)
                                        GlassMaterialPreset.FROSTED -> dialogPalette.accent.copy(alpha = 0.52f)
                                        else -> dialogPalette.accent
                                    }
                                    Surface(
                                        shape = capsuleShape,
                                        color = if (isSelected) {
                                            dialogPalette.accent.copy(alpha = 0.12f)
                                        } else {
                                            Color(mgmtPalette.settings.slot)
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 0.75.dp,
                                            color = if (isSelected) dialogPalette.accent else mgmtPalette.settings.divider
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(capsuleShape)
                                            .clickable {
                                                val nextDraft = ParamStylePreset.applyToSurfaceGlobal(
                                                    globalDraft,
                                                    spec.id
                                                )
                                                updateGlobalDraft { nextDraft }
                                                strokeColorInput = nextDraft.strokeColor.orEmpty()
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchFill)
                                                    .border(0.75.dp, dialogPalette.accent.copy(alpha = 0.55f), CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = spec.label,
                                                color = if (isSelected) dialogPalette.accent else style.primaryText,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            val usesGlass = materialMode == GlassMaterialPreset.FROSTED ||
                                materialMode == GlassMaterialPreset.GLASS
                            if (usesGlass) {
                                val currentLevel = if (materialMode == GlassMaterialPreset.FROSTED) {
                                    frostedLevel
                                } else {
                                    liquidLevel
                                }
                                EditorSliderRow(
                                    title = "玻璃材质强度",
                                    valueText = "$currentLevel%",
                                    value = currentLevel,
                                    range = 0..100,
                                    palette = mgmtPalette,
                                    onValueChange = {
                                        updateGlobalDraft { draft ->
                                            ParamStylePreset.markCustomized(
                                                draft.copy(frostedLevel = it, liquidLevel = it)
                                            )
                                        }
                                    }
                                )
                            }
                            EditorSliderRow(
                                title = "全局表面不透明度",
                                valueText = "$surfaceAlpha%",
                                value = surfaceAlpha,
                                range = 0..100,
                                palette = mgmtPalette,
                                onValueChange = {
                                    updateGlobalDraft { draft ->
                                        ParamStylePreset.markCustomized(draft.copy(surfaceAlpha = it))
                                    }
                                }
                            )
                            EditorSliderRow(
                                title = "弹窗表面不透明度",
                                valueText = "$dialogAlpha%",
                                value = dialogAlpha,
                                range = 0..100,
                                palette = mgmtPalette,
                                onValueChange = {
                                    updateGlobalDraft { draft ->
                                        ParamStylePreset.markCustomized(draft.copy(dialogAlpha = it))
                                    }
                                }
                            )
                            HorizontalDivider(color = mgmtPalette.settings.divider, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { advancedExpanded = !advancedExpanded }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "微调（光学 / 边框 / 壁纸）",
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (deviation.advancedChangedCount > 0) {
                                        Text(
                                            text = "已改 ${deviation.advancedChangedCount} 项",
                                            color = dialogPalette.accent,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Text(
                                    text = if (advancedExpanded) "收起 ▴" else "展开 ▾",
                                    color = style.secondaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            AnimatedVisibility(visible = advancedExpanded) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (usesGlass) {
                                        EditorSliderRow(
                                            title = "模糊倍率 (Blur)",
                                            valueText = "$blurScale%",
                                            value = blurScale,
                                            range = 0..200,
                                            palette = mgmtPalette,
                                            onValueChange = {
                                                updateGlobalDraft { draft ->
                                                    ParamStylePreset.markCustomized(draft.copy(blurScale = it))
                                                }
                                            }
                                        )
                                        EditorSliderRow(
                                            title = "着色倍率 (Tint)",
                                            valueText = "$tintScale%",
                                            value = tintScale,
                                            range = 0..200,
                                            palette = mgmtPalette,
                                            onValueChange = {
                                                updateGlobalDraft { draft ->
                                                    ParamStylePreset.markCustomized(draft.copy(tintScale = it))
                                                }
                                            }
                                        )
                                        EditorSliderRow(
                                            title = "壳层倍率 (Shell)",
                                            valueText = "$shellScale%",
                                            value = shellScale,
                                            range = 0..200,
                                            palette = mgmtPalette,
                                            onValueChange = {
                                                updateGlobalDraft { draft ->
                                                    ParamStylePreset.markCustomized(draft.copy(shellScale = it))
                                                }
                                            }
                                        )
                                        EditorSliderRow(
                                            title = "描边倍率 (Stroke)",
                                            valueText = "$strokeScale%",
                                            value = strokeScale,
                                            range = 0..200,
                                            palette = mgmtPalette,
                                            onValueChange = {
                                                updateGlobalDraft { draft ->
                                                    ParamStylePreset.markCustomized(draft.copy(strokeScale = it))
                                                }
                                            }
                                        )
                                        ColorFieldRow(
                                            label = "玻璃描边颜色 (选填)",
                                            value = strokeColorInput,
                                            style = style,
                                            palette = dialogPalette,
                                            allowDecimalInput = true
                                        ) { nextInput ->
                                            strokeColorInput = nextInput
                                            val parsedStroke = nextInput.trim().takeIf { it.isNotBlank() }?.let { raw ->
                                                ColorPaletteHelper.parseColorInput(raw, allowDecimalArgb = true)?.toString()
                                            }
                                            updateGlobalDraft { draft ->
                                                ParamStylePreset.markCustomized(draft.copy(strokeColor = parsedStroke))
                                            }
                                        }
                                    }
                                    EditorSliderRow(
                                        title = "面板边框线不透明度",
                                        valueText = "$borderAlpha%",
                                        value = borderAlpha,
                                        range = 0..100,
                                        palette = mgmtPalette,
                                        onValueChange = {
                                            updateGlobalDraft { draft ->
                                                ParamStylePreset.markCustomized(draft.copy(panelBorderAlpha = it))
                                            }
                                        }
                                    )
                                    EditorSliderRow(
                                        title = "主背景壁纸模糊度",
                                        valueText = "$wallpaperBlur",
                                        value = wallpaperBlur,
                                        range = 0..25,
                                        palette = mgmtPalette,
                                        onValueChange = {
                                            updateGlobalDraft { draft ->
                                                ParamStylePreset.markCustomized(
                                                    draft.copy(wallpaperBlurDay = it, wallpaperBlurNight = it)
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        1 -> {
                            Text(
                                text = "几何与手感参数保持全局单份，切换日/夜模式时绝不跳变。",
                                color = style.secondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                            EditorSliderRow(
                                title = "全局圆角倍率",
                                valueText = String.format(Locale.US, "%.1fx", cornerStep / 10f),
                                value = cornerStep,
                                range = 0..30,
                                palette = mgmtPalette,
                                onValueChange = {
                                    updateGlobalDraft { draft -> draft.copy(cornerBaseScale = it / 10f) }
                                }
                            )
                            EditorSliderRow(
                                title = "卡片阴影高度",
                                valueText = "${cardShadow}dp",
                                value = cardShadow,
                                range = 0..24,
                                palette = mgmtPalette,
                                onValueChange = {
                                    updateGlobalDraft { draft -> draft.copy(cardShadow = it) }
                                }
                            )
                            EditorSliderRow(
                                title = "空间间距密度 (Density Scale)",
                                valueText = String.format(Locale.US, "%.1fx", densityStep / 10f),
                                value = densityStep,
                                range = 8..13,
                                palette = mgmtPalette,
                                onValueChange = {
                                    exitPreEditRuntimePreview()
                                    densityStep = it
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("搜索框圆角跟随全局倍率", color = style.primaryText, style = MaterialTheme.typography.labelMedium)
                                LegadoMiuixSwitch(
                                    checked = searchCornerFollow,
                                    onCheckedChange = {
                                        updateGlobalDraft { draft -> draft.copy(uiCornerSearchFollow = it) }
                                    },
                                    palette = dialogPalette
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("输入/回复框圆角跟随全局倍率", color = style.primaryText, style = MaterialTheme.typography.labelMedium)
                                LegadoMiuixSwitch(
                                    checked = replyCornerFollow,
                                    onCheckedChange = {
                                        updateGlobalDraft { draft -> draft.copy(uiCornerReplyFollow = it) }
                                    },
                                    palette = dialogPalette
                                )
                            }
                        }
                        2 -> {
                            val currentScopeOverride = scopeMap[selectedScope] ?: SurfaceScopeOverride()
                            LegadoSegmentedControl(
                                options = scopeOptions,
                                selectedValue = selectedScope,
                                palette = dialogPalette,
                                onSelected = { selectedScope = it },
                                tone = SegmentedControlTone.AccentThumb,
                                fontSize = MaterialTheme.typography.labelSmall.fontSize
                            )
                            LegadoSegmentedControl(
                                options = scopeMaterialOptions,
                                selectedValue = currentScopeOverride.materialMode.orEmpty(),
                                palette = dialogPalette,
                                onSelected = { mode ->
                                    exitPreEditRuntimePreview()
                                    scopeMap = scopeMap.toMutableMap().apply {
                                        put(selectedScope, currentScopeOverride.copy(materialMode = mode.ifBlank { null }))
                                    }
                                },
                                tone = SegmentedControlTone.SurfaceThumb,
                                fontSize = MaterialTheme.typography.labelSmall.fontSize
                            )
                            val scopeCornerStep = ((currentScopeOverride.cornerScale ?: (cornerStep / 10f)) * 10f)
                                .toInt().coerceIn(0, 30)
                            EditorSliderRow(
                                title = "该区域圆角倍率",
                                valueText = currentScopeOverride.cornerScale?.let {
                                    String.format(Locale.US, "%.1fx", it)
                                } ?: "继承全局",
                                value = scopeCornerStep,
                                range = 0..30,
                                palette = mgmtPalette,
                                onValueChange = { step ->
                                    exitPreEditRuntimePreview()
                                    scopeMap = scopeMap.toMutableMap().apply {
                                        put(selectedScope, currentScopeOverride.copy(cornerScale = step / 10f))
                                    }
                                }
                            )
                            val scopeAlpha = (currentScopeOverride.alpha ?: surfaceAlpha).coerceIn(0, 100)
                            EditorSliderRow(
                                title = "该区域不透明度",
                                valueText = currentScopeOverride.alpha?.let { "$it%" } ?: "继承全局",
                                value = scopeAlpha,
                                range = 0..100,
                                palette = mgmtPalette,
                                onValueChange = { a ->
                                    exitPreEditRuntimePreview()
                                    scopeMap = scopeMap.toMutableMap().apply {
                                        put(selectedScope, currentScopeOverride.copy(alpha = a))
                                    }
                                }
                            )
                            val scopeShadow = (currentScopeOverride.shadowElevation ?: cardShadow).coerceIn(0, 24)
                            EditorSliderRow(
                                title = "该区域阴影高度",
                                valueText = currentScopeOverride.shadowElevation?.let { "${it}dp" } ?: "继承全局",
                                value = scopeShadow,
                                range = 0..24,
                                palette = mgmtPalette,
                                onValueChange = { sh ->
                                    exitPreEditRuntimePreview()
                                    scopeMap = scopeMap.toMutableMap().apply {
                                        put(selectedScope, currentScopeOverride.copy(shadowElevation = sh))
                                    }
                                }
                            )
                            if (!currentScopeOverride.isEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    LegadoMiuixActionButton(
                                        text = "恢复该区域继承全局",
                                        palette = dialogPalette,
                                        minHeight = 32.dp,
                                        onClick = {
                                            exitPreEditRuntimePreview()
                                            scopeMap = scopeMap.toMutableMap().apply {
                                                put(selectedScope, SurfaceScopeOverride())
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            actions = {
                if (showDirtyBaselineBanner) {
                    Text(
                        text = "基于包内原值保存",
                        color = style.secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                LegadoMiuixActionButton(
                    text = "取消",
                    palette = dialogPalette,
                    onClick = handleDismiss
                )
                Spacer(modifier = Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = "保存参数包",
                    palette = dialogPalette,
                    primary = true,
                    enabled = canSave,
                    onClick = {
                        if (!canSave) return@LegadoMiuixActionButton
                        val payloadToSave = buildDraftPayload()
                        UnifiedPackageDraftStore.clearParamDraft(context)
                        if (!isMountedActive && hasAppliedLive) {
                            UnifiedPackageRepository.restoreParamRuntimeSnapshot(context, runtimeSnapshot)
                            onLiveRuntimeChanged()
                        }
                        onSave(trimmedName, payloadToSave)
                    }
                )
            }
            )
        }
    }

    if (showDiscardConfirm) {
        Dialog(onDismissRequest = { showDiscardConfirm = false }) {
            AppDialogFrame(
                title = "存在未保存的改动",
                content = {
                    Text(
                        text = "当前对「${trimmedName.ifBlank { entry.manifest.name }}」的参数调整尚未保存，请选择如何处理：",
                        color = style.secondaryText,
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                actions = {
                    LegadoMiuixActionButton(
                        text = "继续编辑",
                        palette = dialogPalette,
                        onClick = { showDiscardConfirm = false }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    LegadoMiuixActionButton(
                        text = "放弃改动",
                        palette = dialogPalette,
                        onClick = {
                            showDiscardConfirm = false
                            performDiscardAndClose()
                        }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    LegadoMiuixActionButton(
                        text = "保存并关闭",
                        palette = dialogPalette,
                        primary = true,
                        enabled = canSave,
                        onClick = {
                            if (!canSave) return@LegadoMiuixActionButton
                            showDiscardConfirm = false
                            val payloadToSave = buildDraftPayload()
                            UnifiedPackageDraftStore.clearParamDraft(context)
                            if (!isMountedActive && hasAppliedLive) {
                                UnifiedPackageRepository.restoreParamRuntimeSnapshot(context, runtimeSnapshot)
                                onLiveRuntimeChanged()
                            }
                            onSave(trimmedName, payloadToSave)
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun ColorFieldRow(
    label: String,
    value: String,
    style: AppDialogStyle,
    palette: LegadoMiuixPalette,
    allowDecimalInput: Boolean = false,
    referenceColors: List<Pair<String, String>> = emptyList(),
    onValueChange: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val parsedArgb = remember(value, allowDecimalInput) {
        ColorPaletteHelper.parseColorInput(value, allowDecimalInput)
    }
    val parsedColor = remember(parsedArgb) {
        parsedArgb?.let { Color(it or 0xFF000000.toInt()) }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(parsedColor ?: style.fieldSurface)
                .border(1.dp, style.stroke, CircleShape)
                .clickable { showPicker = true },
            contentAlignment = Alignment.Center
        ) {
            if (parsedColor == null) {
                Text(
                    text = "自",
                    color = style.secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        AppDialogTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = "#RRGGBB 或留空自动派生",
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        LegadoMiuixActionButton(
            text = "调色盘",
            palette = palette,
            minWidth = 58.dp,
            minHeight = 36.dp,
            insidePadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            onClick = { showPicker = true }
        )
    }
    if (showPicker) {
        ColorPalettePickerDialog(
            title = "选择$label",
            initialColorRaw = value,
            allowDecimalInput = allowDecimalInput,
            allowClear = true,
            referenceColors = referenceColors,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                showPicker = false
                onValueChange(picked)
            }
        )
    }
}

@Composable
private fun AssetPathFieldRow(
    label: String,
    value: String,
    onPickFile: ((currentPath: String?, onPicked: (String) -> Unit) -> Unit)?,
    onValueChange: (String) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppDialogTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = "本地路径或留空",
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        if (onPickFile != null) {
            LegadoMiuixActionButton(
                text = "选文件",
                palette = palette,
                minHeight = 36.dp,
                onClick = { onPickFile(value) { picked -> onValueChange(picked) } }
            )
        }
        if (value.isNotBlank()) {
            LegadoMiuixActionButton(
                text = "清空",
                palette = palette,
                minHeight = 36.dp,
                onClick = { onValueChange("") }
            )
        }
    }
}

@Composable
private fun EditorSliderRow(
    title: String,
    valueText: String,
    value: Int,
    range: IntRange,
    palette: AppManagementPalette,
    onValueChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = palette.settings.primaryText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueText,
                color = palette.settings.accent,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        AppThemedStepperSlider(
            value = value.coerceIn(range),
            range = range,
            onValueChange = onValueChange,
            palette = palette.miuix
        )
    }
}

/**
 * 二级《书架封面包编辑器》：
 * - 包名（唯一性校验）
 * - 应用模式（RANDOM / SEQUENCE / MIXED / FALLBACK_ONLY）
 * - 日/夜默认兜底单图（可单填其一自动回退）与分组文件夹默认封面图
 * - 书架封面图集列表（支持多图添加/删除与异步缩略图预览）
 */
@Composable
internal fun CoverSlotPackageEditorDialog(
    entry: UnifiedPackageRepository.StoredEntry,
    existingNames: List<String>,
    showTargetHintBanner: Boolean = false,
    onDismissTargetHint: (() -> Unit)? = null,
    onReshuffle: (() -> Unit)? = null,
    onPickSingleImage: ((currentPath: String?, onPicked: (String) -> Unit) -> Unit)? = null,
    onPickMultipleImages: ((onPicked: (List<String>) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (newName: String, updatedCoverSlot: CoverSlotPackagePayload) -> Unit
) {
    val style = rememberAppDialogStyle()
    val dialogPalette = style.toMiuixPalette()
    val legacyNullTarget = entry.manifest.coverSlot != null &&
        entry.manifest.coverSlot.applyTarget.isNullOrBlank()
    val initialSlot = entry.manifest.coverSlot ?: CoverSlotPackagePayload(
        applyTarget = CoverSlotApplyTarget.DEFAULT_NEW_PACKAGE
    )
    val baseDir = remember(entry.manifest.id, entry.manifest.basePackageId) {
        entry.manifest.basePackageId?.takeIf { it.isNotBlank() }?.let { baseId ->
            entry.dir.parentFile?.listFiles()?.firstOrNull { dir ->
                dir.isDirectory && File(dir, "manifest.json").let { mf ->
                    mf.isFile && runCatching { mf.readText().contains("\"id\": \"$baseId\"") }.getOrDefault(false)
                }
            }
        }
    }

    var nameDraft by remember(entry.manifest.id) { mutableStateOf(entry.manifest.name) }
    var applyTargetDraft by remember(entry.manifest.id) {
        mutableStateOf(
            CoverSlotApplyTarget.normalize(
                initialSlot.applyTarget,
                defaultValue = CoverSlotApplyTarget.LEGACY_FALLBACK
            )
        )
    }
    var applyModeDraft by remember(entry.manifest.id) {
        mutableStateOf(CoverSlotApplyMode.normalize(initialSlot.applyMode))
    }
    var dayDefaultCoverDraft by remember(entry.manifest.id) {
        mutableStateOf(initialSlot.dayDefaultCoverPath.orEmpty())
    }
    var nightDefaultCoverDraft by remember(entry.manifest.id) {
        mutableStateOf(initialSlot.nightDefaultCoverPath.orEmpty())
    }
    var dayGroupCoverDraft by remember(entry.manifest.id) {
        mutableStateOf(initialSlot.dayGroupCoverPath ?: initialSlot.groupCoverPath.orEmpty())
    }
    var nightGroupCoverDraft by remember(entry.manifest.id) {
        mutableStateOf(initialSlot.nightGroupCoverPath.orEmpty())
    }
    var covers by remember(entry.manifest.id) {
        mutableStateOf(initialSlot.covers)
    }

    val otherNames = remember(existingNames, entry.manifest.name) {
        existingNames.filterNot {
            UnifiedPackageRepository.normalizePackageName(it) ==
                UnifiedPackageRepository.normalizePackageName(entry.manifest.name)
        }
    }
    val trimmedName = nameDraft.trim()
    val isDuplicateName = trimmedName.isNotBlank() &&
        !UnifiedPackageRepository.isPackageNameUnique(otherNames, trimmedName)
    val canSave = trimmedName.isNotBlank() && !isDuplicateName

    val targetOptions = remember {
        listOf(
            SegmentedOption(CoverSlotApplyTarget.GROUPS, "分组封面"),
            SegmentedOption(CoverSlotApplyTarget.BOOKS, "书籍封面"),
            SegmentedOption(CoverSlotApplyTarget.BOTH, "分组+书籍")
        )
    }
    val modeOptions = remember {
        listOf(
            SegmentedOption(CoverSlotApplyMode.RANDOM, "随机"),
            SegmentedOption(CoverSlotApplyMode.SEQUENCE, "顺序"),
            SegmentedOption(CoverSlotApplyMode.MIXED, "混合"),
            SegmentedOption(CoverSlotApplyMode.FALLBACK_ONLY, "仅兜底")
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
        ) {
            AppDialogFrame(
                title = "编辑书架封面包",
                content = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (entry.manifest.basePackageId != null) {
                            Text(
                                text = "写时复制派生包（基底 ID: ${entry.manifest.basePackageId}）· 导出时自动物化为独立整包",
                                color = style.secondaryText,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        AppDialogTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            label = "书架封面包名称（严禁重名）",
                            singleLine = true,
                            isError = !canSave,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (isDuplicateName) {
                            Text(
                                text = "包名称「$trimmedName」已存在，请更换名称",
                                color = style.danger,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Text(
                            text = "封面应用目标",
                            color = style.primaryText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (showTargetHintBanner) {
                            CoverSlotTargetHintBanner(
                                style = style,
                                palette = dialogPalette,
                                onDismiss = { onDismissTargetHint?.invoke() }
                            )
                        }
                        if (legacyNullTarget) {
                            Text(
                                text = "旧版封面包未声明应用目标，已按兼容规则默认「书籍封面」；保存后将固化当前目标。",
                                color = dialogPalette.accent,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        LegadoSegmentedControl(
                            options = targetOptions,
                            selectedValue = applyTargetDraft,
                            palette = dialogPalette,
                            onSelected = { applyTargetDraft = it },
                            tone = SegmentedControlTone.AccentThumb,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize
                        )
                        Text(
                            text = when (applyTargetDraft) {
                                CoverSlotApplyTarget.GROUPS -> "图集自动匹配到书架分组/文件夹封面（同名图片优先，其余按应用模式分配），不影响书籍封面"
                                CoverSlotApplyTarget.BOOKS -> "图集自动匹配到书架中书籍的封面（保留原书籍封面包效果）"
                                else -> "图集同时自动匹配书架分组/文件夹封面与书籍封面"
                            },
                            color = style.secondaryText,
                            style = MaterialTheme.typography.labelSmall
                        )

                        Text(
                            text = "封面应用模式",
                            color = style.primaryText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                        LegadoSegmentedControl(
                            options = modeOptions,
                            selectedValue = applyModeDraft,
                            palette = dialogPalette,
                            onSelected = { applyModeDraft = it },
                            tone = SegmentedControlTone.AccentThumb,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize
                        )
                        Text(
                            text = when (applyModeDraft) {
                                CoverSlotApplyMode.RANDOM -> "随机模式：按书籍稳定哈希从图集中选取封面覆盖书架展示"
                                CoverSlotApplyMode.SEQUENCE -> "顺序模式：按顺序逐本分配图集封面"
                                CoverSlotApplyMode.MIXED -> "混合模式：有真实书籍封面时保留原封面，无封面时从图集补全"
                                else -> "仅兜底模式：不使用图集，无封面或开启全局默认封面时显示下方日/夜兜底单图"
                            },
                            color = style.secondaryText,
                            style = MaterialTheme.typography.labelSmall
                        )

                        HorizontalDivider(color = style.stroke)

                        val fallbackSectionTitle = when (applyTargetDraft) {
                            CoverSlotApplyTarget.GROUPS -> "分组默认兜底单图（日/夜可仅填其一自动回退）"
                            CoverSlotApplyTarget.BOOKS -> "书籍默认兜底单图（日/夜可仅填其一自动回退）"
                            else -> "默认兜底单图（日/夜可仅填其一自动回退）"
                        }
                        Text(
                            text = fallbackSectionTitle,
                            color = style.primaryText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (applyTargetDraft == CoverSlotApplyTarget.BOOKS || applyTargetDraft == CoverSlotApplyTarget.BOTH) {
                            CoverSingleSlotRow(
                                label = "日间书籍默认封面",
                                path = dayDefaultCoverDraft,
                                packageDir = entry.dir,
                                baseDir = baseDir,
                                style = style,
                                palette = dialogPalette,
                                onPickFile = onPickSingleImage,
                                onValueChange = { dayDefaultCoverDraft = it }
                            )
                            CoverSingleSlotRow(
                                label = "夜间书籍默认封面",
                                path = nightDefaultCoverDraft,
                                packageDir = entry.dir,
                                baseDir = baseDir,
                                style = style,
                                palette = dialogPalette,
                                onPickFile = onPickSingleImage,
                                onValueChange = { nightDefaultCoverDraft = it }
                            )
                        }
                        if (applyTargetDraft == CoverSlotApplyTarget.GROUPS || applyTargetDraft == CoverSlotApplyTarget.BOTH) {
                            CoverSingleSlotRow(
                                label = "日间分组默认封面",
                                path = dayGroupCoverDraft,
                                packageDir = entry.dir,
                                baseDir = baseDir,
                                style = style,
                                palette = dialogPalette,
                                onPickFile = onPickSingleImage,
                                onValueChange = { dayGroupCoverDraft = it }
                            )
                            CoverSingleSlotRow(
                                label = "夜间分组默认封面",
                                path = nightGroupCoverDraft,
                                packageDir = entry.dir,
                                baseDir = baseDir,
                                style = style,
                                palette = dialogPalette,
                                onPickFile = onPickSingleImage,
                                onValueChange = { nightGroupCoverDraft = it }
                            )
                        }

                        HorizontalDivider(color = style.stroke)

                        val galleryTitle = when (applyTargetDraft) {
                            CoverSlotApplyTarget.GROUPS -> "分组封面图集 (${covers.size} 张)"
                            CoverSlotApplyTarget.BOOKS -> "书籍封面图集 (${covers.size} 张)"
                            else -> "分组+书籍封面图集 (${covers.size} 张)"
                        }
                        val showReshuffle = onReshuffle != null &&
                            covers.isNotEmpty() &&
                            (applyModeDraft == CoverSlotApplyMode.RANDOM || applyModeDraft == CoverSlotApplyMode.MIXED)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = galleryTitle,
                                color = style.primaryText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (showReshuffle) {
                                    LegadoMiuixActionButton(
                                        text = "重新洗牌",
                                        palette = dialogPalette,
                                        primary = false,
                                        minWidth = 0.dp,
                                        minHeight = 32.dp,
                                        insidePadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        onClick = { onReshuffle() }
                                    )
                                }
                                LegadoMiuixActionButton(
                                    text = "+ 添加封面",
                                    palette = dialogPalette,
                                    primary = true,
                                    minHeight = 32.dp,
                                    onClick = {
                                        when {
                                            onPickMultipleImages != null -> onPickMultipleImages { picked ->
                                                if (picked.isNotEmpty()) {
                                                    covers = (covers + picked).distinct()
                                                }
                                            }
                                            onPickSingleImage != null -> onPickSingleImage(null) { picked ->
                                                if (picked.isNotBlank()) {
                                                    covers = (covers + picked).distinct()
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        if (covers.isEmpty()) {
                            Text(
                                text = "暂无图集图片，可点击「+ 添加封面」导入多张图片；留空时将作为纯兜底封面包运行。",
                                color = style.secondaryText,
                                style = MaterialTheme.typography.labelSmall
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                covers.chunked(3).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { coverPath ->
                                            CoverGalleryThumbItem(
                                                path = coverPath,
                                                packageDir = entry.dir,
                                                baseDir = baseDir,
                                                style = style,
                                                modifier = Modifier.weight(1f),
                                                onDelete = {
                                                    covers = covers.filterNot { it == coverPath }
                                                }
                                            )
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                actions = {
                    LegadoMiuixActionButton(
                        text = "取消",
                        palette = dialogPalette,
                        onClick = onDismiss
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    LegadoMiuixActionButton(
                        text = "保存封面包",
                        palette = dialogPalette,
                        primary = true,
                        enabled = canSave,
                        onClick = {
                            if (!canSave) return@LegadoMiuixActionButton
                            val updated = initialSlot.copy(
                                covers = covers.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                                applyMode = CoverSlotApplyMode.normalize(applyModeDraft),
                                applyTarget = CoverSlotApplyTarget.normalize(
                                    applyTargetDraft,
                                    defaultValue = CoverSlotApplyTarget.DEFAULT_NEW_PACKAGE
                                ),
                                dayDefaultCoverPath = dayDefaultCoverDraft.trim().ifBlank { null },
                                nightDefaultCoverPath = nightDefaultCoverDraft.trim().ifBlank { null },
                                dayGroupCoverPath = dayGroupCoverDraft.trim().ifBlank { null },
                                nightGroupCoverPath = nightGroupCoverDraft.trim().ifBlank { null },
                                groupCoverPath = null
                            )
                            onSave(trimmedName, updated)
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun CoverSlotTargetHintBanner(
    style: AppDialogStyle,
    palette: LegadoMiuixPalette,
    onDismiss: () -> Unit
) {
    val shape = MaterialTheme.shapes.small
    Surface(
        shape = shape,
        color = style.fieldSurface,
        border = BorderStroke(0.75.dp, style.stroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "新建封面包现默认作用于「书架分组/文件夹封面」。如需匹配书架书籍封面，可在此切换为「书籍封面」或「分组+书籍」，保存后将自动沿用你的偏好。",
                color = style.primaryText,
                style = MaterialTheme.typography.labelSmall,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f)
            )
            LegadoMiuixActionButton(
                text = "知道了",
                palette = palette,
                cornerRadius = style.actionRadius,
                minWidth = 60.dp,
                minHeight = 32.dp,
                insidePadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                onClick = onDismiss
            )
        }
    }
}

@Composable
private fun CoverSingleSlotRow(
    label: String,
    path: String,
    packageDir: File,
    baseDir: File?,
    style: AppDialogStyle,
    palette: LegadoMiuixPalette,
    onPickFile: ((currentPath: String?, onPicked: (String) -> Unit) -> Unit)?,
    onValueChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CoverAssetThumbnail(
            path = path,
            packageDir = packageDir,
            baseDir = baseDir,
            style = style,
            modifier = Modifier
                .width(34.dp)
                .height(46.dp) // ui-token-ignore: 封面缩略图，纯图片，非文本块
        )
        Box(modifier = Modifier.weight(1f)) {
            AssetPathFieldRow(label, path, onPickFile, onValueChange)
        }
    }
}

@Composable
private fun CoverGalleryThumbItem(
    path: String,
    packageDir: File,
    baseDir: File?,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    onDelete: () -> Unit
) {
    val shape = MaterialTheme.shapes.small
    Column(
        modifier = modifier
            .clip(shape)
            .background(style.fieldSurface)
            .border(0.75.dp, style.stroke, shape)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
        ) {
            CoverAssetThumbnail(
                path = path,
                packageDir = packageDir,
                baseDir = baseDir,
                style = style,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "×",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = File(path).name.ifBlank { path },
            color = style.secondaryText,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CoverAssetThumbnail(
    path: String,
    packageDir: File,
    baseDir: File?,
    style: AppDialogStyle,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path, packageDir, baseDir) {
        val trimmed = path.trim()
        if (trimmed.isBlank() || trimmed.startsWith("http", ignoreCase = true)) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            val file = UnifiedPackageRepository.resolveCoWAssetFile(
                overlayDir = packageDir,
                baseDir = baseDir,
                relativePath = trimmed,
                allowedExternalRoots = listOfNotNull(File(trimmed).takeIf { it.isAbsolute }?.parentFile)
            ) ?: return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while (bounds.outWidth / sample > 240 && bounds.outHeight / sample > 320) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                )?.asImageBitmap()
            }.getOrNull()
        }
    }
    val shape = MaterialTheme.shapes.small
    Box(
        modifier = modifier
            .clip(shape)
            .background(style.fieldSurface)
            .border(0.75.dp, style.stroke, shape),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = if (path.isBlank()) "空" else "图",
                color = style.secondaryText,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
