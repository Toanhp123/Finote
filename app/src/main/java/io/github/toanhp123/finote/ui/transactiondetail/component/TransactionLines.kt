package io.github.toanhp123.finote.ui.transactiondetail.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.SourceText
import io.github.toanhp123.finote.ui.cashentry.component.SourceNotificationBlock
import io.github.toanhp123.finote.ui.common.component.display.DetailLine
import io.github.toanhp123.finote.ui.common.component.display.FinoteStatusTag
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.component.finance.spokenMoneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import io.github.toanhp123.finote.ui.common.format.formatShortDateTime
import io.github.toanhp123.finote.ui.common.spokenWhenHidden
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactiondetail.logic.accountName
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import io.github.toanhp123.finote.ui.transactions.logic.ownName
import io.github.toanhp123.finote.ui.transactions.logic.transactionTitle
import java.time.ZoneId

/**
 * What a transaction holds: the amount, its states, then one line per fact. The title of the sheet names the
 * transaction (`transactionTitle`), so what it says is not a line again. The trash passes no [extras].
 */
@Composable
fun TransactionLines(
    transaction: Transaction,
    tags: List<Tag>,
    accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>,
    modifier: Modifier = Modifier,
    extras: TransactionExtras? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            MoneyText(
                amount = transaction.amount,
                kind = moneyKindOf(transaction),
                style = FinoteTheme.typography.amountLarge,
                shrinkToFit = true,
            )
            States(transaction, extras)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(FinoteTheme.sizes.border)
                .background(FinoteTheme.colors.hairline),
        )
        Facts(transaction, tags, accountsById, transaction.categoryId?.let(categoriesById::get))
        extras?.originalTitle?.let { DetailLine(stringResource(R.string.refund_for), it) }
        extras?.source?.let { SourceNotificationBlock(it, expandedLines = Int.MAX_VALUE) }
    }
}

/** The facts only the detail sheet has. Not a data class: its text must never reach a log. */
class TransactionExtras(
    val isPaired: Boolean,
    val refundedTotal: Long,
    val originalTitle: String?,
    val source: SourceText?,
)

// Only the state that waits for money stands out; the others share one quiet line.
@Composable
private fun States(
    transaction: Transaction,
    extras: TransactionExtras?,
) {
    val reimbursement = stringResource(R.string.reimbursement_title)
    val refunded = extras?.refundedTotal?.takeIf { it > 0 }
    val shownRefund =
        refunded?.let { stringResource(R.string.refund_refunded, moneyString(it, MoneyKind.Neutral)) }
    val spokenRefund =
        refunded?.let { stringResource(R.string.refund_refunded, spokenMoneyString(it, MoneyKind.Neutral)) }
    val quiet =
        buildList {
            if (transaction.type == TransactionType.REFUND) add(stringResource(R.string.refund_label))
            if (transaction.reimbursementStatus == ReimbursementStatus.SETTLED) {
                add(reimbursement + STATE_SEPARATOR + stringResource(R.string.reimbursement_settled))
            }
            if (transaction.isExcludedFromAnalytics) add(stringResource(R.string.transactions_not_in_reports))
            shownRefund?.let(::add)
            if (extras?.isPaired == true) add(stringResource(R.string.transactions_auto_paired))
        }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (transaction.reimbursementStatus == ReimbursementStatus.PENDING) {
            FinoteStatusTag(reimbursement + STATE_SEPARATOR + stringResource(R.string.reimbursement_pending))
        }
        if (quiet.isNotEmpty()) {
            val spoken =
                quiet.joinToString(STATE_SEPARATOR) { if (it == shownRefund) spokenRefund.orEmpty() else it }
            Text(
                text = quiet.joinToString(STATE_SEPARATOR),
                modifier = Modifier.spokenWhenHidden(spoken),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.body,
            )
        }
    }
}

@Composable
private fun Facts(
    transaction: Transaction,
    tags: List<Tag>,
    accountsById: Map<String, Account>,
    category: Category?,
) {
    val resources = LocalResources.current
    val ownName = transaction.ownName()
    if (transaction.feeAmount > 0) {
        DetailLine(stringResource(R.string.cash_entry_fee)) {
            MoneyText(amount = transaction.feeAmount, kind = MoneyKind.Expense, shrinkToFit = true)
        }
    }
    val title = resources.transactionTitle(transaction, category)
    val categoryName =
        category?.let { displayName(it.name, it.nameKey) }
            ?: ownName?.let { stringResource(transaction.type.fallbackTitle()) }
    // A row without a name of its own is titled by its category.
    if (categoryName != null && (ownName != null || categoryName != title)) {
        DetailLine(stringResource(R.string.cash_entry_category), categoryName)
    }
    DetailLine(
        label = stringResource(R.string.cash_entry_account),
        value = resources.accountName(accountsById, transaction.accountId),
    )
    transaction.toAccountId?.let {
        DetailLine(stringResource(R.string.cash_entry_to_account), resources.accountName(accountsById, it))
    }
    DateLine(transaction)
    val note = transaction.note.trim()
    if (note.isNotEmpty() && note != ownName) DetailLine(stringResource(R.string.cash_entry_note), note)
    if (tags.isNotEmpty()) DetailLine(stringResource(R.string.tag_label), tags.joinToString { it.name })
}

// Only a row from a notification knows its time: one typed in for another day is stored as noon. An auto-paired
// transfer has no log of its own, and a row booked from the inbox is MANUAL with a log, so both are asked.
@Composable
private fun DateLine(transaction: Transaction) {
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]
    val isTimed = transaction.notificationLogId != null || transaction.source == TransactionSource.NOTIFICATION_PARSER
    if (!isTimed) {
        DetailLine(stringResource(R.string.cash_entry_date), formatMediumDate(transaction.timestamp, zone, locale))
    } else {
        DetailLine(
            stringResource(R.string.transaction_detail_time),
            formatShortDateTime(transaction.timestamp, zone, locale),
        )
    }
}

private const val STATE_SEPARATOR = " · "
