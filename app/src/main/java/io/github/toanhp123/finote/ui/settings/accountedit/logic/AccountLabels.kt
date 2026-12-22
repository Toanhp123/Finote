package io.github.toanhp123.finote.ui.settings.accountedit.logic

import androidx.annotation.StringRes
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.IdentifierKind

@StringRes
fun IdentifierKind.labelRes(): Int =
    when (this) {
        IdentifierKind.ACCOUNT -> R.string.account_edit_kind_account
        IdentifierKind.CARD -> R.string.account_edit_kind_card
        IdentifierKind.WALLET -> R.string.account_edit_kind_wallet
    }

@StringRes
fun AccountType.labelRes(): Int =
    when (this) {
        AccountType.BANK -> R.string.account_type_bank
        AccountType.CREDIT_CARD -> R.string.account_type_credit_card
        AccountType.WALLET -> R.string.account_type_wallet
        AccountType.CASH -> R.string.account_type_cash
        AccountType.SAVINGS -> R.string.account_type_savings
    }
