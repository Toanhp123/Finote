package io.github.toanhp123.finote.ui.settings.recurring.logic

import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.service.canRecord
import io.github.toanhp123.finote.domain.recurring.service.willWrite
import io.github.toanhp123.finote.domain.recurring.usecase.GetPeriodCandidatesUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.LinkPeriodUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.RecordPeriodUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.ReopenPeriodUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SkipPeriodUseCase
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** [sheet] is null when it is to close. */
data class AnswerResult(
    val sheet: AnswerSheetState?,
    val message: AnswerMessage? = null,
)

/**
 * The answers to an open period, shared by the list and the plan form. Holds no state: it takes and returns
 * [AnswerSheetState].
 */
@Suppress("LongParameterList") // why: one collaborator per answer, plus what the sheet reads
class PeriodAnswerActions
    @Inject
    constructor(
        private val observeAccounts: ObserveAccountsUseCase,
        private val candidates: GetPeriodCandidatesUseCase,
        private val record: RecordPeriodUseCase,
        private val link: LinkPeriodUseCase,
        private val skip: SkipPeriodUseCase,
        private val reopenPeriod: ReopenPeriodUseCase,
        private val clock: Clock,
    ) {
        /** [sheet] with its rows, its accounts and whether "Record" is offered. */
        suspend fun load(sheet: AnswerSheetState): AnswerSheetState {
            val accounts = observeAccounts().first().associateBy { it.id }
            val rows =
                candidates(sheet.period.id).map {
                    val day = Instant.ofEpochMilli(it.transaction.timestamp).atZone(clock.zone).toLocalDate()
                    DatedCandidate(it, day)
                }
            return sheet.copy(
                candidates = rows,
                accounts = accounts,
                isRecordable = canRecord(sheet.plan, sheet.period, accounts, sheet.today),
            )
        }

        /** The sheet to save from, or null when a save already runs. */
        fun startSaving(sheet: AnswerSheetState): AnswerSheetState? =
            if (sheet.isSaving) null else sheet.copy(isSaving = true, error = null)

        suspend fun save(
            sheet: AnswerSheetState,
            intent: AnswerIntent.Save,
        ): AnswerResult =
            try {
                when (val outcome = answer(sheet, intent)) {
                    is Outcome.Ok -> AnswerResult(null, sheet.writtenNext(intent))
                    is Outcome.Err -> refused(sheet, outcome.error)
                }
            } catch (_: StorageException) {
                sheet.failed(AnswerError.FAILED)
            }

        /** Opens a skipped or paid period again; null when done. A storage failure is the caller's to handle. */
        suspend fun reopen(periodId: String): AnswerMessage? =
            when (val outcome = reopenPeriod(periodId)) {
                is Outcome.Ok -> {
                    null
                }

                is Outcome.Err -> {
                    if (outcome.error.isStale()) AnswerMessage.PERIOD_CHANGED else AnswerMessage.FAILED
                }
            }

        private suspend fun answer(
            sheet: AnswerSheetState,
            intent: AnswerIntent.Save,
        ): Outcome<Unit, RecurringError> {
            val id = sheet.period.id
            return when (intent) {
                is AnswerIntent.RowPicked -> {
                    link(id, intent.transactionId)
                }

                AnswerIntent.RecordClicked -> {
                    record(id, sheet.amount, sheet.date)
                }

                AnswerIntent.ConfirmAccepted -> {
                    // Exactly what the dialog showed: anything new asks again.
                    record(id, sheet.amount, sheet.date, sheet.confirm.orEmpty())
                }

                AnswerIntent.SkipClicked -> {
                    skip(id)
                }
            }
        }

        private suspend fun refused(
            sheet: AnswerSheetState,
            error: RecurringError,
        ): AnswerResult =
            when {
                error is RecurringError.NeedsConfirmation -> {
                    // The rows are read again: the dialog may be about one that was not there before.
                    AnswerResult(load(sheet).copy(isSaving = false, confirm = error.reasons))
                }

                error.isStale() -> {
                    AnswerResult(null, AnswerMessage.PERIOD_CHANGED)
                }

                else -> {
                    sheet.failed(
                        when (error) {
                            RecurringError.StillReading -> AnswerError.STILL_READING
                            RecurringError.TooEarly -> AnswerError.TOO_EARLY
                            RecurringError.Ledger(TransactionError.AccountUnusable) -> AnswerError.ACCOUNT_UNUSABLE
                            else -> AnswerError.FAILED
                        },
                    )
                }
            }

        private fun RecurringError.isStale() = this == RecurringError.PeriodChanged || this == RecurringError.NotFound

        private fun AnswerSheetState.failed(error: AnswerError) =
            AnswerResult(copy(isSaving = false, confirm = null, error = error))

        // A link taken from the next period reopens it, and the app may then write it again: say so before it does.
        private fun AnswerSheetState.writtenNext(intent: AnswerIntent.Save): AnswerMessage? {
            if (intent !is AnswerIntent.RowPicked) return null
            val moved =
                candidates
                    ?.find { it.candidate.transaction.id == intent.transactionId }
                    ?.candidate
                    ?.movedFrom
            return AnswerMessage.NEXT_PERIOD_WRITTEN.takeIf { moved != null && willWrite(plan, moved, accounts) }
        }
    }
