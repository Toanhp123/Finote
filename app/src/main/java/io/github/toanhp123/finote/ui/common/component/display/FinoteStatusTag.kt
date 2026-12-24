package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** A small amber label for something that still waits for the user, such as money to be paid back. Not a button. */
@Composable
fun FinoteStatusTag(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = FinoteTheme.colors.warning
    // No vertical padding: under the amount of a row the tag must fit in the height of the second line.
    Text(
        text = text,
        color = colors.onContainer,
        style = FinoteTheme.typography.caption,
        maxLines = 1,
        modifier =
            modifier
                .background(colors.container, FinoteTheme.shapes.full)
                .padding(horizontal = FinoteTheme.spacing.sm),
    )
}

@FinotePreviews
@Composable
private fun FinoteStatusTagPreview() {
    FinotePreviewSurface { FinoteStatusTag("Pending") }
}
