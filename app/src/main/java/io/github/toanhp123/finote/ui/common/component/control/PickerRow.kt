package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A list row for a pick: the chosen one shows a check, which also marks it for a screen reader.
 * [indent] and [endIndent] move the content, not the click area, as in [FinoteListRow]. A row without an [icon] (a
 * "none" pick in a list whose other rows have one) sets [reserveLeading] so its title starts where the others do. A
 * [subtitle] sits under the title.
 */
@Composable
fun PickerRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: Int? = null,
    colorArgb: Int = 0,
    indent: Dp = FinoteTheme.spacing.none,
    reserveLeading: Boolean = false,
    endIndent: Dp = FinoteTheme.spacing.none,
) {
    FinoteListRow(
        title = title,
        modifier = modifier.semantics { selected = isSelected },
        subtitle = subtitle,
        leading =
            when {
                icon != null -> ({ CategoryIcon(iconRes = icon, colorArgb = colorArgb, contentDescription = null) })
                reserveLeading -> ({ Spacer(Modifier.size(FinoteTheme.sizes.avatar)) })
                else -> null
            },
        // The check is an icon, so the selection does not rely on color alone.
        trailing =
            if (isSelected) {
                {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                        tint = FinoteTheme.scheme.primary,
                    )
                }
            } else {
                null
            },
        onClick = onClick,
        indent = indent,
        endIndent = endIndent,
    )
}

@FinotePreviews
@Composable
private fun PickerRowPreview() {
    FinotePreviewSurface {
        Column {
            PickerRow(
                title = "Food",
                isSelected = true,
                onClick = {},
                icon = R.drawable.ic_restaurant,
                colorArgb = PreviewRedArgb,
            )
            PickerRow(title = "No icon", isSelected = false, onClick = {})
            PickerRow(title = "With subtitle", isSelected = false, onClick = {}, subtitle = "Subtitle")
        }
    }
}
