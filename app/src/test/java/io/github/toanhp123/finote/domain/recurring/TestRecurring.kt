package io.github.toanhp123.finote.domain.recurring

import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.time.LocalDate
import java.time.ZoneId

// Test fixtures: every field has a default so call sites name only what matters.
@Suppress("LongParameterList") // why: test fixture
internal fun testPlan(
    id: String = "plan",
    name: String = "Rent",
    amount: Long = 1_000_000,
    type: TransactionType = TransactionType.EXPENSE,
    accountId: String = "cash",
    toAccountId: String? = null,
    categoryId: String? = null,
    merchantName: String? = null,
    frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
    interval: Int = 1,
    start: LocalDate = LocalDate.of(2027, 1, 1),
    nextDue: LocalDate = start,
    shouldAutoCreate: Boolean = false,
    autoWriteFrom: LocalDate = start,
    remindDaysBefore: Int = 1,
    isActive: Boolean = true,
    createdAt: Long = 1L,
    updatedAt: Long = 1L,
) = RecurringPlan(
    id = id,
    name = name,
    amount = amount,
    type = type,
    accountId = accountId,
    toAccountId = toAccountId,
    categoryId = categoryId,
    merchantName = merchantName,
    frequency = frequency,
    intervalCount = interval,
    startDate = start,
    nextDueDate = nextDue,
    shouldAutoCreate = shouldAutoCreate,
    autoWriteFrom = autoWriteFrom,
    remindDaysBefore = remindDaysBefore,
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

@Suppress("LongParameterList") // why: test fixture
internal fun testPeriod(
    dueDate: LocalDate,
    status: PeriodStatus = PeriodStatus.OPEN,
    planId: String = "plan",
    id: String = "$planId-$dueDate",
    transactionId: String? = null,
    isWriteBlocked: Boolean = false,
    rejectedTransactionIds: Set<String> = emptySet(),
    remindedAt: Long? = null,
    askedAt: Long? = null,
    createdAt: Long = 1L,
    updatedAt: Long = 1L,
) = RecurringPeriod(
    id = id,
    planId = planId,
    dueDate = dueDate,
    status = status,
    transactionId = transactionId,
    isWriteBlocked = isWriteBlocked,
    rejectedTransactionIds = rejectedTransactionIds,
    remindedAt = remindedAt,
    askedAt = askedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal val testZone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

/** A ledger row at noon of [date] in [testZone], unless [at] gives the instant. */
@Suppress("LongParameterList") // why: test fixture
internal fun testRow(
    date: LocalDate,
    id: String = "row",
    amount: Long = 1_000_000,
    type: TransactionType = TransactionType.EXPENSE,
    accountId: String = "cash",
    toAccountId: String? = null,
    at: Long =
        date
            .atTime(12, 0)
            .atZone(testZone)
            .toInstant()
            .toEpochMilli(),
    source: TransactionSource = TransactionSource.MANUAL,
    deletedAt: Long? = null,
    createdAt: Long = 1L,
) = Transaction(
    id = id,
    amount = amount,
    feeAmount = 0,
    type = type,
    adjustmentDirection = AdjustmentDirection.entries.first().takeIf { type == TransactionType.ADJUSTMENT },
    accountId = accountId,
    toAccountId = toAccountId,
    timestamp = at,
    deletedAt = deletedAt,
    createdAt = createdAt,
    updatedAt = createdAt,
    source = source,
)
