package io.github.toanhp123.finote.ui.settings.keywordrules.component

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.category.model.KeywordMatchType
import io.github.toanhp123.finote.domain.category.model.KeywordRule
import io.github.toanhp123.finote.ui.common.theme.FinoteSizes
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.keywordrules.KeywordRulesIntent
import io.github.toanhp123.finote.ui.settings.keywordrules.logic.KeywordRuleItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class KeywordRuleRowTest {
    @get:Rule
    val rule = createComposeRule()

    private val intents = mutableListOf<KeywordRulesIntent>()

    // A system rule with no category and no merchant name: the row is only a title and a switch.
    private fun showSystemRule() {
        val system =
            KeywordRule(
                id = "r1",
                keyword = "Grab",
                normalizedKeyword = "grab",
                matchType = KeywordMatchType.CONTAINS,
                merchantName = null,
                categoryId = "c1",
                priority = 0,
                isUserDefined = false,
                isActive = true,
                version = 1,
                createdAt = 1L,
                updatedAt = 1L,
            )
        rule.setContent {
            FinoteTheme { KeywordRuleRow(KeywordRuleItem(system, category = null), onIntent = { intents += it }) }
        }
    }

    // D3 row padding: `md` from the row edge to the visible track, not to the 48dp touch box around it.
    @Test
    fun `a system rule row pads md around the visible track`() {
        showSystemRule()

        val row = rule.onNodeWithText("Grab").getUnclippedBoundsInRoot()
        assertEquals(
            "row height",
            (FinoteSizes().switchTrackHeight + FinoteSpacing().md * 2).value,
            row.height.value,
            0.5f,
        )
        assertTrue("row height ${row.height}", row.height >= FinoteSizes().touchTarget)
    }

    @Test
    fun `tapping a system rule row toggles it`() {
        showSystemRule()

        rule.onNodeWithText("Grab").performClick()

        assertEquals(listOf<KeywordRulesIntent>(KeywordRulesIntent.SystemRuleToggled("r1", false)), intents)
    }
}
