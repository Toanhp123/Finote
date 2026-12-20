package io.github.toanhp123.finote.ui.overview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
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
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class OverviewScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val month = YearMonth.of(2026, 11)
    private val start = OverviewState(month = month, currentMonth = month, today = LocalDate.of(2026, 11, 15))
    private val emptyOverview =
        start.copy(
            isLoading = false,
            hasTransactions = false,
            netWorth = NetWorthCardUi.Hidden,
            hero = heroOf(report().copy(income = 0, expense = 0, net = 0)),
        )
    private val populated =
        start.copy(
            isLoading = false,
            hasTransactions = true,
            report = report(),
            hero = heroOf(report()),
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

    // One pixel inside the button's padding, left of the icon: its corners show the list under them, which dims.
    private fun fabPixel(view: View): Int {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val bounds = button(R.string.overview_add_expense).fetchSemanticsNode().boundsInRoot
        return bitmap.getPixel(bounds.left.toInt() + FAB_SAMPLE_INSET, bounds.center.y.toInt())
    }

    @Test
    fun `before the first answer only the top bar shows`() {
        show(start)

        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.overview_spent)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.overview_empty)).assertDoesNotExist()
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
        rule.onNodeWithText(text(R.string.overview_empty)).assertIsDisplayed()
    }

    @Test
    fun `empty overview has no add button of its own, the floating one is the only`() {
        show(emptyOverview)

        rule.onAllNodesWithText(text(R.string.overview_add_expense)).assertCountEquals(1)
        rule.onNodeWithText(text(R.string.overview_turn_on_capture)).assertDoesNotExist()
    }

    @Test
    fun `empty overview keeps turn-on capture when the listener is off`() {
        var openSetupCount = 0
        show(emptyOverview, isListenerOff = true, onOpenSetup = { openSetupCount++ })

        rule.onAllNodesWithText(text(R.string.overview_add_expense)).assertCountEquals(1)
        rule.onNodeWithText(text(R.string.overview_turn_on_capture)).performClick()

        assertEquals(1, openSetupCount)
    }

    // The button is the one way to turn capture on, so the floating button must not sit on it at first sight.
    @Test
    @Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
    fun `the floating button leaves turn-on capture in view on a short phone`() {
        val withNetWorth = emptyOverview.copy(netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000))
        rule.setContent {
            FinoteTheme {
                // The room under the list that the Overview screenshots give it (a tab root gives the nav bar's).
                val room = PaddingValues(bottom = FinoteTheme.spacing.xxl)
                OverviewScreen(state = withNetWorth, onIntent = {}, contentPadding = room, isListenerOff = true)
            }
        }

        val capture = button(R.string.overview_turn_on_capture).getUnclippedBoundsInRoot()
        val fab = button(R.string.overview_add_expense).getUnclippedBoundsInRoot()

        val onePixel = with(rule.density) { 1.toDp() }
        assertTrue("turn-on capture ends above the floating button", capture.bottom <= fab.top + onePixel)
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
                OverviewScreen(state = populated.copy(report = null, hero = null, isLoading = true), onIntent = {})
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
    fun `a report without its budget keeps the hero a skeleton`() {
        show(populated.copy(hero = null))

        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(1)
        rule.onNodeWithText(text(R.string.overview_spent)).assertDoesNotExist()
        button(R.string.overview_add_expense).assertIsDisplayed()
    }

    @Test
    fun `first load shows a skeleton as tall as the hero card`() {
        var inset = Dp.Unspecified
        var state by mutableStateOf(populated.copy(report = null, hero = null, isLoading = true))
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
        val footer = button(R.string.overview_net_worth_today).getUnclippedBoundsInRoot()

        // The card starts one inset above its label and ends under the net worth row.
        assertEquals((footer.bottom - label.top + inset).value, skeleton.value, 1f)
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
    fun `net worth loading keeps a footer placeholder`() {
        var netWorth by mutableStateOf<NetWorthCardUi>(NetWorthCardUi.Loading)
        rule.setContent {
            FinoteTheme { OverviewScreen(state = populated.copy(netWorth = netWorth), onIntent = {}) }
        }
        val placeholder = rule.onNodeWithTag(NET_WORTH_PLACEHOLDER_TAG).getUnclippedBoundsInRoot().height

        // The longest row: a chip and a sparkline next to the total, in the longer Vietnamese title.
        netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000, points = listOf(4_000_000, 5_000_000))
        rule.waitForIdle()
        val footer = button(R.string.overview_net_worth_today).getUnclippedBoundsInRoot().height

        // Same height: nothing under the card jumps when the total arrives.
        assertEquals(footer.value, placeholder.value, 1f)
    }

    @Test
    fun `only the net worth row is a button inside the hero card`() {
        show(populated)

        rule.onNodeWithText(text(R.string.overview_spent)).assertHasNoClickAction()
        button(R.string.overview_net_worth_today).assertHasClickAction()
    }

    private fun assertFabAddsExpense(state: OverviewState) {
        val types = mutableListOf<TransactionType>()
        show(state, onAddTransaction = { types += it })

        button(R.string.overview_add_expense).performClick()

        assertEquals(listOf(TransactionType.EXPENSE), types)
    }

    @Test
    fun `the floating button adds an expense before the body is known`() = assertFabAddsExpense(start)

    @Test
    fun `the floating button adds an expense while loading`() =
        assertFabAddsExpense(populated.copy(report = null, hero = null, isLoading = true))

    @Test
    fun `the floating button adds an expense on the empty overview`() = assertFabAddsExpense(emptyOverview)

    @Test
    fun `the floating button adds an expense on a report`() = assertFabAddsExpense(populated)

    @Test
    fun `the floating button adds an expense on the retry screen`() =
        assertFabAddsExpense(start.copy(isLoading = false, hasError = true))

    @Test
    fun `the floating button still clicks while a month loads`() =
        assertFabAddsExpense(populated.copy(isLoading = true))

    @Test
    fun `there is no top bar plus`() {
        show(populated)

        rule.onNodeWithContentDescription(text(R.string.overview_add_cd)).assertDoesNotExist()
    }

    @Test
    fun `last row clears the floating button at font 2`() {
        val withMerchant = populated.copy(report = report().copy(merchants = listOf(MerchantTotal("Grab", 380_000))))
        show(withMerchant, fontScale = 2f)

        repeat(SWIPES) { rule.onNode(hasScrollAction()).performTouchInput { swipeUp() } }
        val lastRow = rule.onNodeWithText("Grab").getUnclippedBoundsInRoot()
        val fab = button(R.string.overview_add_expense).getUnclippedBoundsInRoot()

        val onePixel = with(rule.density) { 1.toDp() }
        assertTrue("the last row ends above the button", lastRow.bottom <= fab.top + onePixel)
    }

    @Test
    fun `month move dims the hero of the old month but not the floating button`() {
        lateinit var view: View
        var state by mutableStateOf(populated)
        rule.setContent {
            view = LocalView.current
            FinoteTheme { OverviewScreen(state = state, onIntent = {}) }
        }
        rule.waitForIdle()
        val cardBefore = pixelsOf(view, rule.onNodeWithText(text(R.string.overview_spent)))
        val fabBefore = fabPixel(view)

        // The month moved; the hero still belongs to the old one.
        state = populated.copy(isLoading = true, month = month.minusMonths(1))
        rule.waitForIdle()

        assertFalse(
            "the hero card is dimmed",
            cardBefore.contentEquals(pixelsOf(view, rule.onNodeWithText(text(R.string.overview_spent)))),
        )
        assertTrue(
            "the floating button is not dimmed",
            fabBefore == fabPixel(view),
        )
    }

    @Test
    fun `a report that arrived before its budget leaves the old hero on screen, dimmed`() {
        val october = month.minusMonths(1)
        val oldFigure = formatMoney(8_450_000, MoneyKind.Neutral, context.resources.configuration.locales[0])
        val newFigure = formatMoney(1_000_000, MoneyKind.Neutral, context.resources.configuration.locales[0])
        // October's report is in, its budget is not: the hero is still November's.
        show(populated.copy(month = october, report = report().copy(month = october, expense = 1_000_000)))

        assertTrue(rule.onAllNodesWithText(oldFigure, substring = true).fetchSemanticsNodes().isNotEmpty())
        rule.onAllNodesWithText(newFigure, substring = true).assertCountEquals(0)
    }

    @Test
    fun `a reload of the same month does not dim the hero`() {
        lateinit var view: View
        var state by mutableStateOf(populated)
        rule.setContent {
            view = LocalView.current
            FinoteTheme { OverviewScreen(state = state, onIntent = {}) }
        }
        rule.waitForIdle()
        val before = pixelsOf(view, rule.onNodeWithText(text(R.string.overview_spent)))

        // Same month, a reload: the hero is as fresh as before.
        state = populated.copy(isLoading = true)
        rule.waitForIdle()

        assertTrue(before.contentEquals(pixelsOf(view, rule.onNodeWithText(text(R.string.overview_spent)))))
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
}

private const val SWIPES = 6
private const val FAB_SAMPLE_INSET = 8

private fun heroOf(report: MonthReport) =
    HeroUi(report.month, report, BudgetUi.Loaded(total = null, attention = emptyList()))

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
