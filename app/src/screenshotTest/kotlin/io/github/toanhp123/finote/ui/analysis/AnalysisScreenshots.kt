package io.github.toanhp123.finote.ui.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.IncomeReport
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.ui.AmountsHidden
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallLightAndDark
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.YearMonth

private val NOVEMBER: YearMonth = YearMonth.of(2026, 11)
private const val TODAY_DAY = 15
private val TODAY: LocalDate = NOVEMBER.atDay(TODAY_DAY)
private const val TALL = "spec:width=360dp,height=1500dp"

@PreviewTest
@TallScreenPreviews
@Composable
private fun SpendingPreview() = Frame(populated())

// Vietnamese names with diacritics: the merchant monogram must keep "Đ", "Ă" and "Ư" whole.
@PreviewTest
@Preview(name = "Vietnamese", device = TALL, locale = "vi")
@Composable
private fun SpendingVietnamesePreview() =
    Frame(
        populated(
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

@PreviewTest
@Preview(name = "Light", device = TALL)
@Composable
private fun SpendingExpandedPreview() = Frame(populated().copy(isBucketListExpanded = true))

// Rows dated ahead: no change chip and no biggest rise, and the note says why.
@PreviewTest
@Preview(name = "Light", device = TALL)
@Composable
private fun SpendingFutureRowsPreview() =
    Frame(
        populated(
            // Two million is dated ahead: the pace stops today, the total does not.
            report(hasFutureRows = true, pace = Pace(percent = -14, curveTo(6_450_000), curveTo(7_530_000))),
        ),
    )

// Refunds above spending: the card says so in words, a refunded bucket reads +amount in green and has no share.
@PreviewTest
@Preview(name = "Light", device = TALL)
@Composable
private fun SpendingRefundPreview() =
    Frame(
        populated(
            report(
                income = 1_000_000,
                expense = -120_000,
                buckets =
                    listOf(
                        BucketTotal(ReportFilter.ByCategory("sys_food"), 80_000),
                        BucketTotal(ReportFilter.Uncategorized, 30_000),
                        BucketTotal(ReportFilter.ByCategory("sys_shopping"), -230_000),
                    ),
                bucketsLastMonth = emptyMap(),
                merchants = emptyList(),
                pace = Pace(percent = null, thisMonth = curveTo(-120_000), lastMonth = emptyList()),
            ),
        ),
    )

// Income only: spent is zero, this month's line is flat at zero, last month has spending.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun SpendingIncomeOnlyPreview() =
    Frame(populated(incomeOnly(Pace(percent = -100, curveTo(0), curveTo(3_750_000)))))

// Income only, and no spending last month either: a flat line, no sentence, no last-month line, no chip.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun SpendingNoBasisPreview() = Frame(populated(incomeOnly(Pace(percent = null, curveTo(0), emptyList()))))

// Moving to an earlier month: the old figures stay, dimmed, until the new month arrives.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun SpendingMonthChangePreview() = Frame(populated().copy(isLoading = true, month = NOVEMBER.minusMonths(1)))

@PreviewTest
@ScreenPreviews
@Composable
private fun SpendingEmptyPreview() = Frame(populated(emptyReport()))

@PreviewTest
@TallScreenPreviews
@Composable
private fun IncomePreview() = Frame(populated().copy(section = AnalysisSection.INCOME))

// A row dated ahead: a note takes the chip's place.
@PreviewTest
@Preview(name = "Light", device = TALL)
@Composable
private fun IncomeFutureRowsPreview() =
    Frame(populated(report(hasFutureRows = true)).copy(section = AnalysisSection.INCOME))

// No income this month: 0 ₫, no source list; the six months stay.
@PreviewTest
@TallLightAndDark
@Composable
private fun IncomeWithoutIncomePreview() =
    Frame(
        populated(report(income = 0).copy(incomeReport = IncomeReport())).copy(section = AnalysisSection.INCOME),
    )

@PreviewTest
@TallScreenPreviews
@Composable
private fun CashFlowPreview() = Frame(populated().copy(section = AnalysisSection.CASH_FLOW))

@PreviewTest
@Preview(name = "Vietnamese", device = PHONE, locale = "vi")
@Composable
private fun CashFlowVietnamesePreview() = Frame(populated().copy(section = AnalysisSection.CASH_FLOW))

// A past month that spent more than it earned: plain "Net", and the next-month button is enabled.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun CashFlowOverspentPreview() =
    Frame(
        populated(report(month = NOVEMBER.minusMonths(1), income = 6_000_000))
            .copy(section = AnalysisSection.CASH_FLOW),
    )

// The trend has not answered: its place is kept, so net worth stays where it is.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun CashFlowTrendLoadingPreview() = Frame(populated().copy(section = AnalysisSection.CASH_FLOW, trend = null))

// No row this month: the trend and net worth still show.
@PreviewTest
@ScreenPreviews
@Composable
private fun CashFlowEmptyPreview() = Frame(populated(emptyReport()).copy(section = AnalysisSection.CASH_FLOW))

@PreviewTest
@ScreenPreviews
@Composable
private fun AnalysisLoadingPreview() = Frame(AnalysisState(month = NOVEMBER, currentMonth = NOVEMBER, today = TODAY))

@PreviewTest
@ScreenPreviews
@Composable
private fun AnalysisErrorPreview() =
    Frame(
        AnalysisState(isLoading = false, hasError = true, month = NOVEMBER, currentMonth = NOVEMBER, today = TODAY),
    )

// Amounts hidden: the mask and no change chip; the lines and shares stay.
@PreviewTest
@TallLightAndDark
@Composable
private fun SpendingAmountsHiddenPreview() =
    AmountsHidden {
        Frame(populated())
    }

// Amounts hidden: the sources keep their shares and the columns stay; no figure and no change chip.
@PreviewTest
@TallLightAndDark
@Composable
private fun IncomeAmountsHiddenPreview() =
    AmountsHidden {
        Frame(populated().copy(section = AnalysisSection.INCOME))
    }

// Amounts hidden: the columns stay, their figures and the net worth change do not.
@PreviewTest
@TallLightAndDark
@Composable
private fun CashFlowAmountsHiddenPreview() =
    AmountsHidden {
        Frame(populated().copy(section = AnalysisSection.CASH_FLOW))
    }

@Composable
private fun Frame(state: AnalysisState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            AnalysisScreen(
                state = state,
                onIntent = {},
                modifier = Modifier.statusBarsPadding(),
                contentPadding = PaddingValues(bottom = FinoteTheme.spacing.xxl),
            )
        }
    }
}

private fun populated(report: MonthReport = report()): AnalysisState =
    AnalysisState(
        isLoading = false,
        month = report.month,
        currentMonth = NOVEMBER,
        today = TODAY,
        report = report,
        categoriesById = categories.associateBy { it.id },
        budget = MonthBudget(report.month, totalBudget(report.month)),
        trend = trendEndingWith(report),
        netWorth =
            NetWorthCardUi.Shown(
                total = 12_450_000,
                change = 850_000,
                points = listOf(9_800_000, 10_400_000, 10_100_000, 11_300_000, 11_600_000, 12_450_000),
            ),
    )

private fun totalBudget(month: YearMonth) =
    BudgetStatus(
        budget = Budget("b-total", null, 12_000_000, month, false, 80, null, 0, 0),
        spent = 8_450_000,
        carry = 0,
        available = 12_000_000,
        state = BudgetState.NORMAL,
        percent = 70,
    )

// Five earlier months, then the viewed one with the report's own figures.
private fun trendEndingWith(report: MonthReport) =
    listOf(
        14_000_000L to 9_800_000L,
        14_000_000L to 12_300_000L,
        15_000_000L to 15_900_000L,
        14_500_000L to 11_200_000L,
        15_000_000L to 10_100_000L,
    ).mapIndexed { i, (income, expense) ->
        TrendColumn(report.month.minusMonths(5L - i), income, expense, hasRows = true)
    } + TrendColumn(report.month, report.income, report.expense, report.hasRows)

// A straight cumulative line that ends at [total], so the pace agrees with the month's spending.
private fun curveTo(total: Long): List<Long> = List(TODAY_DAY) { total * (it + 1) / TODAY_DAY }

private fun report(
    month: YearMonth = NOVEMBER,
    income: Long = 15_000_000,
    expense: Long = 8_450_000,
    buckets: List<BucketTotal> = defaultBuckets,
    bucketsLastMonth: Map<ReportFilter, Long> = defaultBucketsLastMonth,
    merchants: List<MerchantTotal> = defaultMerchants,
    pace: Pace = Pace(percent = 12, thisMonth = curveTo(expense), lastMonth = curveTo(7_530_000)),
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
    bucketsSamePeriodLastMonth = bucketsLastMonth,
    hasRows = true,
    incomeReport = defaultIncomeReport,
)

private fun incomeOnly(pace: Pace) =
    report(expense = 0, buckets = emptyList(), bucketsLastMonth = emptyMap(), merchants = emptyList(), pace = pace)

private fun emptyReport() =
    incomeOnly(Pace(percent = null, curveTo(0), emptyList())).copy(income = 0, net = 0, hasRows = false)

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

private val defaultBucketsLastMonth: Map<ReportFilter, Long> =
    mapOf(
        ReportFilter.ByCategory("sys_food") to 2_350_000L,
        ReportFilter.ByCategory("sys_transport") to 1_950_000L,
        ReportFilter.ByCategory("sys_housing") to 1_500_000L,
        ReportFilter.ByCategory("sys_shopping") to 700_000L,
    )

private val defaultIncomeReport =
    IncomeReport(
        sources =
            listOf(
                BucketTotal(ReportFilter.IncomeByCategory("sys_income_salary"), 12_000_000),
                BucketTotal(ReportFilter.IncomeByCategory("sys_income_business"), 2_000_000),
                BucketTotal(ReportFilter.UncategorizedIncome, 1_000_000),
            ),
        lastMonth = 14_000_000,
        percent = 7,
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
        category("sys_income_salary", "payments", 0xFF00897B.toInt()),
        category("sys_income_business", "storefront", 0xFF3949AB.toInt()),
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
