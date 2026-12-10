package io.github.toanhp123.finote.ui.overview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.component.NET_WORTH_PLACEHOLDER_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class OverviewScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val month = YearMonth.of(2026, 11)
    private val start = OverviewState(month = month, currentMonth = month)
    private val emptyOverview =
        start.copy(isLoading = false, hasTransactions = false, netWorth = NetWorthCardUi.Hidden)
    private val populated =
        start.copy(
            isLoading = false,
            hasTransactions = true,
            report = report(),
            netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000),
        )

    private fun show(
        state: OverviewState,
        isListenerOff: Boolean = false,
        onIntent: (OverviewIntent) -> Unit = {},
        onAddTransaction: (TransactionType) -> Unit = {},
        onOpenSetup: () -> Unit = {},
        fontScale: Float = 1f,
    ) = rule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            FinoteTheme {
                OverviewScreen(
                    state = state,
                    onIntent = onIntent,
                    isListenerOff = isListenerOff,
                    onAddTransaction = onAddTransaction,
                    onOpenSetup = onOpenSetup,
                )
            }
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun button(id: Int): SemanticsNodeInteraction = rule.onNode(hasClickAction() and hasText(text(id)))

    // captureToImage returns a flat placeholder under Robolectric, so draw the compose view into a bitmap.
    private fun pixelsOf(
        view: View,
        node: SemanticsNodeInteraction,
    ): IntArray {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val width = bounds.width.toInt()
        val height = bounds.height.toInt()
        return IntArray(width * height).also {
            bitmap.getPixels(it, 0, width, bounds.left.toInt(), bounds.top.toInt(), width, height)
        }
    }

    @Test
    fun `before the first answer only the top bar shows`() {
        show(start)

        rule.onNodeWithContentDescription(text(R.string.overview_add_cd)).assertIsDisplayed()
        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.overview_spent)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.transactions_empty)).assertDoesNotExist()
    }

    @Test
    fun `fresh install shows the switcher, hero at zero and the empty state`() {
        var zero = ""
        rule.setContent {
            FinoteTheme {
                zero = moneyString(0, MoneyKind.Neutral)
                OverviewScreen(state = emptyOverview, onIntent = {})
            }
        }

        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.overview_spent)).assertIsDisplayed()
        assertTrue(rule.onAllNodesWithText(zero, substring = true).fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithText(text(R.string.transactions_empty)).assertIsDisplayed()
    }

    @Test
    fun `empty overview hides the two action buttons`() {
        show(emptyOverview)

        rule.onNodeWithText(text(R.string.overview_transfer)).assertDoesNotExist()
        // The one "add expense" left is the empty state's own action.
        rule.onAllNodesWithText(text(R.string.overview_add_expense)).assertCountEquals(1)
    }

    @Test
    fun `empty overview offers turn-on capture when the listener is off`() {
        var openSetupCount = 0
        show(emptyOverview, isListenerOff = true, onOpenSetup = { openSetupCount++ })

        rule.onNodeWithText(text(R.string.overview_add_expense)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.overview_turn_on_capture)).performClick()

        assertEquals(1, openSetupCount)
    }

    @Test
    fun `error keeps the month switcher usable`() {
        val intents = mutableListOf<OverviewIntent>()
        show(start.copy(isLoading = false, hasError = true), onIntent = { intents += it })

        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.PreviousMonth), intents)
        rule.onNodeWithText(text(R.string.action_retry)).assertIsDisplayed()
    }

    @Test
    fun `load error shows the shared error text and Retry sends RetryClicked`() {
        val intents = mutableListOf<OverviewIntent>()
        show(start.copy(isLoading = false, hasError = true), onIntent = { intents += it })

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.RetryClicked), intents)
    }

    @Test
    fun `first load shows the hero skeleton and three rows, all inside the side margin`() {
        var inset = Dp.Unspecified
        rule.setContent {
            FinoteTheme {
                inset = FinoteTheme.spacing.lg
                OverviewScreen(state = populated.copy(report = null, isLoading = true), onIntent = {})
            }
        }

        val skeletons = rule.onAllNodesWithTag(SKELETON_TAG)
        skeletons.assertCountEquals(4)
        repeat(4) { assertEquals(inset.value, skeletons[it].getUnclippedBoundsInRoot().left.value, 0.5f) }
    }

    @Test
    fun `moving from an error to another month shows the skeleton until it answers`() {
        show(start.copy(isLoading = true, hasError = true, hasTransactions = true))

        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(4)
    }

    @Test
    fun `month change keeps the hero card`() {
        show(populated.copy(isLoading = true))

        // A skeleton would have no label: the label is the card.
        rule.onNodeWithText(text(R.string.overview_spent)).assertIsDisplayed()
        button(R.string.overview_add_expense).assertIsDisplayed()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(0)
    }

    @Test
    fun `first load shows a skeleton as tall as the hero card`() {
        var inset = Dp.Unspecified
        var state by mutableStateOf(populated.copy(report = null, isLoading = true))
        rule.setContent {
            FinoteTheme {
                inset = FinoteTheme.spacing.md
                OverviewScreen(state = state, onIntent = {})
            }
        }
        val skeleton = rule.onAllNodesWithTag(SKELETON_TAG)[0].getUnclippedBoundsInRoot().height

        state = populated
        rule.waitForIdle()
        val label = rule.onNodeWithText(text(R.string.overview_spent)).getUnclippedBoundsInRoot()
        val footer = button(R.string.net_worth_title).getUnclippedBoundsInRoot()

        // The card starts one inset above its label and ends under the net worth row.
        assertEquals((footer.bottom - label.top + inset).value, skeleton.value, 1f)
    }

    @Test
    fun `net worth loading keeps a footer placeholder`() {
        var netWorth by mutableStateOf<NetWorthCardUi>(NetWorthCardUi.Loading)
        rule.setContent {
            FinoteTheme { OverviewScreen(state = populated.copy(netWorth = netWorth), onIntent = {}) }
        }
        val placeholder = rule.onNodeWithTag(NET_WORTH_PLACEHOLDER_TAG).getUnclippedBoundsInRoot().height

        netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000)
        rule.waitForIdle()
        val footer = button(R.string.net_worth_title).getUnclippedBoundsInRoot().height

        // Same height: nothing under the card jumps when the total arrives.
        assertEquals(footer.value, placeholder.value, 1f)
    }

    @Test
    fun `only the net worth row is a button inside the hero card`() {
        show(populated)

        rule.onNodeWithText(text(R.string.overview_spent)).assertHasNoClickAction()
        button(R.string.net_worth_title).assertHasClickAction()
    }

    @Test
    @Config(sdk = [37], qualifiers = "w480dp-h640dp")
    fun `buttons sit side by side with equal size while the labels fit`() {
        var tokens = Triple(Dp.Unspecified, Dp.Unspecified, Dp.Unspecified)
        rule.setContent {
            FinoteTheme {
                tokens = Triple(FinoteTheme.spacing.md, FinoteTheme.spacing.lg, FinoteTheme.sizes.touchTarget)
                OverviewScreen(state = populated, onIntent = {})
            }
        }
        val (gap, inset, touchTarget) = tokens

        val expense = button(R.string.overview_add_expense).getUnclippedBoundsInRoot()
        val transfer = button(R.string.overview_transfer).getUnclippedBoundsInRoot()

        assertEquals(expense.width.value, transfer.width.value, 0.5f)
        assertEquals(expense.top.value, transfer.top.value, 0.5f)
        assertEquals(expense.bottom.value, transfer.bottom.value, 0.5f)
        assertTrue("a button is at least a touch target tall", expense.height >= touchTarget)
        assertEquals("the gap between the buttons", gap.value, (transfer.left - expense.right).value, 0.5f)
        // Together the pair fills the row between the screen insets.
        assertEquals(inset.value, expense.left.value, 0.5f)
        assertEquals((WIDE_WIDTH - inset).value, transfer.right.value, 0.5f)
    }

    @Test
    fun `buttons stack full width when a label does not fit at font 2`() {
        show(populated, fontScale = 2f)

        val expense = button(R.string.overview_add_expense).getUnclippedBoundsInRoot()
        val transfer = button(R.string.overview_transfer).getUnclippedBoundsInRoot()

        assertTrue("the second button is below the first", transfer.top >= expense.bottom)
        assertEquals(expense.width.value, transfer.width.value, 0.5f)
        assertEquals(expense.left.value, transfer.left.value, 0.5f)
    }

    @Test
    fun `the two buttons open expense and transfer entry`() {
        val types = mutableListOf<TransactionType>()
        show(populated, onAddTransaction = { types += it })

        button(R.string.overview_add_expense).performClick()
        button(R.string.overview_transfer).performClick()

        assertEquals(listOf(TransactionType.EXPENSE, TransactionType.TRANSFER), types)
    }

    @Test
    fun `month change dims the figures but not the action buttons`() {
        lateinit var view: View
        var state by mutableStateOf(populated)
        rule.setContent {
            view = LocalView.current
            FinoteTheme { OverviewScreen(state = state, onIntent = {}) }
        }
        rule.waitForIdle()
        val cardBefore = pixelsOf(view, rule.onNodeWithText(text(R.string.overview_spent)))
        val buttonsBefore = pixelsOf(view, button(R.string.overview_add_expense))

        state = populated.copy(isLoading = true)
        rule.waitForIdle()

        assertFalse(
            "the hero card is dimmed",
            cardBefore.contentEquals(pixelsOf(view, rule.onNodeWithText(text(R.string.overview_spent)))),
        )
        assertTrue(
            "the action buttons are not dimmed",
            buttonsBefore.contentEquals(pixelsOf(view, button(R.string.overview_add_expense))),
        )
    }

    @Test
    fun `action buttons still click while a month loads`() {
        val types = mutableListOf<TransactionType>()
        show(populated.copy(isLoading = true), onAddTransaction = { types += it })

        button(R.string.overview_add_expense).performClick()

        assertEquals(listOf(TransactionType.EXPENSE), types)
    }

    @Test
    fun `month move on an empty list does not slide the zero figure`() {
        fun emptyIn(month: YearMonth) =
            emptyOverview.copy(
                month = month,
                report = report().copy(month = month, income = 0, expense = 0, net = 0),
            )
        var state by mutableStateOf(emptyIn(month))
        var zero = ""
        rule.setContent {
            FinoteTheme {
                zero = moneyString(0, MoneyKind.Neutral)
                OverviewScreen(state = state, onIntent = {})
            }
        }
        rule.mainClock.autoAdvance = false
        val before = rule.onAllNodesWithText(zero, substring = true).fetchSemanticsNodes().size

        rule.runOnIdle { state = emptyIn(month.minusMonths(1)) }
        repeat(2) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }

        // A slide would keep the outgoing zero on screen next to the incoming one.
        assertEquals(before, rule.onAllNodesWithText(zero, substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `plus opens add expense`() {
        val types = mutableListOf<TransactionType>()
        show(start, onAddTransaction = { types += it })

        rule.onNodeWithContentDescription(text(R.string.overview_add_cd)).performClick()

        assertEquals(listOf(TransactionType.EXPENSE), types)
    }
}

private val WIDE_WIDTH = 480.dp

private fun report() =
    MonthReport(
        month = YearMonth.of(2026, 11),
        income = 15_000_000,
        expense = 8_450_000,
        net = 6_550_000,
        buckets = emptyList(),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
        hasFutureRows = false,
    )
