package io.github.toanhp123.finote.ui.search.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * The accounts of the list's tabs (not archived or ignored, in their order). A pick calls [onPick]; "Clear filter"
 * calls [onClear] (back to every account). It scrolls with the sheet, so it is a plain list, not a lazy one.
 */
@Composable
fun AccountPickerSheet(
    isVisible: Boolean,
    accounts: List<Account>,
    selectedId: String?,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteBottomSheet(
        isVisible = isVisible,
        onDismiss = onDismiss,
        modifier = modifier,
        footer = {
            FinoteButton(
                text = stringResource(R.string.search_clear),
                onClick = onClear,
                modifier = Modifier.fillMaxWidth().padding(top = FinoteTheme.spacing.sm),
                style = FinoteButtonStyle.Secondary,
            )
        },
    ) {
        Text(
            text = stringResource(R.string.cash_entry_account),
            modifier = Modifier.padding(bottom = FinoteTheme.spacing.sm).semantics { heading() },
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.material.titleLarge,
        )
        val rowIndent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
        FinoteRowList(
            items = accounts,
            modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
            indent = { rowIndent },
        ) { account ->
            PickerRow(
                title = displayName(account.name, account.nameKey),
                isSelected = account.id == selectedId,
                onClick = { onPick(account.id) },
                icon = iconRes(account.icon),
                colorArgb = account.color,
                indent = rowIndent,
            )
        }
    }
}
