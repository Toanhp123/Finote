package io.github.toanhp123.finote.ui.settings.trash.component

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowIcon
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.trash.logic.trashTitle
import io.github.toanhp123.finote.ui.transactions.logic.fallbackIcon
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import io.github.toanhp123.finote.ui.transactions.logic.rowSubtitle

/**
 * One item of the trash. [isChecked] is null outside the select mode: then the row is a button with a long press.
 * In the mode it is one checkbox, and its leading icon gives way to the check mark without moving the text.
 * [daysLeft] is how long the item stays. [onLongClick] gets the row as the source of its menu.
 * No haptic call here: `combinedClickable` plays the long press itself.
 */
@Composable
fun TrashRow(
    item: TrashItem,
    accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>,
    daysLeft: Int,
    isChecked: Boolean?,
    onClick: () -> Unit,
    onLongClick: (MenuSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = LocalResources.current.trashTitle(item, categoriesById)
    // Also in the select mode: the menu that started it is still leaving from this row.
    val source = rememberMenuSource(title)
    val press =
        if (isChecked == null) {
            Modifier.combinedClickable(
                role = Role.Button,
                onLongClickLabel = stringResource(R.string.menu_open),
                onLongClick = { onLongClick(source) },
                onClick = onClick,
            )
        } else {
            Modifier.toggleable(value = isChecked, role = Role.Checkbox, onValueChange = { onClick() })
        }
    FinoteListRow(
        title = title,
        modifier = modifier.menuSource(source).then(press),
        subtitle = trashSubtitle(item, accountsById),
        leading = { if (isChecked == null) ItemIcon(item, categoriesById) else CheckMark(isChecked) },
        trailing = { Trailing((item as? TrashItem.DeletedTransaction)?.transaction, daysLeft) },
    )
}

// The kind of an item is always a word.
@Composable
private fun trashSubtitle(
    item: TrashItem,
    accountsById: Map<String, Account>,
): String {
    val resources = LocalResources.current
    return when (item) {
        is TrashItem.DeletedTransaction -> {
            rowSubtitle(
                item.transaction,
                accountName = { id -> accountsById[id]?.let { resources.displayName(it.name, it.nameKey) } },
                deletedLabel = stringResource(R.string.transactions_deleted_account),
                pendingLabel = stringResource(R.string.reimbursement_pending),
                settledLabel = stringResource(R.string.reimbursement_settled),
                refundLabel =
                    stringResource(R.string.refund_label).takeIf { item.transaction.type == TransactionType.REFUND },
            )
        }

        is TrashItem.DeletedAccount -> {
            stringResource(R.string.cash_entry_account)
        }

        is TrashItem.DeletedTag -> {
            stringResource(R.string.trash_kind_tag)
        }
    }
}

@Composable
private fun ItemIcon(
    item: TrashItem,
    categoriesById: Map<String, Category>,
) {
    val plain = FinoteTheme.scheme.onSurfaceVariant
    when (item) {
        is TrashItem.DeletedTransaction -> {
            val category = item.transaction.categoryId?.let(categoriesById::get)
            CategoryIcon(
                iconRes = category?.let { iconRes(it.icon) } ?: item.transaction.type.fallbackIcon(),
                colorArgb = category?.color ?: plain.toArgb(),
                contentDescription = null,
            )
        }

        is TrashItem.DeletedAccount -> {
            FinoteRowIcon(iconRes(item.account.icon), plain)
        }

        is TrashItem.DeletedTag -> {
            CategoryIcon(iconRes = R.drawable.ic_label, colorArgb = item.tag.color, contentDescription = null)
        }
    }
}

// As wide as the icon it replaces, so nothing shifts when the mode starts. The row says the state.
@Composable
private fun CheckMark(isChecked: Boolean) {
    if (isChecked) {
        FinoteRowIcon(R.drawable.ic_check_circle, FinoteTheme.scheme.primary)
    } else {
        FinoteRowIcon(R.drawable.ic_radio_button_unchecked, FinoteTheme.scheme.onSurfaceVariant)
    }
}

@Composable
private fun Trailing(
    transaction: Transaction?,
    daysLeft: Int,
) {
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        if (transaction != null) {
            MoneyText(amount = transaction.amount, kind = moneyKindOf(transaction), shrinkToFit = true)
        }
        Text(
            text =
                if (daysLeft > 0) {
                    pluralStringResource(R.plurals.trash_days_left, daysLeft, daysLeft)
                } else {
                    stringResource(R.string.trash_due_today)
                },
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.caption,
        )
    }
}
