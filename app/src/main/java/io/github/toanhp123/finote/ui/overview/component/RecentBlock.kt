package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.display.SectionAction
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.transactions.component.TransactionListRow

/**
 * The latest rows, each opening its detail by id, under a heading whose action opens the whole list. [rowActions] says
 * what else a row takes, by its usable accounts. The rows read like Search results.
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
    FinoteSection(
        title = stringResource(R.string.overview_recent),
        modifier = modifier,
        action = SectionAction(stringResource(R.string.overview_view_all), onClick = onViewAll),
    ) {
        FinoteRowList(recent, key = { it.id }) { transaction ->
            TransactionListRow(
                transaction = transaction,
                accountNames = accountNames,
                category = transaction.categoryId?.let(categoriesById::get),
                onClick = { onRowClick(transaction.id) },
                onLongClick =
                    remember(rowActions, transaction, usableIds) { rowActions.longClickOf(transaction, usableIds) },
                onSwipe =
                    remember(rowActions, transaction, usableIds) { rowActions.swipeOf(transaction, usableIds) },
            )
        }
    }
}
