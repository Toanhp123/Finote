package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.component.overlay.requestFocusAfterOpen
import io.github.toanhp123.finote.ui.common.format.GroupedDigitsTransformation
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

@Composable
fun TextPage(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    maxLength: Int? = null,
    keyboardType: KeyboardType = KeyboardType.Unspecified,
) {
    val focusRequester = remember { FocusRequester() }
    // Not in a preview: the cursor would blink in and out of the screenshots.
    val isPreview = LocalInspectionMode.current
    LaunchedEffect(focusRequester) { if (!isPreview) focusRequester.requestFocusAfterOpen() }
    // A number field holds an amount (the fee): show it grouped.
    val locale = LocalConfiguration.current.locales[0]
    val transformation =
        remember(locale, keyboardType) {
            if (keyboardType == KeyboardType.Number) GroupedDigitsTransformation(locale) else VisualTransformation.None
        }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
        FinoteTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            maxLength = maxLength,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            visualTransformation = transformation,
        )
        FinoteButton(
            text = stringResource(R.string.cash_entry_done),
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
