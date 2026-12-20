package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteSectionTest {
    @get:Rule
    val rule = createComposeRule()

    private fun showSection() {
        rule.setContent {
            FinoteTheme {
                FinoteSection(title = "Accounts") { Text("Body") }
            }
        }
    }

    @Test
    fun `the title is a heading`() {
        showSection()

        rule.onNodeWithText("Accounts").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun `the content is displayed`() {
        showSection()

        rule.onNodeWithText("Body").assertIsDisplayed()
    }

    @Test
    fun `section card has no content padding`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.width(300.dp).testTag("box")) {
                    FinoteSection(title = "Accounts") { Box(Modifier.fillMaxWidth().testTag("child")) }
                }
            }
        }

        val box = rule.onNodeWithTag("box").getUnclippedBoundsInRoot()
        val child = rule.onNodeWithTag("child").getUnclippedBoundsInRoot()
        assertEquals(box.left, child.left)
        assertEquals(box.width, child.width)
    }

    @Test
    fun `no action keeps the heading only`() {
        showSection()

        rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).assertCountEquals(0)
    }

    @Test
    fun `action shows the label and clicks`() {
        var clicks = 0
        rule.setContent {
            FinoteTheme {
                FinoteSection(title = "Accounts", action = SectionAction("Ngân sách") { clicks++ }) { Text("Body") }
            }
        }

        rule
            .onNodeWithText("Ngân sách")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `the title row height is unchanged by the action`() {
        rule.setContent {
            FinoteTheme {
                Column {
                    FinoteSection(title = "Plain", modifier = Modifier.testTag("plain")) { Text("Body") }
                    FinoteSection(
                        title = "Acted",
                        modifier = Modifier.testTag("acted"),
                        action = SectionAction("Ngân sách") {},
                    ) { Text("Body") }
                }
            }
        }

        val plain = rule.onNodeWithTag("plain").getUnclippedBoundsInRoot().height
        val acted = rule.onNodeWithTag("acted").getUnclippedBoundsInRoot().height
        assertEquals(plain, acted)
    }
}
