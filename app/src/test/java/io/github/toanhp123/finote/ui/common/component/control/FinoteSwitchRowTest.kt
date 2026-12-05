package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteSwitchRowTest {
    @get:Rule
    val rule = createComposeRule()

    private var reported: Boolean? = null

    private fun showRow(checked: Boolean) {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                FinoteSwitchRow(title = "Trash", checked = checked, onCheckedChange = { reported = it })
            }
        }
    }

    @Test
    fun `tapping the row reports the opposite state`() {
        showRow(checked = false)

        rule.onNodeWithText("Trash").performClick()

        assertEquals(true, reported)
    }

    @Test
    fun `the row is one switch node`() {
        showRow(checked = false)

        rule.onAllNodes(hasText("Trash")).assertCountEquals(1)
        rule
            .onNodeWithText("Trash")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertIsOff()
    }

    @Test
    fun `a switch row spans its card width`() {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                Box(Modifier.width(300.dp).testTag("box")) {
                    FinoteSection(title = "Section") {
                        FinoteSwitchRow(
                            title = "Trash",
                            checked = false,
                            onCheckedChange = {},
                            modifier = Modifier.testTag("row"),
                        )
                    }
                }
            }
        }

        val box = rule.onNodeWithTag("box").getUnclippedBoundsInRoot()
        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        assertEquals(box.left, row.left)
        assertEquals(box.right, row.right)
    }
}
