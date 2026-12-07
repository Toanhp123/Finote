package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.assertNoMidWordBreak
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FinoteNavBarTest {
    @get:Rule
    val rule = createComposeRule()

    // Merged semantics: a tab node carries the text of its label.
    private fun tab(label: String) = isSelectable() and hasText(label)

    private fun showBar(hasSettingsBadge: Boolean = false) {
        rule.setContent {
            FinoteTheme {
                FinoteNavBar(items = previewNavItems(hasSettingsBadge), selectedIndex = 1, onSelect = {})
            }
        }
    }

    @Test
    fun `each tab shows its label`() {
        showBar()

        listOf("Home", "Transactions", "Reports", "Settings").forEach {
            rule.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun `selected tab is marked selected`() {
        showBar()

        rule.onNode(tab("Transactions")).assertIsSelected()
    }

    @Test
    fun `badge tab announces new`() {
        showBar(hasSettingsBadge = true)
        val announced = RuntimeEnvironment.getApplication().getString(R.string.nav_item_new_cd, "Settings")

        rule.onAllNodes(hasContentDescription(announced, substring = true)).assertCountEquals(1)
    }

    @Test
    fun `badged tab reads its label once and says new`() {
        showBar(hasSettingsBadge = true)
        val announced = RuntimeEnvironment.getApplication().getString(R.string.nav_item_new_cd, "Settings")

        val config = rule.onNode(isSelectable() and hasContentDescription(announced)).fetchSemanticsNode().config
        val spoken =
            (
                config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            ).joinToString(" ")
        assertEquals(1, Regex("Settings").findAll(spoken).count())
        assertTrue(
            spoken,
            spoken.contains(RuntimeEnvironment.getApplication().getString(R.string.nav_item_new_cd, "Settings")),
        )
    }

    @Test
    fun `nav bar grows with font scale`() {
        val longLabel = "Ngân sách"
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                FinoteTheme {
                    FinoteNavBar(
                        items = previewNavItems().dropLast(1) + FinoteNavItem(R.drawable.ic_pie_chart, longLabel),
                        selectedIndex = 0,
                        onSelect = {},
                    )
                }
            }
        }

        val tabHeight = rule.onNode(tab("Home")).getUnclippedBoundsInRoot().height
        assertTrue("tab height $tabHeight", tabHeight > 64.dp)
        // "Transactions" is wider than a tab at this scale: it shrinks, "Ngân sách" wraps at its space.
        listOf("Transactions", longLabel).forEach { label ->
            rule.onNodeWithText(label).assertIsDisplayed()
            rule.assertNoMidWordBreak(label)
        }
    }

    private fun showLargeFontBar(labels: List<String>) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                FinoteTheme {
                    FinoteNavBar(
                        items = labels.map { FinoteNavItem(R.drawable.ic_home, it) },
                        selectedIndex = 0,
                        onSelect = {},
                    )
                }
            }
        }
    }

    @Test
    fun `one-word nav labels never break inside a word`() {
        val labels = listOf("Overview", "Transactions", "Budget", "Settings")
        showLargeFontBar(labels)

        labels.forEach { rule.assertNoMidWordBreak(it) }
    }

    @Test
    fun `nav labels do not touch`() {
        val labels = listOf("Overview", "Transactions", "Budget", "Settings")
        showLargeFontBar(labels)

        labels.zipWithNext().forEach { (left, right) ->
            val leftEdge = rule.onNodeWithText(left, useUnmergedTree = true).getUnclippedBoundsInRoot().right
            val rightEdge = rule.onNodeWithText(right, useUnmergedTree = true).getUnclippedBoundsInRoot().left
            assertTrue("'$left' touches '$right'", leftEdge < rightEdge)
        }
    }

    @Test
    fun `icons line up when labels wrap to different line counts`() {
        // "Thu" stays on one line; with Robolectric fonts "Cài đặt" wraps like the others, so it would prove nothing.
        val labels = listOf("Tổng quan", "Giao dịch", "Ngân sách", "Thu")
        showLargeFontBar(labels)

        // Guard: the labels must differ in line count here, or the check below proves nothing.
        val labelHeights =
            labels.map { rule.onNodeWithText(it, useUnmergedTree = true).getUnclippedBoundsInRoot().height }
        assertTrue(labelHeights.toString(), labelHeights.distinct().size > 1)

        val tops =
            rule
                .onAllNodes(hasTestTag(NAV_PILL_TAG), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .map { it.boundsInRoot.top }
        assertEquals(4, tops.size)
        assertEquals(tops.toString(), 1, tops.distinct().size)
    }

    @Test
    fun `label is read once`() {
        showBar()

        assertEquals(1, rule.onAllNodesWithText("Home", useUnmergedTree = false).fetchSemanticsNodes().size)
    }
}
