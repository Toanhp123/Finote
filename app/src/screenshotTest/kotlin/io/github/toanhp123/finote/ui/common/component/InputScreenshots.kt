package io.github.toanhp123.finote.ui.common.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.ColorPicker
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.FinoteChip
import io.github.toanhp123.finote.ui.common.component.control.FinoteFab
import io.github.toanhp123.finote.ui.common.component.control.FinoteFoldButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteSearchField
import io.github.toanhp123.finote.ui.common.component.control.FinoteSegmented
import io.github.toanhp123.finote.ui.common.component.control.FinoteSwitch
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteButtonPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteButtonStyle.entries.forEach { style ->
                FinoteButton(
                    text = style.name,
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                    style = style,
                    leadingIcon = R.drawable.ic_add,
                )
            }
            FinoteButton(text = "Disabled", onClick = {}, modifier = Modifier.fillMaxWidth(), enabled = false)
            FinoteButton(text = "Loading", onClick = {}, modifier = Modifier.fillMaxWidth(), isLoading = true)
        }
    }
}

private val FAB_NARROW_WIDTH = 200.dp

/** The button under a folded list, then under an open one. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteFoldButtonPreview() {
    FinotePreviewSurface {
        Column {
            FinoteFoldButton(isExpanded = false, hiddenCount = 2, onToggle = {})
            FinoteFoldButton(isExpanded = true, hiddenCount = 2, onToggle = {})
        }
    }
}

/** A floating button with a short and a long text; the long one wraps and the button grows. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteFabPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            FinoteFab(text = "Add expense", iconRes = R.drawable.ic_add, onClick = {})
            FinoteFab(
                text = "Add an expense you paid in cash",
                iconRes = R.drawable.ic_add,
                onClick = {},
                modifier = Modifier.width(FAB_NARROW_WIDTH),
            )
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteIconButtonPreview() {
    FinotePreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteIconButton(iconRes = R.drawable.ic_add, contentDescription = "Add", onClick = {})
            FinoteIconButton(iconRes = R.drawable.ic_add, contentDescription = "Add", onClick = {}, enabled = false)
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteTextFieldPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            FinoteTextField(value = "", onValueChange = {}, label = "Note", placeholder = "Placeholder")
            FinoteTextField(value = "Lunch", onValueChange = {}, label = "Note", maxLength = 20)
            FinoteTextField(value = "Lunch", onValueChange = {}, label = "Note", errorText = "Required")
        }
    }
}

@PreviewTest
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

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteSwitchPreview() {
    FinotePreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteSwitch(checked = false, onCheckedChange = {})
            FinoteSwitch(checked = true, onCheckedChange = {})
            FinoteSwitch(checked = false, onCheckedChange = {}, enabled = false)
            FinoteSwitch(checked = true, onCheckedChange = {}, enabled = false)
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteChipPreview() {
    FinotePreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteChip(text = "Food", selected = true, onClick = {}, iconRes = R.drawable.ic_restaurant)
            FinoteChip(text = "Work", selected = false, onClick = {}, iconRes = R.drawable.ic_work)
            FinoteChip(text = "All", selected = false, onClick = {})
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteSegmentedPreview() {
    FinotePreviewSurface {
        FinoteSegmented(
            options = listOf("Expense", "Income", "Transfer"),
            selected = "Income",
            onSelect = {},
            label = { it },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The real type labels at 200%: each fits its segment without a mid-word break. */
@PreviewTest
@Preview(name = "English large font", locale = "en", fontScale = 2f)
@Preview(name = "Vietnamese large font", locale = "vi", fontScale = 2f)
@Composable
private fun FinoteSegmentedTypeLabelsLargeFontPreview() {
    val options =
        listOf(
            stringResource(R.string.cash_entry_expense),
            stringResource(R.string.cash_entry_income),
            stringResource(R.string.cash_entry_transfer),
        )
    FinotePreviewSurface {
        FinoteSegmented(
            options = options,
            selected = options[2],
            onSelect = {},
            label = { it },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun ColorPickerPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            ColorPicker(selected = 0, onPick = {})
            ColorPicker(selected = CategoryPaletteArgb[2], onPick = {})
        }
    }
}
