package io.github.toanhp123.finote.ui.overview

import androidx.lifecycle.SavedStateHandle
import androidx.sqlite.SQLiteException
import app.cash.turbine.Event
import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.ui.common.component.display.ChartLine
import io.github.toanhp123.finote.ui.common.component.display.ChartSeries
import io.github.toanhp123.finote.ui.report.ReportListState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModelTest : OverviewViewModelTestBase() {
    @Test
    fun `starts at the current month and shows its report`() =
        runTest(mainRule.dispatcher) {
            categories.stored["cat-1"] = testCategory("cat-1")
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z", "cat-1"))

            val state = open().state.value

            assertEquals(november, state.month)
            assertEquals(november, state.currentMonth)
            assertFalse(state.isLoading)
            assertFalse(state.hasError)
            assertEquals(true, state.hasTransactions)
            assertEquals(10_000L, state.report?.expense)
            assertEquals(setOf("cat-1"), state.categoriesById.keys)
        }

    @Test
    fun `no rows at all clears hasTransactions`() =
        runTest(mainRule.dispatcher) {
            val state = open().state.value

            assertEquals(false, state.hasTransactions)
            assertNotNull(state.report)
        }

    @Test
    fun `previous then next month moves and next stops at the current month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(OverviewIntent.PreviousMonth)
            // The header moves at once and the body waits for the new month.
            assertEquals(YearMonth.of(2026, 10), vm.state.value.month)
            assertTrue(vm.state.value.isLoading)
            advanceUntilIdle()
            assertFalse(vm.state.value.isLoading)
            assertEquals(YearMonth.of(2026, 10), vm.state.value.month)
            assertEquals(
                YearMonth.of(2026, 10),
                vm.state.value.report
                    ?.month,
            )

            vm.onIntent(OverviewIntent.NextMonth)
            advanceUntilIdle()
            assertEquals(november, vm.state.value.month)

            vm.onIntent(OverviewIntent.NextMonth)
            advanceUntilIdle()
            assertEquals(november, vm.state.value.month)
        }

    @Test
    fun `month survives process death`() =
        runTest(mainRule.dispatcher) {
            val handle = SavedStateHandle()
            open(handle).onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()

            val revived = viewModel(handle)

            assertEquals(YearMonth.of(2026, 10), revived.state.value.month)
            advanceUntilIdle()
            assertEquals(
                YearMonth.of(2026, 10),
                revived.state.value.report
                    ?.month,
            )
        }

    @Test
    fun `a new row re-emits the report`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))
            val vm = open()

            // Only the expense: the recent rows and the trend change on the same write.
            vm.state.map { it.report?.expense }.distinctUntilChanged().test {
                assertEquals(10_000L, awaitItem())
                transactions.transactionsFlow.value += expense("b", 5_000, "2026-11-04T05:00:00Z")
                assertEquals(15_000L, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `bucket click sends OpenReport with month and filter`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            vm.onIntent(OverviewIntent.PreviousMonth)
            advanceUntilIdle()

            vm.effects.test {
                vm.onIntent(OverviewIntent.BucketClicked(ReportFilter.TransferFees))
                assertEquals(
                    OverviewEffect.OpenReport(YearMonth.of(2026, 10), ReportFilter.TransferFees),
                    awaitItem(),
                )
            }
        }

    @Test
    fun `merchant click sends the ByMerchant filter`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.effects.test {
                vm.onIntent(OverviewIntent.MerchantClicked("Highlands"))
                assertEquals(
                    OverviewEffect.OpenReport(november, ReportFilter.ByMerchant("Highlands")),
                    awaitItem(),
                )
            }
        }

    @Test
    fun `toggle buckets expands and collapses`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.onIntent(OverviewIntent.ToggleBuckets)
            assertTrue(vm.state.value.isBucketListExpanded)
            vm.onIntent(OverviewIntent.ToggleBuckets)
            assertFalse(vm.state.value.isBucketListExpanded)
        }

    @Test
    fun `resume on a new day moves the pace without leaving the shown month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            assertEquals(
                15,
                vm.state.value.report
                    ?.pace
                    ?.thisMonth
                    ?.size,
            )

            clock.now = Instant.parse("2026-11-16T05:00:00Z")
            vm.onIntent(OverviewIntent.Resumed)
            advanceUntilIdle()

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
    fun `resume after the month ends shows the old month as a past month`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            clock.now = Instant.parse("2026-11-30T17:30:00Z") // 00:30 on 1 December in Ho Chi Minh City

            vm.onIntent(OverviewIntent.Resumed)
            advanceUntilIdle()

            assertEquals(november, vm.state.value.month)
            assertEquals(YearMonth.of(2026, 12), vm.state.value.currentMonth)
            assertEquals(
                30,
                vm.state.value.report
                    ?.pace
                    ?.thisMonth
                    ?.size,
            )
        }

    @Test
    fun `state, intent and chart strings carry no amount or merchant name`() =
        runTest(mainRule.dispatcher) {
            val merchant = "Highlands"
            val series = ChartSeries(listOf(123_456_789L, 987_654_321L), ChartLine.Primary)
            val listState =
                ReportListState(
                    month = november,
                    filter = ReportFilter.ByMerchant(merchant),
                    today = LocalDate.of(2026, 11, 20),
                    total = 135_792_468L,
                )
            val row = expense("row", 246_813_579L, "2026-11-03T05:00:00Z")
            transactions.transactionsFlow.value = listOf(row)
            val status = overStatus()
            val loaded = BudgetUi.Loaded(total = status, attention = listOf(status))
            val hero = HeroUi(november, requireNotNull(open().state.value.report), loaded)
            val state =
                OverviewState(
                    month = november,
                    currentMonth = november,
                    today = LocalDate.of(2026, 11, 20),
                    hero = hero,
                    recent = listOf(row),
                    trend =
                        listOf(
                            TrendColumn(november, income = 555_666_777L, expense = 111_222_333L, hasRows = true),
                        ),
                    netWorth =
                        NetWorthCardUi.Shown(
                            total = 777_888_999L,
                            change = 1L,
                            points = listOf(777_888_999L),
                        ),
                )
            val text =
                (plainEvents(merchant) + listOf(hero, loaded, BudgetUi.Failed, state, series, listState))
                    .joinToString { it.toString() }

            listOf(merchant, "123456789", "135792468", "246813579", "192837465", "314159265", "555666777", "777888999")
                .forEach { assertFalse(it, text.contains(it)) }
            assertTrue(text.contains("hasTotal=true"))
        }

    private fun overStatus() =
        BudgetStatus(
            testBudget("b", november, limit = 192_837_465L),
            spent = 314_159_265L,
            carry = 0,
            available = 192_837_465L,
            state = BudgetState.OVER,
            percent = 163,
        )

    private fun plainEvents(merchant: String): List<Any> =
        listOf(
            OverviewIntent.MerchantClicked(merchant),
            OverviewIntent.SetBudgetClicked,
            OverviewIntent.BudgetLinkClicked,
            OverviewIntent.RecentClicked("row"),
            OverviewIntent.RecentViewAllClicked,
            OverviewIntent.ColumnSelected(november),
            OverviewIntent.ToggleMerchants,
            OverviewEffect.OpenReport(november, ReportFilter.ByMerchant(merchant)),
            OverviewEffect.OpenBudgetEditor,
            OverviewEffect.OpenBudgetTab,
            OverviewEffect.OpenTransaction("row"),
            OverviewEffect.OpenTransactionsTab,
        )

    @Test
    fun `fresh install hides the card`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["sys_cash"] = testAccount(id = "sys_cash", initialBalance = 0)

            val state = open().state.value

            assertEquals(false, state.hasTransactions)
            assertEquals(NetWorthCardUi.Hidden, state.netWorth)
        }

    @Test
    fun `no counted account hides the card`() =
        runTest(mainRule.dispatcher) {
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))

            assertEquals(NetWorthCardUi.Hidden, open().state.value.netWorth)
        }

    @Test
    fun `card shows total and change`() =
        runTest(mainRule.dispatcher) {
            seedNetWorth()
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))

            assertEquals(
                NetWorthCardUi.Shown(1_500_000, 500_000, listOf(1_000_000, 1_500_000)),
                open().state.value.netWorth,
            )
        }

    @Test
    fun `a zero total with transactions still shows the card`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            transactions.transactionsFlow.value = listOf(expense("a", 10_000, "2026-11-03T05:00:00Z"))

            assertEquals(NetWorthCardUi.Shown(0, null, listOf(0)), open().state.value.netWorth)
        }

    @Test
    fun `net worth storage error hides the card and keeps the report`() =
        runTest(mainRule.dispatcher) {
            val broken = FakeAccountRepository()
            seedNetWorth(broken)
            broken.observeFailure = StorageException(SQLiteException("disk"))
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
            transactions.failObserve = StorageException(SQLiteException("disk"))

            val state = open().state.value

            assertTrue(state.hasError)
            assertEquals(NetWorthCardUi.Shown(1_500_000, 500_000, listOf(1_000_000, 1_500_000)), state.netWorth)
        }

    @Test
    fun `NetWorthClicked sends OpenNetWorth`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            vm.effects.test {
                vm.onIntent(OverviewIntent.NetWorthClicked)
                assertEquals(OverviewEffect.OpenNetWorth, awaitItem())
            }
        }

    @Test
    fun `resume in a new month updates the card`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            accounts.setBalanceSnapshots(listOf(closing(november, 2_000_000)))
            val vm = open()
            assertEquals(NetWorthCardUi.Shown(2_000_000, null, listOf(2_000_000)), vm.state.value.netWorth)

            clock.now = Instant.parse("2026-11-30T17:30:00Z") // 00:30 on 1 December in Ho Chi Minh City
            vm.onIntent(OverviewIntent.Resumed)
            advanceUntilIdle()

            assertEquals(NetWorthCardUi.Shown(2_000_000, 0, listOf(2_000_000, 2_000_000)), vm.state.value.netWorth)
        }

    @Test
    fun `fresh install never shows a skeleton card`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["sys_cash"] = testAccount(id = "sys_cash", initialBalance = 0)
            val vm = viewModel()

            vm.state.test {
                advanceUntilIdle()
                val seen = cancelAndConsumeRemainingEvents().mapNotNull { (it as? Event.Item)?.value }
                // Once the empty state shows, the card is never visible; the screen draws no skeleton there.
                assertTrue(
                    seen.none {
                        !it.isLoading && it.hasTransactions == false &&
                            it.netWorth is NetWorthCardUi.Shown
                    },
                )
                assertEquals(NetWorthCardUi.Hidden, seen.last().netWorth)
            }
        }

    @Test
    fun `card state strings carry no total`() {
        assertFalse(
            NetWorthCardUi.Shown(123_456_789, 987_654_321, listOf(123_456_789)).toString().contains("123456789"),
        )
        assertFalse(
            OverviewState(
                month = november,
                currentMonth = november,
                today = LocalDate.of(2026, 11, 15),
            ).toString().contains("Shown"),
        )
    }

    @Test
    fun `new month after midnight moves currentMonth on resume and on a new emission`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            clock.now = Instant.parse("2026-11-30T17:30:00Z") // 00:30 on 1 December in Ho Chi Minh City

            assertEquals(november, vm.state.value.currentMonth)
            vm.onIntent(OverviewIntent.Resumed)
            assertEquals(YearMonth.of(2026, 12), vm.state.value.currentMonth)

            clock.now = Instant.parse("2026-12-31T17:30:00Z")
            transactions.transactionsFlow.value = listOf(expense("a", 1, "2026-12-03T05:00:00Z"))
            advanceUntilIdle()
            assertEquals(YearMonth.of(2027, 1), vm.state.value.currentMonth)
        }
}
