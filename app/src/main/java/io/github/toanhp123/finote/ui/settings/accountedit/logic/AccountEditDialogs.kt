package io.github.toanhp123.finote.ui.settings.accountedit.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier

/** True when removing a masked number would leave a bank account with none, so a new account may appear later. */
fun isLastIdentifier(
    account: Account,
    identifiers: List<AccountIdentifier>,
): Boolean = account.bankPackageName != null && identifiers.size <= 1
