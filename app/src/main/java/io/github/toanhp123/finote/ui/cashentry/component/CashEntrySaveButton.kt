package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.CashEntryPage
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton

/**
 * The keypad page can outgrow the screen (a log row's source text, a large font): Save sits in the sheet footer in
 * every mode. Only on that page: a sub-page (note, fee) has its own keyboard, and Save would sit under it.
 */
val CashEntryState.isSavePinned: Boolean
    get() = ruleOffer == null && page == CashEntryPage.KEYPAD

@Composable
fun CashEntrySaveButton(
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteButton(
        text = stringResource(R.string.cash_entry_save),
        onClick = { onIntent(CashEntryIntent.SaveClicked) },
        modifier = modifier.fillMaxWidth(),
        enabled = state.isSaveEnabled,
        isLoading = state.isSaving,
    )
}
