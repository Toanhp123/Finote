package io.github.toanhp123.finote.ui.transactiondetail.logic

import android.content.res.Resources
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.ui.common.format.displayName

/** The name of the account [id], live or in the trash. */
fun Resources.accountName(
    accountsById: Map<String, Account>,
    id: String,
): String =
    accountsById[id]?.let { displayName(it.name, it.nameKey) } ?: getString(R.string.transactions_deleted_account)
