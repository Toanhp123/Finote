package io.github.toanhp123.finote.ui.common.component.control

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.hairlineBorder
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A floating action button: an icon and a text on a tinted surface, with no shadow. It is at least [fabHeight] tall
 * and grows with the font scale; the text may wrap. The icon is decoration, so the text names the button.
 */
@Composable
fun FinoteFab(
    text: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = FinoteTheme.scheme.onPrimaryContainer
    Row(
        // The clip comes first so the ripple of `clickable` follows the shape.
        modifier =
            modifier
                .defaultMinSize(minHeight = FinoteTheme.sizes.fabHeight)
                .clip(FinoteTheme.shapes.md)
                .background(FinoteTheme.scheme.primaryContainer)
                .hairlineBorder(FinoteTheme.shapes.md)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = FinoteTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(FinoteTheme.sizes.iconMd),
            tint = contentColor,
        )
        Text(text = text, color = contentColor, style = FinoteTheme.typography.material.labelLarge)
    }
}

@FinotePreviews
@Composable
private fun FinoteFabPreview() {
    FinotePreviewSurface {
        FinoteFab(text = "Add expense", iconRes = R.drawable.ic_add, onClick = {})
    }
}
