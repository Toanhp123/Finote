package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A text link: [text] in `primary` with a chevron as tall as the text. It lays out at its visual size, with no minimum
 * size of its own: the 48dp touch target is Compose's own minimum touch target, as for `FinoteChip`.
 */
@Composable
fun FinoteTextLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = FinoteTheme.typography.caption
    Row(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, color = FinoteTheme.scheme.primary, style = style)
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(with(LocalDensity.current) { style.lineHeight.toDp() }),
            tint = FinoteTheme.scheme.primary,
        )
    }
}

@FinotePreviews
@Composable
private fun FinoteTextLinkPreview() {
    FinotePreviewSurface { FinoteTextLink(text = "Budget", onClick = {}) }
}
