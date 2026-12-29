package io.github.toanhp123.finote.ui.analysis

import androidx.lifecycle.SavedStateHandle
import androidx.sqlite.SQLiteException
import app.cash.turbine.Event
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.ui.analysis.logic.BucketRise
import io.github.toanhp123.finote.ui.analysis.logic.CashFlowNote
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.PeriodChange
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Holds or fails the budget read of one month, so a test decides which answer comes first. */
private class GatedBudgets(
    private val inner: BudgetRepository,
) : BudgetRepository by inner {
    val gates = mutableMapOf<YearMonth, CompletableDeferred<Unit>>()
    val failures = mutableMapOf<YearMonth, Throwable>()
    var subscriptions = 0

    override fun observeUpTo(month: YearMonth): Flow<List<Budget>> =
        inner
            .observeUpTo(month)
            .onStart {
                subscriptions++
                gates[month]?.await()
            }.onEach { _ -> failures[month]?.let { error -> throw error } }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModelTest : AnalysisViewModelTestBase() {
    private val september = november.minusMonths(2)
    private val december = november.plusMonths(1)
    private val disk = StorageException(SQLiteException("disk"))

    private fun setUpTotals() {
        budgets.setUp += listOf(october, november)
        budgets.stored["t0"] = testBudget("t0", october, limit = 3_000_000)
        budgets.stored["t1"] = testBudget("t1", november, limit = 5_000_000)
    }

    private fun AnalysisViewModel.trendMonths() = checkNotNull(state.value.trend).map { it.month }

    @Test
    fun `starts at the current month on spending and shows its report`() =
        runTest(mainRule.dispatcher) {
            categories.stored["cat-1"] = testCategory("cat-1")
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z", "cat-1"))

            val state = open().state.value

            assertEquals(november, state.month)
            assertEquals(november, state.currentMonth)
            assertEquals(AnalysisSection.SPENDING, state.section)
            assertFalse(state.isLoading)
            assertFalse(state.hasError)
            assertEquals(10_000L, state.report?.expense)
            assertEquals(true, state.report?.hasRows)
            assertEquals(setOf("cat-1"), state.categoriesById.keys)
        }

    @Test
    fun `a month with no row has a report that says so`() =
        runTest(mainRule.dispatcher) {
            assertEquals(
                false,
                open()
                    .state.value.report
                    ?.hasRows,
            )
        }

    @Test
    fun `previous then next month moves and next stops at the current month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(AnalysisIntent.PreviousMonth)
            // The header moves at once and the body waits for the new month.
            assertEquals(october, vm.state.value.month)
            assertTrue(vm.state.value.isLoading)
            advanceUntilIdle()
            assertFalse(vm.state.value.isLoading)
            assertEquals(
                october,
                vm.state.value.report
                    ?.month,
            )

            vm.onIntent(AnalysisIntent.NextMonth)
            advanceUntilIdle()
            assertEquals(november, vm.state.value.month)

            vm.onIntent(AnalysisIntent.NextMonth)
            advanceUntilIdle()
            assertEquals(november, vm.state.value.month)
        }

    @Test
    fun `section and month survive process death`() =
        runTest(mainRule.dispatcher) {
            val handle = SavedStateHandle()
            val vm = open(handle)
            vm.onIntent(AnalysisIntent.PreviousMonth)
            vm.onIntent(AnalysisIntent.SectionSelected(AnalysisSection.CASH_FLOW))
            advanceUntilIdle()

            val revived = viewModel(handle)

            assertEquals(october, revived.state.value.month)
            assertEquals(AnalysisSection.CASH_FLOW, revived.state.value.section)
            advanceUntilIdle()
            assertEquals(
                october,
                revived.state.value.report
                    ?.month,
            )
        }

    @Test
    fun `the income section survives process death`() =
        runTest(mainRule.dispatcher) {
            val handle = SavedStateHandle()
            open(handle).onIntent(AnalysisIntent.SectionSelected(AnalysisSection.INCOME))
            advanceUntilIdle()

            assertEquals(AnalysisSection.INCOME, viewModel(handle).state.value.section)
        }

    @Test
    fun `a month move folds the sources`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(AnalysisIntent.ToggleSources)
            assertTrue(vm.state.value.isSourceListExpanded)

            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            assertFalse(vm.state.value.isSourceListExpanded)
        }

    @Test
    fun `a month move keeps the section and resets folds and the column`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(AnalysisIntent.SectionSelected(AnalysisSection.CASH_FLOW))
            vm.onIntent(AnalysisIntent.ToggleBuckets)
            vm.onIntent(AnalysisIntent.ToggleMerchants)
            vm.onIntent(AnalysisIntent.ColumnSelected(october))
            assertTrue(vm.state.value.isBucketListExpanded)
            assertTrue(vm.state.value.isMerchantListExpanded)
            assertEquals(october, vm.state.value.selectedMonth)

            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(AnalysisSection.CASH_FLOW, vm.state.value.section)
            assertFalse(vm.state.value.isBucketListExpanded)
            assertFalse(vm.state.value.isMerchantListExpanded)
            assertNull(vm.state.value.selectedMonth)
        }

    @Test
    fun `a new month leaves the picked month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            passTo("2026-12-02T05:00:00Z")

            assertEquals(october, vm.state.value.month)
            assertEquals(
                october,
                vm.state.value.report
                    ?.month,
            )
            assertEquals(december, vm.state.value.currentMonth)
            assertEquals(LocalDate.of(2026, 12, 2), vm.state.value.today)
        }

    @Test
    fun `with no picked month the page follows the current month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(AnalysisIntent.ToggleBuckets)
            vm.onIntent(AnalysisIntent.ToggleMerchants)
            vm.onIntent(AnalysisIntent.ColumnSelected(october))

            passTo("2026-12-02T05:00:00Z")

            assertEquals(december, vm.state.value.month)
            assertEquals(
                december,
                vm.state.value.report
                    ?.month,
            )
            assertEquals(december, vm.state.value.currentMonth)
            assertFalse(vm.state.value.isBucketListExpanded)
            assertFalse(vm.state.value.isMerchantListExpanded)
            assertNull(vm.state.value.selectedMonth)
        }

    @Test
    fun `a new row re-emits the report`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            vm.state.map { it.report?.expense }.distinctUntilChanged().test {
                assertEquals(10_000L, awaitItem())
                transactions.transactionsFlow.value += expense("b", 5_000, "2026-11-04T05:00:00Z")
                assertEquals(15_000L, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a new day moves the pace without leaving the shown month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            assertEquals(
                15,
                vm.state.value.report
                    ?.pace
                    ?.thisMonth
                    ?.size,
            )

            passTo("2026-11-16T05:00:00Z")

            assertEquals(november, vm.state.value.month)
            assertEquals(
                16,
                vm.state.value.report
                    ?.pace
                    ?.thisMonth
                    ?.size,
            )
        }

    @Test
    fun `bucket, merchant and net worth clicks send their effects`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            vm.effects.test {
                vm.onIntent(AnalysisIntent.BucketClicked(ReportFilter.TransferFees))
                assertEquals(AnalysisEffect.OpenReport(october, ReportFilter.TransferFees), awaitItem())
                vm.onIntent(AnalysisIntent.MerchantClicked("Highlands"))
                assertEquals(AnalysisEffect.OpenReport(october, ReportFilter.ByMerchant("Highlands")), awaitItem())
                vm.onIntent(AnalysisIntent.NetWorthClicked)
                assertEquals(AnalysisEffect.OpenNetWorth, awaitItem())
            }
        }

    @Test
    fun `toggles expand and collapse`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(AnalysisIntent.ToggleBuckets)
            vm.onIntent(AnalysisIntent.ToggleMerchants)
            assertTrue(vm.state.value.isBucketListExpanded)
            assertTrue(vm.state.value.isMerchantListExpanded)
            vm.onIntent(AnalysisIntent.ToggleBuckets)
            vm.onIntent(AnalysisIntent.ToggleMerchants)
            assertFalse(vm.state.value.isBucketListExpanded)
            assertFalse(vm.state.value.isMerchantListExpanded)
        }

    @Test
    fun `trend follows the viewed month`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value =
                listOf(
                    expense("s", 1_000, "2026-09-10T05:00:00Z"),
                    expense("n", 2_000, "2026-11-03T05:00:00Z"),
                )
            val vm = open()
            assertEquals(listOf(september, october, november), vm.trendMonths())

            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(listOf(september, october), vm.trendMonths())
        }

    @Test
    fun `a trend error hides the block silently`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 2_000, "2026-11-03T05:00:00Z"))
            trendSource =
                object : TransactionRepository by transactions {
                    override fun observeTransactionsBetween(
                        startInclusive: Long,
                        endExclusive: Long,
                    ): Flow<List<Transaction>> = flow { throw disk }
                }
            val vm = open()

            vm.effects.test {
                // Answered with nothing, not still loading.
                assertEquals(emptyList<TrendColumn>(), vm.state.value.trend)
                assertFalse(vm.state.value.hasError)
                assertNotNull(vm.state.value.report)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a month move leaves the trend unanswered until the new month answers`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("s", 1_000, "2026-09-10T05:00:00Z"))
            val gate = CompletableDeferred<Unit>()
            var isHeld = false
            trendSource =
                object : TransactionRepository by transactions {
                    override fun observeTransactionsBetween(
                        startInclusive: Long,
                        endExclusive: Long,
                    ): Flow<List<Transaction>> =
                        transactions
                            .observeTransactionsBetween(startInclusive, endExclusive)
                            .onStart { if (isHeld) gate.await() }
                }
            val vm = open()
            assertEquals(november, vm.trendMonths().last())

            isHeld = true
            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()
            assertNull(vm.state.value.trend)

            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(october, vm.trendMonths().last())
        }

    @Test
    fun `a new day computes the trend again and a failed read keeps the trend on screen`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("n", 2_000, "2026-11-03T05:00:00Z"))
            var reads = 0
            var isFailing = false
            trendSource =
                object : TransactionRepository by transactions {
                    override fun observeTransactionsBetween(
                        startInclusive: Long,
                        endExclusive: Long,
                    ): Flow<List<Transaction>> =
                        transactions
                            .observeTransactionsBetween(startInclusive, endExclusive)
                            .onStart {
                                reads++
                                if (isFailing) throw disk
                            }
                }
            val vm = open()
            assertEquals(1, reads)

            isFailing = true
            passTo("2026-11-16T05:00:00Z")

            assertEquals(2, reads)
            assertEquals(listOf(november), vm.trendMonths())
        }

    @Test
    fun `the total budget of the viewed month is loaded and a new day reads it again`() =
        runTest(mainRule.dispatcher) {
            setUpTotals()
            val gated = GatedBudgets(budgets)
            val vm = open(budgetSource = gated)
            assertEquals(
                november,
                vm.state.value.budget
                    ?.month,
            )
            assertEquals(
                5_000_000L,
                vm.state.value.budget
                    ?.total
                    ?.available,
            )
            val before = gated.subscriptions

            passTo("2026-11-16T05:00:00Z")

            assertTrue(gated.subscriptions > before)
        }

    @Test
    fun `the budget of another month is not used for this report`() =
        runTest(mainRule.dispatcher) {
            setUpTotals()
            val gated = GatedBudgets(budgets)
            val gate = CompletableDeferred<Unit>().also { gated.gates[october] = it }
            val vm = open(budgetSource = gated)

            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            // The budget never holds the report back, and the held one still names its own month.
            assertFalse(vm.state.value.isLoading)
            assertEquals(
                october,
                vm.state.value.report
                    ?.month,
            )
            assertEquals(
                november,
                vm.state.value.budget
                    ?.month,
            )

            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(
                october,
                vm.state.value.budget
                    ?.month,
            )
            assertEquals(
                3_000_000L,
                vm.state.value.budget
                    ?.total
                    ?.available,
            )
        }

    @Test
    fun `a budget error is silent and leaves total null`() =
        runTest(mainRule.dispatcher) {
            setUpTotals()
            val gated = GatedBudgets(budgets).also { it.failures[october] = disk }
            val vm = open(budgetSource = gated)

            vm.effects.test {
                vm.onIntent(AnalysisIntent.PreviousMonth)
                advanceUntilIdle()

                assertEquals(MonthBudget(october, null), vm.state.value.budget)
                assertEquals(
                    october,
                    vm.state.value.report
                        ?.month,
                )
                assertFalse(vm.state.value.hasError)
                expectNoEvents()
            }
        }

    @Test
    fun `a budget error on the same month keeps the last total`() =
        runTest(mainRule.dispatcher) {
            setUpTotals()
            val gated = GatedBudgets(budgets)
            val vm = open(budgetSource = gated)
            val before = vm.state.value.budget
            assertNotNull(before?.total)

            vm.effects.test {
                gated.failures[november] = disk
                budgets.update(testBudget("t1", november, limit = 2_000_000))
                advanceUntilIdle()

                assertEquals(before, vm.state.value.budget)
                expectNoEvents()
            }
        }

    @Test
    fun `fresh install hides the net worth card`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["sys_cash"] = testAccount(id = "sys_cash", initialBalance = 0)
            val vm = viewModel()

            vm.state.test {
                advanceUntilIdle()
                val seen = cancelAndConsumeRemainingEvents().mapNotNull { (it as? Event.Item)?.value }
                assertTrue(seen.none { it.netWorth is NetWorthCardUi.Shown })
                assertEquals(NetWorthCardUi.Hidden, seen.last().netWorth)
            }
        }

    @Test
    fun `no counted account hides the net worth card`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))

            assertEquals(NetWorthCardUi.Hidden, open().state.value.netWorth)
        }

    @Test
    fun `net worth card shows today's total and change, whatever month is viewed`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val card = NetWorthCardUi.Shown(1_500_000, 500_000, listOf(1_000_000, 1_500_000))
            val vm = open()
            assertEquals(card, vm.state.value.netWorth)

            vm.onIntent(AnalysisIntent.PreviousMonth)
            advanceUntilIdle()

            assertEquals(card, vm.state.value.netWorth)
        }

    @Test
    fun `a zero total with transactions still shows the card`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))

            assertEquals(NetWorthCardUi.Shown(0, null, listOf(0)), open().state.value.netWorth)
        }

    @Test
    fun `net worth points are the last 6 totals`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            accounts.setBalanceSnapshots((0..7).map { closing(november.minusMonths(7L - it), (it + 1) * 100_000L) })

            val card = open().state.value.netWorth as NetWorthCardUi.Shown

            assertEquals(listOf(300_000L, 400_000L, 500_000L, 600_000L, 700_000L, 800_000L), card.points)
        }

    @Test
    fun `net worth storage error hides the card and keeps the report`() =
        runTest(mainRule.dispatcher) {
            val broken = FakeAccountRepository()
            seedNetWorth(broken)
            broken.observeFailure = disk
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))

            val state = open(netWorthAccounts = broken).state.value

            assertEquals(NetWorthCardUi.Hidden, state.netWorth)
            assertFalse(state.hasError)
            assertEquals(10_000L, state.report?.expense)
        }

    @Test
    fun `a report error leaves the card`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            transactions.failObserve = disk

            val state = open().state.value

            assertTrue(state.hasError)
            assertEquals(NetWorthCardUi.Shown(1_500_000, 500_000, listOf(1_000_000, 1_500_000)), state.netWorth)
        }

    @Test
    fun `a new month updates the card and currentMonth`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            accounts.setBalanceSnapshots(listOf(closing(november, 2_000_000)))
            val vm = open()

            passTo("2026-11-30T17:30:00Z") // 00:30 on 1 December in Ho Chi Minh City

            assertEquals(december, vm.state.value.currentMonth)
            assertEquals(NetWorthCardUi.Shown(2_000_000, 0, listOf(2_000_000, 2_000_000)), vm.state.value.netWorth)
        }

    @Test
    fun `state, intent and effect strings carry no amount or merchant name`() =
        runTest(mainRule.dispatcher) {
            val merchant = "Highlands"
            transactions.transactionsFlow.value =
                listOf(expense("a", 246_813_579L, "2026-11-03T05:00:00Z").copy(merchantName = merchant))
            val report = requireNotNull(open().state.value.report)
            val status =
                BudgetStatus(
                    testBudget("b", november, limit = 192_837_465L),
                    spent = 314_159_265L,
                    carry = 0,
                    available = 192_837_465L,
                    state = BudgetState.OVER,
                    percent = 163,
                )
            val budget = MonthBudget(november, status)
            val state =
                AnalysisState(
                    month = november,
                    currentMonth = november,
                    today = LocalDate.of(2026, 11, 20),
                    report = report,
                    budget = budget,
                    trend = listOf(TrendColumn(november, income = 555_666_777L, expense = 1L, hasRows = true)),
                    netWorth = NetWorthCardUi.Shown(777_888_999L, 1L, listOf(777_888_999L)),
                )
            val filter = ReportFilter.ByMerchant(merchant)
            val text =
                listOf(
                    state,
                    budget,
                    AnalysisIntent.MerchantClicked(merchant),
                    AnalysisIntent.BucketClicked(filter),
                    AnalysisEffect.OpenReport(november, filter),
                    BucketRise(filter, 135_792_468L),
                    PeriodChange(975_318_642L, 12),
                    CashFlowNote.Overspent(864_209_753L),
                ).joinToString { it.toString() }

            listOf(
                merchant,
                "246813579",
                "192837465",
                "314159265",
                "555666777",
                "777888999",
                "135792468",
                "975318642",
                "864209753",
            ).forEach { assertFalse(it, text.contains(it)) }
        }
}
