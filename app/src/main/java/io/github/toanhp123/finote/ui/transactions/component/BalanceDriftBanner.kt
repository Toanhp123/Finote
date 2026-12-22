package io.github.toanhp123.finote.ui.transactions.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

// From here the button leaves the text no room beside it.
private const val STACK_FONT_SCALE = 1.5f

/**
 * Says the account's balance may differ from the bank's, without an amount. [onReconcile] asks for the real balance.
 * [otherCount] other accounts drift too; above zero the banner says so under the message. For a card ([isCard]) it
 * speaks of the debt and points to the credit limit: with a wrong limit the drift comes back on every notification.
 */
@Composable
fun BalanceDriftBanner(
    accountName: String,
    onReconcile: () -> Unit,
    modifier: Modifier = Modifier,
    otherCount: Int = 0,
    isCard: Boolean = false,
) {
    val message = if (isCard) R.string.balance_drift_card_message else R.string.balance_drift_message
    val adjust = if (isCard) R.string.balance_drift_card_adjust else R.string.balance_drift_adjust
    val adjustDescription = if (isCard) R.string.balance_drift_card_adjust_cd else R.string.balance_drift_adjust_cd
    val reconcileDescription = stringResource(adjustDescription, accountName)
    val gap = FinoteTheme.spacing.md
    FinoteCard(modifier = modifier.fillMaxWidth()) {
        if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                DriftText(message, accountName, otherCount)
                AdjustButton(adjust, reconcileDescription, onReconcile)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                DriftText(message, accountName, otherCount, Modifier.weight(1f))
                AdjustButton(adjust, reconcileDescription, onReconcile)
            }
        }
    }
}

@Composable
private fun DriftText(
    @StringRes message: Int,
    accountName: String,
    otherCount: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        Text(
            text = stringResource(message, accountName),
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.body,
        )
        if (otherCount > 0) {
            Text(
                text = pluralStringResource(R.plurals.balance_drift_others, otherCount, otherCount),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.caption,
            )
        }
    }
}

@Composable
private fun AdjustButton(
    @StringRes text: Int,
    description: String,
    onClick: () -> Unit,
) {
    FinoteButton(
        text = stringResource(text),
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
        style = FinoteButtonStyle.Secondary,
    )
}
