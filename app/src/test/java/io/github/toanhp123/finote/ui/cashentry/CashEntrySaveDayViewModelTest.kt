package io.github.toanhp123.finote.ui.cashentry

import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.cashentry.logic.CalcKey
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A sheet that stays open past midnight: which day Save stores. */
@OptIn(ExperimentalCoroutinesApi::class)
class CashEntrySaveDayViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = MutableClock(Instant.parse("2026-11-04T16:59:00Z"), zone) // 23:59 on 4 November
    private val openDay = LocalDate.of(2026, 11, 4)
    private val accounts = FakeAccountRepository().apply { stored[ACCOUNT] = testAccount(ACCOUNT) }
    private val categories = FakeCategoryRepository().apply { stored["c1"] = testCategory("c1") }
    private val transactions =
        FakeTransactionRepository(activeAccounts = setOf(ACCOUNT), categories = mapOf("c1" to CategoryType.EXPENSE))

    private fun TestScope.open(
        id: String? = null,
        refundOf: String? = null,
    ): CashEntryViewModel =
        cashEntryViewModel(id, accounts, categories, transactions, clock, refundOriginalId = refundOf)
            .also { runCurrent() }

    private fun passMidnight() {
        clock.now = Instant.parse("2026-11-04T17:01:00Z") // 00:01 on 5 November
    }

    private fun TestScope.save(viewModel: CashEntryViewModel) {
        viewModel.onIntent(CashEntryIntent.SaveClicked)
        runCurrent()
    }

    private fun Transaction.day() = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    private fun storedSpend(): Transaction =
        tx(TransactionType.EXPENSE, 10_000, account = ACCOUNT, at = clock.millis())
            .copy(id = "spend", categoryId = "c1")
            .also { transactions.stored[it.id] = it }

    @Test
    fun `an untouched date is saved as the day of save`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()
            viewModel.onIntent(CashEntryIntent.KeyPressed(CalcKey.D5))

            passMidnight()
            save(viewModel)

            assertEquals(
                clock.millis(),
                transactions.stored.values
                    .single()
                    .timestamp,
            )
        }

    @Test
    fun `an untouched date of a new refund is saved as the day of save`() =
        runTest(mainRule.dispatcher) {
            val spend = storedSpend()
            val viewModel = open(refundOf = spend.id)

            passMidnight()
            save(viewModel)

            val refund = transactions.stored.values.single { it.type == TransactionType.REFUND }
            assertEquals(openDay.plusDays(1), refund.day())
        }

    @Test
    fun `a picked date is kept past midnight`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()
            viewModel.onIntent(CashEntryIntent.KeyPressed(CalcKey.D5))
            viewModel.onIntent(CashEntryIntent.DatePicked(openDay))

            passMidnight()
            save(viewModel)

            assertEquals(
                openDay,
                transactions.stored.values
                    .single()
                    .day(),
            )
        }

    @Test
    fun `an edited row keeps its date past midnight`() =
        runTest(mainRule.dispatcher) {
            val spend = storedSpend()
            val viewModel = open(id = spend.id)
            viewModel.onIntent(CashEntryIntent.KeyPressed(CalcKey.D5))

            passMidnight()
            save(viewModel)

            assertEquals(spend.timestamp, transactions.stored.getValue(spend.id).timestamp)
        }

    @Test
    fun `the date page opened past midnight preselects the new day`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()

            passMidnight()
            viewModel.onIntent(CashEntryIntent.PageOpened(CashEntryPage.DATE))

            assertEquals(openDay.plusDays(1), viewModel.state.value.date)
            assertTrue(viewModel.state.value.isToday)
            assertFalse(viewModel.state.value.isDatePicked)
        }

    @Test
    fun `the date page of an edited row keeps its date past midnight`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open(id = storedSpend().id)

            passMidnight()
            viewModel.onIntent(CashEntryIntent.PageOpened(CashEntryPage.DATE))

            assertEquals(openDay, viewModel.state.value.date)
        }

    private companion object {
        const val ACCOUNT = "sys_cash"
    }
}
