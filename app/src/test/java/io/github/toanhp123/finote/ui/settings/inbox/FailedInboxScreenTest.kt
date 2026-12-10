package io.github.toanhp123.finote.ui.settings.inbox

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.notification.service.FAIL_NO_RULE_MATCHED
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FailedInboxScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(id: Int) = context.getString(id)

    private fun show(state: FailedInboxState) {
        rule.setContent { FinoteTheme { FailedInboxScreen(state = state, onIntent = {}) } }
    }

    @Test
    fun `loading does not say the inbox is empty`() {
        show(FailedInboxState(isLoading = true))

        rule.onNodeWithText(text(R.string.inbox_empty_title)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
    }

    @Test
    fun `a load error shows the error state and not the empty one`() {
        show(FailedInboxState(isLoading = false, hasError = true))

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.inbox_empty_title)).assertDoesNotExist()
    }

    private fun item(
        id: String,
        title: String,
        isHidden: Boolean,
    ) = FailedInboxItem(
        id = id,
        logIds = listOf(id),
        packageName = "bank",
        title = title,
        content = "synthetic content",
        postTime = 0L,
        receivedAt = 0L,
        reason = FAIL_NO_RULE_MATCHED,
        parsed = null,
        isHidden = isHidden,
        isKeywordHidden = false,
    )

    // D3: a section heading and its card are `sm` apart; the hidden header is the heading of the hidden cards.
    @Test
    fun `the hidden header sits sm above its first card`() {
        show(
            FailedInboxState(
                items = listOf(item("a", "Shown one", isHidden = false), item("b", "Hidden one", isHidden = true)),
                isLoading = false,
                isHiddenExpanded = true,
            ),
        )

        val header = rule.onNodeWithText(context.getString(R.string.inbox_hidden_header, 1)).getUnclippedBoundsInRoot()
        val firstCard = rule.onNodeWithText("Hidden one").getUnclippedBoundsInRoot()
        assertEquals(
            "header to first hidden card",
            FinoteSpacing().sm.value,
            (firstCard.top - header.bottom).value,
            0.5f,
        )
    }

    // D3: separate cards of the list are `md` apart.
    @Test
    fun `two shown cards stay md apart`() {
        show(
            FailedInboxState(
                items = listOf(item("a", "Shown one", isHidden = false), item("b", "Shown two", isHidden = false)),
                isLoading = false,
            ),
        )

        val first = rule.onNodeWithText("Shown one").getUnclippedBoundsInRoot()
        val second = rule.onNodeWithText("Shown two").getUnclippedBoundsInRoot()
        assertEquals("card to card", FinoteSpacing().md.value, (second.top - first.bottom).value, 0.5f)
    }

    @Test
    fun `the hidden header sits md under the last shown card`() {
        show(
            FailedInboxState(
                items = listOf(item("a", "Shown one", isHidden = false), item("b", "Hidden one", isHidden = true)),
                isLoading = false,
            ),
        )

        val card = rule.onNodeWithText("Shown one").getUnclippedBoundsInRoot()
        val header = rule.onNodeWithText(context.getString(R.string.inbox_hidden_header, 1)).getUnclippedBoundsInRoot()
        assertEquals("last card to header", FinoteSpacing().md.value, (header.top - card.bottom).value, 0.5f)
    }
}
