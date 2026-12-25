package io.github.toanhp123.finote.ui.budget.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.budget.BudgetIntent
import io.github.toanhp123.finote.ui.budget.BudgetMenuRequest
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteContextMenu
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteMenuItem
import io.github.toanhp123.finote.ui.common.rememberLastNonNull

/** The actions of one budget row. A null [request] closes the menu; [onDismiss] asks for that. */
@Composable
fun BudgetRowMenu(
    request: BudgetMenuRequest?,
    onIntent: (BudgetIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    // The menu keeps its row while it leaves.
    val shown = rememberLastNonNull(request) ?: return
    FinoteContextMenu(
        isVisible = request != null,
        source = shown.source,
        items =
            listOf(
                FinoteMenuItem(
                    iconRes = R.drawable.ic_edit,
                    label = stringResource(R.string.action_edit),
                    onClick = {
                        onDismiss()
                        onIntent(BudgetIntent.EditClicked(shown.budgetId))
                    },
                ),
                FinoteMenuItem(
                    iconRes = R.drawable.ic_delete,
                    label = stringResource(R.string.action_delete),
                    onClick = {
                        onDismiss()
                        onIntent(BudgetIntent.DeleteClicked(shown.budgetId))
                    },
                    isDestructive = true,
                ),
            ),
        onDismiss = onDismiss,
    )
}
