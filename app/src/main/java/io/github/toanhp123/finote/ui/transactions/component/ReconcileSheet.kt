package io.github.toanhp123.finote.ui.transactions.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.ui.cashentry.component.AmountDisplay
import io.github.toanhp123.finote.ui.cashentry.component.CashKeypad
import io.github.toanhp123.finote.ui.cashentry.logic.AmountExpression
import io.github.toanhp123.finote.ui.cashentry.logic.AmountResult
import io.github.toanhp123.finote.ui.cashentry.logic.CalcKey
import io.github.toanhp123.finote.ui.cashentry.logic.valueOrNull
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.inputFromBalance
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.logic.reconcileBalance
import io.github.toanhp123.finote.ui.transactions.logic.reconcileDifference

/**
 * Asks for the real balance of [account] (null hides the sheet) and shows how far it is from the app's. The amount is
 * typed on the cash-entry keypad; Save sends it, the app never computes an adjustment by itself. A credit card shows
 * and takes its debt, and [onSubmit] still gets the signed balance.
 */
@Composable
fun ReconcileSheet(
    account: Account?,
    onSubmit: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    // The sheet keeps its content while it slides out; the typed text is cleared once it is hidden.
    val shownAccount = rememberLastNonNull(account)
    var expression by rememberSaveable { mutableStateOf("") }
    val result = remember(expression) { AmountExpression.evaluate(expression) }
    // A real balance of zero is valid, so an unfinished result is not an error; only an empty field blocks Save.
    val actual = shownAccount?.let { reconcileBalance(result.valueOrNull(), it.type) }
    // The user types or confirms an amount here: it stays readable.
    AmountsAlwaysShown {
        FinoteBottomSheet(
            isVisible = account != null,
            onDismiss = onDismiss,
            // A card is typed as its debt: a "real balance" title would invite the opposite sign.
            title =
                stringResource(
                    if (shownAccount?.type == AccountType.CREDIT_CARD) {
                        R.string.account_card_debt
                    } else {
                        R.string.reconcile_title
                    },
                ),
            onDismissComplete = { expression = "" },
            footer = { Buttons(actual, onSubmit, onDismiss) },
        ) {
            shownAccount?.let {
                ReconcileContent(
                    account = it,
                    expression = expression,
                    result = result,
                    onKey = { key -> expression = AmountExpression.press(expression, key) },
                )
            }
        }
    }
}

@Composable
private fun ReconcileContent(
    account: Account,
    expression: String,
    result: AmountResult,
    onKey: (CalcKey) -> Unit,
) {
    // The name, the amounts and the keypad are three fields of one form, so they sit `lg` apart.
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
        Text(
            text = displayName(account.name, account.nameKey),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.body,
        )
        Amounts(account, expression, result)
        CashKeypad(onKey = onKey)
    }
}

@Composable
private fun Amounts(
    account: Account,
    expression: String,
    result: AmountResult,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        LabeledMoney(R.string.reconcile_in_app, inputFromBalance(account.currentBalance, account.type))
        // A field label and its control sit `xs` apart.
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            Text(
                text =
                    stringResource(
                        if (account.type == AccountType.CREDIT_CARD) {
                            R.string.reconcile_debt_field
                        } else {
                            R.string.reconcile_field
                        },
                    ),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.fieldLabel,
            )
            AmountDisplay(
                expression = expression,
                result = result,
                kind = MoneyKind.Neutral,
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
                reserveExpressionLine = false,
            )
        }
        reconcileDifference(result.valueOrNull(), account.currentBalance, account.type)
            ?.let { LabeledMoney(R.string.reconcile_difference, it) }
    }
}

@Composable
private fun Buttons(
    actual: Long?,
    onSubmit: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
    ) {
        FinoteButton(
            text = stringResource(R.string.action_cancel),
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
            style = FinoteButtonStyle.Secondary,
        )
        FinoteButton(
            text = stringResource(R.string.cash_entry_save),
            onClick = { actual?.let(onSubmit) },
            modifier = Modifier.weight(1f),
            enabled = actual != null,
        )
    }
}

@Composable
private fun LabeledMoney(
    @StringRes labelRes: Int,
    amount: Long,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(labelRes),
            modifier = Modifier.weight(1f),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.body,
        )
        MoneyText(amount = amount, kind = MoneyKind.Neutral)
    }
}
