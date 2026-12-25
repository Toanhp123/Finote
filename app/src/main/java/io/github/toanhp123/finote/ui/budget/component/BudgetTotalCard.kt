package io.github.toanhp123.finote.ui.budget.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.MonthSlideContent
import io.github.toanhp123.finote.ui.common.format.BudgetHeadline
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.headlineOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.YearMonth

/**
 * The total budget on top of the list, in its own card: what is left (or the minus amount once over), what that is per
 * day in the current month once the bills [dues] are known, and the bar with today's tick. [onEdit] is null in a past
 * month.
 */
@Composable
fun BudgetTotalCard(
    status: BudgetStatus,
    dues: MonthDues?,
    today: LocalDate,
    isCurrentMonth: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
) {
    val headline = headlineOf(status)
    val spacing = FinoteTheme.spacing
    // The pencil sits on the card's corner, over the padding: its touch target adds no height to the header.
    FinoteCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = spacing.none) {
        Box {
            Column(
                modifier = Modifier.padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                val beside = if (onEdit != null) FinoteTheme.sizes.touchTarget - spacing.md else spacing.none
                Column(
                    modifier = Modifier.padding(end = beside),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.budget_left_label),
                        color = FinoteTheme.scheme.onSurface,
                        style = FinoteTheme.typography.caption,
                    )
                    SlidingFigure(Figure(status.budget.month, headline))
                }
                BudgetCardBody(status, dues, today, isCurrentMonth)
            }
            if (onEdit != null) EditButton(onEdit, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun EditButton(
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteIconButton(
        iconRes = R.drawable.ic_edit,
        contentDescription = stringResource(R.string.budget_edit_cd, stringResource(R.string.budget_total_title)),
        onClick = onEdit,
        modifier = modifier,
        tint = FinoteTheme.scheme.onSurfaceVariant,
    )
}

private data class Figure(
    val month: YearMonth,
    val headline: BudgetHeadline,
)

@Composable
private fun SlidingFigure(figure: Figure) {
    MonthSlideContent(target = figure, monthOf = { it.month }, label = "budgetFigure") { shown ->
        MoneyText(
            amount = shown.headline.amount,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountLarge.copy(color = shown.headline.amountColor),
            shrinkToFit = true,
        )
    }
}
