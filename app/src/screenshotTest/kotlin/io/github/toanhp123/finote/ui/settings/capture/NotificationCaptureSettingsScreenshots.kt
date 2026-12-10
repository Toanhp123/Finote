package io.github.toanhp123.finote.ui.settings.capture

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
import io.github.toanhp123.finote.domain.notification.model.RuleUpdateCheck
import io.github.toanhp123.finote.domain.notification.model.RuleUpdateResult
import io.github.toanhp123.finote.domain.notification.model.UserIgnoreKeyword
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.logic.BankSummary
import java.time.ZoneOffset

// 2026-11-10 08:30 UTC. Every preview passes ZoneOffset.UTC, so the text does not depend on the recording machine.
private const val CHECKED_AT = 1_794_299_400_000L

private val banks =
    listOf(
        BankSummary("a", "Vietcombank", activeRuleCount = 3, highestVersion = 2, hasUserEdits = false),
        BankSummary("b", "MB Bank", activeRuleCount = 2, highestVersion = 1, hasUserEdits = false),
        BankSummary("c", "MoMo", activeRuleCount = 5, highestVersion = 1, hasUserEdits = true),
    )

private fun adKeyword(
    id: String,
    packageName: String,
    text: String,
) = UserIgnoreKeyword(id, packageName, text, text.lowercase(), createdAt = 1L)

@PreviewTest
@ScreenPreviews
@Composable
private fun CaptureAdKeywordsPreview() =
    Frame(
        NotificationCaptureSettingsState(
            isStatusLoaded = true,
            isLoading = false,
            // No banks, so the page is short enough to show the list; the groups fall back to the package name.
            adKeywords =
                mapOf(
                    "com.test.bank" to
                        listOf(
                            adKeyword("1", "com.test.bank", "Mời bạn ly cà phê"),
                            adKeyword("2", "com.test.bank", "Ưu đãi cuối tuần"),
                        ),
                    "com.test.wallet" to listOf(adKeyword("3", "com.test.wallet", "Khuyến mãi")),
                ),
        ),
        isAccessEnabled = true,
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun CaptureOffNeverCheckedPreview() =
    Frame(
        NotificationCaptureSettingsState(isStatusLoaded = true, isLoading = false, banks = banks),
        isAccessEnabled = false,
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun CaptureOnCheckingPreview() =
    Frame(
        NotificationCaptureSettingsState(
            isStatusLoaded = true,
            isLoading = false,
            isAutoUpdateEnabled = true,
            isChecking = true,
            banks = banks,
        ),
        isAccessEnabled = true,
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun CaptureOnUpdatedPreview() =
    Frame(
        NotificationCaptureSettingsState(
            isStatusLoaded = true,
            isLoading = false,
            isAutoUpdateEnabled = true,
            lastCheck = RuleUpdateCheck(CHECKED_AT, RuleUpdateResult.Updated(2)),
            banks = banks,
        ),
        isAccessEnabled = true,
    )

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CaptureLoadingPreview() = Frame(NotificationCaptureSettingsState(), isAccessEnabled = true)

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CaptureErrorPreview() =
    Frame(
        NotificationCaptureSettingsState(isStatusLoaded = true, isLoading = false, hasError = true),
        isAccessEnabled = true,
    )

@Composable
private fun Frame(
    state: NotificationCaptureSettingsState,
    isAccessEnabled: Boolean,
) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background).statusBarsPadding()) {
            NotificationCaptureSettingsScreen(
                state = state,
                isAccessEnabled = isAccessEnabled,
                onIntent = {},
                zone = ZoneOffset.UTC,
                // What `ScaffoldPadding.list` hands a pushed list screen.
                contentPadding = PaddingValues(vertical = FinoteTheme.spacing.sm),
            )
        }
    }
}
