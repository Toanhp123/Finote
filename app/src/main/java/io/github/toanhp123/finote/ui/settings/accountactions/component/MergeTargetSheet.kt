package io.github.toanhp123.finote.ui.settings.accountactions.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsIntent
import io.github.toanhp123.finote.ui.settings.accountactions.AccountQuestion

/** The accounts the asked one could merge into. A null [picker] hides the sheet; it keeps its rows while it leaves. */
@Composable
fun MergeTargetSheet(
    picker: AccountQuestion.MergeTarget?,
    onIntent: (AccountActionsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = rememberLastNonNull(picker)
    // The user confirms a merge by these balances: they stay readable.
    AmountsAlwaysShown {
        FinoteBottomSheet(
            isVisible = picker != null,
            modifier = modifier,
            onDismiss = { onIntent(AccountActionsIntent.QuestionDismissed) },
            title = stringResource(R.string.accounts_merge_into),
        ) {
            // The rows escape the sheet padding, then indent so their titles sit at the sheet content edge.
            val rowIndent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
            FinoteRowList(
                items = shown?.targets.orEmpty(),
                modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
                hasLeading = false,
                indent = { rowIndent },
                endIndent = rowIndent,
            ) { target ->
                FinoteListRow(
                    title = displayName(target.name, target.nameKey),
                    trailing = { MoneyText(amount = target.currentBalance, kind = MoneyKind.Neutral) },
                    onClick = { onIntent(AccountActionsIntent.MergeTargetPicked(target.id)) },
                    indent = rowIndent,
                    endIndent = rowIndent,
                )
            }
        }
    }
}
