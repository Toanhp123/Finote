package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Draws no semantics: the row that holds it says the state in words, so color is never the only signal. [marker]
 * (0..1, clamped) draws a thin tick across the bar, reaching `spacing.xs` past it on both sides. It takes no layout
 * space. [reserved] is a second part after [fraction], for money already spoken for; the two never pass the full width.
 */
@Composable
fun FinoteProgressBar(
    fraction: Float,
    tone: ProgressTone,
    modifier: Modifier = Modifier,
    marker: Float? = null,
    reserved: Float = 0f,
) {
    val sizes = FinoteTheme.sizes
    val tickColor = FinoteTheme.scheme.onSurface
    val overhang = FinoteTheme.spacing.xs
    val fill = progressColor(tone)
    val filled = fraction.coerceIn(0f, 1f)
    val held = reserved.coerceIn(0f, 1f - filled)
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(sizes.barHeight)
                .drawWithContent {
                    drawContent()
                    if (marker != null) {
                        val width = sizes.border.toPx()
                        val x = (size.width * marker.coerceIn(0f, 1f)).coerceIn(width / 2, size.width - width / 2)
                        drawRect(
                            color = tickColor,
                            topLeft = Offset(x - width / 2, -overhang.toPx()),
                            size = Size(width, size.height + 2 * overhang.toPx()),
                        )
                    }
                },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(FinoteTheme.shapes.full)
                .background(FinoteTheme.colors.fill),
        ) {
            // Drawn from the start and under the fill, so the two parts meet without a gap at the fill's round end.
            if (held > 0f) BarPart(filled + held, FinoteTheme.scheme.onSurfaceVariant)
            BarPart(filled, fill)
        }
    }
}

@Composable
private fun BarPart(
    fraction: Float,
    color: Color,
) {
    Box(
        Modifier
            .fillMaxWidth(fraction)
            .fillMaxHeight()
            .clip(FinoteTheme.shapes.full)
            .background(color),
    )
}

/** The fill of a bar of [tone], also for a legend swatch beside it. */
@Composable
internal fun progressColor(tone: ProgressTone): Color =
    when (tone) {
        ProgressTone.Normal -> FinoteTheme.scheme.primary
        ProgressTone.Warning -> FinoteTheme.colors.warning.color
        ProgressTone.Over -> FinoteTheme.scheme.error
    }

enum class ProgressTone { Normal, Warning, Over }

@FinotePreviews
@Composable
private fun FinoteProgressBarPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteProgressBar(fraction = 0.4f, tone = ProgressTone.Normal)
            FinoteProgressBar(fraction = 0.85f, tone = ProgressTone.Warning)
            FinoteProgressBar(fraction = 1f, tone = ProgressTone.Over)
            FinoteProgressBar(fraction = 0f, tone = ProgressTone.Normal)
            FinoteProgressBar(fraction = 0.4f, tone = ProgressTone.Normal, marker = 0.6f)
            FinoteProgressBar(fraction = 0.4f, tone = ProgressTone.Normal, reserved = 0.3f)
        }
    }
}
