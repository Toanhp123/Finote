package io.github.toanhp123.finote.ui.settings.tags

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
import io.github.toanhp123.finote.domain.tag.error.TagError
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.tags.component.TagActionsSheet

private fun tag(
    id: String,
    name: String,
    color: Int,
    isArchived: Boolean = false,
) = Tag(id, name, color, isArchived, createdAt = 0L, updatedAt = 0L, deletedAt = null)

private val listed =
    TagsSettingsState(
        isLoading = false,
        tags =
            listOf(
                tag("1", "Du lịch", 0xFF1E88E5.toInt()),
                tag("2", "Tết", 0xFFE53935.toInt()),
                tag("3", "Một nhãn có cái tên rất dài để xem hàng có xuống dòng không", 0xFF43A047.toInt()),
                tag("4", "Đám cưới 2023", 0xFF8E24AA.toInt(), isArchived = true),
                tag("5", "Sinh nhật", 0xFFFB8C00.toInt(), isArchived = true),
            ),
    )

@PreviewTest
@TallScreenPreviews
@Composable
private fun TagsSettingsListPreview() = Screen(listed)

@PreviewTest
@ScreenPreviews
@Composable
private fun TagsSettingsEmptyPreview() = Screen(TagsSettingsState(isLoading = false))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TagsSettingsLoadingPreview() = Screen(TagsSettingsState())

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TagsSettingsErrorPreview() = Screen(TagsSettingsState(isLoading = false, hasError = true))

@PreviewTest
@ScreenPreviews
@Composable
private fun TagsSettingsNameTakenPreview() =
    Screen(
        listed.copy(
            dialog =
                TagsDialog.Edit(
                    id = "2",
                    draft = TagEditDraft(name = "Du lịch", color = 0xFFE53935.toInt(), error = TagError.NameTaken),
                ),
        ),
    )

@PreviewTest
@ScreenPreviews
@Composable
private fun TagsSettingsDeletePreview() = Screen(listed.copy(dialog = TagsDialog.Delete("2")))

// The actions sheet keeps its tag in screen-local state, so it is drawn over the screen as the route would.
@PreviewTest
@ScreenPreviews
@Composable
private fun TagsSettingsActionsSheetPreview() =
    Screen(listed) { TagActionsSheet(tag = listed.tags[1], onIntent = {}, onDismiss = {}) }

@Composable
private fun Screen(
    state: TagsSettingsState,
    overlay: @Composable () -> Unit = {},
) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            TagsSettingsScreen(
                state = state,
                onIntent = {},
                onBack = {},
                modifier = Modifier.statusBarsPadding(),
                // What `ScaffoldPadding.list` hands a pushed list screen.
                contentPadding = PaddingValues(vertical = FinoteTheme.spacing.sm),
            )
            // Called last, as the screen does, so its inline scrim covers the list.
            overlay()
        }
    }
}
