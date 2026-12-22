package io.github.toanhp123.finote.ui.settings.accountedit.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.service.CardSummary
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMonthDay
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** What a stored card shows of itself, as saved; a line without a value is not drawn. */
@Composable
fun CardSummarySection(
    summary: CardSummary,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val lines =
        listOfNotNull(
            SummaryLine(R.string.account_card_debt, amount = summary.debt),
            summary.available?.let { SummaryLine(R.string.account_card_available, amount = it) },
            summary.usedPercent?.let {
                SummaryLine(R.string.account_card_used, text = stringResource(R.string.account_card_used_percent, it))
            },
            summary.nextStatement?.let {
                SummaryLine(R.string.account_card_next_statement, text = formatMonthDay(it, locale))
            },
            summary.nextDue?.let { SummaryLine(R.string.account_card_next_due, text = formatMonthDay(it, locale)) },
        )
    FinoteCard(modifier = modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
        FinoteRowList(lines, hasLeading = false) { line ->
            FinoteListRow(
                title = stringResource(line.labelRes),
                // One TalkBack stop for the label and its value.
                modifier = Modifier.semantics(mergeDescendants = true) {},
                trailing = { SummaryValue(line) },
            )
        }
    }
}

@Composable
private fun SummaryValue(line: SummaryLine) {
    if (line.amount != null) {
        MoneyText(amount = line.amount, kind = MoneyKind.Neutral)
    } else {
        Text(
            text = line.text.orEmpty(),
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.rowTitle,
        )
    }
}

/** One line of the summary: an [amount] in VND, or else a [text]. Not a data class, so no amount reaches a log. */
private class SummaryLine(
    @StringRes val labelRes: Int,
    val amount: Long? = null,
    val text: String? = null,
)
