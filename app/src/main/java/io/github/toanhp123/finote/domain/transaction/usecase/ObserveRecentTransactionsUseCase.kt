package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** The newest [limit] live rows dated up to the end of [today] in the clock's zone; a row dated later stays out. */
class ObserveRecentTransactionsUseCase
    @Inject
    constructor(
        private val transactions: TransactionRepository,
        private val clock: Clock,
    ) {
        operator fun invoke(
            limit: Int,
            today: LocalDate,
        ): Flow<List<Transaction>> {
            val endExclusive =
                today
                    .plusDays(1)
                    .atStartOfDay(clock.zone)
                    .toInstant()
                    .toEpochMilli()
            return transactions.observeRecent(limit, endExclusive)
        }
    }
