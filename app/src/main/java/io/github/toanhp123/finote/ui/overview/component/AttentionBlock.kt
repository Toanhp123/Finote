package io.github.toanhp123.finote.ui.overview.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.isIncome
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.finance.BudgetRow
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.logic.AttentionRow

/**
 * What needs a look: [rows] (from `attentionRows`) in one card under a header. With no row the block, header included,
 * is not drawn.
 */
@Composable
fun AttentionBlock(
    rows: List<AttentionRow>,
    onCategoryClick: (String) -> Unit,
    onUncategorizedClick: (ReportFilter) -> Unit,
    onCaptureClick: () -> Unit,
    onRecurringClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (rows.isEmpty()) return
    FinoteSection(title = stringResource(R.string.overview_attention), modifier = modifier) {
        FinoteRowList(rows) { row ->
            when (row) {
                AttentionRow.CaptureOff -> {
                    NoticeRow(
                        iconRes = R.drawable.ic_notifications,
                        title = stringResource(R.string.overview_capture_off),
                        onClick = onCaptureClick,
                        subtitle = stringResource(R.string.overview_capture_off_hint),
                    )
                }

                is AttentionRow.Recurring -> {
                    RecurringRow(row.questions, onRecurringClick)
                }

                is AttentionRow.Uncategorized -> {
                    val title =
                        if (row.filter.isIncome) {
                            R.plurals.overview_uncategorized_income
                        } else {
                            R.plurals.overview_uncategorized
                        }
                    NoticeRow(
                        iconRes = R.drawable.ic_more_horiz,
                        title = pluralStringResource(title, row.count, row.count),
                        onClick = { onUncategorizedClick(row.filter) },
                    )
                }

                is AttentionRow.Budget -> {
                    val category = row.category
                    BudgetRow(
                        status = row.status,
                        title = displayName(category.name, category.nameKey),
                        onClick = { onCategoryClick(category.id) },
                        leading = {
                            CategoryIcon(
                                iconRes = iconRes(category.icon),
                                colorArgb = category.color,
                                contentDescription = null,
                            )
                        },
                    )
                }
            }
        }
    }
}

// One question is named, with what it owes and how late it is; several are only counted.
@Composable
private fun RecurringRow(
    questions: List<PeriodItem>,
    onClick: () -> Unit,
) {
    val only = questions.singleOrNull()
    if (only == null) {
        NoticeRow(
            iconRes = R.drawable.ic_repeat,
            title = pluralStringResource(R.plurals.overview_questions, questions.size, questions.size),
            onClick = onClick,
        )
    } else {
        FinoteListRow(
            title = only.plan.name,
            leading = { NoticeIcon(R.drawable.ic_repeat) },
            trailing = { AmountAndDue(only) },
            onClick = onClick,
        )
    }
}

@Composable
private fun AmountAndDue(item: PeriodItem) {
    val kind =
        when (item.plan.type) {
            TransactionType.INCOME -> MoneyKind.Income
            TransactionType.TRANSFER -> MoneyKind.Transfer
            else -> MoneyKind.Expense
        }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        MoneyText(amount = item.plan.amount, kind = kind)
        // Red is for a late bill; one due today is not late yet.
        val isLate = item.daysLate > 0
        Text(
            text =
                if (isLate) {
                    pluralStringResource(R.plurals.recurring_days_late, item.daysLate, item.daysLate)
                } else {
                    stringResource(R.string.recurring_due_today)
                },
            color = if (isLate) FinoteTheme.colors.expense.color else FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.caption,
        )
    }
}

@Composable
private fun NoticeRow(
    @DrawableRes iconRes: Int,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    FinoteListRow(
        title = title,
        subtitle = subtitle,
        leading = { NoticeIcon(iconRes) },
        trailing = {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                tint = FinoteTheme.scheme.onSurfaceVariant,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun NoticeIcon(
    @DrawableRes iconRes: Int,
) {
    CategoryIcon(
        iconRes = iconRes,
        colorArgb = FinoteTheme.scheme.onSurfaceVariant.toArgb(),
        contentDescription = null,
    )
}
