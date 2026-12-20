package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChart
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.ColumnCartesianLayerModel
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
import io.github.toanhp123.finote.ui.common.theme.chartColumnShape

// shortcut: a fixed label budget, not a measured one; measure label width when a screen needs wider labels.
private const val MAX_LABELS = 6

// Fewer columns than this sit centered in empty width, so one month is not a bar as wide as the chart.
private const val MIN_SLOTS = 6

/**
 * Column chart with one column per entry of [columns]. The [ChartColumn.isCurrent] column is primary, or expense
 * below zero; the rest are muted. The end away from zero is rounded; a zero line and three hairlines run across.
 * X labels thin out to every Nth column and the last is always labeled. No Y labels and no value labels, so no
 * amount is drawn here. Not scrollable, zoomable or animated: all columns fit, a short series is centered. With a
 * [selection], every column slot is a button of the chart's height, selected while [ChartColumn.isCurrent].
 */
@Composable
fun FinoteColumnChart(
    columns: List<ChartColumn>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selection: ColumnSelection? = null,
) {
    val boxModifier =
        modifier
            .fillMaxWidth()
            .height(FinoteTheme.sizes.chartHeight)
            .semantics { this.contentDescription = contentDescription }
    if (columns.isEmpty()) {
        // Vico rejects an empty series.
        Box(boxModifier)
        return
    }
    val model =
        remember(columns) {
            CartesianChartModel(
                ColumnCartesianLayerModel.build { series(x = columns.indices.toList(), y = columns.map { it.value }) },
            )
        }
    Box(boxModifier) {
        CartesianChartHost(
            chart = rememberColumnChart(columns),
            model = model,
            modifier = Modifier.fillMaxSize(),
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
        )
        if (selection != null) SelectionTargets(columns, selection)
    }
}

@Composable
private fun rememberColumnChart(columns: List<ChartColumn>): CartesianChart {
    val sizes = FinoteTheme.sizes
    val provider = rememberColumnProvider(columns)
    val (floorY, ceilY) = remember(columns) { columns.yRange() }
    val labelStyle =
        FinoteTheme.typography.material.labelSmall
            .copy(color = FinoteTheme.scheme.onSurfaceVariant)
    val step = (columns.size + MAX_LABELS - 1) / MAX_LABELS
    val gap = FinoteTheme.spacing.sm
    val emptySlots = (MIN_SLOTS - columns.size).coerceAtLeast(0)
    val sidePadding = (sizes.chartColumn + gap) * (emptySlots / 2f)
    return rememberCartesianChart(
        rememberColumnCartesianLayer(
            columnProvider = provider,
            rangeProvider = remember(floorY, ceilY) { CartesianLayerRangeProvider.fixed(minY = floorY, maxY = ceilY) },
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
        decorations = rememberChartGrid(floorY, ceilY, fromZero = true),
        layerPadding = remember(sidePadding) { { CartesianLayerPadding(sidePadding, sidePadding) } },
    )
}

// One slot per column, as tall as the chart and as wide as the column's share. Weights, not dp: Zoom.Content scales
// Vico's layer padding, so slots from the same weights keep matching the columns at any width.
// shortcut: more columns than fit at 48dp get narrower slots; Overview passes at most 6.
@Composable
private fun SelectionTargets(
    columns: List<ChartColumn>,
    selection: ColumnSelection,
) {
    val empty = (MIN_SLOTS - columns.size).coerceAtLeast(0)
    Row(Modifier.fillMaxSize()) {
        if (empty > 0) Spacer(Modifier.weight(empty / 2f))
        columns.forEachIndexed { i, column ->
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(selected = column.isCurrent, role = Role.Button, onClick = { selection.onSelect(i) })
                    .semantics { contentDescription = selection.description(i) },
            )
        }
        if (empty > 0) Spacer(Modifier.weight(empty / 2f))
    }
}

// The range is fixed so the grid hairlines land where they say; all zero gets a unit span, not a flat range.
private fun List<ChartColumn>.yRange(): Pair<Double, Double> {
    val floor = minOf(0L, minOf { it.value }).toDouble()
    return floor to (maxOf(0L, maxOf { it.value }).toDouble().takeIf { it > floor } ?: 1.0)
}

/** Makes each column of a [FinoteColumnChart] a button: [onSelect] gets its index, [description] names it. */
data class ColumnSelection(
    val onSelect: (Int) -> Unit,
    val description: (Int) -> String,
)

/** One column: its [value], the X [label] under it, and whether it is the current period. */
data class ChartColumn(
    val value: Long,
    val label: String,
    val isCurrent: Boolean = false,
) {
    // The value is an amount and the label a month: neither may reach a log or crash report.
    override fun toString() = "ChartColumn"
}

@Composable
private fun rememberColumnProvider(columns: List<ChartColumn>): SignColumnProvider {
    val colors = FinoteTheme.colors
    val radius = FinoteTheme.sizes.chartColumnRadius
    return SignColumnProvider(
        currentIndex = columns.indexOfFirst { it.isCurrent },
        currentRise = columnComponent(FinoteTheme.scheme.primary, radius, rising = true),
        currentFall = columnComponent(colors.expense.color, radius, rising = false),
        mutedRise = columnComponent(colors.chartMuted, radius, rising = true),
        mutedFall = columnComponent(colors.chartMuted, radius, rising = false),
    )
}

@Composable
private fun columnComponent(
    color: Color,
    radius: Dp,
    rising: Boolean,
) = rememberLineComponent(
    fill = Fill(color),
    thickness = FinoteTheme.sizes.chartColumn,
    shape = chartColumnShape(radius, rising),
)

// Vico draws every column of a component with the same shape, so the sign picks a component with its own rounding.
private data class SignColumnProvider(
    private val currentIndex: Int,
    private val currentRise: LineComponent,
    private val currentFall: LineComponent,
    private val mutedRise: LineComponent,
    private val mutedFall: LineComponent,
) : ColumnCartesianLayer.ColumnProvider {
    override fun getColumn(
        entry: ColumnCartesianLayerModel.Entry,
        extraStore: ExtraStore,
    ): LineComponent {
        val current = entry.x.toInt() == currentIndex
        return when {
            current && entry.y < 0 -> currentFall
            current -> currentRise
            entry.y < 0 -> mutedFall
            else -> mutedRise
        }
    }

    override fun getWidestSeriesColumn(
        seriesKey: Any,
        seriesIndex: Int,
        extraStore: ExtraStore,
    ) = currentRise
}

private const val PREVIEW_STEP = 1_000_000L
private const val PREVIEW_MONTHS = 12
private const val PREVIEW_NEGATIVE_MONTHS = 3
private const val PREVIEW_LONG_MONTHS = 60

private fun previewColumns(
    count: Int,
    valueOf: (Int) -> Long,
) = List(count) {
    ChartColumn(value = valueOf(it), label = "T${it % PREVIEW_MONTHS + 1}", isCurrent = it == count - 1)
}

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
private fun FinoteColumnChartNegativePreview() {
    FinotePreviewSurface {
        FinoteColumnChart(
            columns = previewColumns(PREVIEW_MONTHS) { -(it + 1) * PREVIEW_STEP },
            contentDescription = "Negative months",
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
