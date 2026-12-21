package io.github.toanhp123.finote.ui.cashentry.logic

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.service.RefundRules
import io.github.toanhp123.finote.domain.transaction.service.manualTimestamp
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.CashEntryPage
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import io.github.toanhp123.finote.ui.cashentry.RefundLinkUi
import io.github.toanhp123.finote.ui.navigation.EditTransaction
import io.github.toanhp123.finote.ui.navigation.RecordRefund
import java.time.Clock
import java.time.Instant

/** The row as a picker or link row; the category is looked up in [categories] for its display name. */
internal fun Transaction.toLinkUi(categories: List<Category>): RefundLinkUi {
    val category = categories.firstOrNull { it.id == categoryId }
    return RefundLinkUi(id, amount, timestamp, merchantName, note, category?.name, category?.nameKey, accountId)
}

/**
 * Refund mode, first lists: the form of a new refund of [CashEntryStart.refundOriginal]. The amount is the room left;
 * the account is the original's when it is usable, else empty; the category and the link are the original's. Null when
 * there is nothing to refund (the spend is gone, is not an expense, or has no room left), so the sheet closes.
 */
internal fun CashEntryState.filledForRefund(
    start: CashEntryStart,
    accountList: List<Account>,
    categoryList: List<Category>,
): CashEntryState? {
    val original = start.refundOriginal?.takeIf { it.type == TransactionType.EXPENSE }
    val room = original?.let { RefundRules.roomLeft(it, start.linkedRefunds, excludingId = null) }
    if (original == null || room == null || room <= 0) return null
    val category =
        CashEntryDefaults.pickCategory(
            categoryList,
            original.categoryId,
            CategoryType.EXPENSE,
            original.categoryId,
        )
    return copy(
        accounts = accountList,
        categories = categoryList.offeredFor(TransactionType.REFUND, original.categoryId),
        isLoading = false,
        type = TransactionType.REFUND,
        expression = room.toString(),
        result = AmountResult.Ok(room),
        selectedAccountId = original.accountId.takeIf { id -> accountList.any { it.id == id } },
        selectedCategoryIds = mapOf(TransactionType.REFUND to category),
        keptCategoryId = original.categoryId,
        refundLinkId = original.id,
        refundLink = original.toLinkUi(categoryList),
    )
}

/**
 * Edit mode, first fill, after the tags: what the refund features read from the stored [row]. A refund keeps its link
 * id whether or not the original still reads as linked, so the form is clean on open. Ends by taking the loaded edit.
 */
internal fun CashEntryState.withStoredRefundData(
    row: Transaction,
    start: CashEntryStart,
    categoryList: List<Category>,
): CashEntryState {
    val live = start.linkedRefunds.filter { it.deletedAt == null }
    return copy(
        storedType = row.type,
        storedAmount = row.amount,
        linkedRefunds = live.map { it.toLinkUi(categoryList) },
        refundedTotal = live.fold(0L) { sum, refund -> Math.addExact(sum, refund.amount) },
        refundLinkId = row.refundForTransactionId,
        refundLink = RefundRules.originalOf(row, start.refundTarget)?.toLinkUi(categoryList),
    ).let { it.copy(loadedEdit = it.toFields()?.let { fields -> it.toEdit(fields) }) }
}

/**
 * The editor an intent opens in place of this sheet, or null. Every one of them is off while the form has unsaved
 * changes, so no edit is lost; the refund mode's own line never opens anything. A link on an unusable account opens
 * nothing (its editor would close at once, with no message).
 */
internal fun CashEntryState.editorFor(
    intent: CashEntryIntent.RefundStep,
    transactionId: String?,
): NavKey? =
    when {
        isDirty -> {
            null
        }

        intent == CashEntryIntent.RecordRefundClicked && shouldShowRecordRefund -> {
            transactionId?.let { RecordRefund(it) }
        }

        intent == CashEntryIntent.RefundLinkClicked && shouldShowRefundActions -> {
            refundLink?.takeIf { canOpen(it) }?.let {
                EditTransaction(it.id)
            }
        }

        intent is CashEntryIntent.LinkedRefundClicked && linkedRefunds.any { it.id == intent.id && canOpen(it) } -> {
            EditTransaction(
                intent.id,
            )
        }

        else -> {
            null
        }
    }

/**
 * Whether the intent opens the original picker: "Đây là hoàn tiền" on a stored income, "change the link" on an edited
 * refund, and the "Gắn" of an edited refund that reads as unlinked. A refund mode or a from-log sheet has none.
 */
internal fun CashEntryState.opensPicker(intent: CashEntryIntent.RefundStep): Boolean =
    when (intent) {
        CashEntryIntent.ThisIsRefundClicked -> shouldShowMarkRefund
        CashEntryIntent.ChangeRefundLinkClicked -> shouldShowRefundActions
        CashEntryIntent.RefundLinkClicked -> shouldShowRefundActions && refundLink == null
        else -> false
    }

/** The time the picker measures its 180 days from: the stored row's, or the form's date when the user moved it. */
internal fun CashEntryState.refundTimeOf(
    row: Transaction,
    clock: Clock,
): Long =
    if (date ==
        Instant.ofEpochMilli(row.timestamp).atZone(clock.zone).toLocalDate()
    ) {
        row.timestamp
    } else {
        manualTimestamp(date, clock)
    }

/** The intents that only change the form. [candidates] are the rows the picker listed. */
internal fun CashEntryState.afterRefund(
    intent: CashEntryIntent.RefundStep,
    allCategories: List<Category>,
    candidates: List<Transaction>,
): CashEntryState =
    when {
        // Only a stored row is edited here; a refund mode and a from-log refund have no stored type.
        isRefundMode || storedType == null -> {
            this
        }

        intent is CashEntryIntent.RefundOriginalPicked -> {
            afterPicked(intent.id, allCategories, candidates)
        }

        intent == CashEntryIntent.UnlinkRefundClicked && refundLink != null -> {
            copy(
                refundLinkId = null,
                refundLink = null,
            )
        }

        intent == CashEntryIntent.NotRefundClicked && shouldShowRefundActions -> {
            notRefund(allCategories)
        }

        intent == CashEntryIntent.RefundedTotalClicked && shouldShowRefundedTotal -> {
            copy(page = CashEntryPage.REFUND_LIST)
        }

        else -> {
            this
        }
    }

/**
 * The picker's choice: the form becomes a refund of the candidate [id], or an unlinked one for null. A link brings the
 * original's category; an unlinked income gets none, an unlinked refund keeps its own. An id the picker did not list
 * changes nothing.
 */
private fun CashEntryState.afterPicked(
    id: String?,
    allCategories: List<Category>,
    candidates: List<Transaction>,
): CashEntryState {
    val original = candidates.firstOrNull { it.id == id }
    if (page != CashEntryPage.REFUND_PICKER || (id != null && original == null)) return this
    val kept = if (original != null) original.categoryId else keptCategoryId
    val category =
        if (original !=
            null
        ) {
            original.categoryId
        } else {
            selectedCategoryIds[TransactionType.REFUND].takeIf {
                type ==
                    TransactionType.REFUND
            }
        }
    return copy(
        type = TransactionType.REFUND,
        refundLinkId = original?.id,
        refundLink = original?.toLinkUi(allCategories),
        selectedCategoryIds = selectedCategoryIds + (TransactionType.REFUND to category),
        keptCategoryId = kept,
        categories = allCategories.offeredFor(TransactionType.REFUND, kept),
        page = CashEntryPage.KEYPAD,
    )
}

/**
 * "Không phải hoàn tiền": back to an income with no link. A stored income gets its own category back (undoing way B);
 * a stored refund has none (spec goal 7).
 */
private fun CashEntryState.notRefund(allCategories: List<Category>): CashEntryState =
    copy(
        type = TransactionType.INCOME,
        refundLinkId = null,
        refundLink = null,
        selectedCategoryIds =
            selectedCategoryIds +
                (
                    TransactionType.INCOME to
                        loadedEdit?.fields?.categoryId.takeIf { storedType == TransactionType.INCOME }
                ),
        categories = allCategories.offeredFor(TransactionType.INCOME, keptCategoryId),
    )
