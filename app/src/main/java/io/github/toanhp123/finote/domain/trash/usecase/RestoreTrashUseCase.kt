package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.daysBetween
import io.github.toanhp123.finote.domain.recurring.service.hasSameRoute
import io.github.toanhp123.finote.domain.recurring.service.localDate
import io.github.toanhp123.finote.domain.recurring.service.matchWindow
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.byId
import io.github.toanhp123.finote.domain.recurring.usecase.syncAfterCommit
import io.github.toanhp123.finote.domain.tag.error.TagError
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import io.github.toanhp123.finote.domain.tag.service.TagRules
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.refitRefunds
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.domain.trash.error.TrashError
import io.github.toanhp123.finote.domain.trash.model.Restored
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.domain.trash.model.TrashKey
import io.github.toanhp123.finote.domain.trash.repository.TrashRepository
import io.github.toanhp123.finote.domain.trash.service.correctionWarnings
import io.github.toanhp123.finote.domain.trash.service.periodWarning
import io.github.toanhp123.finote.domain.trash.service.sameBankWarnings
import java.time.Clock
import javax.inject.Inject

class RestoreTrashUseCase
    @Suppress("LongParameterList") // why: a restore spans four tables and ends with the recurring sync
    @Inject
    constructor(
        private val trash: TrashRepository,
        private val accounts: AccountRepository,
        private val transactions: TransactionRepository,
        private val recurring: RecurringRepository,
        private val tags: TagRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
        private val sync: SyncRecurringUseCase,
    ) {
        /** The picked items that are still in the trash, and the deleted accounts their transactions bring along. */
        private class Picked(
            val rows: List<Transaction>,
            val accounts: List<Account>,
            val broughtAlong: List<Account>,
            val tags: List<Tag>,
        ) {
            val returning = accounts + broughtAlong
            val returningIds = returning.mapTo(HashSet()) { it.id }
            val rowIds = rows.mapTo(HashSet()) { it.id }
        }

        /**
         * Brings back the [keys] that are still in the trash, all or nothing. Refused with every reason to ask until
         * [confirmed] holds them all. A tag whose name a live tag has stays deleted.
         */
        suspend operator fun invoke(
            keys: Set<TrashKey>,
            confirmed: Set<RestoreWarning> = emptySet(),
        ): Outcome<Restored, TrashError> {
            val result =
                tx.write {
                    val picked = read(keys)
                    val reasons = reasonsToAsk(picked)
                    if (confirmed.containsAll(reasons)) {
                        restore(picked)
                    } else {
                        Outcome.Err(TrashError.NeedsConfirmation(reasons))
                    }
                }
            if (result is Outcome.Ok) sync.syncAfterCommit()
            return result
        }

        private suspend fun read(keys: Set<TrashKey>): Picked {
            val items = trash.getItems().filter { it.key in keys }
            val rows = items.filterIsInstance<TrashItem.DeletedTransaction>().map { it.transaction }
            val picked = items.filterIsInstance<TrashItem.DeletedAccount>().map { it.account }
            val broughtAlong =
                (rows.accountIds() - picked.mapTo(HashSet()) { it.id })
                    .mapNotNull { accounts.getAccount(it) }
                    // A merged account never comes back. The merge moved its rows, so none should name one.
                    .filter { it.deletedAt != null && it.mergedIntoId == null }
            val tags = items.filterIsInstance<TrashItem.DeletedTag>().map { it.tag }
            return Picked(rows, picked, broughtAlong, tags)
        }

        private suspend fun reasonsToAsk(picked: Picked): Set<RestoreWarning> {
            val accountIds = picked.rows.accountIds()
            val adjustments =
                trash.getLiveAdjustments(accountIds) + picked.rows.filter { it.type == TransactionType.ADJUSTMENT }
            val merged = trash.getMergedInto(accountIds)
            return buildSet {
                addAll(correctionWarnings(picked.rows, adjustments, merged, clock.zone))
                answeredPeriods(picked)?.let(::add)
                addAll(sameBankWarnings(picked.returning, trash.getLiveAccounts()))
            }
        }

        private suspend fun answeredPeriods(picked: Picked): RestoreWarning? {
            fun RecurringPlan.fits(row: Transaction) = hasSameRoute(row) && amount == row.amount
            val plans = recurring.getPlans().filter { plan -> picked.rows.any { plan.fits(it) } }
            val near =
                plans.flatMap { plan ->
                    val dates = picked.rows.filter { plan.fits(it) }.map { it.localDate(clock.zone) }
                    recurring
                        .getPeriods(plan.id)
                        .filter { period -> dates.any { daysBetween(period.dueDate, it) <= plan.matchWindow } }
                }
            // A payment linked by hand can have another date or amount.
            val periods = (near + recurring.getPeriodsPaidBy(picked.rowIds)).distinctBy { it.id }
            val livePayers =
                periods
                    .mapNotNull { it.transactionId }
                    .filter { id -> transactions.getTransaction(id)?.let { it.deletedAt == null } == true }
            val accountById =
                accounts.byId(plans).mapValues { (id, account) ->
                    if (id in picked.returningIds) account.copy(deletedAt = null) else account
                }
            return periodWarning(picked.rows, plans, periods, accountById, picked.rowIds + livePayers, clock.zone)
        }

        private suspend fun restore(picked: Picked): Outcome<Restored, TrashError> =
            try {
                val now = clock.millis()
                trash.restoreLedger(picked.returningIds, picked.rowIds, now)
                val unlinked = refitLinks(picked, now)
                val skipped = restoreTags(picked.tags, now)
                Outcome.Ok(
                    Restored(
                        count = picked.rows.size + picked.accounts.size + picked.tags.size - skipped,
                        extraAccounts = picked.broughtAlong.size,
                        unlinkedRefunds = unlinked,
                        skippedTags = skipped,
                    ),
                )
            } catch (_: ArithmeticException) {
                // An Err, so the runner rolls the writes back.
                Outcome.Err(TrashError.AmountOverflow)
            }

        /** Every spend whose live refunds this restore may have changed. Returns how many refunds lost their link. */
        private suspend fun refitLinks(
            picked: Picked,
            now: Long,
        ): Int {
            val targets = picked.rowIds + picked.rows.mapNotNull { it.refundForTransactionId }
            return targets.sumOf { transactions.refitRefunds(it, picked.rowIds, now) }
        }

        /** Newest deletion first, each against the names that are live by then. Returns how many stayed deleted. */
        private suspend fun restoreTags(
            picked: List<Tag>,
            now: Long,
        ): Int {
            var skipped = 0
            for (tag in picked) {
                if (TagRules.checkName(tag.name, tags.getLiveTags().map { it.name }) == TagError.NameTaken) {
                    skipped++
                } else {
                    tags.update(tag.copy(deletedAt = null, updatedAt = now))
                }
            }
            return skipped
        }

        private fun List<Transaction>.accountIds() =
            flatMapTo(HashSet()) { listOfNotNull(it.accountId, it.toAccountId) }
    }
