package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionEdit
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.service.RefundRules
import io.github.toanhp123.finote.domain.transaction.service.TransactionRules
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

class UpdateTransactionUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
        private val tags: TagRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /**
         * Applies [edit] to a live, non-adjustment row. Read, copy, check and write share one transaction.
         * Keeps `id`, `source`, `notificationLogId`, `merchantName`, `createdAt` and `adjustmentDirection`.
         * The accounts the row leaves and the accounts it moves to must both be usable.
         * A refund keeps its link, or gets the original's category and flag when linked; a spend's category and
         * flag are copied to its linked refunds.
         */
        suspend operator fun invoke(
            id: String,
            edit: TransactionEdit,
        ): Outcome<Unit, TransactionError> =
            tx.write {
                val fieldError = TransactionRules.checkFields(edit.fields)
                val existing = if (fieldError == null) repository.getTransaction(id) else null
                when {
                    fieldError != null -> {
                        Outcome.Err(fieldError)
                    }

                    existing == null || existing.deletedAt != null || existing.type == TransactionType.ADJUSTMENT -> {
                        Outcome.Err(TransactionError.NotFound)
                    }

                    else -> {
                        refine(existing, edit)
                    }
                }
            }

        /** Refund rules around the edit: type change, spend edit, link and follow; then the usual check and write. */
        private suspend fun refine(
            existing: Transaction,
            edit: TransactionEdit,
        ): Outcome<Unit, TransactionError> {
            val fields = edit.fields
            val linked =
                if (existing.type ==
                    TransactionType.EXPENSE
                ) {
                    repository.getLinkedRefunds(existing.id)
                } else {
                    null
                }
            return try {
                val error =
                    when {
                        !isTypeChangeAllowed(existing.type, fields.type) -> TransactionError.UnsupportedType
                        linked == null -> null
                        else -> RefundRules.checkSpendEdit(fields.amount, fields.type, linked)
                    }
                if (error != null) {
                    Outcome.Err(error)
                } else {
                    when (val refund = resolveRefund(existing, edit)) {
                        is Outcome.Err -> refund
                        is Outcome.Ok -> replace(existing, withEdit(existing, edit, refund.value), edit.tagIds)
                    }
                }
            } catch (_: ArithmeticException) {
                Outcome.Err(TransactionError.AmountOverflow)
            }
        }

        /** Same type, or none of the two is a refund, or the refund trades with income. */
        private fun isTypeChangeAllowed(
            from: TransactionType,
            to: TransactionType,
        ) = from == to || TransactionType.REFUND !in setOf(from, to) || setOf(from, to) == INCOME_REFUND

        /** The category, analytics flag and refund link the row ends up with. */
        private class RefundState(
            val categoryId: String?,
            val isExcludedFromAnalytics: Boolean,
            val refundForTransactionId: String?,
        )

        private suspend fun resolveRefund(
            existing: Transaction,
            edit: TransactionEdit,
        ): Outcome<RefundState, TransactionError> {
            val fields = edit.fields
            val link = fields.refundForTransactionId
            val target = link?.let { repository.getTransaction(it) }
            val error =
                if (fields.type == TransactionType.REFUND && link != null && !isOrphanKept(existing, link, target)) {
                    RefundRules.checkLink(fields.amount, target, repository.getLinkedRefunds(link), existing.id)
                } else {
                    null
                }
            return when {
                error != null -> {
                    Outcome.Err(error)
                }

                // A refund leaves the refund world: its expense category means nothing on an income.
                existing.type == TransactionType.REFUND && fields.type == TransactionType.INCOME -> {
                    Outcome.Ok(RefundState(null, false, null))
                }

                fields.type != TransactionType.REFUND -> {
                    val isExcluded = fields.type == TransactionType.EXPENSE && edit.isExcludedFromAnalytics
                    Outcome.Ok(RefundState(fields.categoryId, isExcluded, null))
                }

                // A refund that already had no original (purged, or unlinked by refitRefunds, roadmap N-64) keeps its
                // flag; one the user unlinks now counts in reports.
                link == null -> {
                    val wasUnlinked =
                        existing.type == TransactionType.REFUND && existing.refundForTransactionId == null
                    Outcome.Ok(RefundState(fields.categoryId, wasUnlinked && existing.isExcludedFromAnalytics, null))
                }

                isOrphanKept(existing, link, target) -> {
                    Outcome.Ok(RefundState(fields.categoryId, existing.isExcludedFromAnalytics, link))
                }

                // checkLink passed, so the target is a live expense; it decides category and flag.
                else -> {
                    Outcome.Ok(RefundState(target?.categoryId, target?.isExcludedFromAnalytics == true, link))
                }
            }
        }

        /** The refund already names [link] and that original is gone: keep the link as it is, no cap, no follow. */
        private fun isOrphanKept(
            existing: Transaction,
            link: String,
            target: Transaction?,
        ) = link == existing.refundForTransactionId && RefundRules.originalOf(existing, target) == null

        private fun withEdit(
            existing: Transaction,
            edit: TransactionEdit,
            refund: RefundState,
        ): Transaction {
            val fields = edit.fields
            val old = Instant.ofEpochMilli(existing.timestamp).atZone(clock.zone)
            val isSameDate = edit.date == null || edit.date == old.toLocalDate()
            val isSameReceiver =
                isSameDate && fields.accountId == existing.accountId && fields.toAccountId == existing.toAccountId
            return existing.copy(
                amount = fields.amount,
                feeAmount = fields.feeAmount,
                type = fields.type,
                accountId = fields.accountId,
                toAccountId = fields.toAccountId,
                categoryId = refund.categoryId,
                note = edit.note.trim(),
                isExcludedFromAnalytics = refund.isExcludedFromAnalytics,
                reimbursementStatus =
                    if (fields.type == TransactionType.EXPENSE) edit.reimbursementStatus else ReimbursementStatus.NONE,
                refundForTransactionId = refund.refundForTransactionId,
                timestamp = if (isSameDate) existing.timestamp else movedTimestamp(old.toLocalTime(), edit.date),
                // The bank printed this balance for the old account and day only.
                postBalance = existing.postBalance.takeIf { isSameDate && fields.accountId == existing.accountId },
                // The receiver's figures hold for the same day and the same pair of accounts only.
                toPostBalance = existing.toPostBalance.takeIf { isSameReceiver },
                toTimestamp = existing.toTimestamp.takeIf { isSameReceiver },
                // The clock may not have moved since createdAt; an edit must still look newer.
                updatedAt = maxOf(clock.millis(), existing.createdAt + 1),
            )
        }

        /** The new date at the row's old local time; a time still ahead of now on today becomes now. */
        private fun movedTimestamp(
            oldTime: LocalTime,
            date: LocalDate,
        ): Long {
            val moved = date.atTime(oldTime).atZone(clock.zone).toInstant()
            return if (date == LocalDate.now(clock) && moved.isAfter(clock.instant())) {
                clock.millis()
            } else {
                moved.toEpochMilli()
            }
        }

        private suspend fun replace(
            existing: Transaction,
            updated: Transaction,
            tagIds: Set<String>?,
        ): Outcome<Unit, TransactionError> {
            val old = setOfNotNull(existing.accountId, existing.toAccountId)
            val usable = repository.getUsableAccountIds(old + setOfNotNull(updated.accountId, updated.toAccountId))
            val categoryType = updated.categoryId?.let { repository.getCategoryType(it) }
            val error =
                if (usable.containsAll(old)) {
                    TransactionRules.check(updated, clock.instant(), usable, categoryType)
                } else {
                    TransactionError.AccountUnusable
                }
            return if (error != null) {
                Outcome.Err(error)
            } else {
                try {
                    repository.update(updated)
                    if (isSpendFollowedByRefunds(existing, updated)) {
                        repository.syncLinkedRefunds(
                            updated.id,
                            updated.categoryId,
                            updated.isExcludedFromAnalytics,
                            updated.updatedAt,
                        )
                    }
                    tagIds?.let { tags.replaceTransactionTags(updated.id, it) }
                    Outcome.Ok(Unit)
                } catch (_: ArithmeticException) {
                    Outcome.Err(TransactionError.AmountOverflow)
                }
            }
        }

        private fun isSpendFollowedByRefunds(
            before: Transaction,
            after: Transaction,
        ) = before.type == TransactionType.EXPENSE &&
            after.type == TransactionType.EXPENSE &&
            (before.categoryId != after.categoryId || before.isExcludedFromAnalytics != after.isExcludedFromAnalytics)

        private companion object {
            val INCOME_REFUND = setOf(TransactionType.INCOME, TransactionType.REFUND)
        }
    }
