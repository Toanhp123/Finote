package io.github.toanhp123.finote.ui.common.component.finance

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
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
class MoneyTextTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val hidden by lazy {
        ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.amount_hidden_cd)
    }

    @Test
    fun `hidden amounts of any size, sign and kind draw the same mask in one color`() {
        val amounts =
            listOf(
                1L to MoneyKind.Neutral,
                45_000L to MoneyKind.Expense,
                15_000_000L to MoneyKind.Income,
                -2_000_000_000L to MoneyKind.Neutral,
                0L to MoneyKind.Transfer,
            )
        rule.setContent {
            FinoteTheme {
                CompositionLocalProvider(LocalAmountsHidden provides true) {
                    val style = FinoteTheme.typography.amountSmall
                    Column {
                        Box(Modifier.testTag("reference")) {
                            Text(
                                text = stringResource(R.string.amount_mask),
                                color = FinoteTheme.scheme.onSurfaceVariant,
                                style = style,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        amounts.forEachIndexed { i, (amount, kind) ->
                            Box(Modifier.testTag("amount$i")) {
                                MoneyText(amount = amount, kind = kind, style = style.copy(color = Color.Red))
                            }
                        }
                    }
                }
            }
        }

        val screen = screenshot()
        val reference = screen.crop("reference")

        val ink = IntArray(reference.width * reference.height)
        reference.getPixels(ink, 0, reference.width, 0, 0, reference.width, reference.height)
        assertTrue("the reference mask was drawn", ink.distinct().size > 1)
        amounts.indices.forEach { assertTrue("amount $it", reference.sameAs(screen.crop("amount$it"))) }
    }

    @Test
    fun `a merged row still reads its title and says the amount is hidden`() {
        rule.setContent {
            FinoteTheme {
                CompositionLocalProvider(LocalAmountsHidden provides true) {
                    Row(Modifier.semantics(mergeDescendants = true) {}) {
                        Text("Coffee")
                        MoneyText(amount = 45_000, kind = MoneyKind.Expense)
                    }
                }
            }
        }

        rule.onNodeWithText("Coffee").assert(hasText(hidden))
        rule.onAllNodes(hasText("45", substring = true), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `moneyString follows the mask and spokenMoneyString says it`() {
        var masked = "" to ""
        var shown = "" to ""
        var mask = ""
        rule.setContent {
            FinoteTheme {
                mask = stringResource(R.string.amount_mask)
                CompositionLocalProvider(LocalAmountsHidden provides true) {
                    masked =
                        moneyString(45_000, MoneyKind.Expense) to spokenMoneyString(45_000, MoneyKind.Expense)
                }
                shown = moneyString(45_000, MoneyKind.Expense) to spokenMoneyString(45_000, MoneyKind.Expense)
            }
        }
        rule.waitForIdle()

        assertEquals(mask to hidden, masked)
        assertEquals(shown.first, shown.second)
        assertTrue(shown.first.contains("45"))
    }

    // captureToImage returns a flat placeholder under Robolectric, so draw the content view into a bitmap.
    private fun screenshot(): Bitmap {
        rule.waitForIdle()
        val content = rule.activity.findViewById<View>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bitmap))
        return bitmap
    }

    private fun Bitmap.crop(tag: String): Bitmap {
        val content = rule.activity.findViewById<View>(android.R.id.content)
        val origin = IntArray(2).also(content::getLocationInWindow)
        val bounds = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow
        return Bitmap.createBitmap(
            this,
            bounds.left.toInt() - origin[0],
            bounds.top.toInt() - origin[1],
            bounds.width.toInt(),
            bounds.height.toInt(),
        )
    }

    // TextStyle.Default has no font size; comparing it with a token size used to throw.
    @Test
    fun `a style without a font size does not crash`() {
        rule.setContent {
            FinoteTheme {
                MoneyText(amount = 45_000, kind = MoneyKind.Expense, style = TextStyle.Default, shrinkToFit = true)
            }
        }

        rule.onNodeWithText("45", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi")
    fun `moneyString matches MoneyText's text`() {
        var sentence = ""
        rule.setContent {
            FinoteTheme {
                sentence = moneyString(1_100, MoneyKind.Neutral)
                MoneyText(amount = 1_100, kind = MoneyKind.Neutral)
            }
        }

        rule.onNodeWithText(sentence).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi")
    fun `an expense keeps its minus sign and takes the text color`() {
        var text = ""
        var onSurface = Color.Unspecified
        rule.setContent {
            FinoteTheme {
                onSurface = FinoteTheme.scheme.onSurface
                text = moneyString(45_000, MoneyKind.Expense)
                MoneyText(amount = 45_000, kind = MoneyKind.Expense)
            }
        }

        assertEquals('\u2212', text.first())
        assertEquals(onSurface, colorOf(text))
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi")
    fun `an expense takes the color of its style`() {
        var text = ""
        rule.setContent {
            FinoteTheme {
                text = moneyString(45_000, MoneyKind.Expense)
                val style = FinoteTheme.typography.amountSmall.copy(color = Color.Blue)
                MoneyText(amount = 45_000, kind = MoneyKind.Expense, style = style)
            }
        }

        assertEquals(Color.Blue, colorOf(text))
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi")
    fun `income and transfer keep their colors`() {
        var income = "" to Color.Unspecified
        var transfer = "" to Color.Unspecified
        rule.setContent {
            FinoteTheme {
                val style = FinoteTheme.typography.amountSmall.copy(color = Color.Blue)
                income = moneyString(1_000, MoneyKind.Income) to FinoteTheme.colors.income.color
                transfer = moneyString(2_000, MoneyKind.Transfer) to FinoteTheme.colors.transfer.color
                MoneyText(amount = 1_000, kind = MoneyKind.Income, style = style)
                MoneyText(amount = 2_000, kind = MoneyKind.Transfer, style = style)
            }
        }

        assertEquals(income.second, colorOf(income.first))
        assertEquals(transfer.second, colorOf(transfer.first))
    }

    private fun colorOf(text: String) =
        rule
            .textLayout(text)
            .layoutInput.style.color
}
