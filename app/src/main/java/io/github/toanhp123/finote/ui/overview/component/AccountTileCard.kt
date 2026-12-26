package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMonthDay
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.logic.AccountTile

/**
 * One card of the account row: a name, an amount, and a second line with the next due date of a credit card or how many
 * accounts a bank holds. The card is one button, so a screen reader reads all of it at once. [hasDetailLine] is true
 * when some card of the row has a second line: every card then keeps the line, empty or not, so all are as tall.
 */
@Composable
fun AccountTileCard(
    tile: AccountTile,
    onClick: () -> Unit,
    hasDetailLine: Boolean,
    modifier: Modifier = Modifier,
) {
    val name =
        when (tile) {
            is AccountTile.Single -> displayName(tile.account.name, tile.account.nameKey)
            is AccountTile.Bank -> tile.bankName
        }
    val amount =
        when (tile) {
            is AccountTile.Single -> tile.account.currentBalance
            is AccountTile.Bank -> tile.total
        }
    FinoteCard(modifier = modifier, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            Text(
                text = name,
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.rowTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MoneyText(
                amount = amount,
                kind = MoneyKind.Neutral,
                style = FinoteTheme.typography.amountMedium,
                shrinkToFit = true,
            )
            if (hasDetailLine) {
                Text(
                    text = detailOf(tile),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun detailOf(tile: AccountTile): String =
    when (tile) {
        is AccountTile.Single -> {
            tile.dueDate
                ?.let {
                    val date = formatMonthDay(it, LocalConfiguration.current.locales[0])
                    stringResource(R.string.accounts_due_date, date)
                }.orEmpty()
        }

        is AccountTile.Bank -> {
            pluralStringResource(R.plurals.accounts_group_count, tile.count, tile.count)
        }
    }
