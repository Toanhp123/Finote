package io.github.toanhp123.finote.ui.common.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private const val SHIMMER_ALPHA = 0.5f
private const val CHART_AREA_ALPHA = 0.22f

/** A soft band of [highlight], one [width] wide. It sweeps left to right across the block as [progress] runs 0 to 1. */
internal fun shimmerBrush(
    highlight: Color,
    progress: Float,
    width: Float,
): Brush {
    val start = (progress * 2f - 1f) * width
    return Brush.horizontalGradient(
        colors = listOf(Color.Transparent, highlight.copy(alpha = SHIMMER_ALPHA), Color.Transparent),
        startX = start,
        endX = start + width,
    )
}

/** The fill under a chart line: [color] at the top, fading to nothing at the bottom. */
internal fun chartAreaBrush(color: Color): Brush =
    Brush.verticalGradient(listOf(color.copy(alpha = CHART_AREA_ALPHA), color.copy(alpha = 0f)))
