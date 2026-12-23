package io.github.toanhp123.finote.ui.settings.trash.logic

import android.content.res.Resources
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.trash.model.Restored
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle

/** The name an item goes by, on its row and on its sheet. */
fun Resources.trashTitle(
    item: TrashItem,
    categoriesById: Map<String, Category>,
): String =
    when (item) {
        is TrashItem.DeletedTransaction -> {
            item.transaction.categoryId
                ?.let(categoriesById::get)
                ?.let { displayName(it.name, it.nameKey) }
                ?: getString(item.transaction.type.fallbackTitle())
        }

        is TrashItem.DeletedAccount -> {
            displayName(item.account.name, item.account.nameKey)
        }

        is TrashItem.DeletedTag -> {
            item.tag.name
        }
    }

/** The name of the account [id], live or in the trash. */
fun Resources.accountName(
    accountsById: Map<String, Account>,
    id: String,
): String =
    accountsById[id]?.let { displayName(it.name, it.nameKey) } ?: getString(R.string.transactions_deleted_account)

/** One message per restore: what came back, then a sentence for each thing that also happened. */
fun Resources.restoredMessage(result: Restored): String {
    fun sentence(
        id: Int,
        count: Int,
    ) = if (count > 0) getQuantityString(id, count, count) else null

    return listOfNotNull(
        sentence(R.plurals.trash_done, result.count) ?: getString(R.string.trash_done_none),
        sentence(R.plurals.trash_done_accounts, result.extraAccounts),
        sentence(R.plurals.trash_done_refunds, result.unlinkedRefunds),
        sentence(R.plurals.trash_done_tags, result.skippedTags),
    ).joinToString(" ")
}
