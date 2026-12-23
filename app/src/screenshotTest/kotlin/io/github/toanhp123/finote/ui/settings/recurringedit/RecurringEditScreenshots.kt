package io.github.toanhp123.finote.ui.settings.recurringedit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDetail
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.LightAndLarge
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toEditDraft
import java.time.LocalDate

private val today = LocalDate.of(2026, 12, 5)

private fun account(
    id: String,
    name: String,
    bankPackageName: String? = null,
) = Account(
    id = id,
    name = name,
    type = AccountType.CASH,
    initialBalance = 0,
    currentBalance = 0,
    currency = "VND",
    icon = "payments",
    color = 0,
    sortOrder = 0,
    isExcludedFromNetWorth = false,
    isArchived = false,
    isIgnored = false,
    createdAt = 0L,
    updatedAt = 0L,
    deletedAt = null,
    bankPackageName = bankPackageName,
    isInitialized = true,
)

private val accounts = listOf(account("wallet", "Ví"), account("bank", "Ngân hàng Mẫu", "fake.bank"))

private val rent =
    RecurringPlan(
        id = "rent",
        name = "Tiền nhà",
        amount = 5_000_000,
        type = TransactionType.EXPENSE,
        accountId = "wallet",
        toAccountId = null,
        categoryId = null,
        merchantName = null,
        frequency = RecurrenceFrequency.MONTHLY,
        intervalCount = 1,
        startDate = today,
        nextDueDate = today,
        shouldAutoCreate = true,
        autoWriteFrom = today,
        remindDaysBefore = 1,
        isActive = true,
        createdAt = 0L,
        updatedAt = 0L,
    )

private fun period(
    month: Int,
    status: PeriodStatus,
) = RecurringPeriod(
    id = "rent-$month",
    planId = "rent",
    dueDate = LocalDate.of(2026, month, 5),
    status = status,
    transactionId = null,
    isWriteBlocked = false,
    rejectedTransactionIds = emptySet(),
    remindedAt = null,
    askedAt = null,
    createdAt = 0L,
    updatedAt = 0L,
)

private val editing =
    RecurringEditState(
        id = rent.id,
        today = today,
        draft = rent.toEditDraft(),
        accounts = accounts,
        detail =
            RecurringPlanDetail(
                rent,
                listOf(
                    period(12, PeriodStatus.OPEN),
                    period(11, PeriodStatus.PAID),
                    period(10, PeriodStatus.SKIPPED),
                ),
                unlinkable = setOf("rent-11"),
            ),
    )

@Composable
private fun Screen(state: RecurringEditState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            RecurringEditScreen(
                state = state,
                onIntent = {},
                onBack = {},
                modifier = Modifier.statusBarsPadding(),
                contentPadding = PaddingValues(FinoteTheme.spacing.lg),
            )
        }
    }
}

@PreviewTest
@ScreenPreviews
@Composable
private fun RecurringEditNewScreenshot() {
    Screen(RecurringEditState(today = today, draft = RecurringEditDraft(today), accounts = accounts))
}

@PreviewTest
@TallScreenPreviews
@Composable
private fun RecurringEditScreenshot() {
    Screen(editing)
}

@PreviewTest
@TallScreenPreviews
@Composable
private fun RecurringEditTrackedScreenshot() {
    val draft = RecurringEditDraft(today, name = "Internet", amountText = "220000", accountId = "bank")
    Screen(
        RecurringEditState(today = today, draft = draft, accounts = accounts, error = RecurringEditError.START_DATE),
    )
}

@PreviewTest
@LightAndLarge
@Composable
private fun RecurringDeleteScreenshot() {
    Screen(editing.copy(isDeleteAsked = true))
}

@PreviewTest
@LightAndLarge
@Composable
private fun RecurringAccountPickerScreenshot() {
    Screen(editing.copy(picker = RecurringPicker.ACCOUNT))
}
