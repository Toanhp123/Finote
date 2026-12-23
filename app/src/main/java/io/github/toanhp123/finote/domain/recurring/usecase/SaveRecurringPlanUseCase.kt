package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.budget.model.PromptTopic
import io.github.toanhp123.finote.domain.budget.repository.NotificationPromptRepository
import io.github.toanhp123.finote.domain.budget.service.BudgetRules
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDraft
import io.github.toanhp123.finote.domain.recurring.model.SaveRecurringResult
import io.github.toanhp123.finote.domain.recurring.port.RecurringNotifier
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.isTracked
import io.github.toanhp123.finote.domain.recurring.service.isUsable
import io.github.toanhp123.finote.domain.recurring.service.restartDate
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

private const val MAX_INTERVAL = 99
private val REMIND_DAYS = setOf(0, 1, 3, 7)

@Suppress("LongParameterList") // why: one collaborator per store it reads or writes; the checks are not worth a class
class SaveRecurringPlanUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val accounts: AccountRepository,
        private val categories: CategoryRepository,
        private val prompt: NotificationPromptRepository,
        private val notifier: RecurringNotifier,
        private val tx: TransactionRunner,
        private val clock: Clock,
        private val sync: SyncRecurringUseCase,
    ) {
        /**
         * Creates or edits a plan. An edit changes open periods and later ones, never a row already in the ledger.
         * A new schedule drops the open periods from today on and starts again. Nothing late is written because of
         * a new plan, another account or automatic writing turned on.
         */
        suspend operator fun invoke(draft: RecurringPlanDraft): Outcome<SaveRecurringResult, RecurringError> {
            valueError(draft)?.let { return Outcome.Err(it) }
            return when (val saved = tx.write { save(draft) }) {
                is Outcome.Err -> {
                    saved
                }

                is Outcome.Ok -> {
                    val (plan, isScheduleEdit) = saved.value
                    if (isScheduleEdit) notifier.cancel(plan.id)
                    sync.syncAfterCommit()
                    Outcome.Ok(SaveRecurringResult(plan.nextDueDate, askOnce()))
                }
            }
        }

        private fun valueError(draft: RecurringPlanDraft): RecurringError? =
            when {
                draft.name.isBlank() -> RecurringError.InvalidName
                draft.amount !in 1L..BudgetRules.MAX_LIMIT -> RecurringError.InvalidAmount
                draft.intervalCount !in 1..MAX_INTERVAL -> RecurringError.InvalidSchedule
                draft.remindDaysBefore !in REMIND_DAYS -> RecurringError.InvalidSchedule
                else -> shapeError(draft)
            }

        private fun shapeError(draft: RecurringPlanDraft): RecurringError? {
            val isValidTransfer =
                draft.toAccountId != null && draft.toAccountId != draft.accountId && draft.categoryId == null
            return when (draft.type) {
                TransactionType.EXPENSE, TransactionType.INCOME -> {
                    RecurringError.InvalidTransfer.takeIf { draft.toAccountId != null }
                }

                TransactionType.TRANSFER -> {
                    RecurringError.InvalidTransfer.takeUnless { isValidTransfer }
                }

                TransactionType.ADJUSTMENT, TransactionType.REFUND -> {
                    RecurringError.Ledger(TransactionError.UnsupportedType)
                }
            }
        }

        /** The saved plan, and whether the schedule of a stored one changed. Every check reads what is stored now. */
        private suspend fun save(draft: RecurringPlanDraft): Outcome<Pair<RecurringPlan, Boolean>, RecurringError> {
            val existing = draft.id?.let { repository.getPlan(it) }
            val today = LocalDate.now(clock)
            val isScheduleEdit = existing != null && !draft.hasScheduleOf(existing)
            val plan = draft.toPlan(existing, today)
            val refusal =
                when {
                    draft.id != null && existing == null -> RecurringError.NotFound
                    (existing == null || isScheduleEdit) && draft.startDate < today -> RecurringError.InvalidSchedule
                    else -> storedError(plan)
                }
            return if (refusal != null) {
                Outcome.Err(refusal)
            } else {
                val saved = if (isScheduleEdit) restart(plan, today) else plan
                if (existing == null) repository.insertPlan(saved) else repository.updatePlan(saved)
                Outcome.Ok(saved to isScheduleEdit)
            }
        }

        private suspend fun storedError(plan: RecurringPlan): RecurringError? {
            val accountById = accounts.byId(listOf(plan))
            return when {
                !plan.isUsable(accountById) -> {
                    RecurringError.AccountUnusable
                }

                // The app writes on the day itself, so a reminder that day would say nothing new.
                plan.shouldAutoCreate && plan.remindDaysBefore == 0 && !plan.isTracked(accountById) -> {
                    RecurringError.InvalidSchedule
                }

                !hasValidCategory(plan) -> {
                    RecurringError.InvalidCategory
                }

                else -> {
                    null
                }
            }
        }

        private suspend fun hasValidCategory(plan: RecurringPlan): Boolean {
            val id = plan.categoryId ?: return true
            val wanted = if (plan.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
            return categories.getCategory(id)?.let { it.deletedAt == null && it.type == wanted } == true
        }

        // Open periods from today on belong to the old schedule. Late and write-blocked ones stay.
        private suspend fun restart(
            plan: RecurringPlan,
            today: LocalDate,
        ): RecurringPlan {
            val (old, kept) =
                repository.getPeriods(plan.id).partition {
                    it.status == PeriodStatus.OPEN && !it.isWriteBlocked && it.dueDate >= today
                }
            repository.deletePeriods(old.mapTo(HashSet()) { it.id })
            return plan.copy(nextDueDate = plan.restartDate(today, kept))
        }

        private fun RecurringPlanDraft.hasScheduleOf(plan: RecurringPlan) =
            frequency == plan.frequency && intervalCount == plan.intervalCount && startDate == plan.startDate

        private fun RecurringPlanDraft.toPlan(
            existing: RecurringPlan?,
            today: LocalDate,
        ): RecurringPlan {
            val now = clock.millis()
            // Such a change must not write a pile of old periods; they stay as questions.
            val restartsWriting =
                existing == null ||
                    existing.accountId != accountId ||
                    existing.toAccountId != toAccountId ||
                    (shouldAutoCreate && !existing.shouldAutoCreate)
            return RecurringPlan(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                amount = amount,
                type = type,
                accountId = accountId,
                toAccountId = toAccountId,
                categoryId = categoryId,
                merchantName = merchantName?.trim()?.ifEmpty { null },
                frequency = frequency,
                intervalCount = intervalCount,
                startDate = startDate,
                nextDueDate = existing?.nextDueDate ?: startDate,
                shouldAutoCreate = shouldAutoCreate,
                autoWriteFrom = if (restartsWriting) today else existing.autoWriteFrom,
                remindDaysBefore = remindDaysBefore,
                isActive = existing?.isActive ?: true,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
        }

        private fun askOnce(): Boolean {
            val isFirst = !prompt.wasAsked(PromptTopic.RECURRING)
            if (isFirst) prompt.markAsked(PromptTopic.RECURRING)
            return isFirst
        }
    }
