package io.github.toanhp123.finote.ui.settings.logs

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
import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.model.NotificationStatus
import io.github.toanhp123.finote.domain.notification.model.ParsedFields
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LogsLoadingPreview() = Screen(NotificationLogsState())

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LogsErrorPreview() = Screen(NotificationLogsState(isLoading = false, hasError = true))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LogsLoadedPreview() =
    Screen(
        NotificationLogsState(
            isLoading = false,
            logs =
                listOf(
                    // One long content line: the row cuts it with an ellipsis.
                    sampleLog(
                        id = "1",
                        status = NotificationStatus.CONFIRMED,
                        content =
                            "Sample Bank: account ending 0000 changed by -50,000 VND at Sample Store. " +
                                "This is made-up text that is long enough to run past the end of the row.",
                        parsed = ParsedFields(50_000, TransactionType.EXPENSE, null, null, null, null),
                    ),
                    sampleLog(id = "2", status = NotificationStatus.FAILED, content = "Short sample text.").copy(
                        failureReason = "No rule matched",
                    ),
                    sampleLog(id = "3", status = NotificationStatus.IGNORED_SPAM, content = ""),
                ),
            bankNames = mapOf(SAMPLE_PACKAGE to "Sample Bank"),
        ),
    )

// The detail sheet of a parsed log: every field, the Copy action and its note.
@PreviewTest
@TallScreenPreviews
@Composable
private fun LogsDetailSheetPreview() {
    val log =
        sampleLog(
            id = "1",
            status = NotificationStatus.CONFIRMED,
            content = "Sample Bank: account ending 0000 changed by -50,000 VND at Sample Store.",
            parsed = ParsedFields(50_000, TransactionType.EXPENSE, "0000", 1_200_000, "Sample Store", "Sample note"),
        )
    Screen(NotificationLogsState(isLoading = false, logs = listOf(log), selected = log))
}

private const val SAMPLE_PACKAGE = "com.example.samplebank"

private fun sampleLog(
    id: String,
    status: NotificationStatus,
    content: String,
    parsed: ParsedFields? = null,
) = NotificationLog(
    id = id,
    packageName = SAMPLE_PACKAGE,
    channelId = null,
    title = "Sample",
    content = content,
    contentHash = "hash-$id",
    postTime = 1_700_000_000_000,
    receivedAt = 1_700_000_000_000 - id.toLong() * 3_600_000,
    status = status,
    failureReason = null,
    parsed = parsed,
)

@Composable
private fun Screen(state: NotificationLogsState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            NotificationLogsScreen(
                state = state,
                onIntent = {},
                modifier = Modifier.statusBarsPadding(),
                // What `ScaffoldPadding.list` hands a pushed list screen.
                contentPadding = PaddingValues(vertical = FinoteTheme.spacing.sm),
            )
        }
    }
}
