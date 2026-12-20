package io.legado.app.ui.widget.keyboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.toMiuixPalette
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
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.KeyboardAssist
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeNumberPickerDialog
import io.legado.app.ui.widget.compose.showComposeTextFormDialog
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.setLayout
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import splitties.init.appCtx

/**
 * 辅助按键配置
 */
class KeyboardAssistsConfig() : ComposeDialogFragment() {

    constructor(callBack: CallBack) : this() {
        this.callBack = callBack
    }

    private var callBack: CallBack? = null
    private var items by mutableStateOf<List<KeyboardAssist>>(emptyList())
    private var showBoardLine by mutableIntStateOf(AppConfig.showBoardLine)

    override fun onStart() {
        super.onStart()
        setLayout(0.9f, 0.9f)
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
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(onClick = ::openLineCountPicker)
                                ) {
                                    Text(
                                        text = stringResource(R.string.assists_key_config),
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.show_line_number, showBoardLine),
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                val palette = style.toMiuixPalette()
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.add),
                                    palette = palette,
                                    prominentOutline = true,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { editKey(null) }
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.close),
                                    palette = palette,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { dismissAllowingStateLoss() }
                                )
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                itemsIndexed(
                                    items = items,
                                    key = { _, item -> "${item.type}_${item.key}" }
                                ) { index, item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable { editKey(item) }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = item.key,
                                                color = style.primaryText,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.value.isNotEmpty() && item.value != item.key) {
                                                Text(
                                                    text = item.value,
                                                    color = style.secondaryText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        val itemPalette = style.toMiuixPalette()
                                        LegadoMiuixActionButton(
                                            text = "↑",
                                            palette = itemPalette,
                                            enabled = index > 0,
                                            minWidth = 0.dp,
                                            cornerRadius = style.actionRadius,
                                            onClick = { moveItem(index, index - 1) }
                                        )
                                        LegadoMiuixActionButton(
                                            text = "↓",
                                            palette = itemPalette,
                                            enabled = index < items.lastIndex,
                                            minWidth = 0.dp,
                                            cornerRadius = style.actionRadius,
                                            onClick = { moveItem(index, index + 1) }
                                        )
                                        LegadoMiuixActionButton(
                                            text = stringResource(R.string.delete),
                                            palette = itemPalette,
                                            danger = true,
                                            minWidth = 0.dp,
                                            cornerRadius = style.actionRadius,
                                            onClick = { deleteItem(item) }
                                        )
                                    }
                                    HorizontalDivider(color = style.stroke.copy(alpha = 0.6f))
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
        viewLifecycleOwner.lifecycleScope.launch {
            appDb.keyboardAssistsDao.flowAll.catch {
                AppLog.put("辅助按键配置获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                items = it
            }
        }
    }

    private fun openLineCountPicker() {
        showComposeNumberPickerDialog(
            title = getString(R.string.setting_show_line_number),
            value = showBoardLine,
            minValue = 1,
            maxValue = 5,
            onValue = { count ->
                putPrefInt(PreferKey.showBoardLine, count)
                showBoardLine = count
                callBack?.requestLayout()
            }
        )
    }

    private fun editKey(keyboardAssist: KeyboardAssist?) {
        showComposeTextFormDialog(
            title = appCtx.getString(R.string.ui_main_auxiliary_keys),
            labels = listOf("key", "value"),
            initialValues = listOf(keyboardAssist?.key.orEmpty(), keyboardAssist?.value.orEmpty()),
            onPositive = { values ->
                val newKey = values.getOrElse(0) { "" }
                val newValue = values.getOrElse(1) { "" }
                lifecycleScope.launch(IO) {
                    val newKeyboardAssist = KeyboardAssist(
                        key = newKey,
                        value = newValue
                    )
                    if (keyboardAssist == null) {
                        newKeyboardAssist.serialNo = appDb.keyboardAssistsDao.maxSerialNo + 1
                        appDb.keyboardAssistsDao.insert(newKeyboardAssist)
                    } else {
                        newKeyboardAssist.serialNo = keyboardAssist.serialNo
                        appDb.keyboardAssistsDao.delete(keyboardAssist)
                        appDb.keyboardAssistsDao.insert(newKeyboardAssist)
                    }
                }
            }
        )
    }

    private fun moveItem(from: Int, to: Int) {
        val reordered = reorderAssists(items, from, to)
        if (reordered === items) return
        items = reordered
        lifecycleScope.launch(IO) {
            appDb.keyboardAssistsDao.update(*reordered.toTypedArray())
        }
    }

    private fun deleteItem(keyboardAssist: KeyboardAssist) {
        lifecycleScope.launch(IO) {
            appDb.keyboardAssistsDao.delete(keyboardAssist)
        }
    }

    interface CallBack {
        /**通知布局管理器重新布局*/
        fun requestLayout()
    }
}

/**
 * 搬动一项后把 serialNo 重编为 1..N；越界或原地不动时原样返回同一列表。
 */
internal fun reorderAssists(
    source: List<KeyboardAssist>,
    from: Int,
    to: Int
): List<KeyboardAssist> {
    if (from !in source.indices || to !in source.indices || from == to) return source
    val mutable = source.toMutableList()
    mutable.add(to, mutable.removeAt(from))
    mutable.forEachIndexed { index, item ->
        item.serialNo = index + 1
    }
    return mutable
}
