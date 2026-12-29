package io.github.toanhp123.finote.ui.report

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
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportRow
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.AmountsHidden
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallLightAndDark
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.report.logic.byDay
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private val NOVEMBER: YearMonth = YearMonth.of(2026, 11)

// A fixed "today": rows 3 days after the first are today, 2 days after are yesterday. The rows carry no real clock.
private val TODAY: LocalDate = LocalDate.of(2026, 11, 6)
private val ZONE: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
private const val DAY_MILLIS = 86_400_000L
private val FIRST = Instant.parse("2026-11-03T05:00:00Z").toEpochMilli()

// Food: three spends and a refund. The refund reads +amount in green and the total is the sum.
@PreviewTest
@ScreenPreviews
@Composable
private fun ReportListCategoryPreview() =
    Frame(
        loaded(
            ReportFilter.ByCategory("sys_food"),
            spend("a", 45_000, 0, "Highlands Coffee"),
            spend("b", 250_000, 1, "Pho 24"),
            refund("c", 120_000, 2),
            spend("d", 85_000, 3, "Circle K", account = archived),
        ),
    )

// A category page with every block: the budget bar, the months and the parts above the day cards.
@PreviewTest
@TallScreenPreviews
@Composable
private fun ReportListCategoryBlocksPreview() = Frame(categoryPage())

// No budget that month and no subcategory entry: the months alone, with no gap for what is missing.
@PreviewTest
@TallLightAndDark
@Composable
private fun ReportListCategoryMonthsOnlyPreview() =
    Frame(categoryPage().let { it.copy(category = it.category?.copy(parts = emptyList(), budget = null)) })

// A month without rows keeps its blocks, then the empty text.
@PreviewTest
@TallLightAndDark
@Composable
private fun ReportListCategoryNoRowsPreview() =
    Frame(
        categoryPage().let { page ->
            page.copy(
                rows = emptyList(),
                days = emptyList(),
                total = 0,
                category =
                    page.category?.let {
                        it.copy(
                            months = it.months.dropLast(1) + MonthAmount(NOVEMBER, 0, hasRows = true),
                            parts = emptyList(),
                            budget = it.budget?.copy(spent = 0, state = BudgetState.NORMAL, percent = 0),
                        )
                    },
            )
        },
    )

@PreviewTest
@TallLightAndDark
@Composable
private fun ReportListCategoryHiddenPreview() = AmountsHidden { Frame(categoryPage()) }

// Refunds above spending: the total reads +amount in green, like the bucket on Overview.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun ReportListNetRefundPreview() =
    Frame(loaded(ReportFilter.ByCategory("sys_food"), refund("a", 230_000, 0), spend("b", 30_000, 1, "Pho 24")))

// A fee list: each row's amount is its fee, with no second fee line.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun ReportListFeesPreview() =
    Frame(loaded(ReportFilter.TransferFees, fee("a", 7_000, 0), fee("b", 7_000, 1), fee("c", 11_000, 2)))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun ReportListMerchantPreview() =
    Frame(
        loaded(
            ReportFilter.ByMerchant("Highlands Coffee"),
            spend("a", 45_000, 0, "Highlands Coffee"),
            spend("b", 62_000, 1, "Highlands Coffee"),
        ),
    )

// Vietnamese labels: two rows on one day share a card with a divider, and the headers read "Hôm nay" and "Hôm qua".
@PreviewTest
@Preview(name = "Vietnamese", device = PHONE, locale = "vi")
@Composable
private fun ReportListVietnamesePreview() =
    Frame(
        loaded(
            ReportFilter.ByCategory("sys_food"),
            spend("a", 45_000, 3, "Highlands Coffee"),
            spend("b", 250_000, 3, "Phở 24"),
            spend("c", 85_000, 2, "Circle K"),
            spend("d", 62_000, 0, "Bún chả Hương Liên"),
        ),
    )

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun ReportListEmptyPreview() = Frame(loaded(ReportFilter.ByCategory("sys_food")))

// Loading: the month shows, then five row blocks inside the `lg` side margin.
@PreviewTest
@ScreenPreviews
@Composable
private fun ReportListLoadingPreview() =
    Frame(ReportListState(month = NOVEMBER, filter = ReportFilter.ByCategory("sys_food"), today = TODAY))

// A failed load: the month stays, with the shared error state and its Retry.
@PreviewTest
@ScreenPreviews
@Composable
private fun ReportListErrorPreview() =
    Frame(
        ReportListState(
            isLoading = false,
            hasError = true,
            month = NOVEMBER,
            filter = ReportFilter.ByCategory("sys_food"),
            today = TODAY,
        ),
    )

@Composable
private fun Frame(state: ReportListState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            ReportListScreen(
                state = state,
                onIntent = {},
                onBack = {},
                modifier = Modifier.statusBarsPadding(),
                // What `ScaffoldPadding.list` hands a pushed list screen.
                contentPadding = PaddingValues(vertical = FinoteTheme.spacing.sm),
            )
        }
    }
}

private fun loaded(
    filter: ReportFilter,
    vararg rows: ReportRow,
) = ReportListState(
    isLoading = false,
    today = TODAY,
    month = NOVEMBER,
    filter = filter,
    rows = rows.sortedByDescending { it.transaction.timestamp },
    days = rows.sortedByDescending { it.transaction.timestamp }.byDay(ZONE),
    total = rows.sumOf { it.amount },
    accountsById = listOf(bank, cash, archived).associateBy { it.id },
    categoriesById = listOf(food).associateBy { it.id },
    openableAccountIds = setOf(bank.id),
)

private fun categoryPage(): ReportListState {
    val page =
        loaded(
            ReportFilter.ByCategory("sys_food"),
            spend("a", 45_000, 0, "Highlands Coffee"),
            spend("b", 250_000, 1, "Pho 24"),
            spend("c", 85_000, 3, "Circle K"),
        )
    val months =
        listOf(2_100_000L, 2_600_000L, -120_000L, 3_100_000L, 2_800_000L, page.total).mapIndexed { index, amount ->
            MonthAmount(NOVEMBER.minusMonths(5L - index), amount, hasRows = true)
        }
    return page.copy(
        category =
            CategoryBlocks(
                months = months,
                parts = listOf(CategoryPart("coffee", 250_000), CategoryPart("sys_food", 130_000)),
                budget =
                    BudgetStatus(
                        budget = Budget("b", "sys_food", 400_000, NOVEMBER, false, 80, null, 0, 0),
                        spent = page.total,
                        carry = 0,
                        available = 400_000,
                        state = BudgetState.WARNING,
                        percent = 95,
                    ),
            ),
        categoriesById = listOf(food, coffee).associateBy { it.id },
    )
}

private fun spend(
    id: String,
    amount: Long,
    daysAfter: Long,
    merchant: String,
    account: Account = bank,
) = ReportRow(transaction(id, TransactionType.EXPENSE, amount, daysAfter, account, merchant, "sys_food"), amount)

private fun refund(
    id: String,
    amount: Long,
    daysAfter: Long,
) = ReportRow(transaction(id, TransactionType.REFUND, amount, daysAfter, bank, "Pho 24", "sys_food"), -amount)

private fun fee(
    id: String,
    fee: Long,
    daysAfter: Long,
) = ReportRow(
    transaction(id, TransactionType.TRANSFER, 2_000_000, daysAfter, bank, null, null, to = cash.id, fee = fee),
    fee,
)

private fun transaction(
    id: String,
    type: TransactionType,
    amount: Long,
    daysAfter: Long,
    account: Account,
    merchant: String?,
    category: String?,
    to: String? = null,
    fee: Long = 0,
): Transaction {
    val at = FIRST + daysAfter * DAY_MILLIS
    return Transaction(
        id = id,
        amount = amount,
        feeAmount = fee,
        type = type,
        adjustmentDirection = null,
        accountId = account.id,
        toAccountId = to,
        timestamp = at,
        deletedAt = null,
        createdAt = at,
        updatedAt = at,
        categoryId = category,
        merchantName = merchant,
    )
}

private fun account(
    id: String,
    name: String,
    isArchived: Boolean = false,
) = Account(
    id = id,
    name = name,
    type = AccountType.BANK,
    initialBalance = 0,
    currentBalance = 0,
    currency = "VND",
    icon = "payments",
    color = PreviewGreenArgb,
    sortOrder = 0,
    isExcludedFromNetWorth = false,
    isArchived = isArchived,
    isInitialized = false,
    createdAt = 0,
    updatedAt = 0,
    deletedAt = null,
)

private val bank = account("acc-bank", "Vietcombank")
private val cash = account("acc-cash", "Cash")
private val archived = account("acc-old", "MoMo", isArchived = true)

private val food =
    Category(
        id = "sys_food",
        name = "sys_food",
        nameKey = "sys_food",
        icon = "restaurant",
        color = PreviewRedArgb,
        type = CategoryType.EXPENSE,
        parentId = null,
        isSystemDefault = true,
        isHidden = false,
        sortOrder = 0,
        createdAt = 0,
        updatedAt = 0,
        deletedAt = null,
    )

private val coffee =
    food.copy(id = "coffee", name = "Coffee", nameKey = null, icon = "local_cafe", parentId = food.id)
