package io.legado.app.ui.main.homepage

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.domain.model.HomepageModuleType
import io.legado.app.domain.model.ModuleDef
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.toastOnUi
import io.legado.app.ui.widget.compose.AppStrokeTokens

/**
 * 主页模块新建/编辑弹窗：
 * 默认只展示标题、样式选择（附样式说明）与分类摘要，高级规则（URL / 参数 JSON）按需折叠展开。
 */
class HomepageModuleEditDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private val viewModel: HomepageViewModel
        get() = when (val parent = parentFragment) {
            is HomepageModuleManageSheet -> parent.viewModel
            is HomepageFragment -> parent.viewModel
            else -> error("Unsupported parentFragment for HomepageModuleEditDialog")
        }

    private val typeEntries: List<HomepageModuleType>
        get() = HomepageModuleType.entries.filter { it != HomepageModuleType.Unknown }

    private var isCreate by mutableStateOf(false)
    private var selectedType by mutableStateOf(HomepageModuleType.Grid.key)
    private var titleText by mutableStateOf("")
    private var urlText by mutableStateOf("")
    private var argsText by mutableStateOf("")
    private var categorySummary by mutableStateOf<String?>(null)
    private var advancedExpanded by mutableStateOf(false)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    val entry = typeEntries.find { it.key == selectedType }
                    val typeValueText = entry?.let { stringResource(it.titleRes) } ?: selectedType
                    val typeDescText = entry?.let {
                        stringResource(HomepageModuleBuilder.styleDescriptionRes(it))
                    }
                    AppDialogFrame(
                        title = stringResource(
                            if (isCreate) R.string.homepage_add_custom_module else R.string.homepage_edit_module
                        ),
                        content = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppDialogTextField(
                                    value = titleText,
                                    onValueChange = { titleText = it },
                                    label = stringResource(R.string.homepage_module_title),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Surface(
                                    onClick = ::openTypePicker,
                                    shape = RoundedCornerShape(style.actionRadius),
                                    color = style.fieldSurface,
                                    border = BorderStroke(AppStrokeTokens.Standard, style.stroke)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.homepage_module_type),
                                                color = style.secondaryText,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Text(
                                                text = typeValueText,
                                                color = style.primaryText,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                            if (!typeDescText.isNullOrBlank()) {
                                                Text(
                                                    text = typeDescText,
                                                    color = style.secondaryText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(top = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "▾",
                                            color = style.secondaryText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                }
                                categorySummary?.let { summary ->
                                    Text(
                                        text = summary,
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                LegadoMiuixActionButton(
                                    text = "${stringResource(R.string.homepage_advanced_options)} ${if (advancedExpanded) "▴" else "▾"}",
                                    palette = palette,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { advancedExpanded = !advancedExpanded }
                                )
                                if (advancedExpanded) {
                                    AppDialogTextField(
                                        value = urlText,
                                        onValueChange = { urlText = it },
                                        label = stringResource(R.string.homepage_module_url),
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    AppDialogTextField(
                                        value = argsText,
                                        onValueChange = { argsText = it },
                                        label = stringResource(R.string.homepage_module_args),
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        },
                        actions = {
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
                                onClick = ::submit
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val args = arguments ?: Bundle()
        isCreate = args.getBoolean("isCreate")
        selectedType = args.getString("type")?.takeIf { it.isNotBlank() }
            ?: HomepageModuleType.Grid.key
        titleText = args.getString("title") ?: ""
        val rawUrl = args.getString("url") ?: ""
        val rawArgs = args.getString("args") ?: ""
        urlText = rawUrl
        argsText = rawArgs
        val kindTitles = HomepageModuleBuilder.parseKindTitles(rawArgs)
        categorySummary = if (!kindTitles.isNullOrEmpty()) {
            getString(
                R.string.homepage_selected_categories_label,
                kindTitles.joinToString("、")
            )
        } else {
            null
        }
        advancedExpanded = isCreate && rawUrl.isBlank() && rawArgs.isBlank()
    }

    private fun openTypePicker() {
        val entries = typeEntries
        showComposeChoiceListDialog(
            title = getString(R.string.homepage_module_type),
            labels = entries.map { entry ->
                "${getString(entry.titleRes)} · ${
                    getString(HomepageModuleBuilder.styleDescriptionRes(entry))
                }"
            },
            selectedIndex = entries.indexOfFirst { it.key == selectedType }
        ) { index ->
            selectedType = entries[index].key
        }
    }

    private fun submit() {
        val args = arguments ?: Bundle()
        val title = titleText.trim()
        val url = urlText.trim()
        val moduleArgs = argsText.trim().ifBlank { null }
        val layoutConfig = args.getString("layoutConfig")?.takeIf { it.isNotBlank() }
        val sourceUrl = args.getString("sourceUrl") ?: return
        val setId = args.getString("setId")
        val sourceName = args.getString("sourceName") ?: ""
        val sourceType = args.getString("sourceType") ?: "book"

        if (title.isBlank()) {
            requireContext().toastOnUi(getString(R.string.homepage_module_title))
            return
        }

        val def = ModuleDef(
            key = args.getString("moduleKey") ?: "",
            type = selectedType,
            title = title,
            args = moduleArgs,
            layoutConfig = layoutConfig,
            url = url.ifBlank { null },
            sourceUrl = sourceUrl,
        )
        if (isCreate) {
            if (sourceType == "rss") {
                viewModel.addRssCustomModule(sourceUrl, setId, def, sourceName)
            } else {
                viewModel.addCustomModule(sourceUrl, setId, def)
            }
        } else {
            viewModel.updateModule(args.getString("id") ?: "", def)
        }
        requireContext().toastOnUi(getString(R.string.homepage_module_added))
        dismissAllowingStateLoss()
    }
}
