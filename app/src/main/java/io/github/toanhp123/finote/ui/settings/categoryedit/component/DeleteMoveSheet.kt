package io.github.toanhp123.finote.ui.settings.categoryedit.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.model.DeleteImpact
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.DeleteChoice
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.DeleteSheet

/**
 * Where the transactions, keyword rules, budgets and recurring plans of the category [name] go before it is deleted.
 * A null [sheet] hides it; it keeps its rows while it leaves. [hasChildren] adds the note that the subcategories go
 * too. The delete button waits for a pick.
 */
@Composable
fun DeleteMoveSheet(
    sheet: DeleteSheet?,
    name: String,
    hasChildren: Boolean,
    onPick: (DeleteChoice) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = rememberLastNonNull(sheet)
    FinoteBottomSheet(
        isVisible = sheet != null,
        onDismiss = onDismiss,
        modifier = modifier,
        title = stringResource(R.string.category_delete_title, name),
        footer =
            shown?.let { current ->
                @Composable {
                    FinoteButton(
                        text = stringResource(R.string.action_delete),
                        onClick = onConfirm,
                        modifier = Modifier.fillMaxWidth(),
                        style = FinoteButtonStyle.Danger,
                        enabled = current.choice != DeleteChoice.Unset,
                    )
                }
            },
    ) {
        if (shown == null) return@FinoteBottomSheet
        Notices(shown.impact, hasChildren)
        TargetRows(shown, onPick)
    }
}

/** What the delete touches, one line each. The lines are one text block, so they sit `xs` apart. */
@Composable
private fun Notices(
    impact: DeleteImpact,
    hasChildren: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        if (impact.transactions > 0) {
            Notice(pluralStringResource(R.plurals.category_delete_move_text, impact.transactions, impact.transactions))
        }
        if (impact.rules > 0) {
            Notice(pluralStringResource(R.plurals.category_delete_rules_text, impact.rules, impact.rules))
        }
        if (impact.budgets > 0) {
            Notice(pluralStringResource(R.plurals.category_delete_budgets_text, impact.budgets, impact.budgets))
        }
        if (impact.plans > 0) {
            Notice(pluralStringResource(R.plurals.category_delete_plans_text, impact.plans, impact.plans))
        }
        if (hasChildren) Notice(stringResource(R.string.category_delete_branch_note))
    }
}

@Composable
private fun Notice(text: String) {
    Text(text = text, color = FinoteTheme.scheme.onSurfaceVariant, style = FinoteTheme.typography.body)
}

/** The "no category" option first, then every category the content can move into. */
@Composable
private fun TargetRows(
    shown: DeleteSheet,
    onPick: (DeleteChoice) -> Unit,
) {
    // The rows escape the sheet padding, then indent so their titles sit at the sheet content edge.
    val rowIndent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
    FinoteRowList(
        items = listOf(null) + shown.targets,
        modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
        indent = { rowIndent },
        endIndent = rowIndent,
    ) { target ->
        if (target == null) {
            PickerRow(
                title = stringResource(R.string.category_delete_none_option),
                isSelected = shown.choice == DeleteChoice.Uncategorized,
                onClick = { onPick(DeleteChoice.Uncategorized) },
                indent = rowIndent,
                reserveLeading = true,
                endIndent = rowIndent,
            )
        } else {
            val parent = shown.targets.firstOrNull { it.id == target.parentId }
            PickerRow(
                title = displayName(target.name, target.nameKey),
                isSelected = shown.choice == DeleteChoice.Into(target.id),
                onClick = { onPick(DeleteChoice.Into(target.id)) },
                // A child alone is ambiguous ("Gas" under which parent?), so it names its parent.
                subtitle = parent?.let { displayName(it.name, it.nameKey) },
                icon = iconRes(target.icon),
                colorArgb = target.color,
                indent = rowIndent,
                endIndent = rowIndent,
            )
        }
    }
}

@FinotePreviews
@Composable
private fun DeleteMoveSheetPreview() {
    FinotePreviewSurface {
        DeleteMoveSheet(
            sheet =
                DeleteSheet(
                    impact = DeleteImpact(transactions = 12, rules = 3, budgets = 2, plans = 1),
                    targets = listOf(previewTarget("a", "Food"), previewTarget("b", "Transport")),
                    choice = DeleteChoice.Into("a"),
                ),
            name = "Shopping",
            hasChildren = true,
            onPick = {},
            onConfirm = {},
            onDismiss = {},
        )
    }
}

private fun previewTarget(
    id: String,
    name: String,
) = Category(
    id = id,
    name = name,
    nameKey = null,
    icon = "restaurant",
    color = PreviewGreenArgb,
    type = CategoryType.EXPENSE,
    parentId = null,
    isSystemDefault = false,
    isHidden = false,
    sortOrder = 0,
    createdAt = 0L,
    updatedAt = 0L,
    deletedAt = null,
)
