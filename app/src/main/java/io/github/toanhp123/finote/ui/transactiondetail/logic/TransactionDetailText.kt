package io.github.toanhp123.finote.ui.transactiondetail.logic

import android.content.res.Resources
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle

/** The name a transaction goes by, on its sheet and in the trash: the category, or the type. */
fun Resources.transactionTitle(
    transaction: Transaction,
    categoriesById: Map<String, Category>,
): String =
    transaction.categoryId
        ?.let(categoriesById::get)
        ?.let { displayName(it.name, it.nameKey) }
        ?: getString(transaction.type.fallbackTitle())

/** The name of the account [id], live or in the trash. */
fun Resources.accountName(
    accountsById: Map<String, Account>,
    id: String,
): String =
    accountsById[id]?.let { displayName(it.name, it.nameKey) } ?: getString(R.string.transactions_deleted_account)
