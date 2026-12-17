package io.legado.app.ui.rss.article

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.data.entities.RssReadRecord
import io.legado.app.ui.rss.read.ReadRss
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette

class ReadRecordDialog() : ComposeDialogFragment() {

    constructor(origin: String?) : this() {
        arguments = Bundle().apply {
            putString("origin", origin)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private val viewModel by viewModels<RssSortViewModel>()
    private val origin: String?
        get() = arguments?.getString("origin")

    private var records by mutableStateOf<List<RssReadRecord>>(emptyList())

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
                        title = stringResource(R.string.read_record),
                        scrollContent = false,
                        content = {
                            if (records.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.empty),
                                    color = style.secondaryText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(vertical = 20.dp)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 420.dp)
                                ) {
                                    items(
                                        items = records,
                                        key = { "${it.origin}|${it.record}" }
                                    ) { item ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    (activity as? AppCompatActivity)?.let { act ->
                                                        ReadRss.readRss(act, item)
                                                    }
                                                    dismissAllowingStateLoss()
                                                }
                                                .padding(vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = item.title.orEmpty(),
                                                color = style.primaryText,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.record.isNotBlank()) {
                                                Text(
                                                    text = item.record,
                                                    color = style.secondaryText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = style.stroke.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        },
                        actions = {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.clear),
                                palette = palette,
                                danger = true,
                                cornerRadius = style.actionRadius,
                                onClick = ::confirmClear
                            )
                            Spacer(modifier = Modifier.width(8.dp))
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
        records = viewModel.getRecords(origin)
    }

    private fun confirmClear() {
        val countRead = viewModel.countRecords(origin)
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = "${getString(R.string.sure_del)}\n$countRead ${getString(R.string.read_record)}",
            dangerPositive = true,
            onPositive = {
                viewModel.deleteAllRecord(origin)
                records = emptyList()
            }
        )
    }
}
