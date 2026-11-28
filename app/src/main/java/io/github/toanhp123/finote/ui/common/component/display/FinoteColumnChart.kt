package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.ColumnCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

// shortcut: a fixed label budget, not a measured one; measure label width when a screen needs wider labels.
private const val MAX_LABELS = 6

// Fewer columns than this sit centered in empty width, so one month is not a bar as wide as the chart.
private const val MIN_SLOTS = 6

/**
 * Column chart with one column per entry of [columns]. A value at or above zero is drawn in the primary color,
 * a value below zero in the expense color, with a zero line across. X labels thin out to every Nth column so
 * they never overlap; the last column is always labeled. No Y labels and no value labels, so no amount is drawn
 * here. Not scrollable or zoomable: all columns fit the width, and a short series is centered, not stretched.
 * Not animated.
 */
@Composable
fun FinoteColumnChart(
    columns: List<ChartColumn>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val sizes = FinoteTheme.sizes
    val scheme = FinoteTheme.scheme
    val boxModifier =
        modifier
            .fillMaxWidth()
            .height(sizes.chartHeight)
            .semantics { this.contentDescription = contentDescription }
    if (columns.isEmpty()) {
        // Vico rejects an empty series.
        Box(boxModifier)
        return
    }
    val rise = rememberLineComponent(fill = Fill(scheme.primary), thickness = sizes.chartColumn)
    val fall = rememberLineComponent(fill = Fill(FinoteTheme.colors.expense.color), thickness = sizes.chartColumn)
    val zeroLine = rememberLineComponent(fill = Fill(scheme.outlineVariant), thickness = sizes.border)
    val labelStyle =
        FinoteTheme.typography.material.labelSmall
            .copy(color = scheme.onSurfaceVariant)
    val model =
        remember(columns) {
            CartesianChartModel(
                ColumnCartesianLayerModel.build { series(x = columns.indices.toList(), y = columns.map { it.value }) },
            )
        }
    val step = (columns.size + MAX_LABELS - 1) / MAX_LABELS
    val gap = FinoteTheme.spacing.sm
    val emptySlots = (MIN_SLOTS - columns.size).coerceAtLeast(0)
    val sidePadding = (sizes.chartColumn + gap) * (emptySlots / 2f)
    val chart =
        rememberCartesianChart(
            rememberColumnCartesianLayer(
                columnProvider = remember(rise, fall) { SignColumnProvider(rise, fall) },
                columnCollectionSpacing = gap,
            ),
            bottomAxis =
                HorizontalAxis.rememberBottom(
                    line = null,
                    label = rememberAxisLabelComponent(style = labelStyle),
                    valueFormatter =
                        remember(columns) {
                            CartesianValueFormatter { _, x, _ -> columns.getOrNull(x.toInt())?.label.orEmpty() }
                        },
                    tick = null,
                    guideline = null,
                    // The offset keeps the last column labeled: labels sit at last - k * step.
                    itemPlacer =
                        remember(step, columns.size) {
                            HorizontalAxis.ItemPlacer.aligned(
                                spacing = { step },
                                offset = { (columns.size - 1) % step },
                            )
                        },
                ),
            decorations = remember(zeroLine) { listOf(HorizontalLine(y = { 0.0 }, line = zeroLine)) },
            layerPadding = remember(sidePadding) { { CartesianLayerPadding(sidePadding, sidePadding) } },
        )
    CartesianChartHost(
        chart = chart,
        model = model,
        modifier = boxModifier,
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
    )
}

/** One column: its [value] and the X [label] under it. */
data class ChartColumn(
    val value: Long,
    val label: String,
) {
    // The value is an amount and the label a month: neither may reach a log or crash report.
    override fun toString() = "ChartColumn"
}

private data class SignColumnProvider(
    private val rise: LineComponent,
    private val fall: LineComponent,
) : ColumnCartesianLayer.ColumnProvider {
    override fun getColumn(
        entry: ColumnCartesianLayerModel.Entry,
        extraStore: ExtraStore,
    ) = if (entry.y < 0) fall else rise

    override fun getWidestSeriesColumn(
        seriesKey: Any,
        seriesIndex: Int,
        extraStore: ExtraStore,
    ) = rise
}

private const val PREVIEW_STEP = 1_000_000L
private const val PREVIEW_MONTHS = 12
private const val PREVIEW_NEGATIVE_MONTHS = 3
private const val PREVIEW_LONG_MONTHS = 60

private fun previewColumns(
    count: Int,
    valueOf: (Int) -> Long,
) = List(count) { ChartColumn(value = valueOf(it), label = "T${it % PREVIEW_MONTHS + 1}") }

@FinotePreviews
@Composable
private fun FinoteColumnChartRisingPreview() {
    FinotePreviewSurface {
        FinoteColumnChart(
            columns = previewColumns(PREVIEW_MONTHS) { (it + 1) * PREVIEW_STEP },
            contentDescription = "Net worth, T1 to T12",
        )
    }
}

@FinotePreviews
@Composable
private fun FinoteColumnChartMixedPreview() {
    FinotePreviewSurface {
        FinoteColumnChart(
            columns = previewColumns(PREVIEW_MONTHS) { (it - PREVIEW_NEGATIVE_MONTHS) * PREVIEW_STEP },
            contentDescription = "Mixed",
        )
    }
}

@FinotePreviews
@Composable
private fun FinoteColumnChartZeroPreview() {
    FinotePreviewSurface {
        FinoteColumnChart(
            columns = previewColumns(PREVIEW_MONTHS) { 0L },
            contentDescription = "All zero",
        )
    }
}

@FinotePreviews
@Composable
private fun FinoteColumnChartLongPreview() {
    FinotePreviewSurface {
        FinoteColumnChart(
            columns = previewColumns(PREVIEW_LONG_MONTHS) { (it + 1) * PREVIEW_STEP },
            contentDescription = "Sixty months",
        )
    }
}
