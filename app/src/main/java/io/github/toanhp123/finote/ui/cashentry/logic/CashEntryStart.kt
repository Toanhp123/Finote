package io.github.toanhp123.finote.ui.cashentry.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.notification.usecase.GetInboxItemUseCase
import io.github.toanhp123.finote.domain.notification.usecase.GetInboxPrefillUseCase
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.usecase.GetTransactionTagIdsUseCase
import io.github.toanhp123.finote.domain.transaction.model.ManualChoices
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.GetLastManualChoicesUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.GetLinkedRefundsUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.GetTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.IsAutoPairedUseCase
import javax.inject.Inject

/**
 * What the first read gives: the last choices in create mode, the stored row (null if gone) and whether
 * auto-pairing made it and the ids of its live tags in edit mode, the inbox item and its prefill (null if gone) in
 * from-log mode. Refund mode reads the spend to refund ([refundOriginal], null if gone). [linkedRefunds] are the live
 * refunds of that spend, or of the edited spend. [refundTarget] is the live row an edited refund names, if any.
 */
@Suppress("LongParameterList") // why: one field per mode's first read; grouping them would hide which mode reads what
internal class CashEntryStart(
    val choices: ManualChoices,
    val row: Transaction?,
    val isAutoPaired: Boolean = false,
    val inbox: InboxSource? = null,
    val tagIds: Set<String> = emptySet(),
    val refundOriginal: Transaction? = null,
    val linkedRefunds: List<Transaction> = emptyList(),
    val refundTarget: Transaction? = null,
) {
    // The row and the inbox item hold notes and amounts; they stay out of logs.
    override fun toString() = "CashEntryStart"
}

/** The first read with the lists the sheet keeps live, so the first fill sees them all. */
internal class CashEntryLists(
    val start: CashEntryStart,
    val accounts: List<Account>,
    val categories: List<Category>,
    val tags: List<Tag>,
) {
    // The lists hold names and balances; they stay out of logs.
    override fun toString() = "CashEntryLists"
}

/** Reads what the cash entry sheet starts with, once per sheet. */
@Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
class CashEntryStartReader
    @Inject
    constructor(
        private val getLastManualChoices: GetLastManualChoicesUseCase,
        private val getTransaction: GetTransactionUseCase,
        private val isAutoPaired: IsAutoPairedUseCase,
        private val getInboxItem: GetInboxItemUseCase,
        private val getInboxPrefill: GetInboxPrefillUseCase,
        private val getTransactionTagIds: GetTransactionTagIdsUseCase,
        private val getLinkedRefunds: GetLinkedRefundsUseCase,
    ) {
        /**
         * Create mode reads the last choices, edit mode the stored row, from-log mode the inbox item, refund mode the
         * spend to refund.
         */
        internal suspend fun read(
            transactionId: String?,
            inboxItemId: String?,
            refundOriginalId: String?,
        ): CashEntryStart =
            when {
                inboxItemId != null -> {
                    CashEntryStart(NO_CHOICES, null, inbox = readInbox(inboxItemId))
                }

                refundOriginalId != null -> {
                    CashEntryStart(
                        NO_CHOICES,
                        null,
                        refundOriginal = getTransaction(refundOriginalId),
                        linkedRefunds = getLinkedRefunds(refundOriginalId),
                    )
                }

                transactionId == null -> {
                    CashEntryStart(getLastManualChoices(), null)
                }

                else -> {
                    readEdit(transactionId)
                }
            }

        // A spend brings its live refunds, a refund the live row it names.
        private suspend fun readEdit(id: String): CashEntryStart {
            val row = getTransaction(id)
            return CashEntryStart(
                NO_CHOICES,
                row,
                isAutoPaired(id),
                tagIds = getTransactionTagIds(id),
                linkedRefunds = if (row?.type == TransactionType.EXPENSE) getLinkedRefunds(id) else emptyList(),
                refundTarget = row?.refundForTransactionId?.let { getTransaction(it) },
            )
        }

        // Null when the item was handled since the inbox showed it.
        private suspend fun readInbox(id: String): InboxSource? {
            val item = getInboxItem(id) ?: return null
            return getInboxPrefill(id)?.let { InboxSource(item, it) }
        }

        private companion object {
            val NO_CHOICES = ManualChoices(null, emptyMap())
        }
    }
