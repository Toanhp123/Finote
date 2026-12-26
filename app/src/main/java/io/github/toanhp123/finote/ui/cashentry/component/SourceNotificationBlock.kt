package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.SourceText
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val COLLAPSED_LINES = 1
private const val EXPANDED_LINES = 8

/**
 * The original notification above the from-log form, so the user can check amount, card digits and direction. One
 * line of the title and of the text until the card is tapped; a tap shows up to [expandedLines] of each, another tap
 * folds it again. The raw text holds amounts, so while they are hidden only a note shows and nothing unfolds.
 */
@Composable
fun SourceNotificationBlock(
    source: SourceText,
    modifier: Modifier = Modifier,
    expandedLines: Int = EXPANDED_LINES,
) {
    val isHidden = LocalAmountsHidden.current
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val lines = if (isExpanded) expandedLines else COLLAPSED_LINES
    val toggle = if (isExpanded) R.string.cash_entry_source_collapse else R.string.cash_entry_source_expand
    val state =
        stringResource(if (isExpanded) R.string.cash_entry_source_expanded else R.string.cash_entry_source_collapsed)
    val muted = FinoteTheme.scheme.onSurfaceVariant
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(FinoteTheme.shapes.lg)
                .background(FinoteTheme.colors.fill)
                // Before the padding, so the whole surface is the touch target.
                .then(
                    if (isHidden) {
                        Modifier
                    } else {
                        Modifier
                            .clickable(role = Role.Button) { isExpanded = !isExpanded }
                            .semantics { stateDescription = state }
                    },
                ).padding(FinoteTheme.spacing.md)
                .animateContentSize(FinoteTheme.motion.standardSize),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.cash_entry_source_title),
            color = muted,
            style = FinoteTheme.typography.sectionLabel,
        )
        if (isHidden) {
            Text(
                text = stringResource(R.string.notification_text_hidden),
                color = muted,
                style = FinoteTheme.typography.caption,
            )
            return@Column
        }
        if (source.title.isNotBlank()) {
            Text(
                text = source.title,
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.rowTitle,
                maxLines = lines,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = source.content,
            color = muted,
            style = FinoteTheme.typography.caption,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(toggle),
            color = FinoteTheme.scheme.primary,
            style = FinoteTheme.typography.caption,
        )
    }
}
