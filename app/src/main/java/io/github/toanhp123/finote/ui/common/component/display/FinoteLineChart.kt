package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.patrykandpatrick.vico.compose.cartesian.CartesianChart
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.chartAreaBrush
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Which theme color and stroke a chart line takes: [Muted] is dashed, [Dotted] is round dots in the warning color. */
enum class ChartLine { Primary, Muted, Dotted }

/** One line. [points] holds one value per day; index 0 is day 1. */
data class ChartSeries(
    val points: List<Long>,
    val line: ChartLine,
) {
    // The points are spending amounts: they must never reach a log or crash report.
    override fun toString() = "ChartSeries(size=${points.size}, line=$line)"
}

/** Maps a point given as fractions (0..1, y up) of the plot to pixels, keeping [inset] px free on every side. */
internal fun plotPoint(
    xFraction: Float,
    yFraction: Float,
    bounds: Size,
    inset: Float,
): Offset =
    Offset(
        inset + xFraction * (bounds.width - 2 * inset),
        inset + (1f - yFraction) * (bounds.height - 2 * inset),
    )

/**
 * Where the today label goes: right of [dot] if it fits, else left, nudged up or down (nearest to the dot first) until
 * no segment of [line] touches it, with [gap] of air above and below. [gap] already includes the dot radius. Falls back
 * to the right of the dot, clamped into [bounds], when no spot is clear.
 */
internal fun todayLabelTopLeft(
    dot: Offset,
    label: Size,
    bounds: Size,
    gap: Float,
    line: List<Offset>,
): Offset {
    val maxX = bounds.width - label.width
    val maxY = bounds.height - label.height
    val preferredY = (dot.y - label.height / 2).coerceIn(0f, maxOf(0f, maxY))
    val steps = ceil(maxOf(0f, maxY)).toInt()
    for (x in listOf(dot.x + gap, dot.x - gap - label.width).filter { it in 0f..maxX }) {
        for (d in 0..steps) {
            for (y in listOf(preferredY - d, preferredY + d).filter { it in 0f..maxY }) {
                val padded = Rect(Offset(x, y - gap), Size(label.width, label.height + 2 * gap))
                if (line.zipWithNext().none { (a, b) -> touches(a, b, padded) }) return Offset(x, y)
            }
        }
    }
    return Offset((dot.x + gap).coerceIn(0f, maxOf(0f, maxX)), preferredY)
}

/** Segment [a]..[b] against [rect], edges included (Liang-Barsky). */
private fun touches(
    a: Offset,
    b: Offset,
    rect: Rect,
): Boolean {
    val p = floatArrayOf(a.x - b.x, b.x - a.x, a.y - b.y, b.y - a.y)
    val q = floatArrayOf(a.x - rect.left, rect.right - a.x, a.y - rect.top, rect.bottom - a.y)
    var enter = 0f
    var leave = 1f
    for (i in p.indices) {
        if (p[i] == 0f) {
            if (q[i] < 0f) leave = -1f // parallel to this edge and outside it
        } else if (p[i] < 0f) {
            enter = maxOf(enter, q[i] / p[i])
        } else {
            leave = minOf(leave, q[i] / p[i])
        }
    }
    return enter <= leave
}

/**
 * Line chart over days 1..[dayCount] with no axes, so no amount is ever drawn here: three hairlines split the height,
 * the primary line has a soft area under it, the muted line is dashed and the dotted line is round dots. [today] (day
 * of month, for the current month only) marks that day's point on the primary line with a dot and a label. [xLabels]
 * are days of month written under the chart, on the same x mapping as the plot; day labels may sit there, amounts
 * never do. A series shorter than [dayCount] stops where it ends. Not interactive, no animation.
 */
@Composable
fun FinoteLineChart(
    series: List<ChartSeries>,
    dayCount: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    today: Int? = null,
    xLabels: List<Int> = emptyList(),
) {
    val sizes = FinoteTheme.sizes
    // Vico rejects an empty series, so those are dropped before the model is built.
    val drawn = remember(series) { series.filter { it.points.isNotEmpty() } }
    // The floor is zero, or lower when refunds pull a cumulative line below it, so such a line is not drawn off-chart.
    val floorY = remember(drawn) { minOf(0L, drawn.minOfOrNull { it.points.min() } ?: 0L).toDouble() }
    // The ceiling is fixed too, so the today overlay can map a value to a height exactly.
    val ceilY = remember(drawn) { maxOf(1L, drawn.maxOfOrNull { it.points.max() } ?: 1L).toDouble() }
    val model =
        remember(drawn) {
            drawn.takeIf { it.isNotEmpty() }?.let {
                CartesianChartModel(
                    LineCartesianLayerModel.build {
                        it.forEach { s -> this.series(x = s.points.indices.map { i -> i + 1 }, y = s.points) }
                    },
                )
            }
        }
    val chart = rememberLineChart(drawn, dayCount, floorY, ceilY)
    val boxModifier =
        Modifier
            .fillMaxWidth()
            .height(sizes.chartHeight)
            .semantics { this.contentDescription = contentDescription }
    Column(modifier.fillMaxWidth()) {
        if (model == null) {
            Box(boxModifier)
        } else {
            Box(boxModifier) {
                CartesianChartHost(
                    chart = chart,
                    model = model,
                    // The inset keeps the dot and the stroke at the first and last day inside the box.
                    modifier = Modifier.fillMaxSize().padding(sizes.chartDot / 2),
                    scrollState = rememberVicoScrollState(scrollEnabled = false),
                    zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
                )
                val primaryPoints = drawn.firstOrNull { it.line == ChartLine.Primary }?.points
                if (today != null && primaryPoints?.getOrNull(today - 1) != null && dayCount > 1) {
                    TodayMarker(
                        // Primary series up to today, as fractions of the plot; the last one is today.
                        line =
                            primaryPoints.take(today).mapIndexed { i, v ->
                                Offset(i / (dayCount - 1f), ((v - floorY) / (ceilY - floorY)).toFloat())
                            },
                    )
                }
            }
        }
        if (dayCount > 1 && xLabels.isNotEmpty()) DayLabels(xLabels, dayCount)
    }
}

@Composable
private fun rememberLineChart(
    drawn: List<ChartSeries>,
    dayCount: Int,
    floorY: Double,
    ceilY: Double,
): CartesianChart {
    val sizes = FinoteTheme.sizes
    val scheme = FinoteTheme.scheme
    val primary =
        rememberChartLine(
            color = scheme.primary,
            stroke = LineCartesianLayer.LineStroke.Continuous(thickness = sizes.chartStroke),
            areaFill =
                remember(
                    scheme.primary,
                ) { LineCartesianLayer.AreaFill.single(Fill(chartAreaBrush(scheme.primary))) },
        )
    val muted =
        rememberChartLine(
            color = scheme.onSurfaceVariant,
            stroke = LineCartesianLayer.LineStroke.Dashed(thickness = sizes.chartStroke),
        )
    val dotted =
        rememberChartLine(
            color = FinoteTheme.colors.warning.color,
            stroke =
                LineCartesianLayer.LineStroke.Dashed(
                    thickness = sizes.chartStroke,
                    cap = StrokeCap.Round,
                    dashLength = sizes.chartDotLength,
                    gapLength = sizes.chartDotGap,
                ),
        )
    return rememberCartesianChart(
        rememberLineCartesianLayer(
            lineProvider =
                LineCartesianLayer.LineProvider.series(
                    drawn.map {
                        when (it.line) {
                            ChartLine.Primary -> primary
                            ChartLine.Muted -> muted
                            ChartLine.Dotted -> dotted
                        }
                    },
                ),
            rangeProvider =
                remember(dayCount, floorY, ceilY) {
                    CartesianLayerRangeProvider.fixed(
                        minX = 1.0,
                        maxX = dayCount.toDouble(),
                        minY = floorY,
                        maxY = ceilY,
                    )
                },
        ),
        decorations = rememberChartGrid(floorY, ceilY),
    )
}

// Vico's own marker cannot flip its label to the left at the right edge, so today is drawn here over the plot: the
// Vico host is padded by the dot radius and the Canvas spans the whole box, so [plotPoint] lands on the same pixels.
@Composable
private fun TodayMarker(line: List<Offset>) {
    val textMeasurer = rememberTextMeasurer()
    val label = stringResource(R.string.chart_today)
    val style =
        FinoteTheme.typography.material.labelSmall
            .copy(color = FinoteTheme.scheme.onSurfaceVariant)
    val dotColor = FinoteTheme.scheme.primary
    val radius = FinoteTheme.sizes.chartDot / 2
    val gap = FinoteTheme.spacing.xs
    Canvas(Modifier.fillMaxSize()) {
        val points = line.map { plotPoint(it.x, it.y, size, radius.toPx()) }
        val dot = points.last()
        drawCircle(color = dotColor, radius = radius.toPx(), center = dot)
        val text = textMeasurer.measure(label, style)
        val topLeft =
            todayLabelTopLeft(
                dot,
                Size(text.size.width.toFloat(), text.size.height.toFloat()),
                size,
                gap.toPx() + radius.toPx(),
                points,
            )
        drawText(text, topLeft = topLeft)
    }
}

// Each label is centered under its day on the same x mapping as [plotPoint] (inset by the dot radius) and clamped into
// the width, so the first and last stay inside the box.
@Composable
private fun DayLabels(
    days: List<Int>,
    dayCount: Int,
) {
    val style =
        FinoteTheme.typography.material.labelSmall
            .copy(color = FinoteTheme.scheme.onSurfaceVariant)
    val inset = FinoteTheme.sizes.chartDot / 2
    val hidden = Modifier.semantics { hideFromAccessibility() }
    Layout(
        content = {
            // The chart's own description carries the meaning; the days are only a visual scale.
            days.forEach { Text(it.toString(), style = style, modifier = hidden) }
        },
        modifier = Modifier.fillMaxWidth().padding(top = FinoteTheme.spacing.xs),
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = constraints.maxWidth
        val insetPx = inset.toPx()
        layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
            placeables.forEachIndexed { i, p ->
                val center = insetPx + (days[i] - 1f) / (dayCount - 1f) * (width - 2 * insetPx)
                p.place((center - p.width / 2f).roundToInt().coerceIn(0, maxOf(0, width - p.width)), 0)
            }
        }
    }
}

@Composable
private fun rememberChartLine(
    color: Color,
    stroke: LineCartesianLayer.LineStroke,
    areaFill: LineCartesianLayer.AreaFill? = null,
) = LineCartesianLayer.rememberLine(
    fill = remember(color) { LineCartesianLayer.LineFill.single(Fill(color)) },
    stroke = stroke,
    areaFill = areaFill,
)

private const val PREVIEW_LONG_DAYS = 30
private const val PREVIEW_SHORT_DAYS = 18
private const val PREVIEW_DAY_COUNT = 31
private const val PREVIEW_DAILY_SPEND = 45_000L
private const val PREVIEW_PROJECTED_SPEND = 60_000L
private const val PREVIEW_MID_DAY = 15

@FinotePreviews
@Composable
private fun FinoteLineChartPreview() {
    FinotePreviewSurface {
        FinoteLineChart(
            series =
                listOf(
                    ChartSeries(cumulative(PREVIEW_LONG_DAYS), ChartLine.Primary),
                    ChartSeries(cumulative(PREVIEW_SHORT_DAYS), ChartLine.Muted),
                    ChartSeries(cumulative(PREVIEW_DAY_COUNT, PREVIEW_PROJECTED_SPEND), ChartLine.Dotted),
                ),
            dayCount = PREVIEW_DAY_COUNT,
            contentDescription = "Spending this month against last month",
            today = PREVIEW_LONG_DAYS,
            xLabels = listOf(1, PREVIEW_MID_DAY, PREVIEW_DAY_COUNT),
        )
    }
}

private fun cumulative(
    days: Int,
    step: Long = PREVIEW_DAILY_SPEND,
): List<Long> = List(days) { (it + 1) * step }
