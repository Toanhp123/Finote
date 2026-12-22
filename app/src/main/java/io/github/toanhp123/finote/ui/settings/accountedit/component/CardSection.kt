package io.github.toanhp123.finote.ui.settings.accountedit.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.format.GroupedDigitsTransformation
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountedit.logic.AccountDraft
import io.github.toanhp123.finote.ui.settings.accountedit.logic.parseStartBalance

private const val DAY_DIGITS = 2

/** The settings of a credit card: limit, statement day and due day. */
@Composable
fun CardSection(
    draft: AccountDraft,
    onDraftChange: (AccountDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
        FinoteTextField(
            value = draft.creditLimit?.toString().orEmpty(),
            onValueChange = {
                onDraftChange(draft.copy(creditLimit = parseStartBalance(it.filter(Char::isDigit))))
            },
            label = stringResource(R.string.account_edit_credit_limit),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = remember(locale) { GroupedDigitsTransformation(locale) },
        )
        DayField(R.string.account_edit_statement_day, draft.statementDay) {
            onDraftChange(draft.copy(statementDay = it))
        }
        DayField(R.string.account_edit_due_day, draft.dueDay) { onDraftChange(draft.copy(dueDay = it)) }
    }
}

/** A day of month. A day outside 1..31 can be typed; Save refuses it with its message. */
@Composable
private fun DayField(
    @StringRes labelRes: Int,
    day: Int?,
    onDayChange: (Int?) -> Unit,
) {
    FinoteTextField(
        value = day?.toString().orEmpty(),
        onValueChange = { onDayChange(it.filter(Char::isDigit).take(DAY_DIGITS).toIntOrNull()) },
        label = stringResource(labelRes),
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}
