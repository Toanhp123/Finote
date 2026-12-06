package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPalette
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb

/** A radio group over [CategoryPalette]. [selected] is the ARGB int of the picked color; any other value picks none. */
@Composable
fun ColorPicker(
    selected: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        CategoryPalette.forEachIndexed { index, color ->
            val argb = color.toArgb()
            val isSelected = argb == selected
            val description = stringResource(R.string.color_swatch_cd, index + 1)
            Box(
                modifier =
                    Modifier
                        .size(FinoteTheme.sizes.touchTarget)
                        .clip(FinoteTheme.shapes.full)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onPick(argb) })
                        .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                Swatch(color = color, isSelected = isSelected)
            }
        }
    }
}

/** The check and the ring tell the picked color apart without relying on color alone. */
@Composable
private fun Swatch(
    color: Color,
    isSelected: Boolean,
) {
    val ring = if (isSelected) FinoteTheme.scheme.onSurface else color
    Box(
        modifier =
            Modifier
                .size(FinoteTheme.sizes.avatar)
                .clip(FinoteTheme.shapes.full)
                .background(color)
                .border(FinoteTheme.sizes.border * 2, ring, FinoteTheme.shapes.full)
                .padding(FinoteTheme.spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(FinoteTheme.sizes.iconSm),
                tint = FinoteTheme.colors.onSwatch(color),
            )
        }
    }
}

@FinotePreviews
@Composable
private fun ColorPickerPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            ColorPicker(selected = 0, onPick = {})
            ColorPicker(selected = CategoryPaletteArgb[2], onPick = {})
        }
    }
}
