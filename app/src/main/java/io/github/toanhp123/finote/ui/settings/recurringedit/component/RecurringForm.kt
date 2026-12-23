package io.github.toanhp123.finote.ui.settings.recurringedit.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.service.firstTracked
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.logic.AmountExpression
import io.github.toanhp123.finote.ui.common.component.control.FinoteChip
import io.github.toanhp123.finote.ui.common.component.control.FinoteSegmented
import io.github.toanhp123.finote.ui.common.component.control.FinoteSwitchRow
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.format.GroupedDigitsTransformation
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurringedit.RecurringPicker
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.intervalLabelRes
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.reminderChoices
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.textRes
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.withType

private const val MAX_NAME_LENGTH = 40
private const val MAX_INTERVAL_DIGITS = 2
private val TYPES = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

/**
 * The fields of a plan, `lg` apart. [accounts] and [categories] are all the live ones. A refusal of the name, the
 * amount or the interval shows on its field; the screen shows the others above Save. [onPick] opens a picker.
 */
@Composable
fun RecurringForm(
    draft: RecurringEditDraft,
    accounts: List<Account>,
    categories: List<Category>,
    error: RecurringEditError?,
    onDraftChange: (RecurringEditDraft) -> Unit,
    onPick: (RecurringPicker) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tracked = firstTracked(draft.accountIds, accounts.associateBy { it.id })
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
        MoneyFields(draft, error, onDraftChange)
        PickedFields(draft, accounts, categories, onPick)
        RepeatFields(draft, error, onDraftChange)
        ReminderChoices(draft, isAutomatic = draft.shouldAutoCreate && tracked == null, onDraftChange)
        if (tracked == null) {
            FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
                FinoteSwitchRow(
                    title = stringResource(R.string.recurring_edit_auto),
                    checked = draft.shouldAutoCreate,
                    onCheckedChange = { onDraftChange(draft.copy(shouldAutoCreate = it)) },
                )
            }
        } else {
            Text(
                text = stringResource(R.string.recurring_edit_waits, displayName(tracked.name, tracked.nameKey)),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.body,
            )
        }
    }
}

@Composable
private fun ColumnScope.MoneyFields(
    draft: RecurringEditDraft,
    error: RecurringEditError?,
    onDraftChange: (RecurringEditDraft) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val typeNames = TYPES.associateWith { stringResource(it.labelRes()) }
    FinoteSegmented(
        options = TYPES,
        selected = draft.type,
        onSelect = { onDraftChange(draft.withType(it)) },
        label = { typeNames.getValue(it) },
        modifier = Modifier.fillMaxWidth(),
    )
    FinoteTextField(
        value = draft.name,
        onValueChange = { onDraftChange(draft.copy(name = it)) },
        label = stringResource(R.string.recurring_edit_name),
        modifier = Modifier.fillMaxWidth(),
        errorText = error.textOn(RecurringEditError.NAME),
        maxLength = MAX_NAME_LENGTH,
    )
    FinoteTextField(
        value = draft.amountText,
        onValueChange = { text ->
            onDraftChange(draft.copy(amountText = text.filter(Char::isDigit).take(AmountExpression.MAX_DIGITS)))
        },
        label = stringResource(R.string.recurring_answer_amount),
        modifier = Modifier.fillMaxWidth(),
        errorText = error.textOn(RecurringEditError.AMOUNT),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = remember(locale) { GroupedDigitsTransformation(locale) },
    )
}

/** The fields picked from a sheet, one row each, and what is wrong with a stored account. */
@Composable
private fun PickedFields(
    draft: RecurringEditDraft,
    accounts: List<Account>,
    categories: List<Category>,
    onPick: (RecurringPicker) -> Unit,
) {
    val isTransfer = draft.type == TransactionType.TRANSFER
    val rows =
        listOf(
            RecurringPicker.ACCOUNT,
            if (isTransfer) RecurringPicker.TO_ACCOUNT else RecurringPicker.CATEGORY,
            RecurringPicker.START_DATE,
        )
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
            FinoteRowList(rows, hasLeading = false) { row ->
                FinoteListRow(
                    title = stringResource(row.labelRes()),
                    subtitle = valueOf(row, draft, accounts, categories),
                    trailing = { Chevron() },
                    onClick = { onPick(row) },
                )
            }
        }
        // Only a stored plan can hold one: the pickers offer usable accounts.
        val isUnusable = draft.accountIds.any { id -> accounts.none { it.id == id && it.isUsable } }
        if (isUnusable && accounts.isNotEmpty()) {
            Text(
                text = stringResource(R.string.recurring_edit_account_unusable),
                color = FinoteTheme.colors.expense.color,
                style = FinoteTheme.typography.caption,
            )
        }
    }
}

@Composable
private fun valueOf(
    row: RecurringPicker,
    draft: RecurringEditDraft,
    accounts: List<Account>,
    categories: List<Category>,
): String =
    when (row) {
        RecurringPicker.START_DATE -> {
            formatMediumDate(draft.startDate, LocalConfiguration.current.locales[0])
        }

        RecurringPicker.CATEGORY -> {
            val category = categories.find { it.id == draft.categoryId }
            category?.let { displayName(it.name, it.nameKey) } ?: stringResource(R.string.cash_entry_no_category)
        }

        else -> {
            val id = if (row == RecurringPicker.ACCOUNT) draft.accountId else draft.toAccountId
            val account = accounts.find { it.id == id }
            account?.let { displayName(it.name, it.nameKey) }
                ?: stringResource(R.string.recurring_edit_choose_account)
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.RepeatFields(
    draft: RecurringEditDraft,
    error: RecurringEditError?,
    onDraftChange: (RecurringEditDraft) -> Unit,
) {
    Labeled(R.string.recurring_edit_repeat) {
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        ) {
            RecurrenceFrequency.entries.forEach { frequency ->
                FinoteChip(
                    text = stringResource(frequency.textRes()),
                    selected = frequency == draft.frequency,
                    onClick = { onDraftChange(draft.copy(frequency = frequency)) },
                )
            }
        }
    }
    FinoteTextField(
        value = draft.intervalText,
        onValueChange = { text ->
            onDraftChange(draft.copy(intervalText = text.filter(Char::isDigit).take(MAX_INTERVAL_DIGITS)))
        },
        label = stringResource(draft.frequency.intervalLabelRes()),
        modifier = Modifier.fillMaxWidth(),
        errorText = error.textOn(RecurringEditError.INTERVAL),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderChoices(
    draft: RecurringEditDraft,
    isAutomatic: Boolean,
    onDraftChange: (RecurringEditDraft) -> Unit,
) {
    Labeled(R.string.recurring_edit_remind) {
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        ) {
            reminderChoices(isAutomatic).forEach { days ->
                FinoteChip(
                    text =
                        if (days == 0) {
                            stringResource(R.string.recurring_edit_remind_same_day)
                        } else {
                            pluralStringResource(R.plurals.recurring_edit_remind_days, days, days)
                        },
                    selected = days == draft.remindDaysBefore,
                    onClick = { onDraftChange(draft.copy(remindDaysBefore = days)) },
                )
            }
        }
        Text(
            text = stringResource(R.string.recurring_edit_late),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.caption,
        )
    }
}

@Composable
private fun Labeled(
    @StringRes labelRes: Int,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        Text(
            text = stringResource(labelRes),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.fieldLabel,
        )
        content()
    }
}

@Composable
private fun Chevron() {
    Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        modifier = Modifier.size(FinoteTheme.sizes.iconMd),
        tint = FinoteTheme.scheme.onSurfaceVariant,
    )
}

@Composable
private fun RecurringEditError?.textOn(field: RecurringEditError): String? =
    if (this == field) stringResource(field.textRes()) else null

private fun TransactionType.labelRes(): Int =
    when (this) {
        TransactionType.INCOME -> R.string.cash_entry_income
        TransactionType.TRANSFER -> R.string.cash_entry_transfer
        else -> R.string.cash_entry_expense
    }

private fun RecurringPicker.labelRes(): Int =
    when (this) {
        RecurringPicker.ACCOUNT -> R.string.cash_entry_account
        RecurringPicker.TO_ACCOUNT -> R.string.cash_entry_to_account
        RecurringPicker.CATEGORY -> R.string.cash_entry_category
        RecurringPicker.START_DATE -> R.string.recurring_edit_first_date
    }
