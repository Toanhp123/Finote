package io.github.toanhp123.finote.ui.transactionmenu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.transaction.model.OpenedTransaction
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactiondetail.component.TransactionLines

// The menu is drawn inline here, without the blur of the page behind it: a preview has no FinoteModalHost.

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionMenuBelowRowPreview() = MenuOverRows(pressed = 1, alignment = Alignment.Top)

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionMenuAboveRowPreview() = MenuOverRows(pressed = ROWS.lastIndex - 1, alignment = Alignment.Bottom)

// ⋮ hands out its source only on a click, so this draws the detail sheet's title row with a source of its own.
@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionMenuFromSheetPreview() {
    FinoteTheme {
        Box(Modifier.fillMaxSize()) {
            val title = ROWS.first().first
            val source = rememberMenuSource(title, isLiftable = false)
            FinoteBottomSheet(
                isVisible = true,
                onDismiss = {},
                title = title,
                titleTrailing = {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_more_vert,
                        contentDescription = stringResource(R.string.menu_open),
                        onClick = {},
                        modifier = Modifier.previewMenuSource(source),
                    )
                },
                footer = {
                    FinoteButton(
                        text = stringResource(R.string.action_edit),
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            ) {
                TransactionLines(transaction, emptyList(), mapOf(cash.id to cash), emptyMap())
            }
            Menu(source)
        }
    }
}

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionMenuDeleteDialogPreview() = Dialog(MenuConfirmKind.DELETE)

@PreviewTest
@ScreenPreviews
@Composable
private fun TransactionMenuDeleteAdjustmentDialogPreview() = Dialog(MenuConfirmKind.DELETE_ADJUSTMENT)

@Composable
private fun Dialog(kind: MenuConfirmKind) {
    FinoteTheme {
        Box {
            Page(Alignment.Top, source = null, pressed = 0)
            TransactionMenuScreen(
                state = TransactionMenuState(confirm = MenuConfirm(transaction.id, kind)),
                request = null,
                onIntent = {},
            )
        }
    }
}

@Composable
private fun MenuOverRows(
    pressed: Int,
    alignment: Alignment.Vertical,
) {
    FinoteTheme {
        Box {
            val source = rememberMenuSource(ROWS[pressed].first)
            Page(alignment, source, pressed)
            Menu(source)
        }
    }
}

// A preview draws one frame: send the new bounds at once, so the menu is measured again before the drawing.
private fun Modifier.previewMenuSource(source: MenuSource) =
    menuSource(source).onGloballyPositioned { Snapshot.sendApplyNotifications() }

// The five actions together: the tallest menu a row can have.
@Composable
private fun Menu(source: MenuSource) {
    TransactionMenuScreen(
        state = TransactionMenuState(menu = OpenedTransaction(transaction, TransactionAction.entries, 0L, null)),
        request = TransactionMenuRequest(transaction.id, source),
        onIntent = {},
    )
}

/** A day card of rows at the top or the bottom of the page; [source] marks the row [pressed]. */
@Composable
private fun Page(
    alignment: Alignment.Vertical,
    source: MenuSource?,
    pressed: Int,
) {
    FinoteScaffold(topBar = { FinoteTopBar(title = "Finote") }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding.page).padding(horizontal = FinoteTheme.spacing.lg),
            verticalArrangement = Arrangement.aligned(alignment),
        ) {
            FinoteCard(contentPadding = FinoteTheme.spacing.none) {
                ROWS.forEachIndexed { index, (title, amount) ->
                    TransactionRow(
                        title = title,
                        subtitle = "Tiền mặt",
                        amount = amount,
                        kind = MoneyKind.Expense,
                        iconRes = R.drawable.ic_restaurant,
                        colorArgb = PreviewRedArgb,
                        modifier =
                            if (source != null &&
                                index == pressed
                            ) {
                                Modifier.previewMenuSource(source)
                            } else {
                                Modifier
                            },
                        onClick = {},
                    )
                }
            }
        }
    }
}

// Four rows fit at font scale 2; more would squeeze the last one, which a scrolling list never does.
private val ROWS =
    listOf(
        "Cà phê" to 45_000L,
        "Ăn trưa" to 60_000L,
        "Gửi xe" to 5_000L,
        "Sách" to 150_000L,
    )

private val cash =
    Account(
        id = "cash",
        name = "Tiền mặt",
        type = AccountType.CASH,
        initialBalance = 0L,
        currentBalance = 0L,
        currency = "VND",
        icon = "payments",
        color = 0,
        sortOrder = 0,
        isExcludedFromNetWorth = false,
        isArchived = false,
        isInitialized = true,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )

private val transaction =
    Transaction(
        id = "t1",
        amount = 45_000L,
        feeAmount = 0L,
        type = TransactionType.EXPENSE,
        adjustmentDirection = null,
        accountId = "cash",
        toAccountId = null,
        // Fixed, mid-day: the date line must not move with the machine's zone or clock.
        timestamp = 1_797_768_000_000L,
        deletedAt = null,
        createdAt = 1L,
        updatedAt = 1L,
    )
