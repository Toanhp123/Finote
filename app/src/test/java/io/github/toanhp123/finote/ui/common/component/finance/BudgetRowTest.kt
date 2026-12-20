package io.github.toanhp123.finote.ui.common.component.finance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

private val BACKDROP = Color(0xFFFF00FF)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class BudgetRowTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var opened = 0
    private var edited = 0

    private fun status(
        spent: Long,
        available: Long = 1_000,
        state: BudgetState = BudgetState.NORMAL,
        carry: Long = 0,
        isRollover: Boolean = carry != 0L,
    ) = BudgetStatus(
        testBudget("b", YearMonth.of(2026, 11), isRollover = isRollover),
        spent,
        carry,
        available,
        state,
        percent = 40,
    )

    private fun show(
        status: BudgetStatus = status(spent = 400),
        onEdit: (() -> Unit)? = null,
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                FinoteTheme {
                    BudgetRow(
                        status = status,
                        title = "Food",
                        onClick = { opened++ },
                        modifier = Modifier.testTag("card"),
                        onEdit = onEdit,
                    )
                }
            }
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun assertShown(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(1) }

    private fun assertGone(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }

    @Test
    fun `row has no card of its own`() {
        var view: View? = null
        rule.setContent {
            view = LocalView.current
            FinoteTheme {
                Box(Modifier.fillMaxWidth().background(BACKDROP)) {
                    BudgetRow(
                        status = status(spent = 400),
                        title = "Food",
                        onClick = {},
                        modifier = Modifier.testTag("row"),
                    )
                }
            }
        }
        rule.waitForIdle()

        // A card would paint its fill or hairline at the left edge; the row leaves the backdrop there.
        val root = checkNotNull(view).rootView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        val bounds = rule.onNodeWithTag("row").fetchSemanticsNode().boundsInWindow

        assertEquals(BACKDROP.toArgb(), bitmap.getPixel(bounds.left.toInt() + 1, bounds.center.y.toInt()))
    }

    @Test
    fun `tapping the row edge opens the budget`() {
        show()

        // The left edge lies in the row padding, so only the clickable row (not its text) takes it.
        rule.onNodeWithTag("card").performTouchInput { click(Offset(2f, centerY)) }

        assertEquals(1, opened)
    }

    // The 48dp edit button sits in the row's md padding like a FinoteListRow trailing touch target: a 64dp top line
    // beside a 40dp icon, not 72dp, and the icon ends md from the row edge.
    @Test
    fun `edit button uses the row padding as its margin`() {
        rule.setContent {
            FinoteTheme {
                BudgetRow(
                    status = status(spent = 400),
                    title = "Food",
                    onClick = {},
                    modifier = Modifier.testTag("card"),
                    leading = { Box(Modifier.size(FinoteTheme.sizes.avatar)) },
                    onEdit = {},
                )
            }
        }

        val row = rule.onNodeWithTag("card").getUnclippedBoundsInRoot()
        val cd = context.getString(R.string.budget_edit_cd, "Food")
        val button = rule.onNodeWithContentDescription(cd).getUnclippedBoundsInRoot()
        assertEquals("button center below row top", 32f, (button.top + button.height / 2 - row.top).value, 0.5f)
        assertEquals("button height", 48f, button.height.value, 0.01f)
        // The 24dp icon is centered in the 48dp box, so the box ends at the row edge when the icon ends 12dp from it.
        assertEquals("button end", row.right.value, button.right.value, 0.5f)
    }

    @Test
    fun `tapping edit edits and does not open the budget`() {
        show(onEdit = { edited++ })

        rule.onNodeWithContentDescription(context.getString(R.string.budget_edit_cd, "Food")).performClick()

        assertEquals(1, edited)
        assertEquals(0, opened)
    }

    @Test
    fun `second line shows spent over available`() {
        // Limit 1.000.000 plus carry 200.000: the second figure is what can be spent, not the limit.
        show(status(spent = 300_000, available = 1_200_000, carry = 200_000))

        assertShown(money(300_000), money(1_200_000))
        assertGone(money(1_000_000))
    }

    @Test
    fun `normal says what is left`() {
        show(status(spent = 400))

        assertShown(text(R.string.budget_left), money(600))
        assertGone(text(R.string.budget_word_near), text(R.string.budget_word_over), text(R.string.budget_word_used_up))
    }

    @Test
    fun `warning says almost out and what is left`() {
        show(status(spent = 850, state = BudgetState.WARNING))

        assertShown(text(R.string.budget_word_near), text(R.string.budget_left), money(150))
    }

    @Test
    fun `over says over and by how much`() {
        show(status(spent = 1_500, state = BudgetState.OVER))

        assertShown(text(R.string.budget_word_over), money(500))
        assertGone(text(R.string.budget_left))
    }

    @Test
    fun `used up says used up and nothing else`() {
        show(status(spent = 1_000, state = BudgetState.OVER))

        assertShown(text(R.string.budget_word_used_up))
        assertGone(text(R.string.budget_left), text(R.string.budget_word_over))
    }

    @Test
    fun `carry line shows when the carry is not zero`() {
        show(status(spent = 400, available = 1_200, carry = 200))

        assertShown(text(R.string.budget_carry))
    }

    @Test
    fun `carry line is hidden when the carry is zero`() {
        show(status(spent = 400, isRollover = true))

        assertGone(text(R.string.budget_carry))
    }

    @Test
    fun `carry line is hidden when the budget does not roll over`() {
        show(status(spent = 400, available = 1_200, carry = 200, isRollover = false))

        assertGone(text(R.string.budget_carry))
    }

    @Test
    fun `no percent text`() {
        show(status(spent = 400))

        rule.onAllNodesWithText("40%", substring = true).assertCountEquals(0)
    }

    @Test
    fun `state sits beside the name at font 1`() {
        show(status(spent = 850, state = BudgetState.WARNING), onEdit = {})

        val name = rule.onNodeWithText("Food", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val state =
            rule
                .onNodeWithText(
                    text(R.string.budget_word_near),
                    useUnmergedTree = true,
                ).getUnclippedBoundsInRoot()

        assertTrue("state top ${state.top} should be above name bottom ${name.bottom}", state.top < name.bottom)
    }

    @Test
    fun `a long state text leaves the name room between font 1_3 and 1_9`() {
        var scale by mutableFloatStateOf(1.3f)
        val status = status(spent = 1_000, available = 1_235_567, state = BudgetState.WARNING)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                FinoteTheme { BudgetRow(status = status, title = "Food", onClick = {}, onEdit = {}) }
            }
        }

        // The state text wraps at some scales and fills the line at others; the name must keep room at every one.
        val narrowest =
            listOf(1.3f, 1.4f, 1.5f, 1.6f, 1.7f, 1.8f, 1.9f).minOf { fontScale ->
                rule.runOnIdle { scale = fontScale }
                rule.waitForIdle()
                rule.onNodeWithText("Food", useUnmergedTree = true).getUnclippedBoundsInRoot().width
            }

        assertTrue("narrowest name width $narrowest should keep room beside the state", narrowest > 80.dp)
    }

    @Test
    fun `state moves under the name at font 2`() {
        show(status(spent = 850, state = BudgetState.WARNING), onEdit = {}, fontScale = 2f)

        val name = rule.onNodeWithText("Food", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val state =
            rule
                .onNodeWithText(
                    text(R.string.budget_word_near),
                    useUnmergedTree = true,
                ).getUnclippedBoundsInRoot()

        assertTrue("state top ${state.top} should be at or below name bottom ${name.bottom}", state.top >= name.bottom)
    }
}
