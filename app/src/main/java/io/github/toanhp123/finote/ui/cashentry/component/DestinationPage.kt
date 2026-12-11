package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** The accounts a transfer can go to. With none, the page says why: fewer than two usable accounts. */
@Composable
fun DestinationPage(
    accounts: List<Account>,
    selectedId: String?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    indent: Dp = FinoteTheme.spacing.none,
    endIndent: Dp = FinoteTheme.spacing.none,
) {
    if (accounts.isEmpty()) {
        FinoteEmptyState(
            iconRes = R.drawable.ic_swap_horiz,
            title = stringResource(R.string.cash_entry_no_destination),
            modifier = modifier,
        )
    } else {
        AccountList(
            accounts = accounts,
            selectedId = selectedId,
            onPick = onPick,
            modifier = modifier.fillMaxSize(),
            indent = indent,
            endIndent = endIndent,
        )
    }
}
