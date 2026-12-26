package io.github.toanhp123.finote.ui.transactions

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
import io.github.toanhp123.finote.domain.account.model.BalanceDrift
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.model.groupByDay
import io.github.toanhp123.finote.ui.AmountsHidden
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallLightAndDark
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionListPreview() = Frame(populated())

// A phone on its side at the largest font: the search entry and the chips are in the list, not pinned.
@PreviewTest
@Preview(name = "Large font", device = "spec:width=640dp,height=360dp,dpi=420", fontScale = 2f)
@Composable
private fun TransactionListShortWindowPreview() = Frame(populated())

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListEmptyPreview() = Frame(populated().copy(days = emptyList()))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListEmptyAccountPreview() =
    Frame(populated().copy(days = emptyList(), selectedAccountId = bank.id))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TransactionListErrorPreview() = Frame(populated().copy(days = emptyList(), hasError = true))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListLoadingPreview() = Frame(TransactionListState(today = TODAY))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListReimbursementPreview() = Frame(populated(withReimbursement = true))

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionListExcludedPreview() = Frame(populated(withExcluded = true))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListRefundPreview() = Frame(populated(withRefund = true))

// The transfer seen from its destination account: no fee line.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListTransferDestinationPreview() {
    val all = populated()
    val rows = all.days.flatMap { it.transactions }
    Frame(all.copy(selectedAccountId = momo.id, days = groupByDay(rows, zone, momo.id)))
}

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListPendingPreview() = Frame(pendingMode(populated(withReimbursement = true)))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListPendingEmptyPreview() =
    Frame(pendingMode(populated(withReimbursement = true)).copy(days = emptyList()))

// Amounts hidden: rows and day totals read as the mask.
@PreviewTest
@TallLightAndDark
@Composable
private fun TransactionListAmountsHiddenPreview() =
    AmountsHidden {
        Frame(populated(withReimbursement = true))
    }

// The reconcile sheet over the list: title, account, amounts and keypad scroll; Cancel and Save stay pinned.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Large font", device = PHONE, fontScale = 2f)
@Composable
private fun TransactionListReconcilePreview() {
    val account = bank.copy(currentBalance = 12_500_000)
    val state = populated()
    // The other accounts stay, so the rows behind the scrim keep their names.
    Frame(state.copy(reconcilingAccountId = account.id, accountsById = state.accountsById + (account.id to account)))
}

// The same sheet for a credit card: "In app" shows the debt as a positive number and the field asks for the debt.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TransactionListReconcileCardPreview() {
    val card = bank.copy(name = "Visa", type = AccountType.CREDIT_CARD, currentBalance = -1_200_000)
    val state = populated()
    Frame(state.copy(reconcilingAccountId = card.id, accountsById = state.accountsById + (card.id to card)))
}

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionListDriftPreview() =
    Frame(
        populated().copy(
            drifts =
                listOf(
                    BalanceDrift(bank.id),
                    BalanceDrift(cash.id),
                    BalanceDrift(momo.id),
                ),
        ),
    )

@PreviewTest
@Preview(name = "Vietnamese", device = PHONE, locale = "vi")
@Preview(name = "Large font", device = PHONE, fontScale = 2f)
@Composable
private fun TransactionListCardDriftPreview() {
    val card = bank.copy(name = "Visa", type = AccountType.CREDIT_CARD, currentBalance = -1_200_000)
    val state = populated()
    Frame(state.copy(drifts = listOf(BalanceDrift(card.id)), accountsById = state.accountsById + (card.id to card)))
}

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TransactionListInboxBannerPreview() = Frame(populated().copy(inboxBannerCount = 3))

// Vietnamese notes and account names with diacritics; category names come from the string resources.
@PreviewTest
@Preview(name = "Vietnamese", device = PHONE, locale = "vi")
@Composable
private fun TransactionListVietnamesePreview() {
    val all = populated()
    val notes = mapOf("t2" to "Cà phê sáng", "t3" to "Nạp ví MoMo", "t6" to "Tiền điện tháng 10")
    val rows = all.days.flatMap { it.transactions }.map { row -> notes[row.id]?.let { row.copy(note = it) } ?: row }
    val accounts = listOf(cash.copy(name = "Tiền mặt"), bank.copy(name = "Ngân hàng Á Châu"))
    val byId = (accounts + momo).associateBy { it.id }
    Frame(all.copy(accounts = accounts, accountsById = byId, days = groupByDay(rows, zone, null)))
}

@Composable
private fun Frame(state: TransactionListState) {
    FinoteTheme {
        // The padding goes on the screen, not the Box: the open sheet then covers the status bar area too.
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            TransactionListScreen(
                state = state,
                onIntent = {},
                modifier = Modifier.statusBarsPadding(),
                contentPadding = PaddingValues(bottom = FinoteTheme.spacing.xxl),
            )
        }
    }
}

// A fixed "today": the day labels must not move with the date the test runs.
private val TODAY: LocalDate = LocalDate.of(2026, 11, 4)
private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

private fun at(
    date: LocalDate,
    hour: Int,
): Long =
    LocalDateTime
        .of(date, LocalTime.of(hour, 0))
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

private fun pendingMode(all: TransactionListState): TransactionListState {
    val pending =
        all.days
            .flatMap { it.transactions }
            .filter { it.reimbursementStatus == ReimbursementStatus.PENDING }
    return all.copy(selectedAccountId = null, isPendingOnly = true, days = groupByDay(pending, zone, null))
}

// withReimbursement marks two expenses; the plain list keeps the references of the list screenshots unchanged.
private fun populated(
    withReimbursement: Boolean = false,
    withExcluded: Boolean = false,
    withRefund: Boolean = false,
): TransactionListState {
    val yesterday = TODAY.minusDays(1)
    val older = LocalDate.of(2026, 10, 29)
    val rows =
        listOf(
            row("t1", TransactionType.INCOME, 15_000_000, at(TODAY, 9), category = "sys_income_salary"),
            row(
                "t2",
                TransactionType.EXPENSE,
                45_000,
                at(TODAY, 8),
                category = "sys_food_coffee",
                note = "Latte",
                status = if (withReimbursement) ReimbursementStatus.PENDING else ReimbursementStatus.NONE,
            ),
            row(
                "t3",
                TransactionType.TRANSFER,
                2_000_000,
                at(yesterday, 20),
                to = momo.id,
                note = "Top up",
                fee = 1_000,
            ),
            row("t4", TransactionType.ADJUSTMENT, 120_000, at(yesterday, 10), direction = AdjustmentDirection.OUT),
            row(
                "t5",
                TransactionType.EXPENSE,
                80_000,
                at(older, 12),
                category = "sys_food_coffee",
                status = if (withReimbursement) ReimbursementStatus.SETTLED else ReimbursementStatus.NONE,
            ),
            row("t6", TransactionType.EXPENSE, 30_000, at(older, 9)),
        ) +
            if (withReimbursement) {
                listOf(row("t7", TransactionType.EXPENSE, 60_000, at(older, 8), status = ReimbursementStatus.PENDING))
            } else {
                emptyList()
            }
    val excluded =
        if (withExcluded) {
            listOf(row("t8", TransactionType.EXPENSE, 250_000, at(TODAY, 7), note = "Gift", isExcluded = true))
        } else {
            emptyList()
        }
    val refund =
        if (withRefund) {
            listOf(
                row("t9", TransactionType.REFUND, 45_000, at(TODAY, 10), category = "sys_food_coffee", note = "Latte"),
            )
        } else {
            emptyList()
        }
    return TransactionListState(
        isLoading = false,
        today = TODAY,
        accounts = listOf(cash, bank),
        days = groupByDay(rows + excluded + refund, zone, null),
        accountsById = listOf(cash, bank, momo).associateBy { it.id },
        categoriesById = categories.associateBy { it.id },
    )
}

private fun row(
    id: String,
    type: TransactionType,
    amount: Long,
    at: Long,
    category: String? = null,
    to: String? = null,
    note: String = "",
    fee: Long = 0,
    direction: AdjustmentDirection? = null,
    status: ReimbursementStatus = ReimbursementStatus.NONE,
    isExcluded: Boolean = false,
) = Transaction(
    id = id,
    amount = amount,
    feeAmount = fee,
    type = type,
    adjustmentDirection = direction,
    accountId = bank.id,
    toAccountId = to,
    timestamp = at,
    deletedAt = null,
    createdAt = at,
    updatedAt = at,
    categoryId = category,
    note = note,
    isExcludedFromAnalytics = isExcluded || status != ReimbursementStatus.NONE,
    reimbursementStatus = status,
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
        category("sys_food_coffee", CategoryType.EXPENSE, "restaurant", PreviewRedArgb),
        category("sys_income_salary", CategoryType.INCOME, "work", PreviewGreenArgb),
    )

private fun category(
    key: String,
    type: CategoryType,
    icon: String,
    color: Int,
) = Category(
    id = key,
    name = key,
    nameKey = key,
    icon = icon,
    color = color,
    type = type,
    parentId = null,
    isSystemDefault = true,
    isHidden = false,
    sortOrder = 0,
    createdAt = 0,
    updatedAt = 0,
    deletedAt = null,
)
