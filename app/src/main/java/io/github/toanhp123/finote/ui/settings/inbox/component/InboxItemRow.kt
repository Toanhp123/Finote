package io.github.toanhp123.finote.ui.settings.inbox.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatShortDateTime
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.inbox.logic.InboxActions
import io.github.toanhp123.finote.ui.settings.inbox.logic.inboxActionsOf
import java.time.ZoneId

/**
 * One inbox item: bank name, the amount when a rule read one, the title and the time. Tapping the card books it.
 * The buttons are the actions [inboxActionsOf] allows for [item].
 */
@Composable
fun InboxItemRow(
    item: FailedInboxItem,
    bankName: String,
    onBook: () -> Unit,
    onDismiss: () -> Unit,
    onAd: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = inboxActionsOf(item)
    val locale = LocalConfiguration.current.locales[0]
    val time = remember(item.postTime, locale) { formatShortDateTime(item.postTime, ZoneId.systemDefault(), locale) }
    val muted = FinoteTheme.scheme.onSurfaceVariant
    // The card pads `md` on three sides. Under a Ghost button it pads nothing: the button's 48dp target already
    // leaves more than `md` under its label. A filled Restore button shows its edge, so `md` stays under it.
    val bottom = if (actions.isRestorable) FinoteTheme.spacing.md else FinoteTheme.spacing.none
    FinoteCard(
        modifier = modifier.fillMaxWidth(),
        onClick = if (actions.isBookable) onBook else null,
        contentPadding = FinoteTheme.spacing.none,
    ) {
        // D3: the text lines are one block (`xs`); the buttons are another element of the card (`sm`).
        Column(
            modifier =
                Modifier.padding(
                    start = FinoteTheme.spacing.md,
                    top = FinoteTheme.spacing.md,
                    end = FinoteTheme.spacing.md,
                    bottom = bottom,
                ),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
                ) {
                    Text(
                        text = bankName,
                        modifier = Modifier.weight(1f),
                        color = muted,
                        style = FinoteTheme.typography.caption,
                    )
                    item.parsed?.takeIf { it.amount > 0 }?.let {
                        MoneyText(
                            amount = it.amount,
                            kind = moneyKindOf(it.type),
                        )
                    }
                }
                Text(
                    // The raw bank text holds amounts.
                    text =
                        if (LocalAmountsHidden.current) {
                            stringResource(R.string.notification_text_hidden)
                        } else {
                            item.title.ifBlank { item.content }
                        },
                    color = FinoteTheme.scheme.onSurface,
                    style = FinoteTheme.typography.rowTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(text = time, color = muted, style = FinoteTheme.typography.caption)
            }
            InboxActions(actions, onDismiss, onAd, onRestore)
        }
    }
}

// A Ghost button pads its text by `lg`, so moving the row left by the card's `md` padding puts the button flush with
// the card's inner edge: the ripple stays inside the card. The text lands 4dp right of the title; that is accepted.
@Composable
private fun InboxActions(
    actions: InboxActions,
    onDismiss: () -> Unit,
    onAd: () -> Unit,
    onRestore: () -> Unit,
) {
    val gap = Arrangement.spacedBy(FinoteTheme.spacing.sm)
    val startsWithGhost = actions.isDismissible || actions.isAdCandidate
    FlowRow(
        modifier = if (startsWithGhost) Modifier.offset(x = -FinoteTheme.spacing.md) else Modifier,
        horizontalArrangement = gap,
        verticalArrangement = gap,
    ) {
        if (actions.isDismissible) {
            FinoteButton(
                text = stringResource(R.string.inbox_action_dismiss),
                onClick = onDismiss,
                style = FinoteButtonStyle.Ghost,
            )
        }
        if (actions.isAdCandidate) {
            FinoteButton(
                text = stringResource(R.string.inbox_action_ad),
                onClick = onAd,
                style = FinoteButtonStyle.Ghost,
            )
        }
        if (actions.isRestorable) {
            FinoteButton(
                text = stringResource(R.string.inbox_action_restore),
                onClick = onRestore,
                style = FinoteButtonStyle.Secondary,
            )
        }
    }
}

private fun moneyKindOf(type: TransactionType) =
    when (type) {
        TransactionType.INCOME, TransactionType.REFUND -> MoneyKind.Income
        TransactionType.EXPENSE -> MoneyKind.Expense
        TransactionType.TRANSFER -> MoneyKind.Transfer
        TransactionType.ADJUSTMENT -> MoneyKind.Neutral
    }
