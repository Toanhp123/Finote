package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextLink
import io.github.toanhp123.finote.ui.common.component.display.FinoteListDivider
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMonthDay
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate

/**
 * What the bills line of the hero adds up: one row per plan still to pay this month, their total, and the way to the
 * recurring page. [dues] is the live one, so a bill paid while the sheet is open leaves it.
 */
@Composable
fun DuesSheet(
    dues: MonthDues?,
    isVisible: Boolean,
    today: LocalDate,
    onRecurring: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The last list stays drawn while the sheet slides away.
    val shown = rememberLastNonNull(dues?.takeIf { it.count > 0 })
    FinoteBottomSheet(
        isVisible = isVisible,
        onDismiss = onDismiss,
        title = stringResource(R.string.overview_dues_title),
        footer = { FinoteTextLink(stringResource(R.string.overview_open_recurring), onRecurring) },
    ) {
        if (shown != null) DueRows(shown, today)
    }
}

@Composable
private fun DueRows(
    dues: MonthDues,
    today: LocalDate,
) {
    val spacing = FinoteTheme.spacing
    val inset = spacing.lg - spacing.md
    // The rows reach the sheet's edges, and their text sits on its margin.
    Column(Modifier.escapeSidePadding(spacing.lg)) {
        FinoteRowList(
            items = dues.bills,
            hasLeading = false,
            indent = { inset },
            endIndent = inset,
            key = { it.plan.id },
        ) { bill ->
            DueRow(bill, today, inset)
        }
        FinoteListDivider(hasLeading = false, indent = inset, endIndent = inset)
        FinoteListRow(
            title = stringResource(R.string.overview_dues_total),
            modifier = Modifier.semantics(mergeDescendants = true) {},
            trailing = { MoneyText(amount = dues.total, kind = MoneyKind.Neutral) },
            indent = inset,
            endIndent = inset,
        )
    }
}

@Composable
private fun DueRow(
    bill: DueBill,
    today: LocalDate,
    inset: Dp,
) {
    val date = bill.dates.singleOrNull()
    val locale = LocalConfiguration.current.locales[0]
    FinoteListRow(
        title = bill.plan.name,
        modifier = Modifier.semantics(mergeDescendants = true) {},
        subtitle =
            if (date != null) {
                formatMonthDay(date, locale)
            } else {
                pluralStringResource(R.plurals.overview_dues_times, bill.dates.size, bill.dates.size)
            },
        trailing = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            ) {
                MoneyText(amount = bill.amount, kind = MoneyKind.Neutral)
                // The dates are in order: the first one tells whether any has passed.
                if (bill.dates.first().isBefore(today)) {
                    Text(
                        text = stringResource(R.string.overview_dues_late),
                        color = FinoteTheme.colors.expense.color,
                        style = FinoteTheme.typography.caption,
                    )
                }
            }
        },
        indent = inset,
        endIndent = inset,
    )
}
