package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.logic.fallbackIcon
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import io.github.toanhp123.finote.ui.transactions.logic.rowSubtitle

/**
 * The latest rows, each opening its detail by id, and a last row that opens the whole list. [rowActions] says what
 * else a row takes, by its usable accounts. The rows read like Search results.
 * It draws nothing when there is no row.
 */
@Composable
fun RecentBlock(
    recent: List<Transaction>,
    accounts: List<Account>,
    categoriesById: Map<String, Category>,
    onRowClick: (String) -> Unit,
    rowActions: TransactionRowActions,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (recent.isEmpty()) return
    val resources = LocalResources.current
    val accountNames =
        remember(accounts, resources) { accounts.associate { it.id to resources.displayName(it.name, it.nameKey) } }
    val usableIds = remember(accounts) { accounts.filter(Account::isUsable).mapTo(mutableSetOf()) { it.id } }
    // A null entry is the "view all" row, so it takes part in the dividers like any other row.
    val rows: List<Transaction?> = recent + null
    FinoteSection(title = stringResource(R.string.overview_recent), modifier = modifier) {
        FinoteRowList(rows, key = { it?.id ?: VIEW_ALL_KEY }) { transaction ->
            if (transaction == null) {
                // Its title lines up with the row titles, so it holds an empty slot as wide as their icon.
                FinoteListRow(
                    title = stringResource(R.string.overview_view_all),
                    leading = { Spacer(Modifier.size(FinoteTheme.sizes.avatar)) },
                    onClick = onViewAll,
                )
            } else {
                RecentRow(
                    transaction = transaction,
                    accountNames = accountNames,
                    category = transaction.categoryId?.let(categoriesById::get),
                    onClick = { onRowClick(transaction.id) },
                    onLongClick =
                        remember(rowActions, transaction, usableIds) {
                            rowActions.longClickOf(transaction, usableIds)
                        },
                    onSwipe =
                        remember(rowActions, transaction, usableIds) {
                            rowActions.swipeOf(transaction, usableIds)
                        },
                )
            }
        }
    }
}

private const val VIEW_ALL_KEY = "view-all"

// The mapping of a Search result row: category or type fallback for the title, accounts and note for the subtitle.
@Composable
private fun RecentRow(
    transaction: Transaction,
    accountNames: Map<String, String>,
    category: Category?,
    onClick: () -> Unit,
    onLongClick: ((MenuSource) -> Unit)?,
    onSwipe: ((RowSwipe) -> Unit)?,
) {
    TransactionRow(
        title = category?.let { displayName(it.name, it.nameKey) } ?: stringResource(transaction.type.fallbackTitle()),
        subtitle =
            rowSubtitle(
                transaction,
                accountNames::get,
                stringResource(R.string.transactions_deleted_account),
                pendingLabel = stringResource(R.string.reimbursement_pending),
                settledLabel = stringResource(R.string.reimbursement_settled),
                refundLabel =
                    stringResource(
                        R.string.refund_label,
                    ).takeIf { transaction.type == TransactionType.REFUND },
                excludedLabel = stringResource(R.string.transactions_not_in_reports),
            ),
        amount = transaction.amount,
        kind = moneyKindOf(transaction),
        iconRes = category?.let { iconRes(it.icon) } ?: transaction.type.fallbackIcon(),
        colorArgb = category?.color ?: FinoteTheme.scheme.onSurfaceVariant.toArgb(),
        fee = transaction.feeAmount,
        isMuted = transaction.isExcludedFromAnalytics,
        onClick = onClick,
        onLongClick = onLongClick,
        onSwipe = onSwipe,
    )
}
