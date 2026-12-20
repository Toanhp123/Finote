package io.github.toanhp123.finote.data.account.mapper

import io.github.toanhp123.finote.data.account.local.entity.AccountBalanceSnapshotEntity
import io.github.toanhp123.finote.domain.account.model.MonthlyBalance

fun AccountBalanceSnapshotEntity.toDomain(): MonthlyBalance =
    MonthlyBalance(
        accountId = accountId,
        monthYear = monthYear,
        openingBalance = openingBalance,
        closingBalance = closingBalance,
        totalIncome = totalIncome,
        totalExpense = totalExpense,
        totalTransferIn = totalTransferIn,
        totalTransferOut = totalTransferOut,
    )
