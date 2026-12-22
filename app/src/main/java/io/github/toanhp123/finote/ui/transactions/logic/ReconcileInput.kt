package io.github.toanhp123.finote.ui.transactions.logic

import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.ui.common.format.balanceFromInput
import io.github.toanhp123.finote.ui.common.format.inputFromBalance

/**
 * The signed balance the reconcile sheet of [type] submits for the typed [value]. Null with nothing typed, or for a
 * card value that has no negation.
 */
fun reconcileBalance(
    value: Long?,
    type: AccountType,
): Long? =
    if (value == null || (type == AccountType.CREDIT_CARD && value == Long.MIN_VALUE)) {
        null
    } else {
        balanceFromInput(value, type)
    }

/**
 * The typed figure minus the app's, in the field's own terms: for a card it is debt, so positive means the bank shows
 * more debt than the app. Null with nothing typed or when it overflows Long.
 */
fun reconcileDifference(
    value: Long?,
    appBalance: Long,
    type: AccountType,
): Long? {
    val actual = reconcileBalance(value, type) ?: return null
    val difference = actual - appBalance
    // The sign bits show an overflow: the operands differ in sign and the result's sign is not the minuend's.
    val overflowed = ((actual xor appBalance) and (actual xor difference)) < 0
    // Long.MIN_VALUE has no negation, and formatMoney refuses it.
    return if (overflowed || difference == Long.MIN_VALUE) null else inputFromBalance(difference, type)
}
