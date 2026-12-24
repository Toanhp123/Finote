package io.github.toanhp123.finote.ui.settings.accountedit.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteCardInset
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowIcon
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountedit.AccountEditIntent
import io.github.toanhp123.finote.ui.settings.accountedit.logic.labelRes

/**
 * The masked numbers of a stored non-cash account. An account without a bank app cannot take one yet. An archived
 * account lists its numbers but offers no change, and says how to get it back.
 */
@Composable
fun IdentifierSection(
    stored: Account,
    identifiers: List<AccountIdentifier>,
    onIntent: (AccountEditIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteSection(title = stringResource(R.string.account_edit_identifiers), modifier = modifier) {
        if (stored.bankPackageName == null) {
            Hint(R.string.account_edit_identifiers_need_bank)
            return@FinoteSection
        }
        if (identifiers.isEmpty()) Hint(R.string.account_edit_identifiers_empty)
        // The null entry is the add row, last in the list; an archived account has none.
        val rows: List<AccountIdentifier?> = if (stored.isArchived) identifiers else identifiers + null
        FinoteRowList(rows) { identifier ->
            if (identifier == null) {
                AddIdentifierRow(onClick = { onIntent(AccountEditIntent.AddIdentifierClicked) })
            } else {
                IdentifierRow(identifier, stored.isArchived, onIntent)
            }
        }
        // Stands where the add row would be.
        if (stored.isArchived) Hint(R.string.account_edit_archived_hint)
    }
}

@Composable
private fun IdentifierRow(
    identifier: AccountIdentifier,
    isArchived: Boolean,
    onIntent: (AccountEditIntent) -> Unit,
) {
    val title =
        stringResource(
            R.string.account_edit_identifier_row,
            stringResource(identifier.kind.labelRes()),
            identifier.mask,
        )
    FinoteListRow(
        title = title,
        leading = { FinoteRowIcon(R.drawable.ic_credit_card, FinoteTheme.scheme.onSurfaceVariant) },
        trailing =
            if (isArchived) {
                null
            } else {
                {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_close,
                        contentDescription = stringResource(R.string.account_edit_identifier_remove_cd, title),
                        onClick = { onIntent(AccountEditIntent.RemoveIdentifierClicked(identifier)) },
                    )
                }
            },
        isTrailingTouchTarget = true,
    )
}

@Composable
private fun AddIdentifierRow(onClick: () -> Unit) {
    FinoteListRow(
        title = stringResource(R.string.account_edit_identifier_add),
        leading = { FinoteRowIcon(R.drawable.ic_add, FinoteTheme.scheme.primary) },
        onClick = onClick,
    )
}

@Composable
private fun Hint(
    @StringRes textRes: Int,
) {
    FinoteCardInset {
        Text(
            text = stringResource(textRes),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.body,
        )
    }
}
