package io.github.toanhp123.finote.ui.settings.inbox.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.notification.service.FAIL_NO_RULE_MATCHED
import io.github.toanhp123.finote.ui.common.theme.FinoteSizes
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class InboxItemRowTest {
    @get:Rule
    val rule = createComposeRule()

    private val spacing = FinoteSpacing()
    private val touchTarget = FinoteSizes().touchTarget

    private fun inboxItem(isKeywordHidden: Boolean = false) =
        FailedInboxItem(
            id = "1",
            logIds = listOf("1"),
            packageName = "bank",
            title = "Title",
            content = "Content",
            postTime = 0L,
            receivedAt = 0L,
            reason = FAIL_NO_RULE_MATCHED,
            parsed = null,
            isHidden = isKeywordHidden,
            isKeywordHidden = isKeywordHidden,
        )

    private fun show(item: FailedInboxItem) {
        rule.setContent {
            FinoteTheme {
                InboxItemRow(
                    item = item,
                    bankName = "Bank",
                    onBook = {},
                    onDismiss = {},
                    onAd = {},
                    onRestore = {},
                    modifier = Modifier.testTag("card"),
                )
            }
        }
    }

    private fun string(id: Int) = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    @Test
    fun `the dismiss button stays inside the card so its ripple is not clipped`() {
        show(inboxItem())

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot()
        val dismiss = rule.onNode(hasText("Dismiss") and hasClickAction()).getUnclippedBoundsInRoot()
        assertTrue("dismiss left ${dismiss.left} must not pass card left ${card.left}", dismiss.left >= card.left)
    }

    // A Ghost button has no edge of its own: its 48dp target holds the label with room to spare. The card pads nothing
    // under it, so the visible space under the label is that room, as near the card padding `md` as 48dp allows.
    @Test
    fun `the space under a ghost button label is the room its touch target leaves, not more`() {
        show(inboxItem())

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot()
        val text = rule.onNodeWithText(string(R.string.inbox_action_dismiss), useUnmergedTree = true)
        val labelBounds = text.getUnclippedBoundsInRoot()
        val room = (touchTarget - labelBounds.height) / 2
        assertEquals("space under the label", room.value, (card.bottom - labelBounds.bottom).value, 0.5f)
        val button = rule.onNode(hasText(string(R.string.inbox_action_dismiss)) and hasClickAction())
        assertEquals("touch target", touchTarget.value, button.getUnclippedBoundsInRoot().height.value, 0.5f)
    }

    // A filled button shows its edge, so the card padding is what the user sees under it.
    @Test
    fun `the space under a restore button is the card padding`() {
        show(inboxItem(isKeywordHidden = true))

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot()
        val restore = rule.onNode(hasText(string(R.string.inbox_action_restore)) and hasClickAction())
        assertEquals(spacing.md.value, (card.bottom - restore.getUnclippedBoundsInRoot().bottom).value, 0.5f)
    }
}
