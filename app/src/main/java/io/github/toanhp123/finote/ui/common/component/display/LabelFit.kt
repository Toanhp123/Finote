package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import io.github.toanhp123.finote.ui.common.theme.minReadableFontSize

/** Lines a label may use: one for a one-word label (it shrinks, see [fitAutoSize]), else [multiWordLines]. */
internal fun fitMaxLines(
    text: String,
    multiWordLines: Int,
): Int = if (' ' in text.trim()) multiWordLines else 1

/**
 * Smallest size a label of [size] shrinks to: half of it, but not under [minReadableFontSize] on screen. The minimum is
 * divided by [fontScale] because [size] is scaled again at layout; at a large font the half rule alone applies.
 */
internal fun fitFloor(
    size: TextUnit,
    fontScale: Float,
): TextUnit {
    val half = size * 0.5f
    val minReadable = minReadableFontSize / fontScale
    val readable = if (minReadable < size) minReadable else size
    return if (half > readable) half else readable
}

/** Shrinks a label down to [fitFloor] so a word too wide for its cell does not break in the middle. */
@Composable
internal fun fitAutoSize(style: TextStyle): TextAutoSize? =
    if (style.fontSize.isSp) {
        val floor = fitFloor(style.fontSize, LocalDensity.current.fontScale)
        TextAutoSize.StepBased(minFontSize = floor, maxFontSize = style.fontSize)
    } else {
        null
    }
