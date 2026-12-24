package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.repository.TransferPairRepository
import io.github.toanhp123.finote.domain.transaction.service.RefundRules
import java.time.Clock
import javax.inject.Inject

class UnpairTransferUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
        private val pairs: TransferPairRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /**
         * Splits an auto-paired transfer back into its two original rows. `NotFound` when [transferId] is missing,
         * deleted, or was not made by pairing; `AccountUnusable` when an original's account cannot take rows now.
         */
        suspend operator fun invoke(transferId: String): Outcome<Unit, TransactionError> =
            tx.write {
                val live = repository.getTransaction(transferId)?.takeIf { it.deletedAt == null }
                val originals = if (live == null) emptyList() else pairs.getPairedOriginals(transferId)
                val accountIds = originals.mapTo(mutableSetOf()) { it.accountId }
                when {
                    originals.isEmpty() -> {
                        Outcome.Err(TransactionError.NotFound)
                    }

                    repository.getUsableAccountIds(accountIds) != accountIds -> {
                        Outcome.Err(TransactionError.AccountUnusable)
                    }

                    else -> {
                        try {
                            val now = clock.millis()
                            pairs.unpair(transferId, now)
                            originals
                                .filter { it.type == TransactionType.EXPENSE }
                                .forEach { repository.refitRefunds(it.id, emptySet(), now) }
                            Outcome.Ok(Unit)
                        } catch (_: ArithmeticException) {
                            Outcome.Err(TransactionError.AmountOverflow)
                        }
                    }
                }
            }
    }

/**
 * Applies `RefundRules.refundsToUnlink` to the live spend [targetId] and gives the kept refunds its category and
 * analytics flag, writing only when one differs. [comingBack] are the refunds that just became live. Returns how many
 * lost the link. Call it inside the caller's write transaction.
 */
internal suspend fun TransactionRepository.refitRefunds(
    targetId: String,
    comingBack: Set<String>,
    now: Long,
): Int {
    val target = getTransaction(targetId)?.takeIf { it.deletedAt == null } ?: return 0
    val refunds = getLinkedRefunds(targetId)
    val unlinked = RefundRules.refundsToUnlink(target, refunds, comingBack)
    unlinkRefunds(unlinked, now)
    val isStale =
        refunds.any {
            it.id !in unlinked &&
                (it.categoryId != target.categoryId || it.isExcludedFromAnalytics != target.isExcludedFromAnalytics)
        }
    if (isStale) {
        syncLinkedRefunds(targetId, target.categoryId, target.isExcludedFromAnalytics, now)
    }
    return unlinked.size
}
