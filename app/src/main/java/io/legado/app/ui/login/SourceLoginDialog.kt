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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

class SourceLoginDialog : ComposeDialogFragment(),
    SourceLoginJsExtensions.Callback {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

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

    private sealed interface RowGroup {
        data class Flow(val items: List<RowUi>) : RowGroup
        data class SizedRow(val items: List<RowUi>) : RowGroup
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
                    val groups = buildRowGroups(rows)

                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .imePadding(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (source != null) {
                                        stringResource(R.string.login_source, source.getTag())
                                    } else {
                                        stringResource(R.string.login)
                                    },
                                    color = style.primaryText,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = style.titleFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (source != null) {
                                    TextButton(
                                        onClick = {
                                            oKToClose = true
                                            login(source)
                                        }
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ok),
                                            color = style.accent
                                        )
                                    }
                                    TextButton(onClick = { openMoreMenu(source) }) {
                                        Text(
                                            text = stringResource(R.string.more),
                                            color = style.secondaryText
                                        )
                                    }
                                }
                            }

                            if (source != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 520.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    groups.forEach { group ->
                                        when (group) {
                                            is RowGroup.Flow -> {
                                                @OptIn(ExperimentalLayoutApi::class)
                                                FlowRow(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    group.items.forEach { rowUi ->
                                                        LoginFieldControl(
                                                            source = source,
                                                            rowUi = rowUi,
                                                            style = style,
                                                            modifier = Modifier
                                                        )
                                                    }
                                                }
                                            }

                                            is RowGroup.SizedRow -> {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    var explicitSum = 0f
                                                    var hasGrow = false
                                                    group.items.forEach { rowUi ->
                                                        val childStyle = rowUi.style()
                                                        val weight = when {
                                                            childStyle.layout_flexBasisPercent > 0f -> {
                                                                explicitSum += childStyle.layout_flexBasisPercent
                                                                childStyle.layout_flexBasisPercent
                                                            }

                                                            childStyle.layout_flexGrow > 0f -> {
                                                                hasGrow = true
                                                                childStyle.layout_flexGrow
                                                            }

                                                            else -> 1f
                                                        }
                                                        LoginFieldControl(
                                                            source = source,
                                                            rowUi = rowUi,
                                                            style = style,
                                                            modifier = Modifier.weight(weight.coerceAtLeast(0.05f))
                                                        )
                                                    }
                                                    if (!hasGrow && explicitSum in 0.01f..0.99f) {
                                                        Spacer(
                                                            modifier = Modifier.weight(
                                                                (1f - explicitSum).coerceAtLeast(0.01f)
                                                            )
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

    private fun buildRowGroups(items: List<RowUi>): List<RowGroup> {
        if (items.isEmpty()) return emptyList()
        val result = arrayListOf<RowGroup>()
        val flowBuf = arrayListOf<RowUi>()
        val sizedBuf = arrayListOf<RowUi>()
        var sizedBasisSum = 0f

        fun flushFlow() {
            if (flowBuf.isNotEmpty()) {
                result.add(RowGroup.Flow(flowBuf.toList()))
                flowBuf.clear()
            }
        }

        fun flushSized() {
            if (sizedBuf.isNotEmpty()) {
                result.add(RowGroup.SizedRow(sizedBuf.toList()))
                sizedBuf.clear()
                sizedBasisSum = 0f
            }
        }

        items.forEach { rowUi ->
            val cs = rowUi.style()
            val isExplicitSized = cs.layout_flexBasisPercent > 0f || cs.layout_flexGrow > 0f
            val isFullTextInput =
                (rowUi.type == Type.text || rowUi.type == Type.password) && !isExplicitSized
            when {
                isFullTextInput -> {
                    flushFlow()
                    flushSized()
                    result.add(RowGroup.SizedRow(listOf(rowUi)))
                }

                isExplicitSized -> {
                    flushFlow()
                    val basis = cs.layout_flexBasisPercent
                    val exceeds = basis > 0f && sizedBasisSum > 0f && sizedBasisSum + basis > 1.01f
                    if (cs.layout_wrapBefore || exceeds) {
                        flushSized()
                    }
                    sizedBuf.add(rowUi)
                    if (basis > 0f) {
                        sizedBasisSum += basis
                    } else if (cs.layout_flexGrow > 0f && basis <= 0f) {
                        sizedBasisSum = 1f
                    }
                }

                else -> {
                    flushSized()
                    if (cs.layout_wrapBefore) {
                        flushFlow()
                    }
                    flowBuf.add(rowUi)
                }
            }
        }
        flushFlow()
        flushSized()
        return result
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun LoginFieldControl(
        source: BaseSource,
        rowUi: RowUi,
        style: AppDialogStyle,
        modifier: Modifier
    ) {
        val name = rowUi.name
        val label = displayLabels[name] ?: name
        val justify = rowUi.style().layout_justifySelf
        val textAlign = when (justify) {
            "center" -> TextAlign.Center
            "flex_end" -> TextAlign.End
            else -> TextAlign.Start
        }

        when (rowUi.type) {
            Type.text, Type.password -> {
                val isPassword = rowUi.type == Type.password
                val value = fieldValues[name] ?: rowUi.default.orEmpty()
                AppDialogTextField(
                    value = value,
                    onValueChange = { next ->
                        fieldValues[name] = next
                        rowUi.action?.let { jsStr ->
                            debounceJobs[name]?.cancel()
                            debounceJobs[name] = lifecycleScope.launch {
                                delay(600)
                                handleButtonClick(source, jsStr, name, false)
                            }
                        }
                    },
                    modifier = modifier,
                    label = label,
                    singleLine = true,
                    visualTransformation = if (isPassword) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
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
                    modifier = modifier
                        .heightIn(min = 44.dp)
                        .clip(shape)
                        .background(style.fieldSurface)
                        .border(1.dp, style.stroke, shape)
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
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = label,
                        color = style.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = current,
                        color = style.primaryText,
                        fontSize = 14.sp,
                        textAlign = textAlign,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Type.button -> {
                val shape = RoundedCornerShape(style.actionRadius)
                Box(
                    modifier = modifier
                        .heightIn(min = 44.dp)
                        .clip(shape)
                        .background(style.fieldSurface)
                        .border(1.dp, style.stroke, shape)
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
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = when (justify) {
                        "flex_start" -> Alignment.CenterStart
                        "flex_end" -> Alignment.CenterEnd
                        else -> Alignment.Center
                    }
                ) {
                    Text(
                        text = label,
                        color = style.primaryText,
                        fontSize = 14.sp,
                        textAlign = textAlign,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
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
                    modifier = modifier
                        .heightIn(min = 44.dp)
                        .clip(shape)
                        .background(style.fieldSurface)
                        .border(1.dp, style.stroke, shape)
                        .combinedClickable(
                            onClick = { toggleAndDispatch(false) },
                            onLongClick = { toggleAndDispatch(true) }
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = when (justify) {
                        "flex_start" -> Alignment.CenterStart
                        "flex_end" -> Alignment.CenterEnd
                        else -> Alignment.Center
                    }
                ) {
                    Text(
                        text = displayText,
                        color = style.primaryText,
                        fontSize = 14.sp,
                        textAlign = textAlign,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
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
        lifecycleScope.launch(IO) {
            val paragraphRuleSource = source as? ParagraphRuleJsExtensions
            if (paragraphRuleSource != null) {
                saveParagraphRuleLoginData(source, loginData)
                if (action == null) {
                    paragraphRuleSource.refreshParagraph()
                    return@launch
                }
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

    private fun saveParagraphRuleLoginData(source: BaseSource, loginData: Map<String, String>) {
        if (source !is ParagraphRuleJsExtensions) return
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
            val loginInfo = viewModel.loginInfo
            if (loginInfo.isEmpty()) {
                viewModel.source?.removeLoginInfo()
            } else {
                viewModel.source?.putLoginInfo(GSON.toJson(loginInfo))
            }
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
