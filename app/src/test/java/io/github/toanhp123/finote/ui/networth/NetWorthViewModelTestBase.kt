package io.github.toanhp123.finote.ui.networth

import io.github.toanhp123.finote.domain.account.model.MonthlyBalance
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.networth.usecase.ObserveNetWorthUseCase
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import org.junit.Rule
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** The setup the net worth ViewModel tests share: a clock the test moves, a fake account store and a seed. */
open class NetWorthViewModelTestBase {
    @get:Rule
    val mainRule = MainDispatcherRule()

    protected val clock = MutableClock(Instant.parse("2026-11-30T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    protected val accounts = FakeAccountRepository()

    protected fun viewModel() = NetWorthViewModel(ObserveNetWorthUseCase(accounts), clock, isDebuggable = true)

    private fun row(
        month: YearMonth,
        closing: Long,
    ) = MonthlyBalance(
        accountId = "a",
        monthYear = month.toString(),
        openingBalance = 0,
        closingBalance = closing,
        totalIncome = 0,
        totalExpense = 0,
        totalTransferIn = 0,
        totalTransferOut = 0,
    )

    /** One counted account with a row in each of [count] months, ending in November 2026. */
    protected fun seed(count: Int) {
        accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
        val november = YearMonth.of(2026, 11)
        accounts.setBalanceSnapshots(List(count) { row(november.minusMonths((count - 1 - it).toLong()), it + 1L) })
    }
}

class MutableClock(
    var now: Instant,
    private val zone: ZoneId,
) : Clock() {
    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)

    override fun instant(): Instant = now
}
