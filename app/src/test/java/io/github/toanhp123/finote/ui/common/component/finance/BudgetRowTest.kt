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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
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
    private var deleted = 0
    private var menus = 0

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
                        onLongClick = { menus++ },
                        onEdit = onEdit,
                        onDelete = { deleted++ },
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

    @Test
    fun `icon sits at the middle of the row`() {
        rule.setContent {
            FinoteTheme {
                BudgetRow(
                    status = status(spent = 400),
                    title = "Food",
                    onClick = {},
                    modifier = Modifier.testTag("card"),
                    leading = { Box(Modifier.size(FinoteTheme.sizes.avatar).testTag("icon")) },
                )
            }
        }

        val row = rule.onNodeWithTag("card").getUnclippedBoundsInRoot()
        val icon = rule.onNodeWithTag("icon", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals((row.top + row.height / 2).value, (icon.top + icon.height / 2).value, 0.5f)
    }

    @Test
    fun `a swipe asks to delete or edit and the row comes back`() {
        show(onEdit = { edited++ })

        swipe(-0.6f)
        assertEquals(1, deleted)
        assertEquals(0, edited)
        assertEquals(0f, rowLeft(), 0f)

        swipe(0.6f)
        assertEquals(1, deleted)
        assertEquals(1, edited)
        assertEquals(0f, rowLeft(), 0f)
        assertEquals(0, opened)
    }

    @Test
    fun `a screen reader edits and deletes without a swipe`() {
        show(onEdit = { edited++ })
        val actions =
            rule
                .onNodeWithTag("card")
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
        assertEquals(listOf(text(R.string.action_edit), text(R.string.action_delete)), actions.map { it.label })

        rule.runOnIdle { actions[0].action() }
        assertEquals(1, edited)
        assertEquals(0, deleted)

        rule.runOnIdle { actions[1].action() }
        rule.waitForIdle()
        assertEquals(1, edited)
        assertEquals(1, deleted)
    }

    @Test
    fun `a long press opens the menu and not the budget`() {
        show()

        rule.onNodeWithTag("card").performTouchInput { longClick() }

        assertEquals(1, menus)
        assertEquals(0, opened)
    }

    private fun rowLeft() =
        rule
            .onNodeWithTag("card")
            .fetchSemanticsNode()
            .positionInRoot.x

    private fun swipe(share: Float) {
        val y =
            rule
                .onNodeWithTag("card")
                .fetchSemanticsNode()
                .boundsInRoot.center.y
        rule.onRoot().performTouchInput {
            down(Offset(centerX, y))
            moveBy(Offset(share * width, 0f))
            up()
        }
        rule.waitForIdle()
    }

    @Test
    fun `second line shows spent over available`() {
        // Limit 1.000.000 plus carry 200.000: the second figure is what can be spent, not the limit.
        show(status(spent = 300_000, available = 1_200_000, carry = 200_000))

        // A screen reader hears "Spent"; the eye sees the figures alone.
        assertShown("${text(R.string.budget_spent)} ${money(300_000)} / ${money(1_200_000)}")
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
    fun `over says over the limit and by how much`() {
        show(status(spent = 1_500, state = BudgetState.OVER))

        assertShown(text(R.string.budget_word_over), money(-500))
        assertGone(text(R.string.budget_left))
    }

    @Test
    fun `used up says so with nothing left`() {
        show(status(spent = 1_000, state = BudgetState.OVER))

        assertShown(text(R.string.budget_word_used_up), text(R.string.budget_left), money(0))
        assertGone(text(R.string.budget_word_over))
    }

    @Test
    fun `nothing available reads as used up`() {
        show(status(spent = 300, available = -200, carry = -1_200, state = BudgetState.OVER))

        assertShown(text(R.string.budget_word_used_up), money(0))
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
    fun `amount sits beside the name and the word at the end of the figures`() {
        show(status(spent = 850, state = BudgetState.WARNING))

        val name = bounds("Food")
        assertTrue("amount beside the name", bounds(money(150)).top < name.bottom)
        val word = bounds(text(R.string.budget_word_near))
        assertTrue("word below the name", word.top >= name.bottom)
        assertEquals("word ends with the amount", bounds(money(150)).right.value, word.right.value, 1f)
    }

    private fun bounds(text: String) = rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun `a long state text leaves the name room between font 1_3 and 1_9`() {
        var scale by mutableFloatStateOf(1.3f)
        val status = status(spent = 1_000, available = 1_235_567, state = BudgetState.WARNING)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                FinoteTheme { BudgetRow(status = status, title = "Food", onClick = {}) }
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
    fun `amount moves under the name at font 2`() {
        show(status(spent = 850, state = BudgetState.WARNING), fontScale = 2f)

        val name = bounds("Food")
        val amount = bounds(money(150))
        assertTrue("amount top ${amount.top} should be at or below ${name.bottom}", amount.top >= name.bottom)
    }
}
