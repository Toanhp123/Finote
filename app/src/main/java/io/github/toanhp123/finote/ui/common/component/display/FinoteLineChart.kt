package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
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

/** Which theme color a chart line takes. */
enum class ChartLine { Primary, Muted }

/** One line. [points] holds one value per day; index 0 is day 1. */
data class ChartSeries(
    val points: List<Long>,
    val line: ChartLine,
) {
    // The points are spending amounts: they must never reach a log or crash report.
    override fun toString() = "ChartSeries(size=${points.size}, line=$line)"
}

/** Which side of the today dot its label sits on. */
internal enum class LabelSide { Start, End }

/** The label sits right of the dot ([LabelSide.End]) unless it would run past [chartWidth]. */
internal fun todayLabelSide(
    dotX: Float,
    labelWidth: Float,
    chartWidth: Float,
    gap: Float,
): LabelSide = if (dotX + gap + labelWidth > chartWidth) LabelSide.Start else LabelSide.End

/**
 * Line chart over days 1..[dayCount] with no axes and no labels, so no amount is ever drawn here: three hairlines
 * split the height, the primary line has a soft area under it and the muted line is dashed. [today] (day of month,
 * for the current month only) marks that day's point on the primary line with a dot and a label. A series shorter
 * than [dayCount] stops where it ends. Not interactive, no animation.
 */
@Composable
fun FinoteLineChart(
    series: List<ChartSeries>,
    dayCount: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    today: Int? = null,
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
        modifier
            .fillMaxWidth()
            .height(sizes.chartHeight)
            .semantics { this.contentDescription = contentDescription }
    if (model == null) {
        Box(boxModifier)
    } else {
        Box(boxModifier) {
            CartesianChartHost(
                chart = chart,
                model = model,
                modifier = Modifier.fillMaxSize(),
                scrollState = rememberVicoScrollState(scrollEnabled = false),
                zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            )
            val todayValue =
                today?.let {
                    drawn.firstOrNull { s -> s.line == ChartLine.Primary }?.points?.getOrNull(it - 1)
                }
            if (today != null && todayValue != null && dayCount > 1) {
                TodayMarker(
                    xFraction = (today - 1f) / (dayCount - 1),
                    yFraction = ((todayValue - floorY) / (ceilY - floorY)).toFloat(),
                )
            }
        }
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
    return rememberCartesianChart(
        rememberLineCartesianLayer(
            lineProvider =
                LineCartesianLayer.LineProvider.series(
                    drawn.map { if (it.line == ChartLine.Primary) primary else muted },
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

// Vico's own marker cannot flip its label to the left at the right edge, so today is drawn here over the plot,
// which spans the whole box because the chart has no axes and no layer padding.
// Known: the flipped label can sit on the line (N-46).
@Composable
private fun TodayMarker(
    xFraction: Float,
    yFraction: Float,
) {
    val textMeasurer = rememberTextMeasurer()
    val label = stringResource(R.string.chart_today)
    val style =
        FinoteTheme.typography.material.labelSmall
            .copy(color = FinoteTheme.scheme.onSurfaceVariant)
    val dotColor = FinoteTheme.scheme.primary
    val radius = FinoteTheme.sizes.chartDot / 2
    val gap = FinoteTheme.spacing.xs
    Canvas(Modifier.fillMaxSize()) {
        val dot = Offset(size.width * xFraction, size.height * (1f - yFraction.coerceIn(0f, 1f)))
        drawCircle(color = dotColor, radius = radius.toPx(), center = dot)
        val text = textMeasurer.measure(label, style)
        val side = todayLabelSide(dot.x, text.size.width.toFloat(), size.width, gap.toPx() + radius.toPx())
        val x =
            if (side ==
                LabelSide.End
            ) {
                dot.x + radius.toPx() + gap.toPx()
            } else {
                dot.x - radius.toPx() - gap.toPx() -
                    text.size.width
            }
        val y = (dot.y - text.size.height / 2f).coerceIn(0f, size.height - text.size.height)
        drawText(text, topLeft = Offset(x, y))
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

@FinotePreviews
@Composable
private fun FinoteLineChartPreview() {
    FinotePreviewSurface {
        FinoteLineChart(
            series =
                listOf(
                    ChartSeries(cumulative(PREVIEW_LONG_DAYS), ChartLine.Primary),
                    ChartSeries(cumulative(PREVIEW_SHORT_DAYS), ChartLine.Muted),
                ),
            dayCount = PREVIEW_DAY_COUNT,
            contentDescription = "Spending this month against last month",
            today = PREVIEW_LONG_DAYS,
        )
    }
}

private fun cumulative(days: Int): List<Long> = List(days) { (it + 1) * PREVIEW_DAILY_SPEND }
