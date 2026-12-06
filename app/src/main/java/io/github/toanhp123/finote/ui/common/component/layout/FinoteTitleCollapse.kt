package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

/**
 * How far the large title has scrolled away: [offsetPx] runs from 0 (expanded) to [maxOffsetPx] (collapsed). The bar
 * sets [maxOffsetPx] from the height it measures. Hang [connection] on the screen's root with `nestedScroll`.
 */
@Stable
class FinoteTitleCollapse(
    offsetPx: Float = 0f,
) {
    private val maxState = mutableFloatStateOf(0f)
    private val offsetState = mutableFloatStateOf(offsetPx)

    var maxOffsetPx: Float
        get() = maxState.floatValue
        set(value) {
            maxState.floatValue = value
            if (offsetState.floatValue > value) offsetState.floatValue = value
        }

    val offsetPx: Float get() = offsetState.floatValue

    val fraction: Float get() = if (maxOffsetPx <= 0f) 0f else (offsetPx / maxOffsetPx).coerceIn(0f, 1f)

    // Returns the part of dy it used. Up (negative dy) grows the offset; down shrinks it.
    private fun scrollBy(dy: Float): Float {
        val next = (offsetPx - dy).coerceIn(0f, maxOffsetPx)
        val used = offsetPx - next
        offsetState.floatValue = next
        return used
    }

    // Collapse before the content scrolls; expand only with what the content left over (it is at its top).
    val connection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset = if (available.y < 0f) Offset(0f, scrollBy(available.y)) else Offset.Zero

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = if (available.y > 0f) Offset(0f, scrollBy(available.y)) else Offset.Zero
        }

    companion object {
        // maxOffsetPx is measured again by the bar, so only the offset is saved.
        val Saver: Saver<FinoteTitleCollapse, *> =
            listSaver(save = { listOf(it.offsetPx) }, restore = { FinoteTitleCollapse(it[0]) })
    }
}
