package io.github.toanhp123.finote.ui.settings.tags

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.ui.common.component.layout.TopBarDividerShown
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TagsSettingsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(id: Int) = context.getString(id)

    private fun show(state: TagsSettingsState) {
        rule.setContent { FinoteTheme { TagsSettingsScreen(state = state, onIntent = {}, onBack = {}) } }
    }

    @Test
    fun `loading does not say there are no tags`() {
        show(TagsSettingsState(isLoading = true))

        rule.onNodeWithText(text(R.string.tag_empty)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
    }

    @Test
    fun `a load error shows the error state and not the empty one`() {
        show(TagsSettingsState(isLoading = false, hasError = true))

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.tag_empty)).assertDoesNotExist()
    }

    @Test
    fun `divider shows after scrolling`() {
        val tags = List(30) { Tag("$it", "Tag $it", 0xFFFF0000.toInt(), false, 0L, 0L, null) }
        show(TagsSettingsState(isLoading = false, tags = tags))
        val bar = rule.onNode(SemanticsMatcher.keyIsDefined(TopBarDividerShown))
        bar.assert(SemanticsMatcher.expectValue(TopBarDividerShown, false))

        rule
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performTouchInput { swipeUp() }

        bar.assert(SemanticsMatcher.expectValue(TopBarDividerShown, true))
    }
}
