package io.github.toanhp123.finote.ui.overview.component

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.OverviewIntent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class MerchantListTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val names = listOf("Alpha", "Bravo", "Charlie", "Delta", "Echo")
    private val intents = mutableListOf<OverviewIntent>()

    private fun merchants(count: Int) =
        names.take(count).mapIndexed { i, name -> MerchantTotal(name, (names.size - i) * 100_000L) }

    private fun show(
        merchants: List<MerchantTotal>,
        isExpanded: Boolean = false,
    ) = rule.setContent {
        FinoteTheme {
            MerchantList(merchants, isExpanded, onIntent = { intents += it })
        }
    }

    @Test
    fun `collapsed it shows three rows and counts the rest in view all`() {
        show(merchants(5))

        names.take(3).forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        names.drop(3).forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }
        rule.onNodeWithText("Xem tất cả (2)").assertIsDisplayed()
    }

    @Test
    fun `view all asks to toggle`() {
        show(merchants(5))

        rule.onNodeWithText("Xem tất cả (2)").performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.ToggleMerchants), intents)
    }

    @Test
    fun `expanded it shows five rows and a collapse row`() {
        show(merchants(5), isExpanded = true)

        names.forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onNodeWithText(context.getString(R.string.action_collapse)).assertIsDisplayed()
    }

    @Test
    fun `three merchants have no view all row`() {
        show(merchants(3))

        names.take(3).forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onAllNodesWithText("Xem tất cả", substring = true).assertCountEquals(0)
    }

    @Test
    fun `a row opens its merchant`() {
        show(merchants(5))

        rule.onNodeWithText("Bravo").performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.MerchantClicked("Bravo")), intents)
    }

    @Test
    fun `no merchant hides the block`() {
        show(emptyList())

        rule.onAllNodesWithText(context.getString(R.string.overview_section_merchants)).assertCountEquals(0)
    }
}
