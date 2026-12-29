package io.github.toanhp123.finote.ui.analysis.component

import android.content.Context
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.PeriodChange
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class PaceCardTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 11, 15)

    // 3.000.000 over 30 days: on the 15th the budget pace is 1.500.000.
    private val available = 3_000_000L

    private fun pace(
        thisSoFar: Long,
        lastSoFar: Long? = 1_500_000,
        percent: Int? = 20,
    ) = Pace(
        percent = percent,
        thisMonth = List(DAY) { (it + 1) * thisSoFar / DAY },
        lastMonth = if (lastSoFar == null) emptyList() else List(DAY) { (it + 1) * lastSoFar / DAY },
    )

    private fun changeOf(pace: Pace) =
        pace.lastMonth.lastOrNull()?.let { PeriodChange(pace.thisMonth.last() - it, pace.percent) }

    private fun show(
        pace: Pace,
        isCurrentMonth: Boolean = true,
        budgetAvailable: Long? = available,
    ) = rule.setContent {
        FinoteTheme {
            PaceCard(
                pace = pace,
                change = changeOf(pace),
                dayCount = DAYS,
                hasFutureRows = false,
                isCurrentMonth = isCurrentMonth,
                today = today,
                budgetAvailable = budgetAvailable,
            )
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun assertShown(vararg texts: String) =
        texts.forEach { assertTrue(it, rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty()) }

    private fun assertGone(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }

    // Any chip: its description starts with the direction word.
    private fun chips(): SemanticsNodeInteractionCollection =
        rule.onAllNodes(
            hasContentDescription(text(R.string.delta_up_cd, "").trim(), substring = true) or
                hasContentDescription(text(R.string.delta_down_cd, "").trim(), substring = true) or
                hasContentDescription(text(R.string.delta_unchanged)),
        )

    @Test
    fun `faster than the budget pace says by how much`() {
        show(pace(thisSoFar = 1_800_000))

        assertShown(text(R.string.overview_pace_faster, money(300_000)))
        assertGone(text(R.string.overview_pace_up, 20))
    }

    @Test
    fun `slower than the budget pace says by how much`() {
        show(pace(thisSoFar = 1_000_000, percent = -33))

        assertShown(text(R.string.overview_pace_slower, money(500_000)))
        assertGone(text(R.string.overview_pace_down, 33))
    }

    @Test
    fun `within 1 percent of the budget pace is on pace`() {
        show(pace(thisSoFar = 1_520_000, percent = 1))

        assertShown(text(R.string.overview_pace_on))
    }

    @Test
    fun `a past month keeps the percent sentence`() {
        show(pace(thisSoFar = 1_800_000), isCurrentMonth = false)

        assertShown(text(R.string.overview_pace_up, 20))
        assertGone(text(R.string.overview_pace_on))
    }

    @Test
    fun `no total budget keeps the percent sentence and has no budget pace`() {
        show(pace(thisSoFar = 1_800_000), budgetAvailable = null)

        assertShown(text(R.string.overview_pace_up, 20))
        assertGone(text(R.string.overview_pace_legend_budget))
    }

    @Test
    fun `an empty budget keeps the percent sentence and has no budget pace`() {
        show(pace(thisSoFar = 1_800_000), budgetAvailable = 0)

        assertShown(text(R.string.overview_pace_up, 20))
        assertGone(text(R.string.overview_pace_legend_budget))
    }

    @Test
    fun `the budget pace legend shows with a positive available amount`() {
        show(pace(thisSoFar = 1_800_000))

        assertShown(text(R.string.overview_pace_legend_budget), text(R.string.overview_pace_legend_last))
    }

    @Test
    fun `the stat pair shows both amounts and the change chip`() {
        show(pace(thisSoFar = 1_800_000, lastSoFar = 1_500_000))

        assertShown(text(R.string.overview_same_period_last_month), money(1_800_000), money(1_500_000))
        // The legend and the stat label both read "this month".
        rule.onAllNodesWithText(text(R.string.overview_pace_legend_this)).assertCountEquals(2)
        rule.onAllNodes(hasContentDescription(money(300_000), substring = true)).assertCountEquals(1)
    }

    @Test
    fun `a fall in spending is a chip too`() {
        show(pace(thisSoFar = 1_000_000, lastSoFar = 1_500_000, percent = -33))

        rule.onAllNodes(hasContentDescription(money(500_000), substring = true)).assertCountEquals(1)
    }

    @Test
    fun `without last month the second figure is a dash and there is no chip`() {
        show(pace(thisSoFar = 1_800_000, lastSoFar = null, percent = null))

        rule.onNode(hasText(text(R.string.stat_no_value_cd)), useUnmergedTree = true).assertIsDisplayed()
        chips().assertCountEquals(0)
        assertShown(money(1_800_000))
    }

    @Test
    fun `day labels are 1, 15 and the last day`() {
        show(pace(thisSoFar = 1_800_000))

        listOf("1", "15", "30").forEach { rule.onNode(hasText(it), useUnmergedTree = true).assertExists() }
    }

    @Test
    fun `the future rows note still shows`() {
        rule.setContent {
            FinoteTheme {
                PaceCard(
                    pace = pace(1_800_000),
                    change = null,
                    dayCount = DAYS,
                    hasFutureRows = true,
                    isCurrentMonth = true,
                    today = today,
                    budgetAvailable = available,
                )
            }
        }

        rule.onNodeWithText(text(R.string.overview_pace_future_note)).assertIsDisplayed()
    }
}

private const val DAY = 15
private const val DAYS = 30
