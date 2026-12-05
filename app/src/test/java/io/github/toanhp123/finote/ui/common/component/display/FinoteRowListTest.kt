package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteRowListTest {
    @get:Rule
    val rule = createComposeRule()

    private fun showList(
        items: List<String>,
        direction: LayoutDirection = LayoutDirection.Ltr,
        isShown: (String) -> Boolean = { true },
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                FinoteTheme(dynamicColor = false) {
                    Box(Modifier.width(300.dp).testTag("box")) {
                        FinoteRowList(items = items, isShown = isShown) { Text(it) }
                    }
                }
            }
        }
    }

    @Test
    fun `three items draw two dividers`() {
        showList(listOf("a", "b", "c"))

        rule.onAllNodesWithTag("finoteListDivider").assertCountEquals(2)
    }

    @Test
    fun `one item draws no divider`() {
        showList(listOf("a"))

        rule.onAllNodesWithTag("finoteListDivider").assertCountEquals(0)
    }

    @Test
    fun `divider start inset is on the right in RTL`() {
        showList(listOf("a", "b"), LayoutDirection.Rtl)

        val box = rule.onNodeWithTag("box").getUnclippedBoundsInRoot()
        val divider = rule.onNodeWithTag("finoteListDivider").getUnclippedBoundsInRoot()
        val leftGap = divider.left - box.left
        val rightGap = box.right - divider.right
        assertTrue("right gap $rightGap must exceed left gap $leftGap", rightGap > leftGap)
    }

    @Test
    fun `a hidden first item puts no divider above the first shown row`() {
        showList(listOf("a", "b", "c"), isShown = { it != "a" })

        rule.onAllNodesWithTag("finoteListDivider").assertCountEquals(1)
    }

    @Test
    fun `a row hidden later leaves the tree once the exit settles`() {
        var isOpen by mutableStateOf(true)
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                FinoteRowList(items = listOf("a", "b"), isShown = { it != "b" || isOpen }) { Text(it) }
            }
        }
        rule.onNodeWithText("b").assertExists()

        isOpen = false
        rule.waitForIdle()

        rule.onNodeWithText("b").assertDoesNotExist()
    }
}
