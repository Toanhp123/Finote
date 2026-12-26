package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.ui.common.format.AccountListItem
import io.github.toanhp123.finote.ui.common.format.groupAccounts
import io.github.toanhp123.finote.ui.common.format.nextDueDates
import java.time.LocalDate

/** One card of the account row. */
sealed interface AccountTile {
    data class Single(
        val account: Account,
        val dueDate: LocalDate?,
    ) : AccountTile {
        // Balances must never reach a log or crash report.
        override fun toString() = "Single(id=${account.id})"
    }

    data class Bank(
        val packageName: String,
        val bankName: String,
        val count: Int,
        val total: Long,
    ) : AccountTile {
        override fun toString() = "Bank(packageName=$packageName, count=$count)"
    }
}

/**
 * The cards of the usable [accounts], in `sortOrder`. Accounts of one bank share a card with their total; a credit card
 * never joins it and has its own, with its next due date on or after [today].
 */
fun accountTiles(
    accounts: List<Account>,
    bankNames: Map<String, String>,
    today: LocalDate,
): List<AccountTile> {
    val (cards, others) = accounts.filter { it.isUsable }.partition { it.type == AccountType.CREDIT_CARD }
    val dueDates = nextDueDates(cards, today)
    return (groupAccounts(others, bankNames) + cards.map { AccountListItem.Single(it) })
        .sortedBy { it.sortOrder }
        .map { item ->
            when (item) {
                is AccountListItem.Single -> {
                    AccountTile.Single(item.account, dueDates[item.account.id])
                }

                is AccountListItem.Group -> {
                    // A group of usable accounts without a card always has a total.
                    AccountTile.Bank(item.packageName, item.bankName, item.members.size, item.total ?: 0)
                }
            }
        }
}
