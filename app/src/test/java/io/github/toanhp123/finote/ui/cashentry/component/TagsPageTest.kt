package io.github.toanhp123.finote.ui.cashentry.component

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TagsPageTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `an archived tag shows its mark as a subtitle, not in the title`() {
        rule.setContent {
            FinoteTheme {
                TagsPage(
                    tags = listOf(testTag(id = "a", name = "Old", isArchived = true), testTag(id = "b", name = "New")),
                    selectedIds = setOf("a"),
                    onToggle = {},
                    onAdd = {},
                )
            }
        }

        // The title is the bare name, and the mark is its own line under it.
        rule.onNodeWithText("Old").assertIsDisplayed().assertIsSelected()
        rule.onNodeWithText(context.getString(R.string.tag_archived_section)).assertIsDisplayed()
        rule.onNodeWithText("New").assertIsDisplayed()
    }
}
