package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A small trend line through [points], evenly spaced, with no axes, drawn in the color of [tone]. Fewer than two
 * points draw nothing and take no space. Color is never the only signal: the line is one semantics node that reads
 * [contentDescription], so the caller says the trend in words.
 */
@Composable
fun FinoteSparkline(
    points: List<Long>,
    tone: DeltaTone,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) return
    val sizes = FinoteTheme.sizes
    val color =
        when (tone) {
            DeltaTone.Good -> FinoteTheme.colors.income.color
            DeltaTone.Bad -> FinoteTheme.colors.expense.color
            DeltaTone.Neutral -> FinoteTheme.scheme.onSurfaceVariant
        }
    Canvas(
        modifier
            .size(sizes.sparklineWidth, sizes.sparklineHeight)
            .clearAndSetSemantics { this.contentDescription = contentDescription },
    ) {
        val strokeWidth = sizes.chartStroke.toPx()
        // Half the stroke on every side keeps the line and its round caps inside the canvas.
        val inset = strokeWidth / 2
        val plotWidth = size.width - strokeWidth
        val plotHeight = size.height - strokeWidth
        val path = Path()
        sparklineYs(points).forEachIndexed { i, y ->
            val point = Offset(inset + plotWidth * i / points.lastIndex, inset + plotHeight * y)
            if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        drawPath(path, color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * The height of every point as a fraction, 0 at the top and 1 at the bottom: the lowest value sits at 1, the highest
 * at 0. Equal points sit at 0.5. It works in `Double`, so values near the `Long` range cannot overflow.
 */
internal fun sparklineYs(points: List<Long>): List<Float> {
    val low = points.minOrNull() ?: return emptyList()
    val span = points.max().toDouble() - low.toDouble()
    return points.map { if (span == 0.0) MIDDLE else (1 - (it.toDouble() - low.toDouble()) / span).toFloat() }
}

private const val MIDDLE = 0.5f

private const val PREVIEW_POINTS = 6
private const val PREVIEW_STEP = 100_000L

@FinotePreviews
@Composable
private fun FinoteSparklinePreview() {
    val rising = List(PREVIEW_POINTS) { it * PREVIEW_STEP }
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteSparkline(points = rising, tone = DeltaTone.Good, contentDescription = "Rising")
            FinoteSparkline(points = rising.reversed(), tone = DeltaTone.Bad, contentDescription = "Falling")
            FinoteSparkline(
                points = List(PREVIEW_POINTS) { PREVIEW_STEP },
                tone = DeltaTone.Neutral,
                contentDescription = "Flat",
            )
            FinoteSparkline(points = listOf(PREVIEW_STEP), tone = DeltaTone.Good, contentDescription = "One point")
        }
    }
}
