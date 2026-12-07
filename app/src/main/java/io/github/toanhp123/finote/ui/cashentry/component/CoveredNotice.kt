package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** Says that a balance adjustment already includes the notification, and offers to dismiss it from the inbox. */
@Composable
fun CoveredNotice(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(FinoteTheme.shapes.lg)
                .background(FinoteTheme.colors.fill)
                .padding(FinoteTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.cash_entry_covered_text),
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.material.bodyMedium,
        )
        FinoteButton(
            text = stringResource(R.string.inbox_action_dismiss),
            onClick = onDismiss,
            style = FinoteButtonStyle.Ghost,
            enabled = enabled,
        )
    }
}
