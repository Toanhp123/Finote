package io.github.toanhp123.finote.ui.common.component.control

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A pill for a filter or a choice. It lays out as the pill you see, so a D3 gap is measured to its edge. The 48dp touch
 * target is Compose's own minimum touch target: a pointer node smaller than 48dp is also hit in the margin around it.
 */
@Composable
fun FinoteChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
) {
    val contentColor = if (selected) FinoteTheme.colors.background else FinoteTheme.scheme.onSurface
    Row(
        // The clip comes first so the ripple of `selectable` follows the pill.
        modifier =
            modifier
                .clip(FinoteTheme.shapes.full)
                .background(if (selected) FinoteTheme.scheme.onSurface else FinoteTheme.colors.fill)
                .selectable(selected = selected, role = Role.Button, onClick = onClick)
                .padding(horizontal = FinoteTheme.spacing.md, vertical = FinoteTheme.spacing.sm)
                // The icon is taller than a text line below font scale 1: one content height keeps every chip equal.
                .heightIn(min = FinoteTheme.sizes.iconSm),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(FinoteTheme.sizes.iconSm),
                tint = contentColor,
            )
        }
        Text(text = text, color = contentColor, style = FinoteTheme.typography.material.labelLarge)
    }
}

@FinotePreviews
@Composable
private fun FinoteChipPreview() {
    FinotePreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteChip(text = "Food", selected = true, onClick = {}, iconRes = R.drawable.ic_restaurant)
            FinoteChip(text = "Work", selected = false, onClick = {}, iconRes = R.drawable.ic_work)
            FinoteChip(text = "All", selected = false, onClick = {})
        }
    }
}
