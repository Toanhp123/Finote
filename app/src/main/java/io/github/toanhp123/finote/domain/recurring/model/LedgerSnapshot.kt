package io.github.toanhp123.finote.domain.recurring.model

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.transaction.model.Transaction

/**
 * Live rows, live accounts, every recurring period and every plan as one state of the database held them, so a write
 * to several of them is in all or none. A null [plans] is a failed read of the plans alone.
 */
data class LedgerSnapshot(
    val rows: List<Transaction>,
    val periods: List<RecurringPeriod>,
    val accounts: List<Account>,
    val plans: List<RecurringPlan>?,
) {
    override fun toString() =
        "LedgerSnapshot(rows=${rows.size}, periods=${periods.size}, accounts=${accounts.size}, plans=${plans?.size})"
}
