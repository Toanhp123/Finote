package io.github.toanhp123.finote.ui.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

// Enough for the pages to change lifecycle, far less than the fade.
private const val MID_FADE_FRAMES = 4

/**
 * Back tapped while a real [NavDisplay] is still fading. Each page drops the top of the stack, the worst a close could
 * do, so only the top bar's own check keeps a second tap from leaving twice.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class DoubleBackHostTest {
    @get:Rule
    val rule = createComposeRule()

    private val backStack = mutableStateListOf<NavKey>(Overview, Settings)

    private fun showHost() {
        rule.setContent {
            FinoteTheme {
                NavDisplay(
                    backStack = backStack,
                    entryProvider =
                        entryProvider<NavKey> {
                            entry<Overview> { Page("overview") }
                            entry<Settings> { Page("settings") }
                            entry<AccountsSettings> { Page("accounts") }
                        },
                )
            }
        }
        rule.waitForIdle()
    }

    @Composable
    private fun Page(name: String) {
        FinoteTopBar(title = name, modifier = Modifier.testTag(name), onBack = { backStack.removeLastOrNull() })
    }

    // By its page: during a fade both pages are there, at the same spot.
    private fun back(page: String): SemanticsNodeInteraction {
        val label = ApplicationProvider.getApplicationContext<Context>().getString(R.string.cd_back)
        return rule.onNode(hasContentDescription(label) and hasAnyAncestor(hasTestTag(page)))
    }

    private fun tapBack(page: String) {
        back(page).performSemanticsAction(SemanticsActions.OnClick)
        // Frame by frame with an idle after each: the recomposition that moves the lifecycles needs both.
        repeat(MID_FADE_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
    }

    private fun openAccountsAndSettle() {
        showHost()
        rule.runOnIdle { openPage(backStack, AccountsSettings) }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    @Test
    fun `a second tap on the leaving page does not leave twice`() {
        openAccountsAndSettle()

        tapBack("accounts")
        tapBack("accounts")

        assertEquals(listOf<NavKey>(Overview, Settings), backStack.toList())
    }

    @Test
    fun `back on the page still arriving does nothing`() {
        openAccountsAndSettle()

        tapBack("accounts")
        tapBack("settings")

        assertEquals(listOf<NavKey>(Overview, Settings), backStack.toList())
    }

    @Test
    fun `back works again once the fade has ended`() {
        openAccountsAndSettle()

        tapBack("accounts")
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        back("settings").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()

        assertEquals(listOf<NavKey>(Overview), backStack.toList())
    }
}
