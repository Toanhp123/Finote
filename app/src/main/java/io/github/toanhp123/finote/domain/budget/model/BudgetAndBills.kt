package io.github.toanhp123.finote.domain.budget.model

import io.github.toanhp123.finote.domain.recurring.model.RecurringMonth

/**
 * The budget month and the recurring month of one day, computed from the same rows of the ledger. A null [budget] or
 * [recurring] is a failed read.
 */
data class BudgetAndBills(
    val budget: BudgetMonth?,
    val recurring: RecurringMonth?,
)
