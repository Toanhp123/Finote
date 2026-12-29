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
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.AmountsHidden
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.TallLightAndDark
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.component.DuesSheet
import io.github.toanhp123.finote.ui.previewBill
import java.time.LocalDate
import java.time.YearMonth

private val NOVEMBER: YearMonth = YearMonth.of(2026, 11)
private const val TODAY_DAY = 15
private val TODAY: LocalDate = NOVEMBER.atDay(TODAY_DAY)

@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewFullPreview() = Frame(populated())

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

// No row yet but accounts hold money: the account cards and the net worth row follow the empty state.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewNoDataWithAccountsPreview() =
    Frame(populated().copy(hasTransactions = false, report = null, accounts = manyAccounts))

// The row of cards: a single account, a bank's two as one card, and a credit card with a due date.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewAccountsPreview() =
    Frame(populated().copy(accounts = manyAccounts, bankNames = mapOf("com.example.bank" to "Example Bank")))

// Nothing to show as a card: no heading, only the net worth row.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewNoAccountsPreview() = Frame(populated().copy(accounts = emptyList()))

// Amounts of billions and a long name: the figures shrink, the name ends in an ellipsis.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewLongAmountsPreview() =
    Frame(
        populated().copy(
            accounts =
                listOf(
                    bank.copy(name = "Household savings and travel fund", currentBalance = 999_999_999_999),
                    creditCard.copy(currentBalance = -250_000_000_000),
                ),
            netWorth = NetWorthCardUi.Shown(total = 749_999_999_999, change = null),
        ),
    )

// The net worth row below zero and while its total loads.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewNetWorthNegativePreview() =
    Frame(populated().copy(netWorth = NetWorthCardUi.Shown(total = -2_400_000, change = null)))

@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewNetWorthLoadingPreview() = Frame(populated().copy(netWorth = NetWorthCardUi.Loading))

// The first load: no figure yet, so the hero card and three rows are skeletons under the title.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewLoadingPreview() = Frame(OverviewState(month = NOVEMBER, today = TODAY, hasTransactions = true))

// A storage error before the first answer: only the title and the error state with Retry.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewFirstErrorPreview() =
    Frame(OverviewState(isLoading = false, hasError = true, month = NOVEMBER, today = TODAY))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun OverviewErrorPreview() = Frame(populated().copy(report = null, hasError = true))

// Refunds above spending: the hero says so in words.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewRefundPreview() = Frame(populated(report = report(income = 1_000_000, expense = -120_000)))

// Path A: a total budget with room left after the bills (the mock figures of the spec: 70.000 to spend, 4.375 a day),
// and one category near its limit under "Cần chú ý".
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

// The attention block with every kind of row: capture off, one late bill, a category near its limit, uncategorized.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewAttentionPreview() = Frame(attention(question("Internet", 220_000, daysLate = 3)), true)

// Several bills waiting are one row with their count.
@PreviewTest
@TallScreenPreviews
@Composable
private fun OverviewAttentionSeveralPreview() =
    Frame(attention(question("Internet", 220_000, daysLate = 3), question("Music", 130_000, daysLate = 0)))

// What the bills line opens: a date, a count of payments, and a late one.
@PreviewTest
@FinotePreviews
@Composable
private fun DuesSheetPreview() {
    FinoteTheme {
        DuesSheet(dues = dues, isVisible = true, today = TODAY, onRecurring = {}, onDismiss = {})
    }
}

// Amounts hidden: the closed eye, the mask everywhere, no change line.
@PreviewTest
@TallLightAndDark
@Composable
private fun OverviewAmountsHiddenPreview() =
    AmountsHidden {
        Frame(
            populated(
                budget =
                    BudgetUi.Loaded(
                        total = budgetStatus(null, limit = 12_000_000, spent = 8_450_000, state = BudgetState.NORMAL),
                        attention = listOf(budgetStatus("sys_food", limit = 3_500_000, spent = 3_200_000)),
                    ),
            ).copy(isAmountsHidden = true),
        )
    }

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
        today = TODAY,
        report = report,
        hero = HeroUi(report.month, report, budget, dues),
        categoriesById = categories.associateBy { it.id },
        netWorth = NetWorthCardUi.Shown(total = 12_450_000, change = 850_000, points = netWorthPoints),
        recent = recent,
        accounts = listOf(bank),
        bankNames = emptyMap(),
    )

private fun attention(vararg questions: PeriodItem): OverviewState {
    val food = budgetStatus("sys_food", limit = 3_500_000, spent = 3_200_000)
    return populated(
        report = report().copy(uncategorizedCount = 4, uncategorizedIncomeCount = 2),
        budget = BudgetUi.Loaded(total = null, attention = listOf(food)),
    ).copy(questions = questions.toList(), accounts = listOf(bank.copy(bankPackageName = "com.example.bank")))
}

private fun question(
    name: String,
    amount: Long,
    daysLate: Int,
): PeriodItem {
    val bill = previewBill(name, amount, TODAY.minusDays(daysLate.toLong()))
    val period =
        RecurringPeriod(
            id = name,
            planId = name,
            dueDate = bill.dates.first(),
            status = PeriodStatus.OPEN,
            transactionId = null,
            isWriteBlocked = false,
            rejectedTransactionIds = emptySet(),
            remindedAt = null,
            askedAt = null,
            createdAt = 0,
            updatedAt = 0,
        )
    return PeriodItem(bill.plan, period, daysLate)
}

private val dues =
    MonthDues(
        NOVEMBER,
        listOf(
            previewBill("Internet", 220_000, NOVEMBER.atDay(10)),
            previewBill("Rent", 3_000_000, NOVEMBER.atDay(20)),
            previewBill("Music", 130_000, NOVEMBER.atDay(18), NOVEMBER.atDay(25)),
        ),
    )

private val netWorthPoints = listOf(9_800_000L, 10_400_000L, 10_100_000L, 11_300_000L, 11_600_000L, 12_450_000L)

private fun budgetStatus(
    categoryId: String?,
    limit: Long,
    spent: Long,
    state: BudgetState = BudgetState.WARNING,
) = BudgetStatus(
    budget = Budget("b-$categoryId", categoryId, limit, NOVEMBER, false, 80, null, 0, 0),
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

private val creditCard =
    bank.copy(
        id = "acc_card",
        name = "Credit card",
        type = AccountType.CREDIT_CARD,
        currentBalance = -1_250_000,
        sortOrder = 3,
        dueDay = 5,
    )

private val manyAccounts =
    listOf(
        bank.copy(id = "acc_cash", name = "Cash", type = AccountType.CASH, currentBalance = 850_000),
        bank.copy(id = "acc_pay", bankPackageName = "com.example.bank", currentBalance = 7_400_000, sortOrder = 1),
        bank.copy(id = "acc_save", bankPackageName = "com.example.bank", currentBalance = 5_450_000, sortOrder = 2),
        creditCard,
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

private fun report(
    income: Long = 15_000_000,
    expense: Long = 8_450_000,
) = MonthReport(
    month = NOVEMBER,
    income = income,
    expense = expense,
    net = income - expense,
    buckets = emptyList(),
    merchants = emptyList(),
    expenseByCategory = emptyMap(),
    pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
    hasFutureRows = false,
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
