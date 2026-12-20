package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** What a field shows through its border: nothing special, the accent while it has focus, red on an error. */
internal enum class FieldState { Idle, Focused, Error }

@Composable
internal fun fieldBorderColor(state: FieldState): Color =
    when (state) {
        FieldState.Idle -> FinoteTheme.colors.hairline
        FieldState.Focused -> FinoteTheme.scheme.primary
        FieldState.Error -> FinoteTheme.colors.expense.color
    }

/** A tonal field: clipped to [shape], filled with `colors.fill`, bordered by [fieldBorderColor] for [state]. */
@Composable
internal fun Modifier.fieldSurface(
    state: FieldState = FieldState.Idle,
    shape: Shape = FinoteTheme.shapes.md,
): Modifier =
    clip(shape)
        .background(FinoteTheme.colors.fill)
        .border(FinoteTheme.sizes.border, fieldBorderColor(state), shape)
