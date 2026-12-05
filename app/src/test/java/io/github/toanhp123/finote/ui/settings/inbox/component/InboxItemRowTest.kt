package io.github.toanhp123.finote.ui.settings.inbox.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.notification.service.FAIL_NO_RULE_MATCHED
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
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

    @Test
    fun `the dismiss button stays inside the card so its ripple is not clipped`() {
        val item =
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
                isHidden = false,
                isKeywordHidden = false,
            )
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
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

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot()
        val dismiss = rule.onNode(hasText("Dismiss") and hasClickAction()).getUnclippedBoundsInRoot()
        assertTrue("dismiss left ${dismiss.left} must not pass card left ${card.left}", dismiss.left >= card.left)
    }
}
