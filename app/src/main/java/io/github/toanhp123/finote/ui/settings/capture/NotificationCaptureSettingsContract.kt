package io.github.toanhp123.finote.ui.settings.capture

import io.github.toanhp123.finote.domain.notification.model.RuleUpdateCheck
import io.github.toanhp123.finote.domain.notification.model.UserIgnoreKeyword
import io.github.toanhp123.finote.ui.settings.logic.BankSummary

/**
 * [isChecking] is true while an update runs. [lastCheck] is null before the first one.
 * [banks] lists the supported banks, read only. [adKeywords] are the taught ad keywords by package name.
 * [isStatusLoaded] is false until the first value of the auto-update switch and the last check, so the switch does not
 * flicker; they come from preferences, apart from the storage chain. [isLoading] is true until the first result of the
 * banks and keywords; [hasError] is a first load of them that failed (a reload that fails with them on screen keeps
 * them).
 */
data class NotificationCaptureSettingsState(
    val isStatusLoaded: Boolean = false,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isAutoUpdateEnabled: Boolean = false,
    val isChecking: Boolean = false,
    val lastCheck: RuleUpdateCheck? = null,
    val banks: List<BankSummary> = emptyList(),
    val adKeywords: Map<String, List<UserIgnoreKeyword>> = emptyMap(),
)

sealed interface NotificationCaptureSettingsIntent {
    data object AccessClicked : NotificationCaptureSettingsIntent

    data class AutoUpdateToggled(
        val isEnabled: Boolean,
    ) : NotificationCaptureSettingsIntent

    data object CheckNowClicked : NotificationCaptureSettingsIntent

    data class AdKeywordDeleteClicked(
        val keywordId: String,
    ) : NotificationCaptureSettingsIntent

    data object BackClicked : NotificationCaptureSettingsIntent

    /** The user asked to load the settings again after a storage error. */
    data object RetryClicked : NotificationCaptureSettingsIntent

    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : NotificationCaptureSettingsIntent
}

sealed interface NotificationCaptureSettingsEffect {
    data object OpenListenerSettings : NotificationCaptureSettingsEffect

    data object Close : NotificationCaptureSettingsEffect

    /** A write failed; the route shows a snackbar. */
    data object ActionFailed : NotificationCaptureSettingsEffect

    /** A reload of the banks or keywords failed while they stayed on screen: the route offers a Retry in a snackbar. */
    data object LoadFailed : NotificationCaptureSettingsEffect
}
