package io.legado.app.ui.book.toc.rule

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.TxtTocRule
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.model.localBook.TextFile
import io.legado.app.ui.association.ImportTxtTocRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.ComposeSuggestionTextInputDialog
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.ACache
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.launch
import io.legado.app.utils.setLayout
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.splitNotBlank
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import io.legado.app.ui.widget.compose.AppStrokeTokens

/**
 * txt目录规则
 */
class TxtTocRuleDialog() : ComposeDialogFragment(),
    TxtTocRuleEditComposeDialog.Callback {

    constructor(tocRegex: String?) : this() {
        arguments = Bundle().apply {
            putString("tocRegex", tocRegex)
        }
    }

    private val importTocRuleKey = "tocRuleUrl"
    private val viewModel: TxtTocRuleViewModel by viewModels()
    private var rules by mutableStateOf<List<TxtTocRule>>(emptyList())
    private var selectedName by mutableStateOf<String?>(null)
    private var durRegex: String? = null

    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it ?: return@registerForActivityResult
        showDialogFragment(ImportTxtTocRuleDialog(it))
    }
    private val importDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showDialogFragment(ImportTxtTocRuleDialog(uri.toString()))
        }
    }

    override fun onStart() {
        super.onStart()
        setLayout(0.9f, 0.8f)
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
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.DIALOG,
                        corners = SurfaceCorners.ALL
                    )
                    val style = surfaceState.style
                    val palette = style.toMiuixPalette()
                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.txt_toc_rule),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.add),
                                    palette = palette,
                                    prominentOutline = true,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { showDialogFragment(TxtTocRuleEditComposeDialog.create()) }
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.more),
                                    palette = palette,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = ::openMoreActions
                                )
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                itemsIndexed(rules, key = { _, rule -> rule.id }) { index, item ->
                                    val selected = item.name == selectedName
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedName = item.name }
                                            .padding(vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .border(
                                                        width = AppStrokeTokens.Emphasis,
                                                        color = if (selected) style.accent else style.secondaryText,
                                                        shape = CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(style.accent)
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(horizontal = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = item.name,
                                                    color = style.primaryText,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (!item.example.isNullOrBlank()) {
                                                    Text(
                                                        text = item.example.orEmpty(),
                                                        color = style.secondaryText,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            LegadoMiuixSwitch(
                                                checked = item.enable,
                                                onCheckedChange = { checked ->
                                                    item.enable = checked
                                                    viewModel.update(item)
                                                },
                                                palette = palette
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            LegadoMiuixActionButton(
                                                text = "↑",
                                                palette = palette,
                                                enabled = index > 0,
                                                minWidth = 0.dp,
                                                cornerRadius = style.actionRadius,
                                                onClick = { moveRule(index, index - 1) }
                                            )
                                            LegadoMiuixActionButton(
                                                text = "↓",
                                                palette = palette,
                                                enabled = index < rules.lastIndex,
                                                minWidth = 0.dp,
                                                cornerRadius = style.actionRadius,
                                                onClick = { moveRule(index, index + 1) }
                                            )
                                            LegadoMiuixActionButton(
                                                text = stringResource(R.string.edit),
                                                palette = palette,
                                                prominentOutline = true,
                                                minWidth = 0.dp,
                                                cornerRadius = style.actionRadius,
                                                onClick = {
                                                    showDialogFragment(TxtTocRuleEditComposeDialog.create(item.id))
                                                }
                                            )
                                            LegadoMiuixActionButton(
                                                text = stringResource(R.string.delete),
                                                palette = palette,
                                                danger = true,
                                                minWidth = 0.dp,
                                                cornerRadius = style.actionRadius,
                                                onClick = { confirmDelete(item) }
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = style.stroke.copy(alpha = 0.55f))
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.cancel),
                                    palette = palette,
                                    cornerRadius = style.actionRadius,
                                    onClick = { dismissAllowingStateLoss() }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.ok),
                                    palette = palette,
                                    primary = true,
                                    cornerRadius = style.actionRadius,
                                    onClick = ::confirmSelection
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        durRegex = arguments?.getString("tocRegex")
        viewLifecycleOwner.lifecycleScope.launch {
            appDb.txtTocRuleDao.observeAll().catch {
                AppLog.put("TXT目录规则对话框获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect { tocRules ->
                initSelectedName(tocRules)
                rules = tocRules
            }
        }
    }

    private fun initSelectedName(tocRules: List<TxtTocRule>) {
        if (selectedName == null && durRegex != null) {
            tocRules.forEach {
                if (durRegex == it.rule + TextFile.spaceChars + it.replacement) {
                    selectedName = it.name
                    return@forEach
                }
            }
            if (selectedName == null) {
                selectedName = ""
            }
        }
    }

    private fun confirmSelection() {
        rules.forEach { tocRule ->
            if (selectedName == tocRule.name) {
                val callBack = activity as? CallBack
                callBack?.onTocRegexDialogResult(tocRule.rule + TextFile.spaceChars + tocRule.replacement)
                dismissAllowingStateLoss()
                return
            }
        }
    }

    private fun openMoreActions() {
        val labels = listOf(
            getString(R.string.import_local),
            getString(R.string.import_on_line),
            getString(R.string.import_by_qr_code),
            getString(R.string.import_default_rule),
            getString(R.string.help)
        )
        showComposeChoiceListDialog(
            title = getString(R.string.more),
            labels = labels
        ) { index ->
            when (index) {
                0 -> importDoc.launch {
                    mode = HandleFileContract.FILE
                    allowExtensions = arrayOf("txt", "json")
                }
                1 -> showImportDialog()
                2 -> qrCodeResult.launch()
                3 -> viewModel.importDefault()
                4 -> showHelp("txtTocRuleHelp")
            }
        }
    }

    private fun moveRule(from: Int, to: Int) {
        if (from !in rules.indices || to !in rules.indices || from == to) return
        val mutable = rules.toMutableList()
        val moved = mutable.removeAt(from)
        mutable.add(to, moved)
        mutable.forEachIndexed { index, item ->
            item.serialNumber = index + 1
        }
        rules = mutable
        viewModel.update(*mutable.toTypedArray())
    }

    private fun confirmDelete(item: TxtTocRule) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = "${getString(R.string.sure_del)}\n${item.name}",
            dangerPositive = true,
            onPositive = {
                viewModel.del(item)
            }
        )
    }

    override fun saveTxtTocRule(txtTocRule: TxtTocRule) {
        viewModel.save(txtTocRule)
    }

    private fun showImportDialog() {
        val aCache = ACache.get(cacheDir = false)
        val defaultUrl = "https://gitee.com/fisher52/YueDuJson/raw/master/myTxtChapterRule.json"
        val cacheUrls = aCache
            .getAsString(importTocRuleKey)
            ?.splitNotBlank(",")
            ?.toMutableList()
            ?: mutableListOf()
        if (!cacheUrls.contains(defaultUrl)) {
            cacheUrls.add(0, defaultUrl)
        }
        showDialogFragment(
            ComposeSuggestionTextInputDialog.create(
                title = getString(R.string.import_on_line),
                hint = "url",
                suggestions = cacheUrls.toList(),
                deletable = true,
                positiveText = getString(R.string.ok),
                negativeText = getString(R.string.cancel),
                validateInput = { it.trim().isNotEmpty() },
                onPositive = { rawUrl ->
                    val url = rawUrl.trim()
                    if (url.isAbsUrl() && !cacheUrls.contains(url)) {
                        cacheUrls.add(0, url)
                        aCache.put(importTocRuleKey, cacheUrls.joinToString(","))
                    }
                    showDialogFragment(ImportTxtTocRuleDialog(url))
                },
                onSuggestionDeleted = { deletedUrl ->
                    cacheUrls.remove(deletedUrl)
                    aCache.put(importTocRuleKey, cacheUrls.joinToString(","))
                }
            )
        )
    }

    interface CallBack {
        fun onTocRegexDialogResult(tocRegex: String) {}
    }
}
