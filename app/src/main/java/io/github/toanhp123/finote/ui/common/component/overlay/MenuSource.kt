package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.round

/** What a menu opens from. [label] names the menu for a screen reader. */
@Stable
class MenuSource internal constructor(
    labelState: State<String>,
    internal val layer: GraphicsLayer,
    internal val isLiftable: Boolean,
    isLifted: Boolean,
) {
    internal val label: String by labelState

    /** Place in the window and size, not cut by what clips the source. */
    internal var bounds by mutableStateOf(IntRect.Zero)

    /** While true the source records its drawing into [layer], for the menu to draw again. */
    internal var isLifted by mutableStateOf(isLifted)

    /** False once the source has left the composition. */
    internal var isAttached by mutableStateOf(true)
}

/** [isLiftable] false is for a button such as ⋮: its menu has no lifted row and no blur, only the dim. */
@Composable
fun rememberMenuSource(
    label: String,
    isLiftable: Boolean = true,
): MenuSource {
    val currentLabel = rememberUpdatedState(label)
    val layer = rememberGraphicsLayer()
    // A preview has no effects to lift the row, so it records from the first frame.
    val isPreview = LocalInspectionMode.current
    val source = remember(layer, isLiftable) { MenuSource(currentLabel, layer, isLiftable, isPreview && isLiftable) }
    DisposableEffect(source) {
        source.isAttached = true
        onDispose { source.isAttached = false }
    }
    return source
}

/** Marks what [source] is: the menu takes its place from here and, when lifted, its drawing. */
fun Modifier.menuSource(source: MenuSource): Modifier =
    onGloballyPositioned { source.bounds = IntRect(it.positionInWindow().round(), it.size) }
        .drawWithContent {
            // Read in the draw phase, so lifting a row recomposes nothing.
            if (source.isLifted) {
                source.layer.record { this@drawWithContent.drawContent() }
                drawLayer(source.layer)
            } else {
                drawContent()
            }
        }
