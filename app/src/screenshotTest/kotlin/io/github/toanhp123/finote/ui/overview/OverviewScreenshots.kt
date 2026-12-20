package io.github.toanhp123.finote.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.YearMonth

private val NOVEMBER: YearMonth = YearMonth.of(2026, 11)
private const val TODAY_DAY = 15
private val TODAY: LocalDate = NOVEMBER.atDay(TODAY_DAY)
private const val LAST_MONTH_DAYS = 30

@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewFullPreview() = Frame(populated())

@PreviewTest
@Preview(name = "Light", device = "spec:width=360dp,height=1500dp")
@Composable
private fun OverviewExpandedPreview() = Frame(populated().copy(isBucketListExpanded = true))

// Income only: Spent is zero, this month's line is flat at zero, last month has spending.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewIncomeOnlyPreview() =
    Frame(
        populated(
            report =
                report(
                    income = 15_000_000,
                    expense = 0,
                    pace =
                        Pace(
                            percent = -100,
                            thisMonth = cumulative(TODAY_DAY, 0),
                            lastMonth = cumulative(TODAY_DAY, 250_000),
                        ),
                ),
        ),
    )

// Income only, and no spending last month either: a flat line, no sentence, no last-month line.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNoBasisPreview() =
    Frame(
        populated(
            report =
                report(
                    income = 15_000_000,
                    expense = 0,
                    pace = Pace(percent = null, thisMonth = cumulative(TODAY_DAY, 0), lastMonth = emptyList()),
                ),
        ),
    )

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNoDataPreview() =
    Frame(populated().copy(hasTransactions = false, report = null, netWorth = NetWorthCardUi.Hidden))

// No row yet and the listener is off: the empty state offers to turn capture on.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNoDataListenerOffPreview() =
    Frame(populated().copy(hasTransactions = false, report = null), isListenerOff = true)

// No row yet but accounts hold money: the hero card shows the net worth row above the empty state.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNoDataWithCardPreview() = Frame(populated().copy(hasTransactions = false, report = null))

// The card in each shape: a fall, a total with no change line (first month), a negative total, the skeleton.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNetWorthFallPreview() =
    Frame(populated().copy(netWorth = NetWorthCardUi.Shown(total = 12_450_000, change = -3_200_000)))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNetWorthNoChangePreview() =
    Frame(populated().copy(netWorth = NetWorthCardUi.Shown(total = 12_450_000, change = null)))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNetWorthNegativePreview() =
    Frame(populated().copy(netWorth = NetWorthCardUi.Shown(total = -2_400_000, change = -1_100_000)))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNetWorthLoadingPreview() = Frame(populated().copy(netWorth = NetWorthCardUi.Loading))

// The first load: no figure yet, so the hero card and three rows are skeletons under the month header.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewLoadingPreview() =
    Frame(OverviewState(month = NOVEMBER, currentMonth = NOVEMBER, today = TODAY, hasTransactions = true))

// Moving to an earlier month: the old figures stay, dimmed, until the new month arrives.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewMonthChangePreview() = Frame(populated().copy(isLoading = true, month = NOVEMBER.minusMonths(1)))

// A storage error before the first answer: only the month header and the error state with Retry.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewFirstErrorPreview() =
    Frame(
        OverviewState(isLoading = false, hasError = true, month = NOVEMBER, currentMonth = NOVEMBER, today = TODAY),
    )

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewErrorPreview() = Frame(populated().copy(report = null, hasError = true))

// Refunds above spending: the hero says so in words, a refunded bucket reads +amount in green and has no share.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewRefundPreview() =
    Frame(
        populated(
            report =
                report(
                    income = 1_000_000,
                    expense = -120_000,
                    buckets =
                        listOf(
                            BucketTotal(ReportFilter.ByCategory("sys_food"), 80_000),
                            BucketTotal(ReportFilter.Uncategorized, 30_000),
                            BucketTotal(ReportFilter.ByCategory("sys_shopping"), -230_000),
                        ),
                    merchants = emptyList(),
                    pace = Pace(percent = null, thisMonth = cumulative(TODAY_DAY, -8_000), lastMonth = emptyList()),
                ),
        ),
    )

// A past month: the next-month button is enabled.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewPastMonthPreview() =
    Frame(
        populated(report = report(month = NOVEMBER.minusMonths(1))).copy(month = NOVEMBER.minusMonths(1)),
    )

// Path A: a total budget with room left, and one category near its limit under "Cần chú ý".
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewBudgetPreview() =
    Frame(
        populated(
            budget =
                BudgetUi.Loaded(
                    total = budgetStatus(null, limit = 12_000_000, spent = 8_450_000, state = BudgetState.NORMAL),
                    attention = listOf(budgetStatus("sys_food", limit = 3_500_000, spent = 3_200_000)),
                ),
        ),
    )

// Path A over the limit: the hero turns to the "over" word and the red figure.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewBudgetOverPreview() =
    Frame(
        populated(
            budget =
                BudgetUi.Loaded(
                    total = budgetStatus(null, limit = 8_000_000, spent = 8_450_000, state = BudgetState.OVER),
                    attention = emptyList(),
                ),
        ),
    )

// Path A in a past month: no per-day line and no today marker.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewBudgetPastMonthPreview() {
    val month = NOVEMBER.minusMonths(1)
    Frame(
        populated(
            report = report(month = month),
            budget =
                BudgetUi.Loaded(
                    total =
                        budgetStatus(
                            null,
                            limit = 12_000_000,
                            spent = 8_450_000,
                            state = BudgetState.NORMAL,
                            month,
                        ),
                    attention = emptyList(),
                ),
        ).copy(month = month),
    )
}

// A net worth of 2,5 tỷ with a rise of 12,5 triệu: the footer must stay on two lines at 360dp.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewNetWorthLargePreview() =
    Frame(
        populated(
            budget =
                BudgetUi.Loaded(
                    total = budgetStatus(null, limit = 12_000_000, spent = 8_450_000, state = BudgetState.NORMAL),
                    attention = emptyList(),
                ),
        ).copy(netWorth = NetWorthCardUi.Shown(total = 2_450_000_000, change = 12_500_000, points = netWorthPoints)),
    )

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewFutureRowsPreview() = Frame(populated(report = report(hasFutureRows = true)))

// Vietnamese names with diacritics: the merchant monogram must keep "Đ", "Ă" and "Ư" whole.
@PreviewTest
@Preview(name = "Vietnamese", device = "spec:width=360dp,height=1500dp", locale = "vi")
@Composable
private fun OverviewVietnamesePreview() =
    Frame(
        populated(
            report =
                report(
                    merchants =
                        listOf(
                            MerchantTotal("Điện lực TP.HCM", 450_000),
                            MerchantTotal("Ăn vặt Bà Tư", 380_000),
                            MerchantTotal("Ứng dụng Grab", 220_000),
                        ),
                ),
        ),
    )

@Composable
private fun Frame(
    state: OverviewState,
    isListenerOff: Boolean = false,
) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            OverviewScreen(
                state = state,
                onIntent = {},
                modifier = Modifier.statusBarsPadding(),
                contentPadding = PaddingValues(bottom = FinoteTheme.spacing.xxl),
                isListenerOff = isListenerOff,
            )
        }
    }
}

private fun populated(
    report: MonthReport = report(),
    budget: BudgetUi = BudgetUi.Loaded(total = null, attention = emptyList()),
): OverviewState =
    OverviewState(
        isLoading = false,
        month = report.month,
        hasTransactions = true,
        currentMonth = NOVEMBER,
        today = TODAY,
        report = report,
        hero = HeroUi(report.month, report, budget),
        categoriesById = categories.associateBy { it.id },
        netWorth = NetWorthCardUi.Shown(total = 12_450_000, change = 850_000, points = netWorthPoints),
        recent = recent,
        accounts = listOf(bank),
        trend = trend,
    )

private val netWorthPoints = listOf(9_800_000L, 10_400_000L, 10_100_000L, 11_300_000L, 11_600_000L, 12_450_000L)

private fun budgetStatus(
    categoryId: String?,
    limit: Long,
    spent: Long,
    state: BudgetState = BudgetState.WARNING,
    month: YearMonth = NOVEMBER,
) = BudgetStatus(
    budget = Budget("b-$categoryId", categoryId, limit, month, false, 80, null, 0, 0),
    spent = spent,
    carry = 0,
    available = limit,
    state = state,
    percent = (spent * 100 / limit).toInt(),
)

private val bank =
    Account(
        id = "acc_bank",
        name = "Bank",
        type = AccountType.BANK,
        initialBalance = 0,
        currentBalance = 0,
        currency = "VND",
        icon = "payments",
        color = 0xFF1E88E5.toInt(),
        sortOrder = 0,
        isExcludedFromNetWorth = false,
        isArchived = false,
        isInitialized = true,
        createdAt = 0,
        updatedAt = 0,
        deletedAt = null,
    )

private val recent =
    listOf(
        transaction("t1", 45_000, TransactionType.EXPENSE, "sys_food", "Highlands Coffee"),
        transaction("t2", 120_000, TransactionType.EXPENSE, "sys_transport", "Grab"),
        transaction("t3", 15_000_000, TransactionType.INCOME, null, null),
    )

private fun transaction(
    id: String,
    amount: Long,
    type: TransactionType,
    categoryId: String?,
    merchant: String?,
) = Transaction(
    id = id,
    amount = amount,
    feeAmount = 0,
    type = type,
    adjustmentDirection = null,
    accountId = "acc_bank",
    toAccountId = null,
    timestamp = 0,
    deletedAt = null,
    createdAt = 0,
    updatedAt = 0,
    categoryId = categoryId,
    merchantName = merchant,
)

private val trend =
    listOf(
        trendColumn(6, 14_000_000, 9_800_000),
        trendColumn(5, 14_000_000, 12_300_000),
        trendColumn(4, 15_000_000, 15_900_000),
        trendColumn(3, 14_500_000, 11_200_000),
        trendColumn(2, 15_000_000, 10_100_000),
        trendColumn(1, 15_000_000, 8_450_000),
    )

// [back] months before November, so the last column is the current month.
private fun trendColumn(
    back: Int,
    income: Long,
    expense: Long,
) = TrendColumn(NOVEMBER.minusMonths(back - 1L), income, expense, hasRows = true)

private fun cumulative(
    days: Int,
    perDay: Long,
): List<Long> = List(days) { (it + 1) * perDay }

private fun report(
    month: YearMonth = NOVEMBER,
    income: Long = 15_000_000,
    expense: Long = 8_450_000,
    buckets: List<BucketTotal> = defaultBuckets,
    merchants: List<MerchantTotal> = defaultMerchants,
    pace: Pace =
        Pace(
            percent = 12,
            thisMonth = cumulative(TODAY_DAY, 563_000),
            lastMonth = cumulative(LAST_MONTH_DAYS, 251_000),
        ),
    hasFutureRows: Boolean = false,
) = MonthReport(
    month = month,
    income = income,
    expense = expense,
    net = income - expense,
    buckets = buckets,
    merchants = merchants,
    expenseByCategory = emptyMap(),
    pace = pace,
    hasFutureRows = hasFutureRows,
)

private val defaultBuckets =
    listOf(
        BucketTotal(ReportFilter.ByCategory("sys_food"), 3_200_000),
        BucketTotal(ReportFilter.ByCategory("sys_transport"), 1_800_000),
        BucketTotal(ReportFilter.ByCategory("sys_housing"), 1_500_000),
        BucketTotal(ReportFilter.ByCategory("sys_shopping"), 900_000),
        BucketTotal(ReportFilter.ByCategory("sys_health"), 500_000),
        BucketTotal(ReportFilter.Uncategorized, 350_000),
        BucketTotal(ReportFilter.TransferFees, 200_000),
    )

private val defaultMerchants =
    listOf(
        MerchantTotal("Highlands Coffee", 450_000),
        MerchantTotal("Grab", 380_000),
        MerchantTotal("Circle K", 220_000),
    )

private val categories =
    listOf(
        category("sys_food", "restaurant", 0xFFE53935.toInt()),
        category("sys_transport", "directions_car", 0xFF1E88E5.toInt()),
        category("sys_housing", "home", 0xFF43A047.toInt()),
        category("sys_shopping", "shopping_bag", 0xFF8E24AA.toInt()),
        category("sys_health", "medical_services", 0xFFFB8C00.toInt()),
    )

private fun category(
    key: String,
    icon: String,
    color: Int,
) = Category(
    id = key,
    name = key,
    nameKey = key,
    icon = icon,
    color = color,
    type = CategoryType.EXPENSE,
    parentId = null,
    isSystemDefault = true,
    isHidden = false,
    sortOrder = 0,
    createdAt = 0,
    updatedAt = 0,
    deletedAt = null,
)
