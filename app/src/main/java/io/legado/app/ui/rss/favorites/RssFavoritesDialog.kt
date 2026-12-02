package io.legado.app.ui.rss.favorites

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssStar
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

class RssFavoritesDialog() : ComposeDialogFragment() {

    constructor(rssArticle: RssArticle) : this() {
        arguments = Bundle().apply {
            putString("title", rssArticle.title)
            putString("group", rssArticle.group)
        }
    }

    constructor(rssStar: RssStar) : this() {
        arguments = Bundle().apply {
            putString("title", rssStar.title)
            putString("group", rssStar.group)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var initialTitle: String? = null
    private var initialGroup: String? = null
    private var titleText by mutableStateOf("")
    private var groupText by mutableStateOf("")

    val callback get() = (parentFragment as? Callback) ?: (activity as? Callback)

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
                        title = stringResource(R.string.favorite),
                        content = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppDialogTextField(
                                    value = titleText,
                                    onValueChange = { titleText = it },
                                    label = stringResource(R.string.title),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                AppDialogTextField(
                                    value = groupText,
                                    onValueChange = { groupText = it },
                                    label = stringResource(R.string.group_name),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        actions = {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.delete),
                                palette = palette,
                                danger = true,
                                cornerRadius = style.actionRadius,
                                onClick = {
                                    callback?.deleteFavorite()
                                    dismissAllowingStateLoss()
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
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
                                onClick = {
                                    val finalTitle = titleText.takeIf { it.isNotBlank() } ?: initialTitle
                                    val finalGroup = groupText.takeIf { it.isNotBlank() } ?: initialGroup
                                    callback?.updateFavorite(finalTitle, finalGroup)
                                    dismissAllowingStateLoss()
                                }
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val args = arguments ?: run {
            dismissAllowingStateLoss()
            return
        }
        initialTitle = args.getString("title")
        initialGroup = args.getString("group")
        titleText = initialTitle.orEmpty()
        groupText = initialGroup.orEmpty()
    }

    interface Callback {

        fun updateFavorite(title: String?, group: String?)

        fun deleteFavorite()

    }
}
