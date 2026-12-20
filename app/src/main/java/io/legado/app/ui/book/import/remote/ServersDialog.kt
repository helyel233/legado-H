package io.legado.app.ui.book.import.remote

import android.content.DialogInterface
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import io.legado.app.constant.AppConst.DEFAULT_WEBDAV_ID
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Server
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.showDialogFragment
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import io.legado.app.ui.widget.compose.AppStrokeTokens

/**
 * 服务器配置
 */
class ServersDialog : ComposeDialogFragment() {

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    val viewModel by viewModels<ServersViewModel>()

    private val callback get() = (activity as? Callback)
    private var servers by mutableStateOf<List<Server>>(emptyList())
    private var selectServerId by mutableLongStateOf(AppConfig.remoteServerId)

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
                                    text = stringResource(R.string.server_config),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.create),
                                    palette = palette,
                                    prominentOutline = true,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { showDialogFragment(ServerConfigDialog()) }
                                )
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                items(servers, key = { it.id }) { item ->
                                    val selected = item.id == selectServerId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable { selectServerId = item.id }
                                            .padding(vertical = 8.dp),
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
                                        Text(
                                            text = item.name,
                                            color = style.primaryText,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 12.dp)
                                        )
                                        LegadoMiuixActionButton(
                                            text = stringResource(R.string.edit),
                                            palette = palette,
                                            prominentOutline = true,
                                            minWidth = 0.dp,
                                            cornerRadius = style.actionRadius,
                                            onClick = { showDialogFragment(ServerConfigDialog(item.id)) }
                                        )
                                        LegadoMiuixActionButton(
                                            text = stringResource(R.string.delete),
                                            palette = palette,
                                            danger = true,
                                            minWidth = 0.dp,
                                            cornerRadius = style.actionRadius,
                                            onClick = { confirmDeleteServer(item) }
                                        )
                                    }
                                    HorizontalDivider(color = style.stroke.copy(alpha = 0.6f))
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
                                    text = stringResource(R.string.text_default),
                                    palette = palette,
                                    cornerRadius = style.actionRadius,
                                    onClick = {
                                        AppConfig.remoteServerId = DEFAULT_WEBDAV_ID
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
                                        AppConfig.remoteServerId = selectServerId
                                        dismissAllowingStateLoss()
                                    }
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
        viewLifecycleOwner.lifecycleScope.launch {
            appDb.serverDao.observeAll().catch {
                AppLog.put("服务器配置界面获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                servers = it
            }
        }
    }

    private fun confirmDeleteServer(server: Server) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                viewModel.delete(server)
            }
        )
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        callback?.onDialogDismiss("serversDialog")
    }

    interface Callback {

        fun onDialogDismiss(tag: String)

    }
}
