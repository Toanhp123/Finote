package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb
import io.github.toanhp123.finote.ui.common.theme.color.toComposeColor

/**
 * A stacked bar that splits a whole into colored parts, each as wide as its share of the sum of [segments].
 * A part with a value of zero or less is left out; with none left, only the track shows. Color is never the only
 * signal: the bar is one semantics node that reads [contentDescription], so the caller says the shares in words.
 */
@Composable
fun FinoteShareBar(
    segments: List<ShareSegment>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(FinoteTheme.sizes.shareBarHeight)
                .clip(FinoteTheme.shapes.full)
                .background(FinoteTheme.colors.fill)
                .clearAndSetSemantics { this.contentDescription = contentDescription },
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.sizes.shareGap),
    ) {
        shareWeights(segments).forEach { (weight, colorArgb) ->
            Box(
                Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .background(colorArgb.toComposeColor()),
            )
        }
    }
}

/**
 * The weight (0..1) and ARGB of every segment with a value above zero. It sums as `Double`, so values near the
 * `Long` range cannot overflow.
 */
internal fun shareWeights(segments: List<ShareSegment>): List<Pair<Float, Int>> {
    val kept = segments.filter { it.value > 0 }
    val weightSum = kept.sumOf { it.value.toDouble() }
    return kept.map { (it.value.toDouble() / weightSum).toFloat() to it.colorArgb }
}

/** One part of a [FinoteShareBar]: a [value] in VND and the color of its part. */
data class ShareSegment(
    val value: Long,
    val colorArgb: Int,
) {
    // The value is money and must never reach a log or crash report.
    override fun toString() = "ShareSegment(colorArgb=$colorArgb)"
}

@FinotePreviews
@Composable
private fun FinoteShareBarPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteShareBar(
                segments =
                    listOf(
                        ShareSegment(value = 6_000_000, colorArgb = PreviewRedArgb),
                        ShareSegment(value = 2_500_000, colorArgb = PreviewGreenArgb),
                        ShareSegment(value = 1_000_000, colorArgb = CategoryPaletteArgb.first()),
                        ShareSegment(value = 500_000, colorArgb = CategoryPaletteArgb.last()),
                    ),
                contentDescription = "Four parts",
            )
            FinoteShareBar(
                segments = listOf(ShareSegment(value = 1_000_000, colorArgb = PreviewRedArgb)),
                contentDescription = "One part",
            )
            FinoteShareBar(segments = emptyList(), contentDescription = "No parts")
        }
    }
}
