package io.legado.app.ui.book.read.config

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.ui.widget.compose.releaseComposeImage
import com.github.liuyueyi.quick.transfer.constants.TransType
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.constant.PageAnim
import io.legado.app.constant.PageAnimationSpeed
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.ReaderFontWeight
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.read.ReadFloatingChromePolicy
import io.legado.app.ui.font.FontSelectDialog
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppMotionTokens
import io.legado.app.ui.widget.compose.AppSpringTier
import io.legado.app.ui.widget.compose.AppSpringTokens
import io.legado.app.ui.widget.compose.AppThemedStepperSlider
import io.legado.app.ui.widget.compose.LegadoMiuixSlider
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.image.CircleImageView
import io.legado.app.utils.ChineseUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlin.math.roundToInt

class ReadStyleDialog : ReaderBottomSheetComposeDialogFragment(),
    FontSelectDialog.CallBack {

    override val maxSheetHeightFraction: Float = 0.70f

    private val callBack get() = activity as? ReadBookActivity

    override fun onDismiss(dialog: DialogInterface) {
        ReadBookConfig.save()
        super.onDismiss(dialog)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                ReadStyleContent()
                            }
            }
        }
    }

    @Composable
    private fun ReadStyleContent() {
        var selectedAnim by rememberSaveable { mutableIntStateOf(ReadBook.pageAnim()) }
        var activeMetricKey by remember { mutableStateOf<String?>(null) }
        var activeMetricLabel by remember { mutableStateOf("") }
        var activeMetricValue by remember { mutableStateOf("") }
        val templateOnly = ReadBook.usesPageTemplate()
        val isEInk = LocalLegadoTokens.current?.env?.isEInk ?: AppConfig.isEInkMode
        val peekSpec = AppSpringTokens.current<Float>(AppSpringTier.Snappy, disabled = isEInk)
        val passiveAlpha by animateFloatAsState(
            targetValue = ReadFloatingChromePolicy.resolveLivePeekAlpha(
                activeMetricKey = activeMetricKey,
                tileKey = "__passive__",
                isEInk = isEInk
            ),
            animationSpec = peekSpec,
            label = "readStyleLivePeekPassive"
        )
        ReaderBottomSheetFrame(
            maxHeightFraction = maxSheetHeightFraction,
            backdropAlpha = passiveAlpha
        ) { style ->
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(if (templateOnly) R.string.reader_template_title else if (ReadBookConfig.usingEpubLayout) R.string.epub_layout_profile else R.string.native_layout_profile),
                        color = style.primaryText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .graphicsLayer { alpha = passiveAlpha }
                            .padding(horizontal = 8.dp)
                    )
                    if (templateOnly) {
                        ReaderTextAction(
                            text = stringResource(R.string.reader_template_title),
                            style = style,
                            onClick = { showDialogFragment<ReaderTemplateDialog>() }
                        )
                        return@Column
                    }
                    TextMetricSection(
                        style = style,
                        activeMetricKey = activeMetricKey,
                        passiveAlpha = passiveAlpha,
                        isEInk = isEInk,
                        onMetricDragChange = { key, label, valueText ->
                            activeMetricKey = key
                            if (key != null) {
                                activeMetricLabel = label
                                activeMetricValue = valueText
                            }
                        }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = passiveAlpha },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimAndToolsSection(
                            style = style,
                            selectedAnim = selectedAnim,
                            onSelectedAnimChange = { selectedAnim = it }
                        )
                        StyleLibrarySection(
                            style = style,
                            onThemeApplied = { selectedAnim = ReadBook.pageAnim() }
                        )
                    }
                }
                AnimatedVisibility(
                    visible = activeMetricKey != null && !isEInk,
                    enter = fadeIn(animationSpec = AppMotionTokens.currentTween(AppMotionTokens.FastMs)),
                    exit = fadeOut(animationSpec = AppMotionTokens.currentTween(AppMotionTokens.FastMs)),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    ReadStyleLivePeekBanner(
                        label = activeMetricLabel,
                        valueText = activeMetricValue,
                        accentColor = style.accent,
                        surfaceColor = style.surface
                    )
                }
            }
        }
    }

    @Composable
    private fun AnimAndToolsSection(
        style: AppDialogStyle,
        selectedAnim: Int,
        onSelectedAnimChange: (Int) -> Unit
    ) {
        var selectedAnimationSpeed by rememberSaveable {
            mutableIntStateOf(ReadBookConfig.pageAnimationSpeed.preferenceValue)
        }
        var shareLayout by rememberSaveable { mutableIntStateOf(if (ReadBookConfig.shareLayout) 1 else 0) }
        var textWeight by rememberSaveable { mutableIntStateOf(ReadBookConfig.textWeight) }
        var chineseMode by rememberSaveable { mutableIntStateOf(AppConfig.chineseConverterType) }
        val chineseLabels = stringArrayResource(R.array.chinese_mode)
        ReaderSectionCard(style = style, title = null) {
            ReaderSegmentedOptions(
                options = pageAnimOptions(),
                selectedValue = selectedAnim.toString(),
                style = style,
                scrollable = true,
                pillStyle = true
            ) { value ->
                val anim = value.toIntOrNull() ?: return@ReaderSegmentedOptions
                if (selectedAnim != anim) {
                    val previousPageAnim = ReadBook.pageAnim()
                    ReadBook.book?.setPageAnim(-1)
                    ReadBookConfig.pageAnim = anim
                    onSelectedAnimChange(anim)
                    callBack?.applyPageAnimationChange(previousPageAnim)
                }
            }
            Text(
                text = stringResource(R.string.page_animation_speed),
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 2.dp)
            )
            ReaderSegmentedOptions(
                options = pageAnimationSpeedOptions(),
                selectedValue = selectedAnimationSpeed.toString(),
                style = style,
                pillStyle = true
            ) { value ->
                val preferenceValue = value.toIntOrNull() ?: return@ReaderSegmentedOptions
                val speed = PageAnimationSpeed.fromPreference(preferenceValue)
                if (selectedAnimationSpeed != speed.preferenceValue) {
                    ReadBookConfig.pageAnimationSpeed = speed
                    selectedAnimationSpeed = speed.preferenceValue
                }
            }
            FontWeightSlider(
                value = textWeight,
                style = style,
                onValueChange = { value ->
                    textWeight = value
                    ReadBookConfig.textWeight = value
                },
                onValueChangeFinished = {
                    postEvent(EventBus.UP_CONFIG, arrayListOf(8, 9, 6))
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ReaderTextAction(
                    text = stringResource(R.string.text_font),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = { showDialogFragment<FontSelectDialog>() }
                )
                ReaderTextAction(
                    text = stringResource(R.string.text_indent),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = { showTextIndentDialog() }
                )
                ReaderTextAction(
                    text = stringResource(R.string.padding),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        dismissAllowingStateLoss()
                        callBack?.showPaddingConfig()
                    }
                )
                if (!ReadBookConfig.usingEpubLayout) ReaderTextAction(
                    text = chineseLabels.getOrElse(chineseMode) { "" },
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        chineseMode = (chineseMode + 1) % chineseLabels.size
                        AppConfig.chineseConverterType = chineseMode
                        ChineseUtils.unLoad(*TransType.entries.toTypedArray())
                        postEvent(EventBus.UP_CONFIG, arrayListOf(5))
                    }
                )
                ReaderTextAction(
                    text = stringResource(R.string.information),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        TipConfigDialog().show(childFragmentManager, "tipConfigDialog")
                    }
                )
            }
            ReaderSwitchRow(
                title = stringResource(R.string.share_layout),
                checked = shareLayout == 1,
                style = style
            ) { checked ->
                shareLayout = if (checked) 1 else 0
                ReadBookConfig.shareLayout = checked
                postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
            }
        }
    }

    @Composable
    private fun FontWeightSlider(
        value: Int,
        style: AppDialogStyle,
        onValueChange: (Int) -> Unit,
        onValueChangeFinished: () -> Unit
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp),
            shape = RoundedCornerShape(style.actionRadius),
            color = style.fieldSurface,
            contentColor = style.primaryText,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.text_font_weight),
                        modifier = Modifier.weight(1f),
                        color = style.primaryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight(value)
                    )
                    Text(
                        text = value.toString(),
                        color = style.accent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                LegadoMiuixSlider(
                    value = value.toFloat(),
                    onValueChange = {
                        onValueChange(
                            it.roundToInt().coerceIn(ReaderFontWeight.MIN, ReaderFontWeight.MAX)
                        )
                    },
                    onValueChangeFinished = onValueChangeFinished,
                    palette = style.toMiuixPalette(),
                    valueRange = ReaderFontWeight.MIN.toFloat()..ReaderFontWeight.MAX.toFloat()
                )
            }
        }
    }

    @Composable
    private fun TextMetricSection(
        style: AppDialogStyle,
        activeMetricKey: String?,
        passiveAlpha: Float,
        isEInk: Boolean,
        onMetricDragChange: (key: String?, label: String, valueText: String) -> Unit,
    ) {
        var textSize by rememberSaveable { mutableIntStateOf(ReadBookConfig.textSize - 5) }
        var letterSpacing by rememberSaveable {
            mutableIntStateOf((ReadBookConfig.letterSpacing * 100).toInt() + 50)
        }
        var lineSpacing by rememberSaveable { mutableIntStateOf(ReadBookConfig.lineSpacingExtra) }
        var paragraphSpacing by rememberSaveable { mutableIntStateOf(ReadBookConfig.paragraphSpacing) }
        val textSizeLabel = stringResource(R.string.text_size)
        val letterSpacingLabel = stringResource(R.string.text_letter_spacing)
        val lineSpacingLabel = stringResource(R.string.line_size)
        val paragraphSpacingLabel = stringResource(R.string.paragraph_size)
        ReaderSectionCard(style = style, title = null, containerAlpha = passiveAlpha) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MetricSliderTile(
                        tileKey = "textSize",
                        activeMetricKey = activeMetricKey,
                        isEInk = isEInk,
                        label = textSizeLabel,
                        value = textSize,
                        valueText = (textSize + 5).toString(),
                        range = 0..45,
                        style = style,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            textSize = it
                            ReadBookConfig.textSize = it + 5
                            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                            onMetricDragChange("textSize", textSizeLabel, (it + 5).toString())
                        },
                        onValueChangeFinished = { onMetricDragChange(null, "", "") }
                    )
                    MetricSliderTile(
                        tileKey = "letterSpacing",
                        activeMetricKey = activeMetricKey,
                        isEInk = isEInk,
                        label = letterSpacingLabel,
                        value = letterSpacing,
                        valueText = ((letterSpacing - 50) / 100f).toString(),
                        range = 0..100,
                        style = style,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            letterSpacing = it
                            ReadBookConfig.letterSpacing = (it - 50) / 100f
                            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                            onMetricDragChange("letterSpacing", letterSpacingLabel, ((it - 50) / 100f).toString())
                        },
                        onValueChangeFinished = { onMetricDragChange(null, "", "") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MetricSliderTile(
                        tileKey = "lineSpacing",
                        activeMetricKey = activeMetricKey,
                        isEInk = isEInk,
                        label = lineSpacingLabel,
                        value = lineSpacing,
                        valueText = ((lineSpacing - 10) / 10f).toString(),
                        range = 0..20,
                        style = style,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            lineSpacing = it
                            ReadBookConfig.lineSpacingExtra = it
                            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                            onMetricDragChange("lineSpacing", lineSpacingLabel, ((it - 10) / 10f).toString())
                        },
                        onValueChangeFinished = { onMetricDragChange(null, "", "") }
                    )
                    MetricSliderTile(
                        tileKey = "paragraphSpacing",
                        activeMetricKey = activeMetricKey,
                        isEInk = isEInk,
                        label = paragraphSpacingLabel,
                        value = paragraphSpacing,
                        valueText = (paragraphSpacing / 10f).toString(),
                        range = 0..20,
                        style = style,
                        modifier = Modifier.weight(1f),
                        onValueChange = {
                            paragraphSpacing = it
                            ReadBookConfig.paragraphSpacing = it
                            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                            onMetricDragChange("paragraphSpacing", paragraphSpacingLabel, (it / 10f).toString())
                        },
                        onValueChangeFinished = { onMetricDragChange(null, "", "") }
                    )
                }
            }
        }
    }

    @Composable
    private fun MetricSliderTile(
        tileKey: String,
        activeMetricKey: String?,
        isEInk: Boolean,
        label: String,
        value: Int,
        valueText: String,
        range: IntRange,
        style: AppDialogStyle,
        modifier: Modifier = Modifier,
        onValueChange: (Int) -> Unit,
        onValueChangeFinished: () -> Unit,
    ) {
        val tileAlpha by animateFloatAsState(
            targetValue = ReadFloatingChromePolicy.resolveLivePeekAlpha(
                activeMetricKey = activeMetricKey,
                tileKey = tileKey,
                isEInk = isEInk
            ),
            animationSpec = AppSpringTokens.current<Float>(AppSpringTier.Snappy, disabled = isEInk),
            label = "metricTileAlpha"
        )
        Surface(
            modifier = modifier
                .heightIn(min = 58.dp)
                .graphicsLayer { alpha = tileAlpha },
            shape = RoundedCornerShape(style.actionRadius),
            color = style.fieldSurface,
            contentColor = style.primaryText,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        color = style.primaryText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = valueText,
                        color = style.accent,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                AppThemedStepperSlider(
                    value = value.coerceIn(range),
                    range = range,
                    onValueChange = { onValueChange(it.coerceIn(range)) },
                    onValueChangeFinished = onValueChangeFinished,
                    palette = style.toMiuixPalette(),
                    trackHeight = 34.dp,
                    thumbSize = 26.dp,
                    endpointWidth = 30.dp
                )
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun StyleLibrarySection(
        style: AppDialogStyle,
        onThemeApplied: () -> Unit
    ) {
        var selectedIndex by rememberSaveable { mutableIntStateOf(ReadBookConfig.styleSelect) }
        var version by rememberSaveable { mutableIntStateOf(0) }
        var onlyThisBook by rememberSaveable { mutableStateOf(ReadBookConfig.onlyThisBook) }
        val context = LocalContext.current
        val configs = remember(version) { ReadBookConfig.configList.toList() }
        ReaderSectionCard(style = style, title = null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                configs.forEachIndexed { index, config ->
                    StylePreviewItem(
                        config = config,
                        selected = selectedIndex == index,
                        style = style,
                        onClick = {
                            changeBgTextConfig(index)
                            selectedIndex = ReadBookConfig.styleSelect
                            onThemeApplied()
                            version++
                        },
                        onLongClick = {
                            showBgTextConfig(index)
                        }
                    )
                }
                AddStyleItem(style = style) {
                    if (onlyThisBook) {
                        context.toastOnUi(R.string.read_style_only_this_book_add_forbidden)
                        return@AddStyleItem
                    }
                    ReadBookConfig.configList.add(ReadBookConfig.Config())
                    showBgTextConfig(ReadBookConfig.configList.lastIndex)
                }
            }
            ReaderSwitchRow(
                title = stringResource(R.string.read_style_only_this_book),
                summary = stringResource(R.string.read_style_only_this_book_summary),
                checked = onlyThisBook,
                enabled = ReadBookConfig.canUseBookStyle,
                style = style
            ) { enabled ->
                ReadBookConfig.setOnlyThisBook(enabled)
                onlyThisBook = enabled
                selectedIndex = ReadBookConfig.styleSelect
                onThemeApplied()
                version++
                postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun StylePreviewItem(
        config: ReadBookConfig.Config,
        selected: Boolean,
        style: AppDialogStyle,
        onClick: () -> Unit,
        onLongClick: () -> Unit
    ) {
        val context = LocalContext.current
        Column(
            modifier = Modifier
                .width(62.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
            ) {
                val defaultText = stringResource(R.string.text)
                AndroidView(
                    factory = { viewContext ->
                        CircleImageView(viewContext).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            val padding = 6.dpToPx()
                            setPadding(padding, padding, padding, padding)
                        }
                    },
                update = { imageView ->
                    imageView.setText(config.name.ifBlank { defaultText })
                    imageView.setTypeface(context.uiTypeface())
                    imageView.setTextColor(config.curTextColor())
                    imageView.setImageDrawable(config.curBgDrawable(100, 150))
                    imageView.borderColor = if (selected) context.accentColor else config.curTextColor()
                    imageView.setTextBold(selected)
                },
                onRelease = { it.releaseComposeImage() },
                modifier = Modifier.size(48.dp)
            )
            }
            Text(
                text = config.name.ifBlank { stringResource(R.string.text) },
                color = if (selected) style.accent else style.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp)
            )
        }
    }

    @Composable
    private fun AddStyleItem(
        style: AppDialogStyle,
        onClick: () -> Unit
    ) {
        Column(
            modifier = Modifier
                .width(62.dp)
                .heightIn(min = 68.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = onClick),
                shape = CircleShape,
                color = style.fieldSurface,
                contentColor = style.primaryText,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.add),
                        tint = style.primaryText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.add),
                color = style.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp)
            )
        }
    }

    private fun showTextIndentDialog() {
        showComposeChoiceListDialog(
            title = getString(R.string.text_indent),
            labels = resources.getStringArray(R.array.indent).toList()
        ) { index ->
            ReadBookConfig.paragraphIndent = "　".repeat(index)
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
    }

    private fun changeBgTextConfig(index: Int) {
        if (ReadBookConfig.onlyThisBook) {
            // 仅本书预设：套用全局样式库中的预设为本书独立样式，不改动全局选中项。
            ReadBook.book?.setPageAnim(-1)
            ReadBookConfig.useStyleForBook(index)
            callBack?.upPageAnim()
            postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
            if (AppConfig.readBarStyleFollowPage) {
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            return
        }
        val oldIndex = ReadBookConfig.styleSelect
        if (index != oldIndex) {
            ReadBook.book?.setPageAnim(-1)
            ReadBookConfig.styleSelect = index
            // Page animation belongs to the selected reading theme. Rebind the
            // delegate now instead of waiting for the activity to be recreated.
            callBack?.upPageAnim()
            postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
            if (AppConfig.readBarStyleFollowPage) {
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
        }
    }

    private fun showBgTextConfig(index: Int): Boolean {
        changeBgTextConfig(index)
        view?.post {
            dismissAllowingStateLoss()
            callBack?.showBgTextConfig()
        }
        return true
    }

    @Composable
    private fun pageAnimOptions(): List<ReaderOption> {
        return listOf(
            ReaderOption(PageAnim.coverPageAnim.toString(), stringResource(R.string.page_anim_cover)),
            ReaderOption(PageAnim.linkedCoverPageAnim.toString(), stringResource(R.string.page_anim_linked_cover)),
            ReaderOption(PageAnim.slidePageAnim.toString(), stringResource(R.string.page_anim_slide)),
            ReaderOption(PageAnim.simulationPageAnim.toString(), stringResource(R.string.page_anim_simulation)),
            ReaderOption(PageAnim.scrollPageAnim.toString(), stringResource(R.string.page_anim_scroll)),
            ReaderOption(PageAnim.noAnim.toString(), stringResource(R.string.page_anim_none))
        )
    }

    @Composable
    private fun pageAnimationSpeedOptions(): List<ReaderOption> {
        return listOf(
            ReaderOption(
                PageAnimationSpeed.EXTREME.preferenceValue.toString(),
                stringResource(R.string.page_animation_speed_extreme)
            ),
            ReaderOption(
                PageAnimationSpeed.STANDARD.preferenceValue.toString(),
                stringResource(R.string.page_animation_speed_standard)
            ),
            ReaderOption(
                PageAnimationSpeed.RELAXED.preferenceValue.toString(),
                stringResource(R.string.page_animation_speed_relaxed)
            ),
            ReaderOption(
                PageAnimationSpeed.ELEGANT.preferenceValue.toString(),
                stringResource(R.string.page_animation_speed_elegant)
            )
        )
    }

    override val curFontPath: String
        get() = ReadBookConfig.textFont

    override fun selectFont(path: String) {
        if (ReadBook.usesPageTemplate()) return
        if (path != ReadBookConfig.textFont || path.isEmpty()) {
            ReadBookConfig.textFont = path
            postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
        }
    }
}
