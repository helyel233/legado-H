package io.legado.app.ui.main.readrecord

import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.help.report.YearlyReportData
import io.legado.app.help.report.YearlyReportImageRenderer
import io.legado.app.help.report.YearlyTopBook
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppDialogStyle

/**
 * 阅读年度报告页。
 */
class YearlyReportActivity :
    VMBaseActivity<ViewBinding, YearlyReportViewModel>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<YearlyReportViewModel>()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppComposeTopBar(
                        title = stringResource(R.string.yearly_report),
                        onBack = ::finish
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        YearlyReportScreen(viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun YearlyReportScreen(viewModel: YearlyReportViewModel) {
    val style = rememberAppDialogStyle()
    val data by viewModel.data.collectAsStateWithLifecycle()
    val year by viewModel.year.collectAsStateWithLifecycle()
    val bookMap by viewModel.bookMap.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(style.surface)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "‹",
                    color = style.accent,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .clickable { viewModel.switchYear(year - 1) }
                        .padding(8.dp)
                )
                Text(
                    text = year.toString(),
                    color = style.primaryText,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "›",
                    color = style.accent,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .clickable { viewModel.switchYear(year + 1) }
                        .padding(8.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.share),
                    color = style.accent,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .clickable { viewModel.shareReport() }
                        .padding(8.dp)
                )
            }
        }
        val report = data
        if (report == null) {
            item {
                Text(
                    text = stringResource(R.string.loading),
                    color = style.secondaryText,
                    modifier = Modifier.padding(vertical = 32.dp)
                )
            }
        } else {
            item { SummaryCards(report, style) }
            item { MonthlyChart(report, style) }
            if (report.topBooks.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.yearly_report_top_books),
                        color = style.secondaryText,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                items(report.topBooks.size, key = { index -> "$index:${report.topBooks[index].bookUrl}" }) { index ->
                    TopBookRow(report.topBooks[index], bookMap, index + 1, style)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun SummaryCards(report: YearlyReportData, style: AppDialogStyle) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryCard(
            value = YearlyReportImageRenderer.formatDuration(report.totalReadTime),
            label = stringResource(R.string.yearly_report_total),
            style = style,
            modifier = Modifier.weight(1f)
        )
        SummaryCard(
            value = report.activeDays.toString(),
            label = stringResource(R.string.yearly_report_active_days),
            style = style,
            modifier = Modifier.weight(1f)
        )
        SummaryCard(
            value = report.longestStreak.toString(),
            label = stringResource(R.string.yearly_report_streak),
            style = style,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SummaryCard(
    value: String,
    label: String,
    style: AppDialogStyle,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(style.fieldSurface, MaterialTheme.shapes.medium)
            .padding(12.dp)
    ) {
        Text(text = value, color = style.accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, color = style.secondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MonthlyChart(report: YearlyReportData, style: AppDialogStyle) {
    val maxMonth = report.monthlyTimes.max().coerceAtLeast(1L)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(style.fieldSurface, MaterialTheme.shapes.medium)
            .padding(12.dp)
    ) {
        Text(
            text = stringResource(R.string.yearly_report_monthly),
            color = style.secondaryText,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            report.monthlyTimes.forEach { time ->
                val fraction = time.toFloat() / maxMonth
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height((fraction * 96f).coerceAtLeast(2f).dp)
                        .background(
                            if (time > 0) style.accent else style.secondaryText,
                            RoundedCornerShape(4.dp)
                        )
                )
            }
        }
    }
}

@Composable
private fun TopBookRow(
    book: YearlyTopBook,
    bookMap: Map<String, io.legado.app.data.entities.Book>,
    rank: Int,
    style: AppDialogStyle
) {
    val shelfBook = bookMap[book.bookUrl]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(style.fieldSurface, MaterialTheme.shapes.medium)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = rank.toString(),
            color = style.accent,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.width(24.dp)
        )
        if (shelfBook != null) {
            BookCoverImage(
                book = shelfBook,
                modifier = Modifier
                    .width(40.dp)
                    .height(54.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = book.name, color = style.primaryText, style = MaterialTheme.typography.titleSmall)
            Text(
                text = YearlyReportImageRenderer.formatDuration(book.readTime),
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
