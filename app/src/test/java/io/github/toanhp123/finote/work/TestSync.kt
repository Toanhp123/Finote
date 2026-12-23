package io.github.toanhp123.finote.work

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.port.RecurringScheduler
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.WriteDuePeriodUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import java.time.Clock

/** The real sync on fakes, for the classes of `work` that trigger it. */
internal fun testSync(
    clock: Clock,
    repository: RecurringRepository = FakeRecurringRepository(),
    accounts: AccountRepository = FakeAccountRepository(),
    notifier: FakeRecurringNotifier = FakeRecurringNotifier(),
    scheduler: RecurringScheduler = FakeRecurringScheduler(),
): SyncRecurringUseCase {
    val tx = FakeTransactionRunner()
    val add = AddTransactionUseCase(FakeTransactionRepository(), FakeTagRepository(), tx, clock)
    val write = WriteDuePeriodUseCase(repository, accounts, add, tx, clock)
    return SyncRecurringUseCase(repository, accounts, write, notifier, scheduler, tx, clock)
}
