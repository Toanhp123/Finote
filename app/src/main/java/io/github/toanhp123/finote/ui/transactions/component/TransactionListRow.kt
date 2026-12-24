package io.github.toanhp123.finote.ui.transactions.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.logic.fallbackIcon
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import io.github.toanhp123.finote.ui.transactions.logic.transactionNote
import io.github.toanhp123.finote.ui.transactions.logic.transactionState
import io.github.toanhp123.finote.ui.transactions.logic.transactionSubtitle
import io.github.toanhp123.finote.ui.transactions.logic.transactionTitle

/**
 * The [TransactionRow] of a [transaction], the same in every list. [amount], [kind] and [fee] differ from the
 * transaction's own only where a list shows a share of it.
 */
@Composable
fun TransactionListRow(
    transaction: Transaction,
    category: Category?,
    accountNames: Map<String, String>,
    onClick: () -> Unit,
    onLongClick: ((MenuSource) -> Unit)?,
    onSwipe: ((RowSwipe) -> Unit)?,
    amount: Long = transaction.amount,
    kind: MoneyKind = moneyKindOf(transaction),
    fee: Long = transaction.feeAmount,
    isAutoPaired: Boolean = false,
) {
    val resources = LocalResources.current
    TransactionRow(
        title = resources.transactionTitle(transaction, category),
        subtitle = resources.transactionSubtitle(transaction, category, accountNames::get),
        amount = amount,
        kind = kind,
        iconRes = category?.let { iconRes(it.icon) } ?: transaction.type.fallbackIcon(),
        colorArgb = category?.color ?: FinoteTheme.scheme.onSurfaceVariant.toArgb(),
        fee = fee,
        note = resources.transactionNote(transaction, isAutoPaired),
        isNoteTag = transaction.reimbursementStatus == ReimbursementStatus.PENDING,
        isMuted = transaction.isExcludedFromAnalytics,
        stateLabel = resources.transactionState(transaction),
        onClick = onClick,
        onLongClick = onLongClick,
        onSwipe = onSwipe,
    )
}
