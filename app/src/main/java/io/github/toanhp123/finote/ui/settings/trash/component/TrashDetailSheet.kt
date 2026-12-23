package io.github.toanhp123.finote.ui.settings.trash.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.trash.TrashIntent
import io.github.toanhp123.finote.ui.settings.trash.TrashState
import io.github.toanhp123.finote.ui.settings.trash.logic.accountName
import io.github.toanhp123.finote.ui.settings.trash.logic.trashTitle
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import java.time.Instant
import java.time.ZoneId

/** The details of the open item, with its one action, restore, in the footer. Call it at the screen root. */
@Composable
fun TrashDetailSheet(
    state: TrashState,
    onIntent: (TrashIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The sheet keeps its content while it slides out.
    val shown = rememberLastNonNull(state.opened?.let { it to state.openedTags })
    val resources = LocalResources.current
    FinoteBottomSheet(
        isVisible = state.opened != null,
        onDismiss = { onIntent(TrashIntent.SheetDismissed) },
        modifier = modifier,
        title = shown?.let { (item, _) -> resources.trashTitle(item, state.categoriesById) },
        footer = {
            FinoteButton(
                text = stringResource(R.string.trash_restore),
                onClick = { onIntent(TrashIntent.RestoreClicked) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isRestoring,
            )
        },
    ) {
        val (item, tags) = shown ?: return@FinoteBottomSheet
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            if (item is TrashItem.DeletedTransaction) {
                TransactionLines(item.transaction, tags, state.accountsById, state.categoriesById)
            }
            DetailLine(R.string.trash_deleted_on, date(item.deletedAt))
        }
    }
}

@Composable
private fun ColumnScope.TransactionLines(
    transaction: Transaction,
    tags: List<Tag>,
    accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>,
) {
    val resources = LocalResources.current
    val accountIds = listOfNotNull(transaction.accountId, transaction.toAccountId)
    if (accountIds.any { accountsById[it]?.deletedAt != null }) {
        Text(
            text = stringResource(R.string.trash_brings_account),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.body,
        )
    }
    AmountLine(typeRes(transaction.type), transaction.amount, moneyKindOf(transaction))
    if (transaction.feeAmount > 0) {
        AmountLine(R.string.cash_entry_fee, transaction.feeAmount, MoneyKind.Expense)
    }
    DetailLine(R.string.cash_entry_account, resources.accountName(accountsById, transaction.accountId))
    transaction.toAccountId?.let { DetailLine(R.string.cash_entry_to_account, resources.accountName(accountsById, it)) }
    val merchant = transaction.merchantName?.takeIf { it.isNotBlank() }
    val merchantLabel = merchantRes(transaction.type)
    if (merchant != null && merchantLabel != null) DetailLine(merchantLabel, merchant)
    transaction.categoryId?.let(categoriesById::get)?.let {
        DetailLine(R.string.cash_entry_category, displayName(it.name, it.nameKey))
    }
    DetailLine(R.string.cash_entry_date, date(transaction.timestamp))
    if (transaction.note.isNotBlank()) DetailLine(R.string.cash_entry_note, transaction.note)
    if (tags.isNotEmpty()) DetailLine(R.string.tag_label, tags.joinToString { it.name })
}

@StringRes
private fun typeRes(type: TransactionType): Int =
    when (type) {
        TransactionType.EXPENSE -> R.string.cash_entry_expense
        TransactionType.INCOME -> R.string.cash_entry_income
        TransactionType.TRANSFER -> R.string.transactions_transfer
        TransactionType.ADJUSTMENT -> R.string.transactions_adjustment
        TransactionType.REFUND -> R.string.refund_label
    }

// Money in names who sent it, money out who got it. The other types name nobody, as in the list row.
@StringRes
private fun merchantRes(type: TransactionType): Int? =
    when (type) {
        TransactionType.EXPENSE -> R.string.trash_paid_to
        TransactionType.INCOME, TransactionType.REFUND -> R.string.trash_paid_from
        TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> null
    }

@Composable
private fun date(epochMillis: Long): String =
    formatMediumDate(
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate(),
        LocalConfiguration.current.locales[0],
    )

@Composable
private fun DetailLine(
    @StringRes labelRes: Int,
    value: String,
) {
    Line(labelRes) {
        Text(text = value, color = FinoteTheme.scheme.onSurface, style = FinoteTheme.typography.rowTitle)
    }
}

@Composable
private fun AmountLine(
    @StringRes labelRes: Int,
    amount: Long,
    kind: MoneyKind,
) {
    Line(labelRes) {
        MoneyText(amount = amount, kind = kind, style = FinoteTheme.typography.amountMedium, shrinkToFit = true)
    }
}

// A label over its value, read as one stop.
@Composable
private fun Line(
    @StringRes labelRes: Int,
    value: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        Text(
            text = stringResource(labelRes),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.fieldLabel,
        )
        value()
    }
}
