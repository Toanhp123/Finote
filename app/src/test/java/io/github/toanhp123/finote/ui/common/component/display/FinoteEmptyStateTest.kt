package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.theme.FinoteSizes
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val TITLE = "Nothing here"
private const val MESSAGE = "A line of help."
private val BOX_HEIGHT = 600.dp

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h800dp")
class FinoteEmptyStateTest {
    @get:Rule
    val rule = createComposeRule()

    private val iconAndGap = FinoteSizes().emptyIcon + FinoteSpacing().sm

    @Test
    fun `empty state centers its block in the space it is given`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.size(width = 300.dp, height = BOX_HEIGHT)) {
                    FinoteEmptyState(iconRes = R.drawable.ic_receipt_long, title = TITLE, message = MESSAGE)
                }
            }
        }

        val title = rule.onNodeWithText(TITLE).getUnclippedBoundsInRoot()
        val message = rule.onNodeWithText(MESSAGE).getUnclippedBoundsInRoot()
        val above = title.top - iconAndGap
        val below = BOX_HEIGHT - message.bottom
        assertEquals("space above the block vs below it", above.value, below.value, 1f)
    }

    @Test
    fun `error state centers its block in the space it is given`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.size(width = 300.dp, height = BOX_HEIGHT)) { FinoteErrorState(onRetry = {}) }
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val title = rule.onNodeWithText(context.getString(R.string.load_error)).getUnclippedBoundsInRoot()
        val retry = rule.onNodeWithText(context.getString(R.string.action_retry)).getUnclippedBoundsInRoot()
        val above = title.top - iconAndGap
        val below = BOX_HEIGHT - retry.bottom
        assertEquals("space above the block vs below it", above.value, below.value, 1f)
    }

    // A scroll or a lazy item gives no height to fill: the state wraps its block instead of failing to measure.
    @Test
    fun `empty state inside a scrolling column wraps its block`() {
        rule.setContent {
            FinoteTheme {
                Column(Modifier.height(BOX_HEIGHT).verticalScroll(rememberScrollState()).testTag("scroll")) {
                    FinoteEmptyState(iconRes = R.drawable.ic_receipt_long, title = TITLE)
                }
            }
        }

        rule.onNodeWithText(TITLE).assertIsDisplayed()
        val title = rule.onNodeWithText(TITLE).getUnclippedBoundsInRoot()
        assertEquals("top of the block in a scroll", (FinoteSpacing().xl + iconAndGap).value, title.top.value, 1f)
    }
}
