package io.legado.app.ui.main.explore

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.help.source.clearExploreKindsCache
import io.legado.app.help.source.exploreKinds
import io.legado.app.ui.common.UiErrorMapper
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.DismissWhenCallbackMissing
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

class DiscoverKindsDialogFragment : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    private var dialogHeightPx = 0
    private var composeContent: (@Composable () -> Unit)? = null
    private var onDismiss: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    DismissWhenCallbackMissing(
                        missing = composeContent == null,
                        dismiss = ::dismissAllowingStateLoss
                    )
                    val surfaceState = rememberAppSurfaceState(AppSurfaceDomain.DIALOG)
                    AppSurfaceShell(
                        state = surfaceState,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        val content = composeContent
                        if (content != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(with(LocalDensity.current) { dialogHeightPx.toDp() })
                            ) {
                                content()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        onDismiss?.invoke()
        onDismiss = null
    }

    companion object {
        fun create(
            dialogHeightPx: Int,
            onDismiss: (() -> Unit)? = null,
            content: @Composable () -> Unit,
        ): DiscoverKindsDialogFragment {
            return DiscoverKindsDialogFragment().apply {
                this.dialogHeightPx = dialogHeightPx
                this.onDismiss = onDismiss
                this.composeContent = content
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DiscoverKindsDialogContent(
    source: BookSource,
    kindsCache: ExploreKindsCache,
    onUrlSelected: (ExploreKind, String) -> Unit
) {
    val context = LocalContext.current
    val palette = rememberClassicExplorePalette()
    var refreshTick by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var kinds by remember { mutableStateOf<List<ExploreKind>>(emptyList()) }

    LaunchedEffect(source.bookSourceUrl, refreshTick) {
        loading = true
        val result = runCatching {
            withContext(IO) {
                source.clearExploreKindsCache()
                source.exploreKinds()
            }
        }
        loading = false
        result.onSuccess { loaded ->
            kinds = loaded
            if (loaded.isEmpty()) {
                context.toastOnUi(R.string.explore_empty)
            }
        }.onFailure {
            if (it is CancellationException) throw it
            AppLog.put("完整发现刷新失败", it)
            context.toastOnUi(UiErrorMapper.messageFor(it).text)
        }
    }

    PullToRefreshBox(
        isRefreshing = loading && kinds.isNotEmpty(),
        onRefresh = { refreshTick += 1 },
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.controlSurface, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = source.bookSourceName,
                    color = palette.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (loading && kinds.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = palette.accent,
                    )
                }
            } else {
                ExploreClassicKindsGrid(
                    sourceUrl = source.bookSourceUrl,
                    source = source,
                    kinds = kinds,
                    kindsCache = kindsCache,
                    palette = palette,
                    glassSig = "dialog",
                    useGlassCards = false,
                    onUrlClick = { kind, rawUrl ->
                        val url = kind.normalizedDiscoverUrl()?.takeIf { it.isNotBlank() }
                            ?: rawUrl.takeIf { it.isNotBlank() }
                            ?: return@ExploreClassicKindsGrid
                        onUrlSelected(kind, url)
                    },
                    onRequestRefresh = {
                        refreshTick += 1
                    },
                )
            }
        }
    }
}
