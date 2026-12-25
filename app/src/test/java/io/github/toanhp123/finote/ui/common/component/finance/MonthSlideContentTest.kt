package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class MonthSlideContentTest {
    @get:Rule
    val rule = createComposeRule()

    private var month by mutableStateOf(YearMonth.of(2026, 11))
    private var amount by mutableLongStateOf(111_000)

    private fun show() {
        rule.setContent {
            FinoteTheme {
                MonthSlideContent(target = month to amount, monthOf = { it.first }) { Text("${it.second}") }
            }
        }
        rule.mainClock.autoAdvance = false
    }

    @Test
    fun `a new amount in the same month replaces the figure without a slide`() {
        show()

        rule.runOnIdle { amount = 222_000 }
        advanceFrames()

        rule.onNodeWithText("222000").assertExists()
        // A slide would keep the outgoing figure on screen for a while.
        rule.onNodeWithText("111000").assertDoesNotExist()
    }

    @Test
    fun `a new month slides and keeps the outgoing figure until the slide ends`() {
        show()

        rule.runOnIdle {
            month = month.plusMonths(1)
            amount = 222_000
        }
        advanceFrames()

        rule.onNodeWithText("222000").assertExists()
        rule.onNodeWithText("111000").assertExists()
    }

    private fun advanceFrames() =
        repeat(2) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
}
