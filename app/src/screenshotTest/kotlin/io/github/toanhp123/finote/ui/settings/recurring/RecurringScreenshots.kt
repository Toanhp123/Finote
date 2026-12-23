package io.github.toanhp123.finote.ui.settings.recurring

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.recurring.error.ConfirmReason
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction
import io.github.toanhp123.finote.domain.recurring.model.PeriodCandidate
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.PlanItem
import io.github.toanhp123.finote.domain.recurring.model.PlanItemState
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringOverview
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.LightAndLarge
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerError
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState
import io.github.toanhp123.finote.ui.settings.recurring.logic.DatedCandidate
import java.time.LocalDate

private val today = LocalDate.of(2026, 12, 5)

private fun plan(
    id: String,
    name: String,
    amount: Long,
    type: TransactionType = TransactionType.EXPENSE,
    toAccountId: String? = null,
) = RecurringPlan(
    id = id,
    name = name,
    amount = amount,
    type = type,
    accountId = "wallet",
    toAccountId = toAccountId,
    categoryId = null,
    merchantName = null,
    frequency = RecurrenceFrequency.MONTHLY,
    intervalCount = 1,
    startDate = today,
    nextDueDate = today,
    shouldAutoCreate = false,
    autoWriteFrom = today,
    remindDaysBefore = 1,
    isActive = true,
    createdAt = 0L,
    updatedAt = 0L,
)

private val wallet =
    Account(
        id = "wallet",
        name = "Ví",
        type = AccountType.CASH,
        initialBalance = 0,
        currentBalance = 0,
        currency = "VND",
        icon = "payments",
        color = 0,
        sortOrder = 0,
        isExcludedFromNetWorth = false,
        isArchived = false,
        isInitialized = false,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )

private val rent = plan("rent", "Tiền nhà", 3_000_000)
private val rentPeriod =
    RecurringPeriod(
        id = "rent-period",
        planId = "rent",
        dueDate = LocalDate.of(2026, 12, 1),
        status = PeriodStatus.OPEN,
        transactionId = null,
        isWriteBlocked = false,
        rejectedTransactionIds = emptySet(),
        remindedAt = null,
        askedAt = null,
        createdAt = 0L,
        updatedAt = 0L,
    )

private fun upcoming(
    id: String,
    name: String,
    amount: Long,
    state: PlanItemState,
    type: TransactionType = TransactionType.EXPENSE,
) = PlanItem(
    plan(id, name, amount, type),
    LocalDate.of(2026, 12, 25),
    state,
    wallet.copy(name = "Techcombank").takeIf { state == PlanItemState.WAITING_FOR_BANK },
)

private val overview =
    RecurringOverview(
        questions = listOf(PeriodItem(rent, rentPeriod, daysLate = 4)),
        upcoming =
            listOf(
                upcoming("netflix", "Netflix", 260_000, PlanItemState.WAITING_FOR_BANK),
                upcoming("net", "Internet", 220_000, PlanItemState.WILL_WRITE),
                upcoming("salary", "Lương", 25_000_000, PlanItemState.WILL_ASK, TransactionType.INCOME),
                upcoming("old", "Quỹ du lịch dài ngày của cả nhà", 1_500_000, PlanItemState.ACCOUNT_UNUSABLE),
            ),
        paused = listOf(PlanItem(plan("gym", "Gym", 500_000), null, PlanItemState.PAUSED)),
    )

private fun row(
    id: String,
    note: String,
    action: CandidateAction,
) = DatedCandidate(
    PeriodCandidate(
        Transaction(
            id = id,
            type = TransactionType.EXPENSE,
            amount = 3_000_000,
            feeAmount = 0,
            adjustmentDirection = null,
            accountId = "wallet",
            toAccountId = null,
            categoryId = null,
            merchantName = null,
            note = note,
            source = TransactionSource.MANUAL,
            timestamp = 0L,
            deletedAt = null,
            createdAt = 0L,
            updatedAt = 0L,
        ),
        action,
    ),
    today,
)

private val answering =
    AnswerSheetState(
        plan = rent,
        period = rentPeriod,
        today = today,
        candidates =
            listOf(
                row("1", "Chuyển tiền nhà", CandidateAction.LINK),
                row("2", "Góp quỹ", CandidateAction.NOTE),
            ),
        accounts = mapOf(wallet.id to wallet),
        isRecordable = true,
    )

@PreviewTest
@TallScreenPreviews
@Composable
private fun RecurringListPreview() =
    Screen(RecurringState(isLoading = false, overview = overview), isBannerShown = true)

@PreviewTest
@ScreenPreviews
@Composable
private fun RecurringEmptyPreview() = Screen(RecurringState(isLoading = false))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RecurringLoadingPreview() = Screen(RecurringState())

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RecurringErrorPreview() = Screen(RecurringState(isLoading = false, hasError = true))

@PreviewTest
@TallScreenPreviews
@Composable
private fun PeriodAnswerSheetPreview() =
    Screen(RecurringState(isLoading = false, sheet = answering.copy(error = AnswerError.STILL_READING)))

@PreviewTest
@LightAndLarge
@Composable
private fun PeriodAnswerSheetShortPhonePreview() = Screen(RecurringState(isLoading = false, sheet = answering))

@PreviewTest
@LightAndLarge
@Composable
private fun ConfirmRecordDialogPreview() =
    Screen(
        RecurringState(
            isLoading = false,
            sheet = answering.copy(confirm = setOf(ConfirmReason.SameAmount("1"), ConfirmReason.AdjustedAfter)),
        ),
    )

@Composable
private fun Screen(
    state: RecurringState,
    isBannerShown: Boolean = false,
) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            RecurringScreen(
                state = state,
                onIntent = {},
                onBack = {},
                modifier = Modifier.statusBarsPadding(),
                isBannerShown = isBannerShown,
                // What `ScaffoldPadding.list` hands a pushed list screen.
                contentPadding = PaddingValues(vertical = FinoteTheme.spacing.sm),
            )
        }
    }
}
