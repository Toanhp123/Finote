package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.finance.MerchantMonogram
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.moneyOf
import io.github.toanhp123.finote.ui.overview.OverviewIntent
import io.github.toanhp123.finote.ui.overview.logic.TOP_ROWS

/**
 * The top merchants of the month, each one opening its report. The first three show; a row under them opens the rest
 * in place ([isExpanded]). It draws nothing when there are none.
 */
@Composable
fun MerchantList(
    merchants: List<MerchantTotal>,
    isExpanded: Boolean,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (merchants.isEmpty()) return
    // A null entry is the "view all" row, so it takes part in the dividers like any other row.
    val rows: List<MerchantTotal?> = merchants + if (merchants.size > TOP_ROWS) listOf(null) else emptyList()
    val top = merchants.take(TOP_ROWS)
    FinoteSection(title = stringResource(R.string.overview_section_merchants), modifier = modifier) {
        FinoteRowList(rows, hasLeading = true, isShown = { isExpanded || it == null || it in top }) { merchant ->
            if (merchant == null) {
                val hiddenCount = merchants.size - TOP_ROWS
                ViewAllRow(isExpanded, hiddenCount, onToggle = { onIntent(OverviewIntent.ToggleMerchants) })
            } else {
                FinoteListRow(
                    title = merchant.name,
                    leading = { MerchantMonogram(merchant.name) },
                    trailing = {
                        val (amount, kind) = moneyOf(merchant.amount)
                        MoneyText(amount = amount, kind = kind)
                    },
                    onClick = { onIntent(OverviewIntent.MerchantClicked(merchant.name)) },
                )
            }
        }
    }
}
