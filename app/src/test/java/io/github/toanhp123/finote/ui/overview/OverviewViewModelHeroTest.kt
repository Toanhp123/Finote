package io.github.toanhp123.finote.ui.overview

import androidx.sqlite.SQLiteException
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** Holds or fails the budget read of one month, so a test decides which answer comes first. */
private class GatedBudgetRepository(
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

/** The hero pairs a month's report with that month's budget, and the intents and effects the budget work adds. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelHeroTest : OverviewViewModelTestBase() {
    private val disk = StorageException(SQLiteException("disk"))

    private fun setUpTotals() {
        budgets.setUp += november
        budgets.stored["t1"] = testBudget("t1", november)
    }

    @Test
    fun `with a total budget the hero carries it`() =
        runTest(mainRule.dispatcher) {
            setUpTotals()
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))

            val hero = open().state.value.hero

            assertEquals(november, hero?.month)
            assertEquals(10_000L, hero?.report?.expense)
            val budget = hero?.budget as BudgetUi.Loaded
            assertNotNull(budget.total)
            assertTrue(budget.attention.isEmpty())
        }

    @Test
    fun `category budgets only list the warning and over categories in order`() =
        runTest(mainRule.dispatcher) {
            listOf("food", "fun", "rent").forEach { categories.stored[it] = testCategory(it, name = it) }
            budgets.setUp += november
            listOf("food", "fun", "rent").forEach { budgets.stored[it] = testBudget(it, november, it) }
            transactions.transactionsFlow.value =
                listOf(
                    expense("a", 900_000, "2026-11-03T05:00:00Z", "food"),
                    expense("b", 1_500_000, "2026-11-03T05:00:00Z", "fun"),
                    expense("c", 100_000, "2026-11-03T05:00:00Z", "rent"),
                )

            val budget =
                open()
                    .state.value.hero
                    ?.budget as BudgetUi.Loaded

            assertNull(budget.total)
            assertEquals(listOf("fun", "food"), budget.attention.map { it.budget.categoryId })
            assertEquals(listOf(BudgetState.OVER, BudgetState.WARNING), budget.attention.map { it.state })
        }

    @Test
    fun `the old hero is not drawn on the new month's first day`() =
        runTest(mainRule.dispatcher) {
            val december = november.plusMonths(1)
            setUpTotals()
            budgets.setUp += december
            budgets.stored["t2"] = testBudget("t2", december)
            transactions.transactionsFlow.value =
                listOf(
                    expense("n", 10_000, "2026-11-03T05:00:00Z"),
                    expense("d", 20_000, "2026-12-01T03:00:00Z"),
                )
            val gated = GatedBudgetRepository(budgets)
            val gate = CompletableDeferred<Unit>().also { gated.gates[december] = it }
            val vm = open(budgetSource = gated)
            val seen = mutableListOf<OverviewState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { seen += it } }

            passTo("2026-12-01T05:00:00Z")

            // The report is not gated on the budget; only the hero waits for both.
            with(vm.state.value) {
                assertEquals(december, month)
                assertEquals(december, report?.month)
                assertFalse(isLoading)
                assertNull(hero)
            }

            gate.complete(Unit)
            advanceUntilIdle()

            with(vm.state.value) {
                assertEquals(december, hero?.month)
                assertEquals(20_000L, hero?.report?.expense)
                assertTrue(hero?.budget is BudgetUi.Loaded)
            }
            assertTrue(seen.all { it.hero == null || (it.hero.month == it.month && it.hero.report.month == it.month) })
        }

    @Test
    fun `a day change subscribes the budget again`() =
        runTest(mainRule.dispatcher) {
            setUpTotals()
            val gated = GatedBudgetRepository(budgets)
            open(budgetSource = gated)
            val before = gated.subscriptions

            clock.now = Instant.parse("2026-11-16T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertTrue(gated.subscriptions > before)
        }

    @Test
    fun `budget error on a new month shows Failed, silently`() =
        runTest(mainRule.dispatcher) {
            val december = november.plusMonths(1)
            setUpTotals()
            budgets.setUp += december
            val gated = GatedBudgetRepository(budgets).also { it.failures[december] = disk }
            val vm = open(budgetSource = gated)

            vm.effects.test {
                passTo("2026-12-02T05:00:00Z")

                assertEquals(
                    december,
                    vm.state.value.hero
                        ?.month,
                )
                assertEquals(
                    BudgetUi.Failed,
                    vm.state.value.hero
                        ?.budget,
                )
                assertEquals(
                    december,
                    vm.state.value.hero
                        ?.report
                        ?.month,
                )
                expectNoEvents()
            }
        }

    @Test
    fun `budget error on the same month keeps the last Loaded`() =
        runTest(mainRule.dispatcher) {
            setUpTotals()
            val gated = GatedBudgetRepository(budgets)
            val vm = open(budgetSource = gated)
            val before =
                vm.state.value.hero
                    ?.budget
            assertTrue(before is BudgetUi.Loaded)

            vm.effects.test {
                gated.failures[november] = disk
                budgets.update(testBudget("t1", november, limit = 2_000_000))
                advanceUntilIdle()

                assertEquals(
                    before,
                    vm.state.value.hero
                        ?.budget,
                )
                assertEquals(
                    november,
                    vm.state.value.hero
                        ?.month,
                )
                expectNoEvents()
            }
        }

    @Test
    fun `set budget click opens the editor`() =
        effectOf(OverviewIntent.SetBudgetClicked, OverviewEffect.OpenBudgetEditor)

    @Test
    fun `budget link opens the budget tab`() = effectOf(OverviewIntent.BudgetLinkClicked, OverviewEffect.OpenBudgetTab)

    @Test
    fun `recent click opens that transaction`() =
        effectOf(OverviewIntent.RecentClicked("tx-1"), OverviewEffect.OpenTransaction("tx-1"))

    @Test
    fun `recent view all opens the transactions tab`() =
        effectOf(OverviewIntent.RecentViewAllClicked, OverviewEffect.OpenTransactionsTab)

    private fun effectOf(
        intent: OverviewIntent,
        expected: OverviewEffect,
    ) = runTest(mainRule.dispatcher) {
        val vm = open()

        vm.effects.test {
            vm.onIntent(intent)
            assertEquals(expected, awaitItem())
        }
    }

    @Test
    fun `the state carries today and a day change moves it`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            assertEquals(LocalDate.of(2026, 11, 15), vm.state.value.today)

            clock.now = Instant.parse("2026-11-16T05:00:00Z")
            currentDay.refresh()
            advanceUntilIdle()

            assertEquals(LocalDate.of(2026, 11, 16), vm.state.value.today)
        }

    @Test
    fun `net worth points are the last 6 totals`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            accounts.setBalanceSnapshots((0..7).map { closing(november.minusMonths(7L - it), (it + 1) * 100_000L) })
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))

            val card = open().state.value.netWorth as NetWorthCardUi.Shown

            assertEquals(listOf(300_000L, 400_000L, 500_000L, 600_000L, 700_000L, 800_000L), card.points)
        }
}
