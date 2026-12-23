package io.legado.app.ui.rss.read

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import io.legado.app.data.entities.RssArticle
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppStrokeTokens
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.GSON

data class RssTypographyConfig(
    val fontScalePercent: Int = 100,
    val lineHeightTenths: Int = 16,
    val paddingHorizontalPx: Int = 16
)

object RssReaderTypography {
    const val STYLE_ELEMENT_ID = "legado-rss-typo"
    const val MIN_FONT_PERCENT = 75
    const val MAX_FONT_PERCENT = 160
    const val MIN_LINE_HEIGHT_TENTHS = 12
    const val MAX_LINE_HEIGHT_TENTHS = 24
    const val MIN_PADDING_PX = 0
    const val MAX_PADDING_PX = 40

    fun clamp(cfg: RssTypographyConfig): RssTypographyConfig = RssTypographyConfig(
        fontScalePercent = cfg.fontScalePercent.coerceIn(MIN_FONT_PERCENT, MAX_FONT_PERCENT),
        lineHeightTenths = cfg.lineHeightTenths.coerceIn(MIN_LINE_HEIGHT_TENTHS, MAX_LINE_HEIGHT_TENTHS),
        paddingHorizontalPx = cfg.paddingHorizontalPx.coerceIn(MIN_PADDING_PX, MAX_PADDING_PX)
    )

    fun currentConfig(): RssTypographyConfig = clamp(
        RssTypographyConfig(
            fontScalePercent = AppConfig.rssFontSize,
            lineHeightTenths = AppConfig.rssLineHeight,
            paddingHorizontalPx = AppConfig.rssPaddingHorizontal
        )
    )

    fun saveConfig(cfg: RssTypographyConfig): RssTypographyConfig {
        val clamped = clamp(cfg)
        AppConfig.rssFontSize = clamped.fontScalePercent
        AppConfig.rssLineHeight = clamped.lineHeightTenths
        AppConfig.rssPaddingHorizontal = clamped.paddingHorizontalPx
        return clamped
    }

    fun buildCss(cfg: RssTypographyConfig): String {
        val c = clamp(cfg)
        val lineHeight = "${c.lineHeightTenths / 10}.${c.lineHeightTenths % 10}"
        return "html,body{font-size:${c.fontScalePercent}% !important;}" +
            "body{line-height:$lineHeight !important;" +
            "padding-left:${c.paddingHorizontalPx}px !important;" +
            "padding-right:${c.paddingHorizontalPx}px !important;" +
            "box-sizing:border-box !important;}"
    }

    fun buildStyleTag(cfg: RssTypographyConfig): String {
        return "<style id=\"$STYLE_ELEMENT_ID\">${buildCss(cfg)}</style>"
    }

    fun buildLiveUpdateJs(cfg: RssTypographyConfig): String {
        val cssLiteral = GSON.toJson(buildCss(cfg))
        return "(function(){" +
            "var id='$STYLE_ELEMENT_ID';" +
            "var el=document.getElementById(id);" +
            "if(!el){el=document.createElement('style');el.id=id;(document.head||document.documentElement).appendChild(el);}" +
            "el.textContent=$cssLiteral;" +
            "})();"
    }
}

class RssTypographyDialog() : ComposeDialogFragment() {

    interface Callback {
        fun onRssTypographyChanged(config: RssTypographyConfig)
    }

    constructor(isCustomStyleSource: Boolean) : this() {
        arguments = Bundle().apply {
            putBoolean(ARG_CUSTOM_STYLE, isCustomStyleSource)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val isCustomStyle = arguments?.getBoolean(ARG_CUSTOM_STYLE, false) == true
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    var config by remember { mutableStateOf(RssReaderTypography.currentConfig()) }
                    val updateConfig: (RssTypographyConfig) -> Unit = { next ->
                        val saved = RssReaderTypography.saveConfig(next)
                        config = saved
                        (activity as? Callback)?.onRssTypographyChanged(saved)
                    }
                    AppDialogFrame(
                        title = stringResource(R.string.rss_typography),
                        content = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (isCustomStyle) {
                                    Text(
                                        text = stringResource(R.string.rss_typo_custom_style_hint),
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                TypographyStepperRow(
                                    label = stringResource(R.string.rss_typo_font_size),
                                    valueText = "${config.fontScalePercent}%",
                                    enabled = !isCustomStyle,
                                    onDecrease = { updateConfig(config.copy(fontScalePercent = config.fontScalePercent - 5)) },
                                    onIncrease = { updateConfig(config.copy(fontScalePercent = config.fontScalePercent + 5)) }
                                )
                                TypographyStepperRow(
                                    label = stringResource(R.string.rss_typo_line_height),
                                    valueText = "${config.lineHeightTenths / 10}.${config.lineHeightTenths % 10}",
                                    enabled = !isCustomStyle,
                                    onDecrease = { updateConfig(config.copy(lineHeightTenths = config.lineHeightTenths - 1)) },
                                    onIncrease = { updateConfig(config.copy(lineHeightTenths = config.lineHeightTenths + 1)) }
                                )
                                TypographyStepperRow(
                                    label = stringResource(R.string.rss_typo_padding_horizontal),
                                    valueText = "${config.paddingHorizontalPx}px",
                                    enabled = !isCustomStyle,
                                    onDecrease = { updateConfig(config.copy(paddingHorizontalPx = config.paddingHorizontalPx - 4)) },
                                    onIncrease = { updateConfig(config.copy(paddingHorizontalPx = config.paddingHorizontalPx + 4)) }
                                )
                            }
                        },
                        actions = {
                            if (!isCustomStyle) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.reset),
                                    palette = palette,
                                    cornerRadius = style.actionRadius,
                                    onClick = { updateConfig(RssTypographyConfig()) }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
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

    companion object {
        private const val ARG_CUSTOM_STYLE = "custom_style"
    }
}

@Composable
private fun TypographyStepperRow(
    label: String,
    valueText: String,
    enabled: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (enabled) style.primaryText else style.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        LegadoMiuixActionButton(
            text = "-",
            palette = palette,
            enabled = enabled,
            cornerRadius = style.actionRadius,
            minWidth = 40.dp,
            minHeight = 36.dp,
            onClick = onDecrease
        )
        Text(
            text = valueText,
            color = if (enabled) style.primaryText else style.secondaryText,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        LegadoMiuixActionButton(
            text = "+",
            palette = palette,
            enabled = enabled,
            cornerRadius = style.actionRadius,
            minWidth = 40.dp,
            minHeight = 36.dp,
            onClick = onIncrease
        )
    }
}

@Composable
internal fun RssAdjacentNavBar(
    prev: RssArticle?,
    next: RssArticle?,
    switching: Boolean,
    onPrevClick: (RssArticle) -> Unit,
    onNextClick: (RssArticle) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(style.surface)
    ) {
        HorizontalDivider(
            thickness = AppStrokeTokens.current(AppStrokeTokens.Standard),
            color = style.stroke
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegadoMiuixActionButton(
                text = stringResource(R.string.rss_prev_article),
                palette = palette,
                enabled = prev != null && !switching,
                cornerRadius = style.actionRadius,
                onClick = { prev?.let(onPrevClick) }
            )
            Text(
                text = (next ?: prev)?.title.orEmpty(),
                color = style.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            LegadoMiuixActionButton(
                text = stringResource(R.string.rss_next_article),
                palette = palette,
                enabled = next != null && !switching,
                primary = next != null,
                cornerRadius = style.actionRadius,
                onClick = { next?.let(onNextClick) }
            )
        }
    }
}
