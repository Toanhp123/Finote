package io.github.toanhp123.finote.ui.overview

import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import java.time.LocalDate
import java.time.YearMonth

// Test fixtures for the attention block: made-up names and amounts only.
internal fun attentionCategory(
    id: String,
    name: String,
) = Category(
    id = id,
    name = name,
    nameKey = null,
    icon = "restaurant",
    color = 0xFFE53935.toInt(),
    type = CategoryType.EXPENSE,
    parentId = null,
    isSystemDefault = false,
    isHidden = false,
    sortOrder = 0,
    createdAt = 0,
    updatedAt = 0,
    deletedAt = null,
)

// 1.000.000 available; 900.000 spent reads as a warning, 1.200.000 as over.
internal fun attentionStatus(
    categoryId: String,
    month: YearMonth = YearMonth.of(2026, 11),
    state: BudgetState = BudgetState.WARNING,
    spent: Long = 900_000,
) = BudgetStatus(
    budget = testBudget("b-$categoryId", month, categoryId = categoryId),
    spent = spent,
    carry = 0,
    available = 1_000_000,
    state = state,
    percent = (spent / 10_000).toInt(),
)

internal fun attentionQuestion(
    name: String = "Internet",
    daysLate: Int = 3,
    amount: Long = 220_000,
): PeriodItem {
    val due = LocalDate.of(2026, 11, 15).minusDays(daysLate.toLong())
    return PeriodItem(testPlan(id = name, name = name, amount = amount), testPeriod(due, planId = name), daysLate)
}
