package io.github.toanhp123.finote.domain.search.model

import io.github.toanhp123.finote.domain.report.model.IncomeExpense
import io.github.toanhp123.finote.domain.transaction.model.TransactionDay

/** Matching rows by local day, newest first, and their income and expense by the report rules. */
data class SearchResult(
    val days: List<TransactionDay>,
    val totals: IncomeExpense,
) {
    override fun toString() = "SearchResult(days=${days.size})"
}
