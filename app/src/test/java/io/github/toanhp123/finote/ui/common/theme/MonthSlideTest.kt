package io.github.toanhp123.finote.ui.common.theme

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.component.finance.MonthSlideContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

/**
 * S3. On a device, `WindowRecomposer` turns the system "animator duration scale" into a `MotionDurationScale` in the
 * recomposer's context, so Compose ends every animation at once when it is 0: `monthSlide` needs no `snap()` token.
 * The test rule installs its own recomposer and never reads `Settings.Global`, so the test gives it that same element.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class MonthSlideTest {
    @get:Rule
    val rule =
        createComposeRule(
            effectContext =
                object : MotionDurationScale {
                    override val scaleFactor = 0f
                },
        )

    @Test
    fun `month slide ends at once when animations are off`() {
        var month by mutableStateOf(YearMonth.of(2026, 11))
        var amount by mutableLongStateOf(111_000)
        rule.setContent {
            FinoteTheme {
                MonthSlideContent(target = month to amount, monthOf = { it.first }) { Text("${it.second}") }
            }
        }
        rule.mainClock.autoAdvance = false

        rule.runOnIdle {
            month = month.plusMonths(1)
            amount = 222_000
        }
        // Recompose, start the transition, drop the outgoing figure. At full scale this takes about 16 frames.
        repeat(FRAMES_TO_FINISH) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }

        rule.onNodeWithText("222", substring = true).assertExists()
        rule.onNodeWithText("111", substring = true).assertDoesNotExist()
    }

    private companion object {
        const val FRAMES_TO_FINISH = 3
    }
}
