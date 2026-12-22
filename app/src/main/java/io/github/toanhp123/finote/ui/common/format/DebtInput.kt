package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.domain.account.model.AccountType

/** The signed balance that a number typed for [type] means: a card field holds the debt, so any sign is flipped. */
fun balanceFromInput(
    value: Long,
    type: AccountType,
): Long = if (type == AccountType.CREDIT_CARD) Math.negateExact(value) else value

/** What the field of [type] shows for a signed [balance]. */
fun inputFromBalance(
    balance: Long,
    type: AccountType,
): Long = balanceFromInput(balance, type)
