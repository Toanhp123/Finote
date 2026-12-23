package io.github.toanhp123.finote.domain.recurring.model

import java.time.LocalDate

/**
 * [nextDueDate] is the next date a new or changed schedule gives, which can be later than the picked one. After an edit
 * that leaves the schedule alone it is the first date with no period yet, so show it only after a create or a schedule
 * edit.
 * [shouldAskNotificationPermission] is true once: for the first saved plan before the app has asked for bills.
 */
data class SaveRecurringResult(
    val nextDueDate: LocalDate,
    val shouldAskNotificationPermission: Boolean,
)
