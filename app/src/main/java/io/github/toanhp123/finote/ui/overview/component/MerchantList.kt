package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.finance.MerchantMonogram
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.format.moneyOf
import io.github.toanhp123.finote.ui.overview.OverviewIntent
import io.github.toanhp123.finote.ui.overview.logic.TOP_ROWS

/**
 * The top merchants of the month, each one opening its report. The first three show; a button under them opens the
 * rest in place ([isExpanded]). It draws nothing when there are none.
 */
@Composable
fun MerchantList(
    merchants: List<MerchantTotal>,
    isExpanded: Boolean,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (merchants.isEmpty()) return
    val top = merchants.take(TOP_ROWS)
    FoldingSection(
        title = stringResource(R.string.overview_section_merchants),
        isExpanded = isExpanded,
        hiddenCount = merchants.size - TOP_ROWS,
        onToggle = { onIntent(OverviewIntent.ToggleMerchants) },
        modifier = modifier,
    ) {
        FinoteRowList(merchants, hasLeading = true, isShown = { isExpanded || it in top }) { merchant ->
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
