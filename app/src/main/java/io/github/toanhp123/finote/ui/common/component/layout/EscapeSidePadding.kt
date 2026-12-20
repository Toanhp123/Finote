package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

/**
 * Is as wide as the parent plus [sidePadding] on each side, so a full-width child (a list of rows) can reach the edge
 * of a padded sheet or screen. Pass the parent's side padding.
 */
fun Modifier.escapeSidePadding(sidePadding: Dp): Modifier =
    // shortcut: callers must pass the parent's actual side padding, upgrade to a composition local at a third
    // container.
    layout { measurable, constraints ->
        val extra = sidePadding.roundToPx()
        val width = constraints.maxWidth + 2 * extra
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
    }
