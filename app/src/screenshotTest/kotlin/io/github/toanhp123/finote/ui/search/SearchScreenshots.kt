package io.github.toanhp123.finote.ui.search

import android.content.res.Configuration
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
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.report.model.IncomeExpense
import io.github.toanhp123.finote.domain.search.model.SearchFilter
import io.github.toanhp123.finote.domain.search.model.SearchResult
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.model.groupByDay
import io.github.toanhp123.finote.ui.LightAndLarge
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

// Nothing typed: the hint explains what to type.
@PreviewTest
@ScreenPreviews
@Composable
private fun SearchHintPreview() = Frame(base(SearchFilter()))

// Text, a time and a category: the total line, day headers without a net, an archived and an adjustment row read-only.
@PreviewTest
@ScreenPreviews
@Composable
private fun SearchResultsPreview() =
    Frame(
        base(SearchFilter(text = "an", time = SearchTime.THIS_MONTH, categoryId = "sys_food"), results()),
    )

// Account and two tags chosen: the chips show the account name and "2 tags".
@PreviewTest
@LightAndLarge
@Composable
private fun SearchChipsSetPreview() =
    Frame(
        base(
            SearchFilter(text = "an", accountId = bank.id, tagIds = setOf("tag-trip", "tag-tet")),
            results(),
        ),
    )

@PreviewTest
@LightAndLarge
@Composable
private fun SearchOneTagPreview() = Frame(base(SearchFilter(tagIds = setOf("tag-trip")), results()))

@PreviewTest
@ScreenPreviews
@Composable
private fun SearchNoResultsPreview() =
    Frame(base(SearchFilter(text = "xyz"), SearchResult(emptyList(), IncomeExpense(0, 0))))

// Refunds above spending: the total line says so in words, with the amount as a plain number.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun SearchRefundTotalPreview() =
    Frame(base(SearchFilter(text = "an"), results().copy(totals = IncomeExpense(income = 0, expense = -230_000))))

// Vietnamese labels: the day headers read "Hôm nay" and "Hôm qua", the rows share one card per day.
@PreviewTest
@Preview(name = "Vietnamese", device = PHONE, locale = "vi")
@Composable
private fun SearchVietnamesePreview() = Frame(base(SearchFilter(text = "an", time = SearchTime.THIS_MONTH), results()))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun SearchLoadingPreview() = Frame(base(SearchFilter(text = "an")).copy(isLoading = true, result = null))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SearchErrorPreview() = Frame(base(SearchFilter(text = "an")).copy(hasError = true, result = null))

@PreviewTest
@LightAndLarge
@Composable
private fun SearchTimePickerPreview() =
    Frame(base(SearchFilter(time = SearchTime.LAST_MONTH)).copy(picker = SearchPicker.TIME))

@PreviewTest
@LightAndLarge
@Composable
private fun SearchAccountPickerPreview() =
    Frame(base(SearchFilter(accountId = bank.id)).copy(picker = SearchPicker.ACCOUNT))

@PreviewTest
@LightAndLarge
@Composable
private fun SearchCategoryPickerPreview() =
    Frame(base(SearchFilter(categoryId = "sys_food")).copy(picker = SearchPicker.CATEGORY))

@PreviewTest
@LightAndLarge
@Composable
private fun SearchTagPickerPreview() =
    Frame(base(SearchFilter(tagIds = setOf("tag-trip"))).copy(picker = SearchPicker.TAG))

@Composable
private fun Frame(state: SearchState) {
    FinoteTheme {
        // The padding goes on the screen, not the Box: the open sheet then covers the status bar area too.
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            SearchScreen(
                state = state,
                onIntent = {},
                onBack = {},
                modifier = Modifier.statusBarsPadding(),
                contentPadding = PaddingValues(bottom = FinoteTheme.spacing.xxl),
            )
        }
    }
}

// A fixed "today": the day labels must not move with the date the test runs.
private val TODAY: LocalDate = LocalDate.of(2026, 11, 4)
private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

private fun base(
    filter: SearchFilter,
    result: SearchResult = SearchResult(emptyList(), IncomeExpense(0, 0)),
) = SearchState(
    filter = filter,
    isLoading = false,
    today = TODAY,
    result = result,
    accounts = listOf(cash, bank, momo),
    categories = categories,
    tags = tags,
    openableAccountIds = setOf(cash.id, bank.id),
)

private fun results(): SearchResult {
    val rows =
        listOf(
            row("t1", TransactionType.EXPENSE, 65_000, at(TODAY, 12), "sys_food_coffee", "Pho Thin"),
            row("t2", TransactionType.EXPENSE, 45_000, at(TODAY, 8), "sys_food_coffee", "Highlands Coffee"),
            row("t3", TransactionType.INCOME, 500_000, at(TODAY.minusDays(1), 20), "sys_income_salary", "Bonus"),
            row(
                "t4",
                TransactionType.ADJUSTMENT,
                120_000,
                at(TODAY.minusDays(1), 10),
                direction = AdjustmentDirection.OUT,
            ),
            row("t5", TransactionType.EXPENSE, 80_000, at(TODAY.minusDays(6), 12), "sys_food", "Bun cha", momo.id),
        )
    return SearchResult(groupByDay(rows, zone, null), IncomeExpense(income = 500_000, expense = 190_000))
}

private fun at(
    date: LocalDate,
    hour: Int,
): Long =
    LocalDateTime
        .of(date, LocalTime.of(hour, 0))
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

private fun row(
    id: String,
    type: TransactionType,
    amount: Long,
    at: Long,
    category: String? = null,
    merchant: String? = null,
    account: String = bank.id,
    direction: AdjustmentDirection? = null,
) = Transaction(
    id = id,
    amount = amount,
    feeAmount = 0,
    type = type,
    adjustmentDirection = direction,
    accountId = account,
    toAccountId = null,
    timestamp = at,
    deletedAt = null,
    createdAt = at,
    updatedAt = at,
    categoryId = category,
    merchantName = merchant,
)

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

private val cash = account("acc-cash", "Cash")
private val bank = account("acc-bank", "Vietcombank")
private val momo = account("acc-momo", "MoMo", isArchived = true)

private val categories =
    listOf(
        category("sys_food", CategoryType.EXPENSE, "restaurant", PreviewRedArgb),
        category("sys_food_coffee", CategoryType.EXPENSE, "restaurant", PreviewRedArgb, parentId = "sys_food"),
        category("old_gym", CategoryType.EXPENSE, "restaurant", PreviewRedArgb, isHidden = true, nameKey = null),
        category("sys_income_salary", CategoryType.INCOME, "work", PreviewGreenArgb),
    )

private fun category(
    id: String,
    type: CategoryType,
    icon: String,
    color: Int,
    parentId: String? = null,
    isHidden: Boolean = false,
    nameKey: String? = id,
) = Category(
    id = id,
    name = id,
    nameKey = nameKey,
    icon = icon,
    color = color,
    type = type,
    parentId = parentId,
    isSystemDefault = nameKey != null,
    isHidden = isHidden,
    sortOrder = 0,
    createdAt = 0,
    updatedAt = 0,
    deletedAt = null,
)

private val tags =
    listOf(
        tag("tag-trip", "Da Lat trip"),
        tag("tag-tet", "Tet", isArchived = true),
    )

private fun tag(
    id: String,
    name: String,
    isArchived: Boolean = false,
) = Tag(id, name, PreviewGreenArgb, isArchived, createdAt = 0, updatedAt = 0, deletedAt = null)
