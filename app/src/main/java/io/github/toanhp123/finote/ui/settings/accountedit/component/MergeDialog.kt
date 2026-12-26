package io.github.toanhp123.finote.ui.settings.accountedit.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountedit.MergeQuestion

@Composable
fun MergeDialog(
    question: MergeQuestion,
    isVisible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val (source, target, count) = question
    // The user confirms a merge by these amounts: they stay readable.
    AmountsAlwaysShown {
        FinoteDialog(
            isVisible = isVisible,
            title =
                stringResource(
                    R.string.accounts_merge_dialog_title,
                    displayName(source.name, source.nameKey),
                    displayName(target.name, target.nameKey),
                ),
            text = mergeText(source, count, question.droppedStart),
            onDismiss = onDismiss,
            confirmText = stringResource(R.string.accounts_merge_confirm),
            onConfirm = onConfirm,
            isDestructive = true,
            content = { MergeBalances(source, target) },
        )
    }
}

/** The move count, plus the warning when the merge drops the source's start balance. */
@Composable
private fun mergeText(
    source: Account,
    count: Int,
    droppedStart: Long?,
): String {
    val moves = pluralStringResource(R.plurals.accounts_merge_dialog_text, count, count)
    if (droppedStart == null) return moves
    val amount = moneyString(droppedStart, MoneyKind.Neutral)
    val warning =
        stringResource(R.string.accounts_merge_drops_start, amount, displayName(source.name, source.nameKey))
    return "$moves\n\n$warning"
}

/** Both balances, so the user sees what each side holds before the merge. */
@Composable
private fun MergeBalances(
    source: Account,
    target: Account,
) {
    // The rows escape the dialog padding, then indent so their titles line up with the dialog text.
    val rowIndent = FinoteTheme.spacing.xl - FinoteTheme.spacing.md
    FinoteRowList(
        items = listOf(source, target),
        modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.xl),
        hasLeading = false,
        indent = { rowIndent },
        endIndent = rowIndent,
    ) { account ->
        FinoteListRow(
            title = displayName(account.name, account.nameKey),
            trailing = { MoneyText(amount = account.currentBalance, kind = MoneyKind.Neutral) },
            indent = rowIndent,
            endIndent = rowIndent,
        )
    }
}
