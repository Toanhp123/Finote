package io.github.toanhp123.finote.ui.settings.accountactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.IdentifierKind
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate

private fun account(
    id: String,
    name: String,
    balance: Long,
    type: AccountType = AccountType.BANK,
    bank: String? = "vcb",
) = Account(
    id = id,
    name = name,
    type = type,
    initialBalance = balance,
    currentBalance = balance,
    currency = "VND",
    icon = "payments",
    color = 0,
    sortOrder = 0,
    isExcludedFromNetWorth = false,
    isArchived = false,
    isInitialized = true,
    createdAt = 1L,
    updatedAt = 1L,
    deletedAt = null,
    bankPackageName = bank,
)

private val bank = account("vcb1", "VCB ••1234", 12_450_000L)
private val other = account("vcb2", "VCB ••5678", 3_200_000L)
private val card =
    account("card", "TCB ••4321", -4_500_000L, AccountType.CREDIT_CARD, bank = "tcb")
        .copy(creditLimit = 20_000_000L, statementDay = 20, dueDay = 5)
private val archived = account("old", "Old savings", 2_000_000L).copy(isArchived = true, isIgnored = true)
private val cash = account("cash", "Tiền mặt", 1_250_000L, AccountType.CASH, bank = null).copy(isInitialized = false)

private fun state(
    opened: Account?,
    masks: List<AccountIdentifier> = emptyList(),
    question: AccountQuestion? = null,
) = AccountActionsState(
    today = LocalDate.of(2026, 1, 10),
    accounts = listOf(bank, other, card, archived, cash),
    openedId = opened?.id,
    identifiers = masks,
    bankNames = mapOf("vcb" to "Vietcombank", "tcb" to "Techcombank"),
    question = question,
)

@PreviewTest
@ScreenPreviews
@Composable
private fun AccountSheetBankPreview() =
    Screen(
        state(
            bank,
            listOf(
                AccountIdentifier("vcb", IdentifierKind.ACCOUNT, "1234", bank.id),
                AccountIdentifier("vcb", IdentifierKind.CARD, "9876", bank.id),
            ),
        ).let { it.copy(accounts = it.accounts?.map { a -> if (a == bank) a.copy(isPrimary = true) else a }) },
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun AccountSheetCardPreview() =
    Screen(state(card, listOf(AccountIdentifier("tcb", IdentifierKind.CARD, "4321", card.id))))

@PreviewTest
@ScreenPreviews
@Composable
private fun AccountSheetArchivedPreview() = Screen(state(archived))

@PreviewTest
@ScreenPreviews
@Composable
private fun AccountSheetProvisionalCashPreview() = Screen(state(cash))

@PreviewTest
@ScreenPreviews
@Composable
private fun AccountMergeTargetPreview() =
    Screen(state(opened = null, question = AccountQuestion.MergeTarget(bank.id, listOf(other))))

@PreviewTest
@ScreenPreviews
@Composable
private fun AccountIgnoreDialogPreview() =
    Screen(state(opened = null, question = AccountQuestion.Ignore(bank.id, trashableCount = 3, shouldTrash = true)))

@PreviewTest
@ScreenPreviews
@Composable
private fun AccountDeleteDialogPreview() = Screen(state(opened = null, question = AccountQuestion.Delete(bank.id)))

// A long press hands out the source, so this draws one row with a source of its own. The seven actions together: the
// tallest menu an account can have.
@PreviewTest
@ScreenPreviews
@Composable
private fun AccountMenuRowPreview() {
    Page {
        val source = rememberMenuSource(bank.name)
        FinoteCard(modifier = Modifier.padding(FinoteTheme.spacing.lg), contentPadding = FinoteTheme.spacing.none) {
            FinoteListRow(
                title = bank.name,
                modifier = Modifier.previewMenuSource(source),
                trailing = { MoneyText(amount = bank.currentBalance, kind = MoneyKind.Neutral) },
                onClick = {},
            )
        }
        Actions(state(opened = null), AccountMenuRequest(bank.id, source))
    }
}

// ⋮ hands out its source only on a click, so this draws the sheet's title row with a source of its own.
@PreviewTest
@ScreenPreviews
@Composable
private fun AccountMenuFromSheetPreview() {
    Page {
        val source = rememberMenuSource(bank.name, isLiftable = false)
        FinoteBottomSheet(
            isVisible = true,
            onDismiss = {},
            title = bank.name,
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
            MoneyText(
                amount = bank.currentBalance,
                kind = MoneyKind.Neutral,
                style = FinoteTheme.typography.amountLarge,
            )
        }
        Actions(state(opened = null), AccountMenuRequest(bank.id, source))
    }
}

// One frame is drawn: send the new bounds at once, so the menu is measured again before the drawing.
private fun Modifier.previewMenuSource(source: MenuSource) =
    menuSource(source).onGloballyPositioned { Snapshot.sendApplyNotifications() }

@Composable
private fun Screen(state: AccountActionsState) = Page { Actions(state, menu = null) }

@Composable
private fun Actions(
    state: AccountActionsState,
    menu: AccountMenuRequest?,
) = AccountActionsScreen(state = state, menu = menu, onMenuChange = {}, onIntent = {})

@Composable
private fun Page(content: @Composable () -> Unit) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background).statusBarsPadding()) { content() }
    }
}
