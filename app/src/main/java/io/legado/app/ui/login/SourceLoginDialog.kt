package io.legado.app.ui.login

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.script.rhino.runScriptWithContext
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.rule.RowUi
import io.legado.app.data.entities.rule.RowUi.Type
import io.legado.app.help.book.ParagraphRuleJsExtensions
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.openUrl
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import kotlin.math.roundToInt
import io.legado.app.ui.widget.compose.AppStrokeTokens

internal data class FlexItemSpec(
    val index: Int,
    val intrinsicWidth: Int,
    val flexBasisPercent: Float,
    val flexGrow: Float,
    val flexShrink: Float,
    val wrapBefore: Boolean,
    val fullWidthDefault: Boolean
)

internal data class FlexPlacedItem(
    val index: Int,
    val width: Int
)

/**
 * 纯函数实现书源 `loginUi` 的 CSS Flexbox 折行与宽度分配，兼容 2.0 `FlexboxLayout` 语义：
 * - 支持同行混排 auto 宽度与 flexGrow/flexBasisPercent 控件，不强行拆行；
 * - 支持 0.5+0.5 / 0.33*3 / 0.25*4 等百分比之和 <= 1.01 的条目在同排自适应扣除间距不误折行；
 * - 剩余空间仅按 flexGrow 分配，不插多余留白 Spacer。
 */
internal fun layoutFlexLines(
    items: List<FlexItemSpec>,
    containerWidth: Int,
    hGap: Int
): List<List<FlexPlacedItem>> {
    if (items.isEmpty() || containerWidth <= 0) return emptyList()
    val safeGap = hGap.coerceAtLeast(0)

    data class Pending(val spec: FlexItemSpec, val baseWidth: Int)

    val rawLines = mutableListOf<List<Pending>>()
    var currentLine = mutableListOf<Pending>()
    var usedWidth = 0
    var basisSum = 0f

    fun flush() {
        if (currentLine.isNotEmpty()) {
            rawLines += currentLine
            currentLine = mutableListOf()
            usedWidth = 0
            basisSum = 0f
        }
    }

    for (item in items) {
        val baseWidth = when {
            item.fullWidthDefault -> containerWidth
            item.flexBasisPercent > 0f -> (containerWidth * item.flexBasisPercent)
                .roundToInt()
                .coerceIn(1, containerWidth)
            else -> item.intrinsicWidth.coerceIn(1, containerWidth)
        }
        val gap = if (currentLine.isEmpty()) 0 else safeGap
        val fitsByBasis = item.flexBasisPercent > 0f &&
            currentLine.isNotEmpty() &&
            currentLine.all { it.spec.flexBasisPercent > 0f } &&
            basisSum + item.flexBasisPercent <= 1.01f
        val shouldWrap = currentLine.isNotEmpty() && (
            item.wrapBefore ||
                (!fitsByBasis && usedWidth + gap + baseWidth > containerWidth)
            )
        if (shouldWrap) {
            flush()
        }
        val effectiveGap = if (currentLine.isEmpty()) 0 else safeGap
        currentLine += Pending(item, baseWidth)
        usedWidth += effectiveGap + baseWidth
        if (item.flexBasisPercent > 0f) {
            basisSum += item.flexBasisPercent
        }
    }
    flush()

    return rawLines.map { line ->
        val totalGap = safeGap * (line.size - 1)
        val available = (containerWidth - totalGap).coerceAtLeast(line.size)
        val baseSum = line.sumOf { it.baseWidth }
        val delta = available - baseSum
        val widths = IntArray(line.size) { line[it].baseWidth }

        if (delta > 0) {
            val totalGrow = line.sumOf { it.spec.flexGrow.coerceAtLeast(0f).toDouble() }.toFloat()
            if (totalGrow > 0f) {
                var distributed = 0
                var lastGrowIdx = -1
                for (i in line.indices) {
                    val g = line[i].spec.flexGrow.coerceAtLeast(0f)
                    if (g > 0f) {
                        val add = (delta * (g / totalGrow)).toInt()
                        widths[i] += add
                        distributed += add
                        lastGrowIdx = i
                    }
                }
                if (lastGrowIdx >= 0 && distributed < delta) {
                    widths[lastGrowIdx] += (delta - distributed)
                }
            }
        } else if (delta < 0) {
            val overflow = -delta
            val rawTotalWeight = line.sumOf {
                (it.spec.flexShrink.coerceAtLeast(0f) * it.baseWidth).toDouble()
            }.toFloat()
            // fitsByBasis 强制同行但全部 flexShrink=0 时，按 baseWidth 等比扣减防止右边缘裁切
            val fallbackByBase = rawTotalWeight <= 0f
            val totalWeight = if (fallbackByBase) baseSum.toFloat() else rawTotalWeight
            if (totalWeight > 0f) {
                var shrunk = 0
                var lastShrinkIdx = -1
                for (i in line.indices) {
                    val weight = if (fallbackByBase) {
                        line[i].baseWidth.toFloat()
                    } else {
                        line[i].spec.flexShrink.coerceAtLeast(0f) * line[i].baseWidth
                    }
                    if (weight > 0f) {
                        val cut = (overflow * (weight / totalWeight)).toInt()
                        val maxCut = (widths[i] - 1).coerceAtLeast(0)
                        val actualCut = cut.coerceAtMost(maxCut)
                        widths[i] -= actualCut
                        shrunk += actualCut
                        lastShrinkIdx = i
                    }
                }
                if (lastShrinkIdx >= 0 && shrunk < overflow) {
                    val remain = overflow - shrunk
                    widths[lastShrinkIdx] = (widths[lastShrinkIdx] - remain).coerceAtLeast(1)
                }
            }
        }

        line.indices.map { i ->
            FlexPlacedItem(index = line[i].spec.index, width = widths[i].coerceAtLeast(1))
        }
    }
}

class SourceLoginDialog : ComposeDialogFragment(),
    SourceLoginJsExtensions.Callback {

    override val dialogSize: AppDialogSize = AppDialogSize.Wide

    private val viewModel by activityViewModels<SourceLoginViewModel>()
    private var lastClickTime: Long = 0
    private var oKToClose = false
    private var rowUis: List<RowUi>? = null
    private var rows by mutableStateOf<List<RowUi>>(emptyList())
    private val fieldValues = mutableStateMapOf<String, String>()
    private val displayLabels = mutableStateMapOf<String, String>()
    private var hasChange = false
    private var loginUrl: String? = null
    private val debounceJobs = mutableMapOf<String, Job>()

    private val sourceLoginJsExtensions by lazy {
        SourceLoginJsExtensions(
            activity as AppCompatActivity,
            viewModel.source,
            viewModel.bookType,
            this
        )
    }

    override fun upUiData(data: Map<String, Any?>?) {
        try {
            activity?.runOnUiThread { // 在主线程中更新 UI
                handleUpUiData(data)
            }
        } catch (e: Exception) {
            AppLog.put("upLoginData Error: " + e.localizedMessage, e)
        }
    }

    override fun reUiView(deltaUp: Boolean) {
        activity?.runOnUiThread {
            handleReUiView(deltaUp)
        }
    }

    private fun handleReUiView(deltaUp: Boolean) {
        val source = viewModel.source ?: return
        val loginUiStr = source.loginUi ?: return
        val codeStr = loginUiStr.let {
            when {
                it.startsWith("@js:") -> it.substring(4)
                it.startsWith("<js>") -> it.substring(4, it.lastIndexOf("<"))
                else -> null
            }
        }
        if (codeStr != null) {
            hasChange = true
            lifecycleScope.launch(Main) {
                val parsed = withContext(IO) {
                    val loginUiJson = evalUiJs(codeStr)
                    loginUi(loginUiJson)
                }
                rowUis = parsed
                applyRows(parsed, deltaUp)
            }
        } else {
            val parsed = loginUi(loginUiStr)
            rowUis = parsed
            applyRows(parsed, deltaUp)
        }
    }

    private fun handleUpUiData(data: Map<String, Any?>?) {
        hasChange = true
        if (data == null) {
            val newLoginInfo: MutableMap<String, String> = mutableMapOf()
            rowUis?.forEach { rowUi ->
                val default = rowUi.default
                when (rowUi.type) {
                    Type.text, Type.password -> {
                        val value = default ?: ""
                        newLoginInfo[rowUi.name] = value
                        fieldValues[rowUi.name] = value
                    }

                    Type.button -> {
                        displayLabels[rowUi.name] = rowUi.viewName ?: rowUi.name
                    }

                    Type.toggle -> {
                        val char = default ?: run {
                            val chars = rowUi.chars?.filterNotNull() ?: listOf("chars is null")
                            chars.getOrNull(0) ?: ""
                        }
                        newLoginInfo[rowUi.name] = char
                        fieldValues[rowUi.name] = char
                        displayLabels[rowUi.name] = rowUi.viewName ?: rowUi.name
                    }

                    Type.select -> {
                        val chars = rowUi.chars?.filterNotNull() ?: listOf("chars", "is null")
                        val value = default ?: chars.getOrNull(0) ?: ""
                        newLoginInfo[rowUi.name] = value
                        fieldValues[rowUi.name] = value
                    }
                }
            }
            viewModel.loginInfo = newLoginInfo
            return
        }
        val loginInfo = viewModel.loginInfo
        data.forEach { (key, rawValue) ->
            val strValue = rawValue?.toString()
            val rowUi = rowUis?.firstOrNull { it.name == key }
            if (rowUi != null) {
                val resolved = strValue ?: rowUi.default
                when (rowUi.type) {
                    Type.text, Type.password -> {
                        val v = resolved ?: ""
                        loginInfo[rowUi.name] = v
                        fieldValues[rowUi.name] = v
                    }

                    Type.button -> {
                        displayLabels[rowUi.name] = resolved ?: rowUi.viewName ?: key
                    }

                    Type.toggle -> {
                        val char = resolved ?: run {
                            val chars = rowUi.chars?.filterNotNull() ?: listOf("chars is null")
                            chars.getOrNull(0) ?: ""
                        }
                        loginInfo[rowUi.name] = char
                        fieldValues[rowUi.name] = char
                    }

                    Type.select -> {
                        val chars = rowUi.chars?.filterNotNull() ?: listOf("chars", "is null")
                        val selected = resolved?.takeIf { it in chars } ?: chars.getOrNull(0) ?: ""
                        loginInfo[rowUi.name] = selected
                        fieldValues[rowUi.name] = selected
                    }
                }
            } else {
                loginInfo[key] = strValue ?: ""
            }
        }
    }

    suspend fun evalUiJs(jsStr: String): String? {
        val source = viewModel.source ?: return null
        val loginJS = loginUrl ?: ""
        val result = rowUis?.let {
            getLoginData(it)
        } ?: viewModel.loginInfo.toMutableMap()
        return try {
            runScriptWithContext {
                source.evalJS("$loginJS\n$jsStr") {
                    put("result", result)
                    put("book", viewModel.book)
                    put("chapter", viewModel.chapter)
                }.toString()
            }
        } catch (e: Exception) {
            AppLog.put(source.getTag() + " loginUi err:" + (e.localizedMessage ?: e.toString()), e)
            null
        }
    }

    fun loginUi(json: String?): List<RowUi>? {
        return GSON.fromJsonArray<RowUi>(json).onFailure {
            AppLog.put("loginUi json parse err:" + it.localizedMessage, it)
        }.getOrNull()
    }

    private fun applyRows(newRows: List<RowUi>?, deltaUp: Boolean) {
        val list = newRows.orEmpty()
        val loginInfo = viewModel.loginInfo
        val newNames = list.map { it.name }.toSet()
        if (!deltaUp) {
            fieldValues.clear()
            displayLabels.clear()
        } else {
            fieldValues.keys.filter { it !in newNames }.forEach { fieldValues.remove(it) }
            displayLabels.keys.filter { it !in newNames }.forEach { displayLabels.remove(it) }
        }
        list.forEach { rowUi ->
            val name = rowUi.name
            val viewName = rowUi.viewName
            val default = rowUi.default
            val preserveExisting = deltaUp && (name in fieldValues)
            when (rowUi.type) {
                Type.text, Type.password -> {
                    if (!preserveExisting) {
                        fieldValues[name] = loginInfo[name] ?: default.orEmpty()
                    }
                }

                Type.select -> {
                    if (!preserveExisting) {
                        val chars = rowUi.chars?.filterNotNull() ?: listOf("chars", "is null")
                        val infoV = loginInfo[name]
                        val char = if (infoV.isNullOrEmpty()) {
                            hasChange = true
                            default ?: chars[0]
                        } else {
                            infoV
                        }
                        loginInfo[name] = char
                        fieldValues[name] = char
                    }
                }

                Type.toggle -> {
                    if (!preserveExisting) {
                        val chars = rowUi.chars?.filterNotNull() ?: listOf("chars is null")
                        val infoV = loginInfo[name]
                        val char = if (infoV.isNullOrEmpty()) {
                            hasChange = true
                            default ?: chars[0]
                        } else {
                            infoV
                        }
                        loginInfo[name] = char
                        fieldValues[name] = char
                    }
                }
            }
            if (!deltaUp || name !in displayLabels) {
                when {
                    viewName == null -> {
                        displayLabels[name] = name
                    }

                    viewName.length in 3..19 && viewName.first() == '\'' && viewName.last() == '\'' -> {
                        val stripped = viewName.substring(1, viewName.length - 1)
                        if (rowUi.type == Type.button || rowUi.type == Type.toggle) {
                            rowUi.viewName = stripped
                        }
                        displayLabels[name] = stripped
                    }

                    else -> {
                        displayLabels[name] = name
                        lifecycleScope.launch {
                            val evaluated = runCatching {
                                withContext(IO) { evalUiJs(viewName) }
                            }
                            evaluated.onSuccess { resolved ->
                                if (resolved.isNullOrEmpty()) {
                                    displayLabels[name] = "null"
                                } else {
                                    if (rowUi.type == Type.button || rowUi.type == Type.toggle) {
                                        rowUi.viewName = resolved
                                    }
                                    displayLabels[name] = resolved
                                }
                            }.onFailure {
                                displayLabels[name] = "err"
                            }
                        }
                    }
                }
            }
        }
        rows = list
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
                    val source = viewModel.source
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.DIALOG,
                        corners = SurfaceCorners.ALL
                    )
                    val style = surfaceState.style
                    val maxContentHeight = (LocalConfiguration.current.screenHeightDp * 0.72f)
                        .coerceAtLeast(320f)
                        .dp

                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .imePadding(),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // 顶栏采用紧凑图标按钮，给书源标题留足空间并保持与 2.0 类似的分区层次
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (source != null) {
                                        stringResource(R.string.login_source, source.getTag())
                                    } else {
                                        stringResource(R.string.login)
                                    },
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = style.titleFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (source != null) {
                                    IconButton(
                                        onClick = {
                                            oKToClose = true
                                            login(source)
                                        }
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = stringResource(R.string.ok),
                                            tint = style.accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    IconButton(onClick = { openMoreMenu(source) }) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_more_vert),
                                            contentDescription = stringResource(R.string.more),
                                            tint = style.secondaryText,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(style.stroke.copy(alpha = 0.55f))
                            )

                            if (source != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = maxContentHeight)
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                ) {
                                    LoginFlexLayout(
                                        rows = rows,
                                        horizontalGap = 8.dp,
                                        verticalGap = 8.dp
                                    ) { visibleRows ->
                                        visibleRows.forEach { rowUi ->
                                            LoginFieldControl(
                                                source = source,
                                                rowUi = rowUi,
                                                style = style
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

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val source = viewModel.source ?: return
        loginUrl = source.getLoginJs()
        val loginUiStr = source.loginUi ?: return
        val codeStr = loginUiStr.let {
            when {
                it.startsWith("@js:") -> it.substring(4)
                it.startsWith("<js>") -> it.substring(4, it.lastIndexOf("<"))
                else -> null
            }
        }
        if (codeStr != null) {
            lifecycleScope.launch(Main) {
                val parsed = withContext(IO) {
                    val loginUiJson = evalUiJs(codeStr)
                    loginUi(loginUiJson)
                }
                rowUis = parsed
                applyRows(parsed, false)
            }
        } else {
            val parsed = loginUi(loginUiStr)
            rowUis = parsed
            applyRows(parsed, false)
        }
    }

    @Composable
    private fun LoginFlexLayout(
        rows: List<RowUi>,
        horizontalGap: Dp,
        verticalGap: Dp,
        content: @Composable (List<RowUi>) -> Unit
    ) {
        // LoginFieldControl 对未知 type 不渲染；先过滤，保证 content 与 measurables 一一对应
        val visibleRows = rows.filter { it.isRenderableLoginField() }
        Layout(
            content = { content(visibleRows) },
            modifier = Modifier.fillMaxWidth()
        ) { measurables, constraints ->
            if (measurables.isEmpty()) {
                return@Layout layout(constraints.minWidth, 0) {}
            }
            val containerWidth = constraints.maxWidth.coerceAtLeast(1)
            val hGapPx = horizontalGap.roundToPx()
            val vGapPx = verticalGap.roundToPx()

            val specs = measurables.mapIndexed { index, measurable ->
                val rowUi = visibleRows.getOrNull(index)
                val cs = rowUi?.style()
                val basis = cs?.layout_flexBasisPercent ?: -1f
                val grow = cs?.layout_flexGrow ?: 0f
                val shrink = cs?.layout_flexShrink ?: 1f
                val wrapBefore = cs?.layout_wrapBefore ?: false
                val isTextInput = rowUi?.type == Type.text || rowUi?.type == Type.password
                val fullWidthDefault = isTextInput && basis <= 0f && grow <= 0f
                val intrinsic = when {
                    fullWidthDefault || basis > 0f -> containerWidth
                    // flexGrow 输入框用固定最小基础宽参与折行，避免打字变长把同行按钮顶到下一行
                    isTextInput && grow > 0f -> 120.dp.roundToPx().coerceAtMost(containerWidth)
                    else -> measurable.maxIntrinsicWidth(Constraints.Infinity).coerceIn(1, containerWidth)
                }
                FlexItemSpec(
                    index = index,
                    intrinsicWidth = intrinsic,
                    flexBasisPercent = basis,
                    flexGrow = grow,
                    flexShrink = shrink,
                    wrapBefore = wrapBefore,
                    fullWidthDefault = fullWidthDefault
                )
            }

            val placedLines = layoutFlexLines(specs, containerWidth, hGapPx)
            val linePlaceables = placedLines.map { line ->
                line.map { item ->
                    val w = item.width.coerceIn(1, containerWidth)
                    measurables[item.index].measure(
                        Constraints(
                            minWidth = w,
                            maxWidth = w,
                            minHeight = 0,
                            maxHeight = Constraints.Infinity
                        )
                    )
                }
            }
            val lineHeights = linePlaceables.map { row -> row.maxOfOrNull { it.height } ?: 0 }
            val totalHeight = lineHeights.sum() +
                vGapPx * (lineHeights.size - 1).coerceAtLeast(0)

            layout(containerWidth, totalHeight) {
                var y = 0
                linePlaceables.forEachIndexed { lineIdx, placeables ->
                    val rowHeight = lineHeights[lineIdx]
                    var x = 0
                    placeables.forEach { placeable ->
                        val offsetY = (rowHeight - placeable.height) / 2
                        placeable.placeRelative(x = x, y = y + offsetY)
                        x += placeable.width + hGapPx
                    }
                    y += rowHeight + vGapPx
                }
            }
        }
    }

    private fun RowUi.isRenderableLoginField(): Boolean = when (type) {
        Type.text, Type.password, Type.button, Type.toggle, Type.select -> true
        else -> false
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun LoginFieldControl(
        source: BaseSource,
        rowUi: RowUi,
        style: AppDialogStyle
    ) {
        val name = rowUi.name
        val label = displayLabels[name] ?: name
        val justify = rowUi.style().layout_justifySelf
        val textAlign = when (justify) {
            "flex_start" -> TextAlign.Start
            "flex_end" -> TextAlign.End
            "center" -> TextAlign.Center
            else -> if (rowUi.type == Type.text || rowUi.type == Type.password) {
                TextAlign.Start
            } else {
                TextAlign.Center
            }
        }

        when (rowUi.type) {
            Type.text, Type.password -> {
                val isPassword = rowUi.type == Type.password
                val value = fieldValues[name] ?: rowUi.default.orEmpty()
                var passwordVisible by remember(name) { mutableStateOf(false) }
                AppDialogTextField(
                    value = value,
                    onValueChange = { next ->
                        if (next != value) {
                            hasChange = true
                        }
                        fieldValues[name] = next
                        viewModel.loginInfo[name] = next
                        rowUi.action?.let { jsStr ->
                            debounceJobs[name]?.cancel()
                            debounceJobs[name] = lifecycleScope.launch {
                                delay(600)
                                handleButtonClick(source, jsStr, name, false)
                            }
                        }
                    },
                    label = label,
                    singleLine = isPassword,
                    maxLines = if (isPassword) 1 else 4,
                    visualTransformation = if (isPassword && !passwordVisible) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                    trailingIcon = if (isPassword) {
                        {
                            Box(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { passwordVisible = !passwordVisible }
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (passwordVisible) R.drawable.ic_visibility else R.drawable.ic_visibility_off
                                    ),
                                    contentDescription = label,
                                    tint = if (passwordVisible) style.accent else style.secondaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    textStyle = LocalTextStyle.current.copy(
                        color = style.primaryText,
                        fontFamily = style.bodyFontFamily,
                        textAlign = textAlign
                    )
                )
            }

            Type.select -> {
                val chars = rowUi.chars?.filterNotNull() ?: listOf("chars", "is null")
                val current = fieldValues[name] ?: rowUi.default ?: chars.firstOrNull().orEmpty()
                val shape = RoundedCornerShape(style.actionRadius)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .clip(shape)
                        .background(style.fieldSurface)
                        .border(AppStrokeTokens.Standard, style.stroke, shape)
                        .clickable {
                            requireContext().showComposeChoiceListDialog(
                                title = label,
                                labels = chars,
                                selectedIndex = chars.indexOf(current)
                            ) { position ->
                                hasChange = true
                                val nextChar = chars[position]
                                fieldValues[name] = nextChar
                                viewModel.loginInfo[name] = nextChar
                                rowUi.action?.let { actionJs ->
                                    handleButtonClick(source, actionJs, name, false)
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = label,
                        color = style.secondaryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = current,
                        color = style.primaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_drop_down),
                        contentDescription = null,
                        tint = style.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Type.button -> {
                val shape = RoundedCornerShape(style.actionRadius)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .clip(shape)
                        .background(style.fieldSurface)
                        .border(AppStrokeTokens.Standard, style.stroke, shape)
                        .combinedClickable(
                            onClick = {
                                val now = System.currentTimeMillis()
                                if (now - lastClickTime < 200) return@combinedClickable
                                lastClickTime = now
                                handleButtonClick(source, rowUi.action, name, false)
                            },
                            onLongClick = {
                                val now = System.currentTimeMillis()
                                if (now - lastClickTime < 200) return@combinedClickable
                                lastClickTime = now
                                handleButtonClick(source, rowUi.action, name, true)
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = when (justify) {
                        "flex_start" -> Alignment.CenterStart
                        "flex_end" -> Alignment.CenterEnd
                        else -> Alignment.Center
                    }
                ) {
                    Text(
                        text = label,
                        color = style.primaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 19.sp,
                        textAlign = textAlign
                    )
                }
            }

            Type.toggle -> {
                val chars = rowUi.chars?.filterNotNull() ?: listOf("chars is null")
                val current = fieldValues[name] ?: rowUi.default ?: chars.firstOrNull().orEmpty()
                val left = justify != "right"
                val displayText = if (left) current + label else label + current
                val shape = RoundedCornerShape(style.actionRadius)

                fun toggleAndDispatch(isLongClick: Boolean) {
                    val now = System.currentTimeMillis()
                    if (now - lastClickTime < 200) return
                    lastClickTime = now
                    val currentIndex = chars.indexOf(current)
                    val nextIndex = if (chars.isEmpty()) 0 else (currentIndex + 1) % chars.size
                    val nextChar = chars.getOrNull(nextIndex).orEmpty()
                    hasChange = true
                    fieldValues[name] = nextChar
                    viewModel.loginInfo[name] = nextChar
                    handleButtonClick(source, rowUi.action, name, isLongClick)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .clip(shape)
                        .background(style.fieldSurface)
                        .border(AppStrokeTokens.Standard, style.stroke, shape)
                        .combinedClickable(
                            onClick = { toggleAndDispatch(false) },
                            onLongClick = { toggleAndDispatch(true) }
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = when (justify) {
                        "flex_start" -> Alignment.CenterStart
                        "flex_end" -> Alignment.CenterEnd
                        else -> Alignment.Center
                    }
                ) {
                    Text(
                        text = displayText,
                        color = style.primaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 19.sp,
                        textAlign = textAlign
                    )
                }
            }
        }
    }

    private fun openMoreMenu(source: BaseSource) {
        showComposeActionListDialog(
            title = getString(R.string.more),
            labels = listOf(
                getString(R.string.show_login_header),
                getString(R.string.del_login_header),
                getString(R.string.log)
            )
        ) { index ->
            when (index) {
                0 -> {
                    val loginHeader = source.getLoginHeader()
                    showComposeConfirmDialog(
                        title = getString(R.string.login_header),
                        message = loginHeader,
                        positiveText = if (loginHeader != null) {
                            getString(R.string.copy_text)
                        } else {
                            getString(R.string.ok)
                        },
                        showNegative = loginHeader != null,
                        messageInContent = true,
                        onPositive = loginHeader?.let { header ->
                            { appCtx.sendToClip(header) }
                        }
                    )
                }

                1 -> source.removeLoginHeader()
                2 -> showDialogFragment<AppLogDialog>()
            }
        }
    }

    private fun handleButtonClick(
        source: BaseSource,
        action: String?,
        name: String,
        isLongClick: Boolean
    ) {
        val loginData = getLoginData(rowUis)
        val paragraphRuleSource = source as? ParagraphRuleJsExtensions
        val shouldPersist = hasChange || paragraphRuleSource != null
        if (hasChange) {
            hasChange = false
        }
        lifecycleScope.launch(IO) {
            if (shouldPersist) {
                persistLoginData(source, loginData)
            }
            if (paragraphRuleSource != null && action == null) {
                paragraphRuleSource.refreshParagraph()
                return@launch
            }
            if (action.isAbsUrl()) {
                context?.openUrl(action!!)
            } else if (action != null) {
                // JavaScript
                val buttonFunctionJS = action
                val loginJS = loginUrl ?: return@launch
                kotlin.runCatching {
                    runScriptWithContext {
                        source.evalJS("$loginJS\n$buttonFunctionJS") {
                            put("java", sourceLoginJsExtensions)
                            put("result", loginData)
                            put("book", viewModel.book)
                            put("chapter", viewModel.chapter)
                            put("isLongClick", isLongClick)
                        }
                    }
                }.onFailure { e ->
                    ensureActive()
                    AppLog.put("LoginUI Button $name JavaScript error", e)
                }
            }
        }
    }

    private fun persistLoginData(source: BaseSource, loginData: Map<String, String>) {
        if (loginData.isEmpty()) {
            source.removeLoginInfo()
        } else {
            source.putLoginInfo(GSON.toJson(loginData))
        }
    }

    private fun getLoginData(rowUis: List<RowUi>?): MutableMap<String, String> {
        val loginData = hashMapOf<String, String>()
        rowUis?.forEach { rowUi ->
            when (rowUi.type) {
                Type.text, Type.password -> {
                    // 没文本的时候存空字符串，而不是删除 loginInfo
                    loginData[rowUi.name] = fieldValues[rowUi.name] ?: rowUi.default ?: ""
                }
            }
        }
        return viewModel.loginInfo.toMutableMap().apply { putAll(loginData) }
    }

    private fun login(source: BaseSource) {
        lifecycleScope.launch(IO) {
            val loginData = getLoginData(rowUis)
            if (loginData.isEmpty()) {
                source.removeLoginInfo()
                withContext(Main) {
                    dismissAllowingStateLoss()
                }
            } else if (source.putLoginInfo(GSON.toJson(loginData))) {
                try {
                    val buttonFunctionJS =
                        "if (typeof login=='function'){ login.apply(this); } else { throw('Function login not implements!!!') }"
                    val loginJS = loginUrl ?: return@launch
                    runScriptWithContext {
                        source.evalJS("$loginJS\n$buttonFunctionJS") {
                            put("java", sourceLoginJsExtensions)
                            put("result", loginData)
                            put("book", viewModel.book)
                            put("chapter", viewModel.chapter)
                            put("isLongClick", false)
                        }
                    }
                    context?.toastOnUi(R.string.success)
                    withContext(Main) {
                        dismissAllowingStateLoss()
                    }
                } catch (e: Exception) {
                    AppLog.put("登录出错\n${e.localizedMessage}", e)
                    context?.toastOnUi(
                        appCtx.getString(R.string.misc_login_failed_n, e.localizedMessage)
                    )
                    e.printOnDebug()
                }
            }
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        if (!oKToClose && hasChange) {
            viewModel.source?.let { persistLoginData(it, viewModel.loginInfo) }
        }
        debounceJobs.values.forEach { it.cancel() }
        debounceJobs.clear()
        super.onDismiss(dialog)
        // 配置变更重建时 DialogFragment 会 dismiss 旧实例触发本回调，此时不能关闭宿主
        if (activity?.isChangingConfigurations != true) {
            activity?.finish()
        }
    }
}
