package io.github.toanhp123.finote.ui.settings.accountactions.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.DetailLine
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMonthDay
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsIntent
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsState
import io.github.toanhp123.finote.ui.settings.accountactions.logic.cardSummaryOf
import io.github.toanhp123.finote.ui.settings.accountedit.logic.labelRes

/**
 * The read-only sheet of one account: what it holds, ⋮ for its actions, "Edit" and, for a usable account, its
 * transactions. Call it at the screen root.
 */
@Composable
fun AccountDetailSheet(
    state: AccountActionsState,
    onIntent: (AccountActionsIntent) -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Non-null while open, whatever it draws, so a leaving sheet repeats that and nothing older.
    val shown =
        rememberLastNonNull(
            state.openedId?.let { id ->
                SheetContent(state.accounts?.firstOrNull { it.id == id }, state.identifiers)
            },
        )
    val account = shown?.account
    // A leaving sheet still draws its buttons: a tap on them then runs nothing.
    val isOpen = state.openedId != null
    val title = account?.let { LocalResources.current.displayName(it.name, it.nameKey) }
    FinoteBottomSheet(
        isVisible = isOpen,
        onDismiss = { onIntent(AccountActionsIntent.SheetDismissed) },
        modifier = modifier,
        title = title,
        titleTrailing =
            if (account != null && title != null) {
                { MenuButton(title, onOpenMenu = { if (isOpen) onOpenMenu(account.id, it) }) }
            } else {
                null
            },
        footer = account?.let { { Buttons(it, onIntent = { intent -> if (isOpen) onIntent(intent) }) } },
    ) {
        when {
            state.hasError -> FinoteErrorState(onRetry = { onIntent(AccountActionsIntent.RetryClicked) })
            account == null -> FinoteSkeletonList(PaddingValues(), itemHeight = FinoteTheme.sizes.touchTarget)
            else -> Details(account, shown.identifiers, state)
        }
    }
}

/** What the sheet draws: a null [account] is one still being read. */
private class SheetContent(
    val account: Account?,
    val identifiers: List<AccountIdentifier>,
)

@Composable
private fun MenuButton(
    label: String,
    onOpenMenu: (MenuSource) -> Unit,
) {
    // A button is not lifted: its menu only dims the sheet.
    val source = rememberMenuSource(label, isLiftable = false)
    FinoteIconButton(
        iconRes = R.drawable.ic_more_vert,
        contentDescription = stringResource(R.string.menu_open),
        onClick = { onOpenMenu(source) },
        modifier = Modifier.menuSource(source),
    )
}

@Composable
private fun Buttons(
    account: Account,
    onIntent: (AccountActionsIntent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        FinoteButton(
            text = stringResource(R.string.action_edit),
            onClick = { onIntent(AccountActionsIntent.ActionPicked(account.id, AccountAction.EDIT)) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (account.isUsable) {
            FinoteButton(
                text = stringResource(R.string.account_menu_view_transactions),
                onClick = { onIntent(AccountActionsIntent.ViewTransactionsClicked) },
                modifier = Modifier.fillMaxWidth(),
                style = FinoteButtonStyle.Secondary,
            )
        }
    }
}

// In the order of the design; a line without a value is not drawn.
@Composable
private fun Details(
    account: Account,
    identifiers: List<AccountIdentifier>,
    state: AccountActionsState,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
        if (account.isArchived) Note(stringResource(R.string.account_detail_archived))
        if (account.isIgnored) Note(stringResource(R.string.accounts_ignored_label))
        Amounts(account, state)
        DetailLine(stringResource(R.string.account_edit_type), stringResource(account.type.labelRes()))
        account.bankPackageName?.let {
            DetailLine(stringResource(R.string.account_edit_bank_app), state.bankNames[it] ?: it)
        }
        if (identifiers.isNotEmpty()) Identifiers(identifiers)
        if (account.type == AccountType.CREDIT_CARD) {
            account.creditLimit?.let { MoneyLine(stringResource(R.string.account_edit_credit_limit), it) }
        }
        if (account.isPrimary) Note(stringResource(R.string.account_edit_primary))
        if (account.isExcludedFromNetWorth) Note(stringResource(R.string.account_edit_exclude))
    }
}

/** The balance, or for a card its summary. A card's debt stops at zero, so an overpaid one shows its balance too. */
@Composable
private fun Amounts(
    account: Account,
    state: AccountActionsState,
) {
    val card = cardSummaryOf(account, state.today)
    if (card == null || account.currentBalance > 0) {
        MoneyText(
            amount = account.currentBalance,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountLarge,
            shrinkToFit = true,
        )
    }
    card?.let { MoneyLine(stringResource(R.string.account_card_debt), it.debt) }
    if (account.isUsable && !account.isInitialized) {
        val hint =
            if (card == null) R.string.account_detail_provisional else R.string.account_detail_provisional_debt
        Note(stringResource(hint))
    }
    if (card == null) return
    val locale = LocalConfiguration.current.locales[0]
    card.available?.let { MoneyLine(stringResource(R.string.account_card_available), it) }
    card.usedPercent?.let {
        DetailLine(
            stringResource(R.string.account_card_used),
            stringResource(R.string.account_card_used_percent, it),
        )
    }
    card.nextStatement?.let {
        DetailLine(stringResource(R.string.account_card_next_statement), formatMonthDay(it, locale))
    }
    card.nextDue?.let {
        DetailLine(stringResource(R.string.account_card_next_due), formatMonthDay(it, locale))
    }
}

@Composable
private fun MoneyLine(
    label: String,
    amount: Long,
) {
    DetailLine(label) { MoneyText(amount = amount, kind = MoneyKind.Neutral) }
}

@Composable
private fun Identifiers(identifiers: List<AccountIdentifier>) {
    DetailLine(stringResource(R.string.account_edit_identifiers)) {
        identifiers.forEach {
            Text(
                text =
                    stringResource(
                        R.string.account_edit_identifier_row,
                        stringResource(it.kind.labelRes()),
                        it.mask,
                    ),
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.rowTitle,
            )
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text = text, color = FinoteTheme.scheme.onSurfaceVariant, style = FinoteTheme.typography.body)
}
