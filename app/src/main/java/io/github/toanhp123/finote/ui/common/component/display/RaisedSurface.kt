package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** A hairline outline in [shape]. It keeps a surface apart from the one under it. */
@Composable
internal fun Modifier.hairlineBorder(shape: Shape): Modifier =
    border(FinoteTheme.sizes.border, FinoteTheme.colors.hairline, shape)

/** A solid surface above the cards: clipped to [shape], filled with `colors.raised`, outlined by a hairline. */
@Composable
internal fun Modifier.raisedSurface(shape: Shape): Modifier =
    clip(shape).background(FinoteTheme.colors.raised).hairlineBorder(shape)
