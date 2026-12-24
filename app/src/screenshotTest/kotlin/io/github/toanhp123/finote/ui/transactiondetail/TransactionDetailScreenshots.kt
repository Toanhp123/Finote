package io.github.toanhp123.finote.ui.transactiondetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.OpenedTransaction
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.cashentry.SourceText
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.ZoneId

// Every line an expense can show, on a tall phone so none is scrolled away.
@PreviewTest
@TallScreenPreviews
@Composable
private fun TransactionDetailExpensePreview() = Screen(expense)

// The same on a phone: the lines scroll and the button stays pinned.
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun TransactionDetailExpensePhonePreview() = Screen(expense)

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionDetailPendingPreview() =
    Screen(
        opened(
            row(TransactionType.EXPENSE, 320_000L, category = "sys_food_coffee", note = "Ăn trưa cả nhóm dự án")
                .copy(reimbursementStatus = ReimbursementStatus.PENDING, isExcludedFromAnalytics = true),
            listOf(TransactionAction.EDIT, TransactionAction.DELETE),
        ),
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionDetailTransferPreview() =
    Screen(
        opened(
            row(TransactionType.TRANSFER, 2_000_000L, fee = 1_100L, to = "momo", note = "Nạp ví"),
            listOf(TransactionAction.EDIT, TransactionAction.UNPAIR, TransactionAction.DELETE),
            isPaired = true,
        ),
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionDetailAdjustmentPreview() =
    Screen(
        opened(
            row(TransactionType.ADJUSTMENT, 120_000L, direction = AdjustmentDirection.OUT),
            listOf(TransactionAction.DELETE),
        ),
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionDetailReadOnlyPreview() =
    Screen(
        opened(
            row(TransactionType.EXPENSE, 80_000L, accountId = "old", category = "sys_food_coffee")
                .copy(reimbursementStatus = ReimbursementStatus.SETTLED, isExcludedFromAnalytics = true),
            actions = emptyList(),
        ),
    )

@Composable
private fun Screen(state: TransactionDetailState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            TransactionDetailScreen(state, onIntent = {}, onDismissComplete = {}, onOpenMenu = { _, _ -> })
        }
    }
}

private val timestamp =
    LocalDate
        .of(2026, 12, 20)
        .atTime(12, 0)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

private fun row(
    type: TransactionType,
    amount: Long,
    fee: Long = 0L,
    accountId: String = "bank",
    to: String? = null,
    category: String? = null,
    note: String = "",
    direction: AdjustmentDirection? = null,
) = Transaction(
    id = "t1",
    amount = amount,
    feeAmount = fee,
    type = type,
    adjustmentDirection = direction,
    accountId = accountId,
    toAccountId = to,
    timestamp = timestamp,
    deletedAt = null,
    createdAt = timestamp,
    updatedAt = timestamp,
    categoryId = category,
    note = note,
)

private fun account(
    id: String,
    name: String,
    isArchived: Boolean = false,
) = Account(
    id = id,
    name = name,
    type = AccountType.BANK,
    initialBalance = 0L,
    currentBalance = 0L,
    currency = "VND",
    icon = "payments",
    color = 0,
    sortOrder = 0,
    isExcludedFromNetWorth = false,
    isArchived = isArchived,
    isInitialized = true,
    createdAt = 0L,
    updatedAt = 0L,
    deletedAt = null,
)

private val coffee =
    Category(
        id = "sys_food_coffee",
        name = "sys_food_coffee",
        nameKey = "sys_food_coffee",
        icon = "restaurant",
        color = PreviewRedArgb,
        type = CategoryType.EXPENSE,
        parentId = null,
        isSystemDefault = true,
        isHidden = false,
        sortOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )

private fun opened(
    transaction: Transaction,
    actions: List<TransactionAction>,
    refundedTotal: Long = 0L,
    isPaired: Boolean = false,
) = TransactionDetailState(
    opened = OpenedTransaction(transaction, actions, refundedTotal, original = null, isPaired),
    accountsById =
        listOf(
            account("bank", "Ngân hàng Demo"),
            account("momo", "MoMo"),
            account("old", "Ví cũ", isArchived = true),
        ).associateBy { it.id },
    categoriesById = mapOf(coffee.id to coffee),
)

private val expense =
    opened(
        row(TransactionType.EXPENSE, 45_000L, category = "sys_food_coffee", note = "Cà phê sáng với nhóm dự án")
            .copy(merchantName = "Highlands Coffee", notificationLogId = "log"),
        listOf(
            TransactionAction.EDIT,
            TransactionAction.CHANGE_CATEGORY,
            TransactionAction.RECORD_REFUND,
            TransactionAction.DELETE,
        ),
        refundedTotal = 15_000L,
    ).copy(
        tags =
            listOf(
                Tag("trip", "Du lịch", 0, false, 0L, 0L, null),
                Tag("work", "Công việc", 0, false, 0L, 0L, null),
            ),
        source =
            SourceText(
                title = "Ngân hàng Demo",
                content = "TK 0000 -45,000 VND luc 12:00 20/12. So du 1,000,000 VND. ND: Highlands Coffee",
            ),
    )
