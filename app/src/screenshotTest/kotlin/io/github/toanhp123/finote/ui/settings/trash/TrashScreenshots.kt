package io.github.toanhp123.finote.ui.settings.trash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.domain.trash.model.Trash
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.trash.component.TrashRow
import io.github.toanhp123.finote.ui.settings.trash.component.TrashRowMenu
import io.github.toanhp123.finote.ui.settings.trash.logic.trashDays
import java.time.LocalDate
import java.time.ZoneId

private val today = LocalDate.of(2026, 12, 23)

private fun noon(day: Int) =
    LocalDate
        .of(2026, 12, day)
        .atTime(12, 0)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

private fun account(
    id: String,
    name: String,
    deletedAt: Long? = null,
) = Account(
    id = id,
    name = name,
    type = AccountType.CASH,
    initialBalance = 0L,
    currentBalance = 0L,
    currency = "VND",
    icon = "account_balance_wallet",
    color = 0,
    sortOrder = 0,
    isExcludedFromNetWorth = false,
    isArchived = false,
    isInitialized = true,
    createdAt = 1L,
    updatedAt = 1L,
    deletedAt = deletedAt,
)

private fun row(
    id: String,
    amount: Long,
    note: String,
    deletedDay: Int,
    type: TransactionType = TransactionType.EXPENSE,
    accountId: String = "cash",
    toAccountId: String? = null,
) = TrashItem.DeletedTransaction(
    Transaction(
        id = id,
        amount = amount,
        feeAmount = 0L,
        type = type,
        adjustmentDirection = null,
        accountId = accountId,
        toAccountId = toAccountId,
        timestamp = noon(10),
        deletedAt = noon(deletedDay),
        createdAt = noon(10),
        updatedAt = noon(deletedDay),
        note = note,
    ),
)

private val cash = account("cash", "Tiền mặt")
private val old = account("old", "Ví cũ", deletedAt = noon(12))
private val coffee = row("1", 45_000L, "Cà phê", deletedDay = 23)

private val items =
    listOf(
        coffee,
        TrashItem.DeletedTag(Tag("trip", "Du lịch", 0xFF1E88E5.toInt(), false, 1L, 1L, noon(23))),
        row("2", 2_000_000L, "", deletedDay = 22, type = TransactionType.TRANSFER, toAccountId = "old"),
        row("3", 15_000_000L, "Lương tháng này và thưởng cuối năm", deletedDay = 22, type = TransactionType.INCOME),
        TrashItem.DeletedAccount(old),
    )

private val listed =
    TrashState(
        today = today,
        isLoading = false,
        trash = Trash(items, startedAt = noon(1)),
        days = trashDays(items, ZoneId.systemDefault()),
        accountsById = listOf(cash, old).associateBy { it.id },
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun TrashListPreview() = Screen(listed)

@PreviewTest
@ScreenPreviews
@Composable
private fun TrashSelectPreview() = Screen(listed.copy(selected = setOf(coffee.key)))

@PreviewTest
@ScreenPreviews
@Composable
private fun TrashDetailSheetPreview() = Screen(listed.copy(opened = items[2]))

@PreviewTest
@ScreenPreviews
@Composable
private fun TrashDetailMerchantPreview() =
    Screen(listed.copy(opened = coffee.copy(transaction = coffee.transaction.copy(merchantName = "Highlands Coffee"))))

@PreviewTest
@ScreenPreviews
@Composable
private fun TrashDialogPreview() =
    Screen(
        listed.copy(
            warnings =
                setOf(
                    RestoreWarning.CorrectedAfter(2),
                    RestoreWarning.SameBankAccount(returningId = "old", otherId = "cash"),
                ),
        ),
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun TrashEmptyPreview() = Screen(TrashState(today = today, isLoading = false))

// A long press hands out the source, so this draws one row of the trash with a source of its own.
@PreviewTest
@ScreenPreviews
@Composable
private fun TrashRowMenuPreview() {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background).statusBarsPadding()) {
            val source = rememberMenuSource("Cà phê")
            FinoteCard(
                modifier = Modifier.padding(FinoteTheme.spacing.lg),
                contentPadding = FinoteTheme.spacing.none,
            ) {
                TrashRow(
                    item = coffee,
                    accountsById = listed.accountsById,
                    categoriesById = emptyMap(),
                    daysLeft = 30,
                    isChecked = null,
                    onClick = {},
                    onLongClick = {},
                    // One frame is drawn: send the new bounds at once, so the menu is measured again before the drawing.
                    modifier = Modifier.menuSource(source).onGloballyPositioned { Snapshot.sendApplyNotifications() },
                )
            }
            TrashRowMenu(TrashMenuRequest(coffee.key, source), onIntent = {}, onDismiss = {})
        }
    }
}

@Composable
private fun Screen(state: TrashState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            TrashScreen(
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
