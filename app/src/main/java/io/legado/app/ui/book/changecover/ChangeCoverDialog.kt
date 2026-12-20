package io.legado.app.ui.book.changecover

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.toMiuixPalette
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.Lifecycle.State.STARTED
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.legado.app.R
import io.legado.app.data.entities.SearchBook
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.image.CoverImageView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * 换封面
 */
class ChangeCoverDialog() : ComposeDialogFragment() {

    constructor(name: String, author: String) : this() {
        arguments = Bundle().apply {
            putString("name", name)
            putString("author", author)
        }
    }

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val callBack: CallBack? get() = activity as? CallBack
    private val viewModel: ChangeCoverViewModel by viewModels()

    private var searchState by mutableIntStateOf(0)
    private var covers by mutableStateOf<List<SearchBook>>(emptyList())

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
                    val actionRes = when (searchState) {
                        1 -> R.string.stop
                        2 -> R.string.resume
                        else -> R.string.refresh
                    }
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
                                    text = stringResource(R.string.change_cover_source),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                val palette = style.toMiuixPalette()
                                LegadoMiuixActionButton(
                                    text = stringResource(actionRes),
                                    palette = palette,
                                    prominentOutline = true,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { viewModel.startOrStopSearch() }
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.close),
                                    palette = palette,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { dismissAllowingStateLoss() }
                                )
                            }
                            if (searchState == 1) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    color = style.accent,
                                    trackColor = style.stroke
                                )
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(
                                    items = covers,
                                    // 默认封面与封面规则结果的 bookUrl 均为空串，组合键避免 LazyVerticalGrid 重复 key 崩溃
                                    key = { "${it.bookUrl}|${it.originName}|${it.coverUrl.orEmpty()}" }
                                ) { item ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(style.actionRadius))
                                            .clickable { changeTo(item.coverUrl ?: "") },
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        BookCoverImage(
                                            book = item,
                                            style = CoverImageView.CoverStyle.GRID,
                                            loadOnlyWifi = false,
                                            fragment = this@ChangeCoverDialog,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(0.72f)
                                        )
                                        Text(
                                            text = item.originName,
                                            color = style.secondaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.initData(arguments)
        viewModel.searchStateData.observe(viewLifecycleOwner) { state ->
            searchState = state
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(STARTED) {
                viewModel.dataFlow.conflate().collect { list ->
                    covers = list
                    delay(1000)
                }
            }
        }
    }

    private fun changeTo(coverUrl: String) {
        callBack?.coverChangeTo(coverUrl)
        dismissAllowingStateLoss()
    }

    interface CallBack {
        fun coverChangeTo(coverUrl: String)
    }
}
