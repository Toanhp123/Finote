package io.github.toanhp123.finote.ui.settings.accounts.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.ui.common.component.display.ExpandChevron
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accounts.AccountsSettingsIntent

/** The archived accounts: a header with their count that opens and closes the list. */
@Composable
fun ArchivedSection(
    archived: List<Account>,
    isExpanded: Boolean,
    onIntent: (AccountsSettingsIntent) -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The header is the first row (null); the accounts follow and show while the section is open.
    val rows: List<Account?> = listOf(null) + archived
    FinoteCard(modifier = modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
        FinoteRowList(
            rows,
            hasLeading = false,
            isShown = { isExpanded || it == null },
            key = { it?.id ?: "header" },
        ) { account ->
            if (account == null) {
                FinoteListRow(
                    title = stringResource(R.string.accounts_archived_title, archived.size),
                    trailing = { ExpandChevron(isExpanded) },
                    onClick = { onIntent(AccountsSettingsIntent.ArchivedToggled) },
                )
            } else {
                AccountRow(account, onIntent, onOpenMenu)
            }
        }
    }
}
