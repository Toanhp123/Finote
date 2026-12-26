package io.github.toanhp123.finote.ui.settings.recurring.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.FinoteFoldButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.component.display.FieldSkeletons
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDatePicker
import io.github.toanhp123.finote.ui.common.format.GroupedDigitsTransformation
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMonthDay
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerIntent
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState
import io.github.toanhp123.finote.ui.settings.recurring.logic.DatedCandidate
import io.github.toanhp123.finote.ui.settings.recurring.logic.recordTextRes
import io.github.toanhp123.finote.ui.settings.recurring.logic.textRes
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf

private const val SHOWN_ROWS = 3

/**
 * The answers to one open period, in this order: a row already in the ledger, "Record", "Skip". It shows while [state]
 * is not null; its date picker and confirm dialog come with it.
 */
@Composable
fun PeriodAnswerSheet(
    state: AnswerSheetState?,
    onIntent: (AnswerIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The sheet keeps its content while it slides out.
    val shown = rememberLastNonNull(state)
    var isPickingDate by remember(shown?.period?.id) { mutableStateOf(false) }
    // The user types or confirms an amount here: it stays readable.
    AmountsAlwaysShown {
        FinoteBottomSheet(
            isVisible = state != null,
            onDismiss = { onIntent(AnswerIntent.Dismissed) },
            modifier = modifier,
            title = shown?.plan?.name,
            // No answer before the ledger rows are on screen.
            footer =
                shown?.takeIf { it.candidates != null }?.let { sheet ->
                    @Composable { AnswerFooter(sheet, onIntent) }
                },
        ) {
            if (shown != null) AnswerContent(shown, onIntent, onPickDate = { isPickingDate = true })
        }
        if (shown != null) {
            FinoteDatePicker(
                isVisible = isPickingDate && state != null,
                selected = shown.date,
                onConfirm = {
                    isPickingDate = false
                    onIntent(AnswerIntent.DatePicked(it))
                },
                onDismiss = { isPickingDate = false },
                latest = shown.today,
            )
        }
        ConfirmRecordDialog(
            reasons = state?.confirm?.takeUnless { state.isSaving },
            onConfirm = { onIntent(AnswerIntent.ConfirmAccepted) },
            onDismiss = { onIntent(AnswerIntent.ConfirmDismissed) },
        )
    }
}

@Composable
private fun AnswerContent(
    state: AnswerSheetState,
    onIntent: (AnswerIntent) -> Unit,
    onPickDate: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl)) {
        Text(
            text = stringResource(R.string.recurring_due_on, formatMonthDay(state.period.dueDate, locale)),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.caption,
        )
        val rows = state.candidates
        if (rows == null) {
            FieldSkeletons(count = SHOWN_ROWS)
            return@Column
        }
        if (rows.isNotEmpty()) LedgerRows(state, rows, onIntent)
        if (state.isRecordable) RecordFields(state, onIntent, onPickDate)
    }
}

@Composable
private fun LedgerRows(
    state: AnswerSheetState,
    rows: List<DatedCandidate>,
    onIntent: (AnswerIntent) -> Unit,
) {
    val spacing = FinoteTheme.spacing
    // The rows reach the sheet's edges; their text stays on its side margin.
    val inset = spacing.lg - spacing.md
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Text(
            text = stringResource(R.string.recurring_answer_ledger),
            modifier = Modifier.semantics { heading() },
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.sectionLabel,
        )
        val shown = if (state.isExpanded) rows else rows.take(SHOWN_ROWS)
        FinoteRowList(
            items = shown,
            modifier = Modifier.escapeSidePadding(spacing.lg),
            hasLeading = false,
            indent = { inset },
            endIndent = inset,
        ) { LedgerRow(state, it, onIntent) }
        if (rows.size > SHOWN_ROWS) {
            FinoteFoldButton(
                isExpanded = state.isExpanded,
                hiddenCount = rows.size - SHOWN_ROWS,
                onToggle = { onIntent(AnswerIntent.MoreToggled) },
                modifier = Modifier.escapeSidePadding(spacing.lg),
            )
        }
    }
}

@Composable
private fun LedgerRow(
    state: AnswerSheetState,
    row: DatedCandidate,
    onIntent: (AnswerIntent) -> Unit,
) {
    val transaction = row.candidate.transaction
    val spacing = FinoteTheme.spacing
    val locale = LocalConfiguration.current.locales[0]
    val account = state.accounts[transaction.accountId]?.let { displayName(it.name, it.nameKey) }
    val title =
        transaction.merchantName?.takeIf { it.isNotBlank() }
            ?: transaction.note.ifBlank { stringResource(transaction.type.fallbackTitle()) }
    Column {
        FinoteListRow(
            title = title,
            subtitle = listOfNotNull(formatMonthDay(row.date, locale), account).joinToString(" · "),
            trailing = { MoneyText(amount = transaction.amount, kind = moneyKindOf(transaction)) },
            indent = spacing.lg - spacing.md,
            endIndent = spacing.lg - spacing.md,
        )
        Column(
            modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, bottom = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            candidateHint(state, row.candidate.action)?.let {
                Text(text = it, color = FinoteTheme.scheme.onSurfaceVariant, style = FinoteTheme.typography.caption)
            }
            if (row.candidate.action != CandidateAction.NOTE) {
                FinoteButton(
                    text = stringResource(R.string.recurring_answer_this),
                    onClick = { onIntent(AnswerIntent.RowPicked(transaction.id)) },
                    style = FinoteButtonStyle.Secondary,
                    enabled = !state.isSaving,
                )
            }
        }
    }
}

// What picking the row does, when it is not a plain link.
@Composable
private fun candidateHint(
    state: AnswerSheetState,
    action: CandidateAction,
): String? =
    when (action) {
        CandidateAction.LINK -> {
            null
        }

        CandidateAction.CONVERT -> {
            val other = state.accounts[state.plan.toAccountId]
            val name = other?.let { displayName(it.name, it.nameKey) }.orEmpty()
            stringResource(R.string.recurring_answer_convert, name)
        }

        CandidateAction.NOTE -> {
            stringResource(R.string.recurring_answer_note)
        }
    }

@Composable
private fun RecordFields(
    state: AnswerSheetState,
    onIntent: (AnswerIntent) -> Unit,
    onPickDate: () -> Unit,
) {
    val spacing = FinoteTheme.spacing
    val locale = LocalConfiguration.current.locales[0]
    Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
        FinoteTextField(
            value = state.amountText,
            onValueChange = { onIntent(AnswerIntent.AmountChanged(it)) },
            label = stringResource(R.string.amount_label),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = remember(locale) { GroupedDigitsTransformation(locale) },
        )
        FinoteListRow(
            title = stringResource(R.string.cash_entry_date),
            modifier = Modifier.escapeSidePadding(spacing.lg),
            subtitle = formatMonthDay(state.date, locale),
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                    tint = FinoteTheme.scheme.onSurfaceVariant,
                )
            },
            onClick = onPickDate,
            indent = spacing.lg - spacing.md,
            endIndent = spacing.lg - spacing.md,
        )
    }
}

/** The pinned answers: the error line above "Record", which is primary, then "Skip". */
@Composable
private fun AnswerFooter(
    state: AnswerSheetState,
    onIntent: (AnswerIntent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        state.error?.let {
            Text(
                text = stringResource(it.textRes()),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = FinoteTheme.colors.expense.color,
                style = FinoteTheme.typography.caption,
            )
        }
        if (state.isRecordable) {
            FinoteButton(
                text = stringResource(state.plan.type.recordTextRes()),
                onClick = { onIntent(AnswerIntent.RecordClicked) },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.amount > 0,
                isLoading = state.isSaving,
            )
        }
        FinoteButton(
            text = stringResource(R.string.recurring_answer_skip),
            onClick = { onIntent(AnswerIntent.SkipClicked) },
            modifier = Modifier.fillMaxWidth(),
            style = FinoteButtonStyle.Ghost,
            enabled = !state.isSaving,
        )
    }
}
