package io.github.toanhp123.finote.ui

import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.time.LocalDate

/** One bill still due on [dates], for the previews of the budget and Overview. */
fun previewBill(
    name: String,
    amount: Long,
    vararg dates: LocalDate,
) = DueBill(
    plan =
        RecurringPlan(
            id = name,
            name = name,
            amount = amount,
            type = TransactionType.EXPENSE,
            accountId = "a",
            toAccountId = null,
            categoryId = null,
            merchantName = null,
            frequency = RecurrenceFrequency.MONTHLY,
            intervalCount = 1,
            startDate = dates.first(),
            nextDueDate = dates.first(),
            shouldAutoCreate = false,
            autoWriteFrom = dates.first(),
            remindDaysBefore = 0,
            isActive = true,
            createdAt = 0,
            updatedAt = 0,
        ),
    dates = dates.toList(),
)
