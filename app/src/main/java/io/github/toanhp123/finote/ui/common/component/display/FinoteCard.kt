package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** A rounded surface. With [onClick] it shows a ripple while pressed. [contentPadding] insets [content]. */
@Composable
fun FinoteCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = FinoteTheme.spacing.md,
    content: @Composable ColumnScope.() -> Unit,
) {
    val press =
        if (onClick == null) {
            Modifier
        } else {
            Modifier.clickable(
                role = Role.Button,
                onClick = onClick,
            )
        }
    Column(
        modifier =
            modifier
                .clip(FinoteTheme.shapes.lg)
                .background(FinoteTheme.colors.card)
                .hairlineBorder(FinoteTheme.shapes.lg)
                .then(press)
                .padding(contentPadding),
        content = content,
    )
}

@FinotePreviews
@Composable
private fun FinoteCardPreview() {
    FinotePreviewSurface {
        Column {
            FinoteCard { Text(text = "Card") }
            FinoteCard(onClick = {}) { Text(text = "Clickable card") }
        }
    }
}
