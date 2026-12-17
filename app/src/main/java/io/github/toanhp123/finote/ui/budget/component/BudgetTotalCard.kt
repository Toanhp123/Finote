package io.github.toanhp123.finote.ui.budget.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.finance.BudgetCardBody
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.MonthSlideContent
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.headlineOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import java.time.YearMonth

/**
 * The total budget on top of the list, in its own card: what is left (or how far over), what that is per day in the
 * current month, and the bar with today's tick. [onEdit] is null in a past month.
 */
@Composable
fun BudgetTotalCard(
    status: BudgetStatus,
    today: LocalDate,
    isCurrentMonth: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
) {
    // S7: "Remaining" with what is left, "Almost out" (warning color) with the same, "Over" with by how much,
    // "Used up" with nothing. The word keeps its color.
    val headline = headlineOf(status, R.string.budget_left_label)
    FinoteCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = FinoteTheme.spacing.lg,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            Header(label = stringResource(headline.label), color = headline.labelColor, onEdit = onEdit)
            SlidingFigure(Figure(status.budget.month, headline.amount, headline.isAlert))
            BudgetCardBody(status, today, isCurrentMonth)
        }
    }
}

@Composable
private fun Header(
    label: String,
    color: Color,
    onEdit: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.heightIn(min = FinoteTheme.sizes.touchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = color,
            style = FinoteTheme.typography.caption,
        )
        if (onEdit != null) {
            FinoteIconButton(
                iconRes = R.drawable.ic_edit,
                contentDescription =
                    stringResource(R.string.budget_edit_cd, stringResource(R.string.budget_total_title)),
                onClick = onEdit,
            )
        }
    }
}

private data class Figure(
    val month: YearMonth,
    val amount: Long,
    val isAlert: Boolean,
)

@Composable
private fun SlidingFigure(figure: Figure) {
    MonthSlideContent(target = figure, monthOf = { it.month }, label = "budgetFigure") { shown ->
        val color = if (shown.isAlert) FinoteTheme.scheme.error else FinoteTheme.scheme.onSurface
        MoneyText(
            amount = shown.amount,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountLarge.copy(color = color),
            shrinkToFit = true,
        )
    }
}
