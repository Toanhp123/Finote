package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionDay
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate

/**
 * One lazy item per day: a [DayHeader] and, under it, the day's rows in one card with a divider between them.
 * The list must not space its items: a day after the first gets `xl` above its header.
 * The header and the card sit `md` apart.
 * [row] draws one transaction without a card of its own.
 */
fun LazyListScope.transactionDays(
    days: List<TransactionDay>,
    today: LocalDate,
    showNet: Boolean,
    row: @Composable (Transaction) -> Unit,
) {
    days.forEachIndexed { index, day ->
        item(key = "day-${day.date}") {
            val spacing = FinoteTheme.spacing
            Column(
                modifier = Modifier.animateItem().padding(top = if (index == 0) spacing.none else spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                DayHeader(day.date, today, if (showNet) day.net else null)
                FinoteCard(
                    modifier =
                        Modifier
                            .padding(horizontal = spacing.lg)
                            .animateContentSize(FinoteTheme.motion.standardSize),
                    contentPadding = spacing.none,
                ) {
                    FinoteRowList(day.transactions, key = { it.id }) { row(it) }
                }
            }
        }
    }
}
