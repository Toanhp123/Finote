package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A list row with a switch. The row owns the tap and announces its label with the state;
 * the switch is only the picture. [indent] and [endIndent] move the title and the switch, not the tap area; [subtitle]
 * and [leading] are as in [FinoteListRow].
 * The row pads `md` to the visible track, so it is as tall as other rows with a 32dp control and still a touch target.
 */
@Composable
fun FinoteSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    indent: Dp = FinoteTheme.spacing.none,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    endIndent: Dp = FinoteTheme.spacing.none,
) {
    FinoteListRow(
        title = title,
        subtitle = subtitle,
        leading = leading,
        modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        trailing = { FinoteSwitch(checked = checked, onCheckedChange = null, modifier = Modifier.trackHeightOnly()) },
        indent = indent,
        endIndent = endIndent,
    )
}

/**
 * Reports the height of the track, not of the 48dp box around it, and draws the box in full. The picture has no tap
 * of its own (the row owns it), so only empty margin is left out of the layout; the row stays a touch target.
 */
@Composable
private fun Modifier.trackHeightOnly(): Modifier {
    val trackHeight = FinoteTheme.sizes.switchTrackHeight
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val height = minOf(placeable.height, trackHeight.roundToPx())
        layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
    }
}

@FinotePreviews
@Composable
private fun FinoteSwitchRowPreview() {
    FinotePreviewSurface {
        Column {
            FinoteSwitchRow(title = "Off", checked = false, onCheckedChange = {})
            FinoteSwitchRow(title = "On", checked = true, onCheckedChange = {})
        }
    }
}
