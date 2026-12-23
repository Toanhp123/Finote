package io.github.toanhp123.finote.ui.settings.recurring

import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.recurring.usecase.GetPeriodCandidatesUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.LinkPeriodUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.ObserveRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.RecordPeriodUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.ReopenPeriodUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SkipPeriodUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.WriteDuePeriodUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.UpdateTransactionUseCase
import io.github.toanhp123.finote.ui.settings.recurring.logic.PeriodAnswerActions
import java.time.LocalDate

/** The real use cases on fakes, for the tests of the Recurring screen. Today is 2027-01-10, 15:00. */
class RecurringFixture {
    val clock = MutableClock(afternoon(day(1, 10)), testZone)
    val currentDay = CurrentDay(clock)
    val accounts =
        FakeAccountRepository().apply {
            stored["cash"] = testAccount(id = "cash", name = "Wallet")
            stored["bank"] = testAccount(id = "bank", name = "Fake bank").copy(bankPackageName = "fake.bank")
        }
    val ledger = FakeTransactionRepository(activeAccounts = setOf("cash", "bank"))
    val repository = FakeRecurringRepository { ledger.stored.values }

    val tx = FakeTransactionRunner()
    private val add = AddTransactionUseCase(ledger, FakeTagRepository(), tx, clock)
    val sync =
        SyncRecurringUseCase(
            repository,
            accounts,
            WriteDuePeriodUseCase(repository, accounts, add, tx, clock),
            FakeRecurringNotifier(),
            FakeRecurringScheduler(),
            tx,
            clock,
        )

    val actions =
        PeriodAnswerActions(
            ObserveAccountsUseCase(accounts),
            GetPeriodCandidatesUseCase(repository, accounts, clock),
            RecordPeriodUseCase(repository, accounts, add, tx, clock, sync),
            LinkPeriodUseCase(
                repository,
                accounts,
                UpdateTransactionUseCase(ledger, FakeTagRepository(), tx, clock),
                tx,
                clock,
                sync,
            ),
            SkipPeriodUseCase(repository, tx, clock, sync),
            ReopenPeriodUseCase(repository, ledger, tx, clock, sync),
            clock,
        )

    fun viewModel() =
        RecurringViewModel(
            ObserveRecurringUseCase(repository, accounts),
            sync,
            actions,
            currentDay,
            isDebuggable = true,
        )

    fun day(
        month: Int,
        day: Int,
    ): LocalDate = LocalDate.of(2027, month, day)

    /**
     * The test adds the periods by hand, so the plan is moved past them: the sync on open opens none of its own.
     */
    suspend fun store(
        plan: RecurringPlan,
        vararg periods: RecurringPeriod,
    ) {
        repository.insertPlan(plan.copy(nextDueDate = day(6, 1)))
        repository.insertPeriods(periods.toList())
    }

    fun addRow(row: Transaction) {
        ledger.stored[row.id] = row
    }

    fun addRow(
        id: String,
        date: LocalDate,
    ) = addRow(testRow(date, id = id))

    fun goTo(date: LocalDate) {
        clock.now = afternoon(date)
        currentDay.refresh()
    }

    private fun afternoon(date: LocalDate) = date.atTime(15, 0).atZone(testZone).toInstant()
}
