package io.github.toanhp123.finote.ui.analysis.component

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.analysis.AnalysisIntent
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

private const val DAYS = 10

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class SpendingSummaryCardTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val intents = mutableListOf<AnalysisIntent>()
    private val food = ReportFilter.ByCategory("cat-1")

    // 2.000.000 in 10 days, 1.500.000 last month: up 500.000; Food rose 300.000; 200.000 a day.
    private fun report(
        expense: Long = 2_000_000,
        spentByDay: Long = 200_000,
        baseline: Map<ReportFilter, Long> = mapOf(food to 1_200_000L),
    ) = MonthReport(
        month = YearMonth.of(2026, 11),
        income = 0,
        expense = expense,
        net = -expense,
        buckets = listOf(BucketTotal(food, 1_500_000)),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace =
            Pace(
                percent = 33,
                thisMonth = List(DAYS) { (it + 1) * spentByDay },
                lastMonth = listOf(1_500_000),
            ),
        hasFutureRows = false,
        bucketsSamePeriodLastMonth = baseline,
        hasRows = true,
    )

    private fun show(
        report: MonthReport,
        fontScale: Float = 1f,
    ) = rule.setContent {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
            FinoteTheme {
                SpendingSummaryCard(
                    report = report,
                    categoriesById = mapOf("cat-1" to testCategory("cat-1")),
                    onIntent = { intents += it },
                )
            }
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun assertShown(vararg texts: String) =
        texts.forEach { assertTrue(it, rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty()) }

    private fun assertGone(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }

    // A chip reads its direction and amount in its own description.
    private fun chipsOf(amount: Long) = rule.onAllNodes(hasContentDescription(money(amount), substring = true))

    @Test
    fun `shows spent, its change, the biggest rise and the average`() {
        show(report())

        assertShown(text(R.string.overview_spent), money(2_000_000))
        chipsOf(500_000).assertCountEquals(1)
        assertShown(text(R.string.analysis_biggest_rise), "Food")
        chipsOf(300_000).assertCountEquals(1)
        assertShown(text(R.string.analysis_average), money(200_000))
    }

    @Test
    fun `the rise opens its group`() {
        show(report())

        rule.onNodeWithText("Food").performClick()

        assertEquals(listOf<AnalysisIntent>(AnalysisIntent.BucketClicked(food)), intents)
    }

    @Test
    fun `the rise and the average are hidden when there is none`() {
        show(report(expense = 0, spentByDay = 0, baseline = emptyMap()))

        assertShown(text(R.string.overview_spent), money(0))
        assertGone(text(R.string.analysis_biggest_rise), "Food", text(R.string.analysis_average))
    }

    @Test
    fun `refunds above spending read in their own words`() {
        show(report(expense = -300_000, spentByDay = -30_000, baseline = emptyMap()))

        assertShown(text(R.string.overview_spent_refund), money(300_000))
        assertGone(text(R.string.overview_spent), money(-300_000), text(R.string.analysis_average))
    }

    @Test
    fun `a long average stays whole at a large font`() {
        show(report(expense = 999_999_999_990, spentByDay = 99_999_999_999), fontScale = 2f)

        val average = rule.textLayout(money(99_999_999_999), useUnmergedTree = true)
        assertFalse(average.hasVisualOverflow)
    }
}
