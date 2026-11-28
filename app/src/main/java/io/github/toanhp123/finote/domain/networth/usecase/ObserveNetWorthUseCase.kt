package io.github.toanhp123.finote.domain.networth.usecase

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.domain.networth.service.NetWorthCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.YearMonth
import javax.inject.Inject

/**
 * The net worth series up to the month the caller passes, so a resume in a new month resubscribes.
 * Calculator errors (corrupt rows only) are not mapped; they surface like `BalanceCalculator`'s.
 */
class ObserveNetWorthUseCase
    @Inject
    constructor(
        private val accounts: AccountRepository,
    ) {
        operator fun invoke(currentMonth: YearMonth): Flow<List<NetWorthMonth>> =
            combine(accounts.observeAccounts(), accounts.observeBalanceSnapshots()) { list, snapshots ->
                NetWorthCalculator.months(list, snapshots, currentMonth)
            }.distinctUntilChanged()
    }
