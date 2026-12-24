package io.github.toanhp123.finote.ui.transactions.component

import android.content.Context
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.TransactionListState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The chip row brings the selected chip into view when the choice or the accounts change, and only then. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionFilterChipsTest {
    @get:Rule
    val rule = createComposeRule()

    private val all = ApplicationProvider.getApplicationContext<Context>().getString(R.string.transactions_all)
    private val accounts = (1..12).map { testAccount(id = "acc-$it", name = "Account $it") }
    private val lastSelected =
        TransactionListState(today = LocalDate.of(2026, 11, 4), accounts = accounts, selectedAccountId = "acc-12")
    private var state by mutableStateOf(lastSelected)

    private fun setChips() {
        rule.setContent {
            FinoteTheme { TransactionFilterChips(state, onIntent = {}, Modifier.width(200.dp).testTag(CHIPS)) }
        }
        rule.waitForIdle()
    }

    private fun setChipsInDays() {
        rule.setContent {
            FinoteTheme {
                LazyColumn(Modifier.width(200.dp).height(400.dp).testTag(DAYS)) {
                    item { TransactionFilterChips(state, onIntent = {}, Modifier.testTag(CHIPS)) }
                    items(DAY_COUNT) { Spacer(Modifier.height(100.dp)) }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun scrollChipsToStart() {
        rule.onNodeWithTag(CHIPS).performScrollToIndex(0)
        rule.waitForIdle()
    }

    private fun scrollDaysAwayAndBack() {
        rule.onNodeWithTag(DAYS).performScrollToIndex(DAY_COUNT)
        rule.waitForIdle()
        rule.onNodeWithTag(CHIPS).assertDoesNotExist()
        rule.onNodeWithTag(DAYS).performScrollToIndex(0)
        rule.waitForIdle()
    }

    private fun boundsOf(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot()

    @Test
    fun `the selected chip is scrolled into view`() {
        setChips()

        rule.onNodeWithText("Account 12").assertIsDisplayed()
    }

    @Test
    fun `chips that arrive after the choice are scrolled too`() {
        state = lastSelected.copy(accounts = emptyList())
        setChips()

        state = lastSelected
        rule.waitForIdle()

        rule.onNodeWithText("Account 12").assertIsDisplayed()
    }

    @Test
    fun `a new balance does not move the chips`() {
        setChips()
        rule.onNodeWithText("Account 12").assertIsDisplayed()
        scrollChipsToStart()

        state = lastSelected.copy(accounts = accounts.map { it.copy(currentBalance = it.currentBalance + 1) })
        rule.waitForIdle()

        rule.onNodeWithText(all).assertIsDisplayed()
    }

    @Test
    fun `chips that leave the screen and return stay where they were`() {
        setChipsInDays()
        rule.onNodeWithText("Account 12").assertIsDisplayed()
        scrollChipsToStart()

        scrollDaysAwayAndBack()

        rule.onNodeWithText(all).assertIsDisplayed()
    }

    @Test
    fun `a chip in full view does not move the row`() {
        state = lastSelected.copy(selectedAccountId = null)
        setChips()
        val row = rule.onNodeWithTag(CHIPS).getUnclippedBoundsInRoot()
        val chip = boundsOf("Account 1")
        assertTrue(chip.left >= row.left && chip.right <= row.right)

        state = lastSelected.copy(selectedAccountId = "acc-1")
        rule.waitForIdle()

        assertEquals(chip, boundsOf("Account 1"))
    }

    @Test
    fun `a scroll stopped by a finger does not run again`() {
        state = lastSelected.copy(selectedAccountId = null)
        setChipsInDays()
        val start = boundsOf("Account 1")

        rule.mainClock.autoAdvance = false
        state = lastSelected
        // The finger lands as soon as the row is on its way.
        rule.mainClock.advanceTimeUntil { boundsOf("Account 1") != start }
        rule.onNodeWithText("Account 12").assertDoesNotExist()
        rule.onNodeWithTag(CHIPS).performTouchInput {
            down(center)
            moveBy(Offset(viewConfiguration.touchSlop * 2, 0f))
            up()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("Account 12").assertDoesNotExist()

        scrollDaysAwayAndBack()

        rule.onNodeWithText("Account 12").assertDoesNotExist()
    }

    private companion object {
        const val CHIPS = "chips"
        const val DAYS = "days"
        const val DAY_COUNT = 30
    }
}
