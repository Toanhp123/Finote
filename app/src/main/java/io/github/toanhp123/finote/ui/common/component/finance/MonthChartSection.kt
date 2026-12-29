package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import io.github.toanhp123.finote.ui.common.component.display.ChartColumn
import io.github.toanhp123.finote.ui.common.component.display.ColumnSelection
import io.github.toanhp123.finote.ui.common.component.display.FinoteCardInset
import io.github.toanhp123.finote.ui.common.component.display.FinoteColumnChart
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A titled card of months: [sentence], a column chart and [reading]. Null [columns] have not answered yet and draw
 * blocks as tall as one line of sentence, the chart and [readingLines] caption lines.
 */
@Composable
fun MonthChartSection(
    title: String,
    chartDescription: String,
    columns: List<ChartColumn>?,
    selection: ColumnSelection?,
    modifier: Modifier = Modifier,
    readingLines: Int = 1,
    sentence: @Composable () -> Unit = {},
    reading: @Composable () -> Unit = {},
) {
    FinoteSection(title = title, modifier = modifier) {
        FinoteCardInset {
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
                if (columns == null) {
                    val (sentenceHeight, readingHeight) =
                        with(LocalDensity.current) {
                            FinoteTheme.typography.body.lineHeight
                                .toDp() to
                                FinoteTheme.typography.caption.lineHeight
                                    .toDp() * readingLines
                        }
                    FinoteSkeleton(Modifier.fillMaxWidth().height(sentenceHeight))
                    FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.chartHeight))
                    FinoteSkeleton(Modifier.fillMaxWidth().height(readingHeight))
                } else {
                    sentence()
                    FinoteColumnChart(columns = columns, contentDescription = chartDescription, selection = selection)
                    reading()
                }
            }
        }
    }
}

@FinotePreviews
@Composable
private fun MonthChartSectionPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            MonthChartSection(
                title = "Six months",
                chartDescription = "Monthly chart",
                columns = listOf(ChartColumn(1, "T10"), ChartColumn(2, "T11", isCurrent = true)),
                selection = null,
                sentence = { Text("Sentence", style = FinoteTheme.typography.body) },
                reading = { Text("Reading", style = FinoteTheme.typography.caption) },
            )
            MonthChartSection(title = "Loading", chartDescription = "", columns = null, selection = null)
        }
    }
}
