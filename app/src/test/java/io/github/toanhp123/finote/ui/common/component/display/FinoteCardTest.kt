package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FinoteCardTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `content padding none lets a child fill the card width`() {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                FinoteCard(Modifier.width(200.dp).testTag("card"), contentPadding = FinoteTheme.spacing.none) {
                    Box(Modifier.fillMaxWidth().height(10.dp).testTag("child"))
                }
            }
        }

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot().width
        val child = rule.onNodeWithTag("child").getUnclippedBoundsInRoot().width
        assertEquals(card, child)
    }

    @Test
    fun `default content padding insets the child`() {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                FinoteCard(Modifier.width(200.dp).testTag("card")) {
                    Box(Modifier.fillMaxWidth().height(10.dp).testTag("child"))
                }
            }
        }

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot().width
        val child = rule.onNodeWithTag("child").getUnclippedBoundsInRoot().width
        assertEquals(card - 24.dp, child)
    }
}
