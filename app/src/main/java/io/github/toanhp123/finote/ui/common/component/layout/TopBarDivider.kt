package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** Whether the top bar's divider is on. Not read by a screen reader: it only lets a test see the flag. */
internal val TopBarDividerShown = SemanticsPropertyKey<Boolean>("TopBarDividerShown")

/**
 * A full-width hairline on the bottom edge, faded in when [isShown]. It is drawn over the content and takes no layout
 * space.
 */
@Composable
internal fun Modifier.topBarDivider(isShown: Boolean): Modifier {
    val alpha by animateFloatAsState(if (isShown) 1f else 0f, FinoteTheme.motion.standard)
    val color = FinoteTheme.colors.hairline
    val thickness = FinoteTheme.sizes.border
    return this
        .drawWithContent {
            drawContent()
            val height = thickness.toPx()
            drawRect(
                color = color,
                topLeft = Offset(0f, size.height - height),
                size = Size(size.width, height),
                alpha = alpha.coerceIn(0f, 1f), // the spring overshoots
            )
        }.semantics { this[TopBarDividerShown] = isShown }
}
