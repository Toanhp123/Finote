package io.github.toanhp123.finote.domain.budget

import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import java.time.YearMonth

/** Holds or fails the budget read of one month, so a test decides which answer comes first. */
internal class GatedBudgets(
    private val inner: BudgetRepository,
) : BudgetRepository by inner {
    val gates = mutableMapOf<YearMonth, CompletableDeferred<Unit>>()
    val failures = mutableMapOf<YearMonth, Throwable>()
    var subscriptions = 0

    override fun observeUpTo(month: YearMonth): Flow<List<Budget>> =
        inner
            .observeUpTo(month)
            .onStart {
                subscriptions++
                gates[month]?.await()
            }.onEach { _ -> failures[month]?.let { error -> throw error } }
}
