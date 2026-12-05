package io.github.toanhp123.finote.ui.common.component.display

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A leading icon for a [FinoteListRow], centered in an avatar-size box. Every leading slot of a list is as wide as a
 * category tile, so the titles line up and [FinoteListDivider] starts where they do.
 */
@Composable
fun FinoteRowIcon(
    @DrawableRes iconRes: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(FinoteTheme.sizes.avatar), contentAlignment = Alignment.Center) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(FinoteTheme.sizes.iconMd),
            tint = tint,
        )
    }
}

@FinotePreviews
@Composable
private fun FinoteRowIconPreview() {
    FinotePreviewSurface {
        Row {
            FinoteRowIcon(R.drawable.ic_add, FinoteTheme.scheme.primary)
            FinoteRowIcon(R.drawable.ic_swap_vert, FinoteTheme.scheme.onSurfaceVariant)
        }
    }
}
