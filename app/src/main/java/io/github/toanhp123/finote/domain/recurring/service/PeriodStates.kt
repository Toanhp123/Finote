package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import java.time.LocalDate

/** The account of the plan that bank notifications feed, the source before the destination. */
fun RecurringPlan.trackedAccount(accounts: Map<String, Account>): Account? = firstTracked(accountIds, accounts)

/** The first of [accountIds] that bank notifications feed; for a plan that is not saved yet. */
fun firstTracked(
    accountIds: Iterable<String>,
    accounts: Map<String, Account>,
): Account? = accountIds.firstNotNullOfOrNull { id -> accounts[id]?.takeIf { it.bankPackageName != null } }

/** Bank notifications feed one of the plan's accounts, so the app waits for them and never writes by itself. */
fun RecurringPlan.isTracked(accounts: Map<String, Account>): Boolean = trackedAccount(accounts) != null

fun RecurringPlan.isUsable(accounts: Map<String, Account>): Boolean = accountIds.all { accounts[it]?.isUsable == true }

/** Whether the app writes a row due on [dueDate] by itself, when no period says otherwise. */
fun RecurringPlan.writesOn(
    dueDate: LocalDate,
    accounts: Map<String, Account>,
): Boolean = isActive && isUsable(accounts) && !isTracked(accounts) && shouldAutoCreate && dueDate >= autoWriteFrom

/** Whether the app writes the row of this open period itself, once its due date has come. */
fun willWrite(
    plan: RecurringPlan,
    period: RecurringPeriod,
    accounts: Map<String, Account>,
): Boolean = !period.isWriteBlocked && plan.writesOn(period.dueDate, accounts)

/**
 * The day this open period starts to need an answer; null when the app writes it itself, and while an account of the
 * plan cannot be used, because "Record" is refused then.
 */
fun questionDate(
    plan: RecurringPlan,
    period: RecurringPeriod,
    accounts: Map<String, Account>,
): LocalDate? =
    when {
        !plan.isUsable(accounts) || willWrite(plan, period, accounts) -> null
        plan.isTracked(accounts) -> plan.dayAfterWindow(period)
        else -> period.dueDate
    }

/** "Record payment" waits on a tracked account while the notification may still come. */
fun canRecord(
    plan: RecurringPlan,
    period: RecurringPeriod,
    accounts: Map<String, Account>,
    today: LocalDate,
): Boolean = !plan.isTracked(accounts) || today >= plan.dayAfterWindow(period)

/**
 * Open again because the user took its row away or reopened it: not written, and announced no more. A mark that was
 * empty becomes 0, which counts as marked but never as the latest announcement.
 */
fun RecurringPeriod.reopenedByUser(now: Long): RecurringPeriod =
    copy(
        status = PeriodStatus.OPEN,
        transactionId = null,
        isWriteBlocked = true,
        remindedAt = remindedAt ?: 0,
        askedAt = askedAt ?: 0,
        updatedAt = now,
    )

private fun RecurringPlan.dayAfterWindow(period: RecurringPeriod): LocalDate = period.dueDate.plusDays(matchWindow + 1L)
