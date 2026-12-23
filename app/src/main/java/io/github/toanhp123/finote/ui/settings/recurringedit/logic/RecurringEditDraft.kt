package io.github.toanhp123.finote.ui.settings.recurringedit.logic

import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDraft
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.time.LocalDate

private val REMINDER_DAYS = listOf(0, 1, 3, 7)

/** The form as typed. [amountText] and [intervalText] hold digits only. [merchantName] is carried, not edited. */
data class RecurringEditDraft(
    val startDate: LocalDate,
    val type: TransactionType = TransactionType.EXPENSE,
    val name: String = "",
    val amountText: String = "",
    val accountId: String? = null,
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val merchantName: String? = null,
    val frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
    val intervalText: String = "1",
    val remindDaysBefore: Int = 1,
    val shouldAutoCreate: Boolean = false,
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0
    val interval: Int get() = intervalText.toIntOrNull() ?: 0
    val accountIds: List<String> get() = listOfNotNull(accountId, toAccountId)

    val isSaveable: Boolean
        get() =
            name.isNotBlank() &&
                amount > 0 &&
                accountId != null &&
                (type != TransactionType.TRANSFER || toAccountId != null)

    // Names, amounts and merchants must never reach a log or crash report.
    override fun toString() = "RecurringEditDraft(type=$type, frequency=$frequency)"
}

/** A category and a destination belong to the type they were picked for. */
fun RecurringEditDraft.withType(type: TransactionType): RecurringEditDraft =
    if (type == this.type) this else copy(type = type, categoryId = null, toAccountId = null)

/** A transfer never goes from an account to itself. */
fun RecurringEditDraft.withAccount(id: String): RecurringEditDraft =
    copy(accountId = id, toAccountId = toAccountId.takeIf { it != id })

/** The app writes on the day itself, so an automatic plan cannot also remind that day. */
fun RecurringEditDraft.normalized(isTracked: Boolean): RecurringEditDraft =
    if (shouldAutoCreate && !isTracked && remindDaysBefore == 0) copy(remindDaysBefore = 1) else this

/** The reminder choices, in days before the due date. */
fun reminderChoices(isAutomatic: Boolean): List<Int> = if (isAutomatic) REMINDER_DAYS - 0 else REMINDER_DAYS

/** A new plan, or one whose repeat or first date differs from [stored]. */
fun RecurringEditDraft.isNewSchedule(stored: RecurringPlan?): Boolean =
    stored == null ||
        frequency != stored.frequency ||
        interval != stored.intervalCount ||
        startDate != stored.startDate

fun RecurringEditDraft.toPlanDraft(id: String?) =
    RecurringPlanDraft(
        id = id,
        name = name,
        amount = amount,
        type = type,
        accountId = accountId.orEmpty(),
        toAccountId = toAccountId,
        categoryId = categoryId,
        merchantName = merchantName,
        frequency = frequency,
        intervalCount = interval,
        startDate = startDate,
        remindDaysBefore = remindDaysBefore,
        shouldAutoCreate = shouldAutoCreate,
    )

fun RecurringPlan.toEditDraft() =
    RecurringEditDraft(
        startDate = startDate,
        type = type,
        name = name,
        amountText = amount.toString(),
        accountId = accountId,
        toAccountId = toAccountId,
        categoryId = categoryId,
        merchantName = merchantName,
        frequency = frequency,
        intervalText = intervalCount.toString(),
        remindDaysBefore = remindDaysBefore,
        shouldAutoCreate = shouldAutoCreate,
    )
