package io.github.toanhp123.finote.data.recurring.mapper

import io.github.toanhp123.finote.data.recurring.local.dao.LostPeriodRow
import io.github.toanhp123.finote.data.recurring.local.entity.RecurringPeriodEntity
import io.github.toanhp123.finote.data.recurring.local.entity.RecurringPlanEntity
import io.github.toanhp123.finote.domain.recurring.model.LostPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import java.time.LocalDate

fun RecurringPlanEntity.toDomain(): RecurringPlan =
    RecurringPlan(
        id = id,
        name = name,
        amount = amount,
        type = type,
        accountId = accountId,
        toAccountId = toAccountId,
        categoryId = categoryId,
        merchantName = merchantName,
        frequency = frequency,
        intervalCount = intervalCount,
        startDate = LocalDate.parse(startDate),
        nextDueDate = LocalDate.parse(nextDueDate),
        shouldAutoCreate = shouldAutoCreate,
        autoWriteFrom = LocalDate.parse(autoWriteFrom),
        remindDaysBefore = remindDaysBefore,
        isActive = isActive,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun RecurringPlan.toEntity(): RecurringPlanEntity =
    RecurringPlanEntity(
        id = id,
        name = name,
        amount = amount,
        type = type,
        accountId = accountId,
        toAccountId = toAccountId,
        categoryId = categoryId,
        merchantName = merchantName,
        frequency = frequency,
        intervalCount = intervalCount,
        startDate = startDate.toString(),
        nextDueDate = nextDueDate.toString(),
        shouldAutoCreate = shouldAutoCreate,
        autoWriteFrom = autoWriteFrom.toString(),
        remindDaysBefore = remindDaysBefore,
        isActive = isActive,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun RecurringPeriodEntity.toDomain(): RecurringPeriod =
    RecurringPeriod(
        id = id,
        planId = planId,
        dueDate = LocalDate.parse(dueDate),
        status = status,
        transactionId = transactionId,
        isWriteBlocked = isWriteBlocked,
        rejectedTransactionIds = rejectedTransactionIds.split(',').filterTo(mutableSetOf()) { it.isNotEmpty() },
        remindedAt = remindedAt,
        askedAt = askedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun RecurringPeriod.toEntity(): RecurringPeriodEntity =
    RecurringPeriodEntity(
        id = id,
        planId = planId,
        dueDate = dueDate.toString(),
        status = status,
        transactionId = transactionId,
        isWriteBlocked = isWriteBlocked,
        rejectedTransactionIds = rejectedTransactionIds.joinToString(","),
        remindedAt = remindedAt,
        askedAt = askedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun LostPeriodRow.toDomain(): LostPeriod = LostPeriod(period.toDomain(), isHiddenByPairing)
