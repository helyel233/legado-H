package io.legado.app.ui.book.read

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.legado.app.R
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.setLayout
import io.legado.app.utils.toastOnUi

class SelectionSearchEngineManageDialog() : ComposeDialogFragment() {

    constructor(onChanged: (() -> Unit)?) : this() {
        this.onChanged = onChanged
    }

    private var onChanged: (() -> Unit)? = null
    private var engines by mutableStateOf<List<ContentSelectConfig.SearchEngine>>(emptyList())
    private var editingDialogVisible by mutableStateOf(false)
    private var editingTarget by mutableStateOf<ContentSelectConfig.SearchEngine?>(null)

    override fun onStart() {
        super.onStart()
        setLayout(0.92f, 0.72f)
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
                                    text = stringResource(R.string.selection_search_engine_manage),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { dismissAllowingStateLoss() }) {
                                    Text(stringResource(R.string.close), color = style.secondaryText)
                                }
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(engines, key = { _, engine -> engine.id }) { index, engine ->
                                    Surface(
                                        shape = RoundedCornerShape(style.panelRadius),
                                        color = style.fieldSurface,
                                        border = BorderStroke(1.dp, style.stroke)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = engine.name,
                                                color = style.primaryText,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = engine.url,
                                                color = style.secondaryText,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                            if (!engine.hideCss.isNullOrBlank()) {
                                                Text(
                                                    text = stringResource(R.string.selection_search_engine_hide_css_enabled),
                                                    color = style.accent,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                TextButton(
                                                    onClick = { moveEngine(index, index - 1) },
                                                    enabled = index > 0
                                                ) {
                                                    Text(
                                                        text = "↑",
                                                        color = if (index > 0) style.secondaryText else style.secondaryText.copy(alpha = 0.35f)
                                                    )
                                                }
                                                TextButton(
                                                    onClick = { moveEngine(index, index + 1) },
                                                    enabled = index < engines.lastIndex
                                                ) {
                                                    Text(
                                                        text = "↓",
                                                        color = if (index < engines.lastIndex) style.secondaryText else style.secondaryText.copy(alpha = 0.35f)
                                                    )
                                                }
                                                TextButton(onClick = { openEditor(engine) }) {
                                                    Text(stringResource(R.string.edit), color = style.accent)
                                                }
                                                TextButton(onClick = { confirmDelete(engine) }) {
                                                    Text(stringResource(R.string.delete), color = style.danger)
                                                }
                                            }
                                        }
                                    }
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
                                    text = stringResource(R.string.restore_default),
                                    palette = palette,
                                    cornerRadius = style.actionRadius,
                                    onClick = ::restoreDefault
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
                                    text = stringResource(R.string.add),
                                    palette = palette,
                                    primary = true,
                                    cornerRadius = style.actionRadius,
                                    onClick = { openEditor(null) }
                                )
                            }
                        }
                    }
                    if (editingDialogVisible) {
                        SearchEngineEditorDialog(
                            initial = editingTarget,
                            onDismiss = { editingDialogVisible = false },
                            onSave = { saved ->
                                if (saveEditedEngine(saved)) {
                                    editingDialogVisible = false
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        engines = ContentSelectConfig.searchEngines(requireContext())
    }

    private fun openEditor(engine: ContentSelectConfig.SearchEngine?) {
        editingTarget = engine
        editingDialogVisible = true
    }

    private fun restoreDefault() {
        ContentSelectConfig.resetSearchEngines(requireContext())
        engines = ContentSelectConfig.searchEngines(requireContext())
        onChanged?.invoke()
    }

    private fun moveEngine(from: Int, to: Int) {
        if (from !in engines.indices || to !in engines.indices || from == to) return
        val mutable = engines.toMutableList()
        val moved = mutable.removeAt(from)
        mutable.add(to, moved)
        saveAndRefresh(mutable)
    }

    private fun saveEditedEngine(edited: ContentSelectConfig.SearchEngine): Boolean {
        val name = edited.name.trim()
        val url = edited.url.trim()
        if (name.isBlank() || url.isBlank()) {
            toastOnUi(R.string.cannot_empty)
            return false
        }
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            toastOnUi(R.string.selection_search_engine_url_error)
            return false
        }
        val normalized = edited.copy(
            name = name,
            url = url,
            hideCss = edited.hideCss?.trim().orEmpty()
        )
        val mutable = engines.toMutableList()
        val index = mutable.indexOfFirst { it.id == normalized.id }
        if (index >= 0) {
            mutable[index] = normalized
        } else {
            mutable += normalized
        }
        saveAndRefresh(mutable)
        return true
    }

    private fun confirmDelete(engine: ContentSelectConfig.SearchEngine) {
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = engine.name,
            dangerPositive = true,
            onPositive = {
                val mutable = engines.filterNot { it.id == engine.id }
                val next = mutable.ifEmpty { ContentSelectConfig.defaultSearchEngines.toList() }
                saveAndRefresh(next)
            }
        )
    }

    private fun saveAndRefresh(updated: List<ContentSelectConfig.SearchEngine>) {
        ContentSelectConfig.saveSearchEngines(requireContext(), updated)
        engines = ContentSelectConfig.searchEngines(requireContext())
        onChanged?.invoke()
    }
}

@Composable
private fun SearchEngineEditorDialog(
    initial: ContentSelectConfig.SearchEngine?,
    onDismiss: () -> Unit,
    onSave: (ContentSelectConfig.SearchEngine) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial) { mutableStateOf(initial?.url.orEmpty()) }
    var hideCss by remember(initial) { mutableStateOf(initial?.hideCss.orEmpty()) }

    Dialog(onDismissRequest = onDismiss) {
        AppDialogFrame(
            title = stringResource(if (initial == null) R.string.add else R.string.edit),
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppDialogTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(R.string.selection_search_engine_name),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppDialogTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = stringResource(R.string.selection_search_engine_url_hint),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppDialogTextField(
                        value = hideCss,
                        onValueChange = { hideCss = it },
                        label = stringResource(R.string.selection_search_engine_hide_css_hint),
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            actions = {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.cancel),
                    palette = palette,
                    cornerRadius = style.actionRadius,
                    onClick = onDismiss
                )
                Spacer(modifier = Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = stringResource(R.string.ok),
                    palette = palette,
                    primary = true,
                    cornerRadius = style.actionRadius,
                    onClick = {
                        onSave(
                            ContentSelectConfig.SearchEngine(
                                id = initial?.id ?: "engine_${System.currentTimeMillis()}",
                                name = name,
                                url = url,
                                hideCss = hideCss
                            )
                        )
                    }
                )
            }
        )
    }
}
