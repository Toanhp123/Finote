package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A single-line field for a search: a search icon first, [placeholder] while empty, and a clear button last once there
 * is text. The Search key on the keyboard drops the focus, which closes the keyboard. [focusRequester] lets the screen
 * put the cursor in the field when it opens.
 */
@Composable
fun FinoteSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    val focus = if (focusRequester == null) Modifier else Modifier.focusRequester(focusRequester)
    val textStyle = FinoteTheme.typography.material.bodyLarge
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().then(focus),
        textStyle = textStyle.copy(color = FinoteTheme.scheme.onSurface),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        singleLine = true,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(FinoteTheme.scheme.primary),
        decorationBox = { innerTextField ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = FinoteTheme.sizes.touchTarget)
                        .clip(FinoteTheme.shapes.md)
                        .background(FinoteTheme.colors.card)
                        .border(
                            FinoteTheme.sizes.border,
                            if (isFocused) FinoteTheme.scheme.primary else FinoteTheme.colors.glass.stroke,
                            FinoteTheme.shapes.md,
                        ).padding(start = FinoteTheme.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                    tint = FinoteTheme.scheme.onSurfaceVariant,
                )
                Box(modifier = Modifier.weight(1f).padding(vertical = FinoteTheme.spacing.sm)) {
                    if (value.isEmpty()) {
                        Text(text = placeholder, color = FinoteTheme.scheme.onSurfaceVariant, style = textStyle)
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_close,
                        contentDescription = stringResource(R.string.cd_clear),
                        onClick = { onValueChange("") },
                    )
                }
            }
        },
    )
}

@FinotePreviews
@Composable
private fun FinoteSearchFieldPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            FinoteSearchField(value = "", onValueChange = {}, placeholder = "Search transactions")
            FinoteSearchField(value = "pho bo", onValueChange = {}, placeholder = "Search transactions")
        }
    }
}
