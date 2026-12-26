package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextLink
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A [FinoteSectionHeading] with a [FinoteCard] under it.
 * The card has no padding so rows span it; put non-row content in [FinoteCardInset].
 */
@Composable
fun FinoteSection(
    title: String,
    modifier: Modifier = Modifier,
    action: SectionAction? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        FinoteSectionHeading(title, action = action)
        FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) { content() }
    }
}

/**
 * The heading row of a section, for a block that draws its own surfaces under it, such as a row of cards. The title is
 * announced as a heading. An [action] adds a link-like label with a chevron at the end of the row; it is as tall as the
 * label, so the row does not grow, and it relies on Compose's own minimum touch target like `FinoteChip`.
 */
@Composable
fun FinoteSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    action: SectionAction? = null,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.sectionLabel,
        )
        if (action != null) {
            FinoteTextLink(action.label, action.onClick, Modifier.padding(start = FinoteTheme.spacing.sm))
        }
    }
}

/** The link-like button at the end of a [FinoteSection] heading. */
data class SectionAction(
    val label: String,
    val onClick: () -> Unit,
)

@FinotePreviews
@Composable
private fun FinoteSectionPreview() {
    FinotePreviewSurface {
        FinoteSection(title = "Accounts", action = SectionAction("Budget") {}) { Text(text = "Body") }
    }
}
