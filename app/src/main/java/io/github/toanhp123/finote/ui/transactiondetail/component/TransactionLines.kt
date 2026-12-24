package io.github.toanhp123.finote.ui.transactiondetail.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.SourceText
import io.github.toanhp123.finote.ui.cashentry.component.SourceNotificationBlock
import io.github.toanhp123.finote.ui.common.component.display.DetailLine
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactiondetail.logic.accountName
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import java.time.ZoneId

/** What a transaction holds, one line per value it has. The trash passes no [extras]. */
@Composable
fun TransactionLines(
    transaction: Transaction,
    tags: List<Tag>,
    accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>,
    modifier: Modifier = Modifier,
    extras: TransactionExtras? = null,
) {
    val resources = LocalResources.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
        val category = transaction.categoryId?.let(categoriesById::get)
        // A transfer or an adjustment with no category is titled by its type, so the amount does not say it again.
        val isTitledByType = category == null && typeRes(transaction.type) == transaction.type.fallbackTitle()
        val amountLabel = if (isTitledByType) R.string.amount_label else typeRes(transaction.type)
        AmountLine(amountLabel, transaction.amount, moneyKindOf(transaction))
        if (transaction.feeAmount > 0) {
            AmountLine(R.string.cash_entry_fee, transaction.feeAmount, MoneyKind.Expense)
        }
        DetailLine(
            label = stringResource(R.string.cash_entry_account),
            value = resources.accountName(accountsById, transaction.accountId),
        )
        transaction.toAccountId?.let {
            DetailLine(stringResource(R.string.cash_entry_to_account), resources.accountName(accountsById, it))
        }
        val merchant = transaction.merchantName?.takeIf { it.isNotBlank() }
        val merchantLabel = merchantRes(transaction.type)
        if (merchant != null && merchantLabel != null) DetailLine(stringResource(merchantLabel), merchant)
        category?.let {
            DetailLine(stringResource(R.string.cash_entry_category), displayName(it.name, it.nameKey))
        }
        DetailLine(
            label = stringResource(R.string.cash_entry_date),
            value =
                formatMediumDate(
                    transaction.timestamp,
                    ZoneId.systemDefault(),
                    LocalConfiguration.current.locales[0],
                ),
        )
        if (transaction.note.isNotBlank()) DetailLine(stringResource(R.string.cash_entry_note), transaction.note)
        if (tags.isNotEmpty()) DetailLine(stringResource(R.string.tag_label), tags.joinToString { it.name })
        if (extras != null) ExtraLines(transaction, extras)
    }
}

/** The lines only the detail sheet has. Not a data class: its text must never reach a log. */
class TransactionExtras(
    val refundedTotal: Long,
    val originalTitle: String?,
    val source: SourceText?,
)

@Composable
private fun ExtraLines(
    transaction: Transaction,
    extras: TransactionExtras,
) {
    when (transaction.reimbursementStatus) {
        // A reimbursement already says why the row is out of reports, as on its list row.
        ReimbursementStatus.NONE -> {
            if (transaction.isExcludedFromAnalytics) PlainLine(stringResource(R.string.transactions_not_in_reports))
        }

        ReimbursementStatus.PENDING -> {
            ReimbursementLine(R.string.reimbursement_pending)
        }

        ReimbursementStatus.SETTLED -> {
            ReimbursementLine(R.string.reimbursement_settled)
        }
    }
    if (extras.refundedTotal > 0) {
        val refunded = moneyString(extras.refundedTotal, MoneyKind.Neutral)
        PlainLine(stringResource(R.string.refund_refunded, refunded))
    }
    extras.originalTitle?.let { DetailLine(stringResource(R.string.refund_for), it) }
    extras.source?.let { SourceNotificationBlock(it, expandedLines = Int.MAX_VALUE) }
}

@Composable
private fun ReimbursementLine(
    @StringRes statusRes: Int,
) {
    DetailLine(stringResource(R.string.reimbursement_title), stringResource(statusRes))
}

@Composable
private fun PlainLine(text: String) {
    Text(text = text, color = FinoteTheme.scheme.onSurfaceVariant, style = FinoteTheme.typography.body)
}

@Composable
private fun AmountLine(
    @StringRes labelRes: Int,
    amount: Long,
    kind: MoneyKind,
) {
    DetailLine(stringResource(labelRes)) {
        MoneyText(amount = amount, kind = kind, style = FinoteTheme.typography.amountMedium, shrinkToFit = true)
    }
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
