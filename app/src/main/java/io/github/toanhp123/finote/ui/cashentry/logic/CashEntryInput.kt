package io.github.toanhp123.finote.ui.cashentry.logic

import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.recurring.service.localDate
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionEdit
import io.github.toanhp123.finote.domain.transaction.model.TransactionFields
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.CashEntryPage
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import java.time.LocalDate
import java.time.ZoneId

internal fun CashEntryState.backToKeypad() = copy(page = CashEntryPage.KEYPAD)

/** A save runs: the sheet is busy and an earlier save error is cleared. */
internal fun CashEntryState.busy() = copy(isSaving = true, saveError = null, saveErrorRoom = null)

internal fun CashEntryState.afterKey(key: CalcKey): CashEntryState {
    val next = AmountExpression.press(expression, key)
    return copy(expression = next, result = AmountExpression.evaluate(next), saveError = null, saveErrorRoom = null)
}

/** An id that is not in the live list (for example archived while the page was open) changes nothing. */
internal fun CashEntryState.withAccount(id: String): CashEntryState =
    // A destination equal to the new source is cleared, so the two never match.
    if (accounts.any { it.id == id }) {
        copy(selectedAccountId = id, destinationId = destinationId?.takeIf { it != id }).backToKeypad()
    } else {
        this
    }

/** Only a live account other than the source counts; anything else changes nothing. */
internal fun CashEntryState.withDestination(id: String): CashEntryState =
    if (destinationChoices.any { it.id == id }) copy(destinationId = id).backToKeypad() else this

internal fun CashEntryState.withCategory(id: String?): CashEntryState =
    copy(selectedCategoryIds = selectedCategoryIds + (type to id)).backToKeypad()

/** Digits only, at most MAX_DIGITS: the fee fits a Long, and the use case checks amount + fee. */
internal fun feeOf(text: String): Long =
    text
        .filter { it in '0'..'9' }
        .take(AmountExpression.MAX_DIGITS)
        .toLongOrNull() ?: 0L

/**
 * What a save of the form writes: a transfer keeps its destination and fee and has no category; a refund keeps its
 * link id. Null while the amount or the account is missing.
 */
internal fun CashEntryState.toFields(): TransactionFields? {
    val amount = (result as? AmountResult.Ok)?.amount
    val accountId = selectedAccountId
    if (amount == null || accountId == null) return null
    val isTransfer = type == TransactionType.TRANSFER
    return TransactionFields(
        amount = amount,
        feeAmount = if (isTransfer) fee else 0L,
        type = type,
        accountId = accountId,
        toAccountId = if (isTransfer) destinationId else null,
        categoryId = if (isTransfer) null else selectedCategoryIds[type],
        refundForTransactionId = if (type == TransactionType.REFUND) refundLinkId else null,
    )
}

/** What an edit saves: [fields] with the form's date, note, reimbursement and tags. The tags replace the row's. */
internal fun CashEntryState.toEdit(fields: TransactionFields): TransactionEdit =
    TransactionEdit(
        fields,
        date,
        note,
        reimbursement.isExcludedFromAnalytics,
        reimbursement.status,
        selectedTagIds,
    )

/**
 * What the category mode saves: the loaded edit with [categoryId]. The flag and status are [row]'s own, which [toEdit]
 * would round, and no tags leaves the row's tags as they are. The day is [row]'s in [zone], the one of the save: the
 * loaded day is of the zone at load time, and another day would move the row. Null when no row filled the form.
 */
internal fun CashEntryState.categoryEdit(
    row: Transaction,
    categoryId: String?,
    zone: ZoneId,
): TransactionEdit? =
    loadedEdit?.let {
        it.copy(
            fields = it.fields.copy(categoryId = categoryId),
            date = row.localDate(zone),
            isExcludedFromAnalytics = row.isExcludedFromAnalytics,
            reimbursementStatus = row.reimbursementStatus,
            tagIds = null,
        )
    }

/** The intents that only set a field or turn the page. [allCategories] is every category; [today] the clock's date. */
internal fun CashEntryState.afterForm(
    intent: CashEntryIntent.FormStep,
    allCategories: List<Category>,
    today: LocalDate,
): CashEntryState =
    when (intent) {
        is CashEntryIntent.KeyPressed -> {
            afterKey(intent.key)
        }

        is CashEntryIntent.TypeChanged -> {
            copy(type = intent.type, categories = allCategories.offeredFor(intent.type, keptCategoryId))
        }

        is CashEntryIntent.AccountPicked -> {
            withAccount(intent.id)
        }

        is CashEntryIntent.DestinationPicked -> {
            withDestination(intent.id)
        }

        is CashEntryIntent.FeeChanged -> {
            copy(fee = feeOf(intent.text), saveError = null, saveErrorRoom = null)
        }

        is CashEntryIntent.CategoryPicked -> {
            withCategory(intent.id)
        }

        is CashEntryIntent.DatePicked -> {
            copy(date = intent.date, isToday = intent.date == today, isDatePicked = true, isDateMissing = false)
                .backToKeypad()
        }

        is CashEntryIntent.PageOpened -> {
            // The date page preselects the day of now, which may have changed since the sheet opened.
            (if (intent.page == CashEntryPage.DATE) datedOn(today) else this).copy(page = intent.page)
        }

        CashEntryIntent.PageClosed -> {
            backToKeypad()
        }

        is CashEntryIntent.ReimbursementPicked -> {
            copy(reimbursement = intent.choice).backToKeypad()
        }
    }
