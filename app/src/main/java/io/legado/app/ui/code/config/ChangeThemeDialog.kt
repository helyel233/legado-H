package io.legado.app.ui.code.config

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import io.legado.app.ui.widget.compose.AppStrokeTokens

class ChangeThemeDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var callBack: CallBack? = null
    private var editThemeAuto by mutableStateOf(AppConfig.editThemeAuto)
    private var selectedThemeIndex by mutableIntStateOf(-1)

    private val isDark: Boolean
        get() = editThemeAuto && ThemeConfig.isDarkTheme()

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is CallBack) {
            callBack = context
        }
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
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    AppDialogFrame(
                        title = stringResource(R.string.change_theme),
                        content = {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.system_auto),
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    LegadoMiuixSwitch(
                                        checked = editThemeAuto,
                                        onCheckedChange = ::toggleAutoTheme,
                                        palette = palette
                                    )
                                }
                                THEME_ROWS.forEach { (left, right) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ThemeOptionChip(
                                            label = stringResource(left.labelRes),
                                            selected = selectedThemeIndex == left.index,
                                            style = style,
                                            modifier = Modifier.weight(1f),
                                            onClick = { selectTheme(left.index) }
                                        )
                                        ThemeOptionChip(
                                            label = stringResource(right.labelRes),
                                            selected = selectedThemeIndex == right.index,
                                            style = style,
                                            modifier = Modifier.weight(1f),
                                            onClick = { selectTheme(right.index) }
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.close),
                                palette = palette,
                                primary = true,
                                cornerRadius = style.actionRadius,
                                onClick = { dismissAllowingStateLoss() }
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        refreshSelection()
    }

    private fun refreshSelection() {
        val index = if (isDark) AppConfig.editThemeDark else AppConfig.editTheme
        selectedThemeIndex = index
        callBack?.upTheme(index)
    }

    private fun toggleAutoTheme(checked: Boolean) {
        putPrefBoolean(PreferKey.editThemeAuto, checked)
        editThemeAuto = checked
        refreshSelection()
    }

    private fun selectTheme(index: Int) {
        if (isDark) {
            putPrefInt(PreferKey.editThemeDark, index)
        } else {
            putPrefInt(PreferKey.editTheme, index)
        }
        selectedThemeIndex = index
        callBack?.upTheme(index)
    }

    private data class ThemeEntry(val index: Int, val labelRes: Int)

    companion object {
        private val THEME_ROWS = listOf(
            ThemeEntry(0, R.string.edit_theme_monokai_dimmed) to ThemeEntry(1, R.string.edit_theme_monokai),
            ThemeEntry(2, R.string.edit_theme_modern_dark) to ThemeEntry(3, R.string.edit_theme_modern_light),
            ThemeEntry(4, R.string.edit_theme_solarized_dark) to ThemeEntry(5, R.string.edit_theme_solarized_light),
            ThemeEntry(6, R.string.edit_theme_abyss) to ThemeEntry(7, R.string.edit_theme_quiet_light)
        )
    }

    interface CallBack {
        fun upTheme(index: Int)
    }
}

@Composable
private fun ThemeOptionChip(
    label: String,
    selected: Boolean,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(style.actionRadius),
        color = if (selected) style.accent.copy(alpha = 0.14f) else style.fieldSurface,
        border = BorderStroke(AppStrokeTokens.Standard, if (selected) style.accent else style.stroke)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) style.accent else style.primaryText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
