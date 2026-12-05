package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * `md` padding for non-row content (text, a field, a button) inside a [FinoteSection] card.
 * The card's own padding is zero.
 */
@Composable
fun FinoteCardInset(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.padding(FinoteTheme.spacing.md)) { content() }
}

@FinotePreviews
@Composable
private fun FinoteCardInsetPreview() {
    FinotePreviewSurface {
        FinoteSection(title = "Notes") {
            FinoteCardInset { Text(text = "Plain text in a list card") }
        }
    }
}
