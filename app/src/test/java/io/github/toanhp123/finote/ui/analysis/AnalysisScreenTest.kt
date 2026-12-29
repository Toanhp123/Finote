package io.github.toanhp123.finote.ui.analysis

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.IncomeReport
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.component.display.fitFloor
import io.github.toanhp123.finote.ui.common.component.display.fitMaxLines
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.attentionCategory
import io.github.toanhp123.finote.ui.overview.attentionStatus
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
import java.util.Locale
import kotlin.math.abs

private val NOVEMBER = YearMonth.of(2026, 11)
private val OCTOBER = NOVEMBER.minusMonths(1)
private const val MILLION = 1_000_000L

// At the mdpi of these qualifiers a dp is a px; a caption line is 16sp.
private const val ONE_LINE_PX = 16f

// The step of TextAutoSize.StepBased.
private const val AUTO_SIZE_STEP = 0.25f

// Tall, so every block of the lazy list is composed and their order can be read.
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h2000dp")
class AnalysisScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val intents = mutableListOf<AnalysisIntent>()
    private val trend =
        listOf(
            TrendColumn(OCTOBER, income = 9 * MILLION, expense = 10 * MILLION, hasRows = true),
            TrendColumn(NOVEMBER, income = 12 * MILLION, expense = 5 * MILLION, hasRows = true),
        )

    private fun report(
        buckets: List<BucketTotal> = listOf(BucketTotal(ReportFilter.Uncategorized, 2 * MILLION)),
        merchants: List<MerchantTotal> = listOf(MerchantTotal("Shop", MILLION)),
    ) = MonthReport(
        month = NOVEMBER,
        income = 12 * MILLION,
        expense = 5 * MILLION,
        net = 7 * MILLION,
        buckets = buckets,
        merchants = merchants,
        expenseByCategory = emptyMap(),
        pace = Pace(percent = 20, thisMonth = listOf(1_800_000), lastMonth = listOf(1_500_000)),
        hasFutureRows = false,
        hasRows = true,
    )

    private val populated =
        AnalysisState(
            isLoading = false,
            month = NOVEMBER,
            currentMonth = NOVEMBER,
            today = LocalDate.of(2026, 11, 15),
            report = report(),
            budget = MonthBudget(NOVEMBER, attentionStatus("t")),
            trend = trend,
            netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000),
        )
    private val cashFlow = populated.copy(section = AnalysisSection.CASH_FLOW)
    private val income =
        populated.copy(
            section = AnalysisSection.INCOME,
            report =
                report().copy(
                    incomeReport =
                        IncomeReport(
                            sources =
                                listOf(
                                    BucketTotal(ReportFilter.IncomeByCategory("salary"), 10 * MILLION),
                                    BucketTotal(ReportFilter.UncategorizedIncome, 2 * MILLION),
                                ),
                            lastMonth = 10 * MILLION,
                            percent = 20,
                        ),
                ),
            categoriesById = mapOf("salary" to attentionCategory("salary", "Salary")),
        )
    private val emptyMonth =
        populated.copy(
            report = report(buckets = emptyList(), merchants = emptyList()).copy(hasRows = false),
        )

    private fun show(state: AnalysisState) =
        rule.setContent { FinoteTheme { AnalysisScreen(state = state, onIntent = { intents += it }) } }

    private fun text(id: Int) = context.getString(id)

    // The chip of a rise reads as "Tăng ...".
    private fun riseChips() =
        rule.onAllNodes(hasContentDescription(context.getString(R.string.delta_up_cd, "").trim(), substring = true))

    private fun assertShown(vararg ids: Int) =
        ids.forEach {
            assertTrue(text(it), rule.onAllNodesWithText(text(it)).fetchSemanticsNodes().isNotEmpty())
        }

    private fun assertGone(vararg ids: Int) = ids.forEach { rule.onAllNodesWithText(text(it)).assertCountEquals(0) }

    private fun topOf(id: Int) =
        rule
            .onAllNodesWithText(text(id))
            .onFirst()
            .fetchSemanticsNode()
            .boundsInRoot.top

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

    // Whether [label] is drawn differently once the month before [state]'s starts to load.
    private fun isRedrawnWhileLoading(
        state: AnalysisState,
        label: Int,
    ): Boolean {
        lateinit var view: View
        var shown by mutableStateOf(state)
        rule.setContent {
            view = LocalView.current
            FinoteTheme { AnalysisScreen(state = shown, onIntent = {}) }
        }
        rule.waitForIdle()
        val before = pixelsOf(view, rule.onNodeWithText(text(label)))

        shown = state.copy(isLoading = true, month = OCTOBER)
        rule.waitForIdle()

        return !before.contentEquals(pixelsOf(view, rule.onNodeWithText(text(label))))
    }

    private fun assertSwitcherAndSections() {
        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.analysis_section_spending)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.analysis_section_cash_flow)).assertIsDisplayed()
    }

    @Test
    fun `spending opens first with groups, pace and merchants in that order`() {
        show(populated)

        rule.onNodeWithText(text(R.string.analysis_section_spending)).assertIsSelected()
        val summary = topOf(R.string.analysis_average)
        val groups = topOf(R.string.overview_section_buckets)
        val pace = topOf(R.string.overview_pace_legend_this)
        val merchants = topOf(R.string.overview_section_merchants)
        assertTrue("$summary < $groups < $pace < $merchants", summary < groups && groups < pace && pace < merchants)
        assertShown(R.string.overview_pace_legend_budget)
        // The summary card and the pace card each show the month's change.
        riseChips().assertCountEquals(2)
        assertGone(R.string.overview_trend_title, R.string.overview_net_worth_today, R.string.analysis_empty)
    }

    @Test
    fun `cash flow shows the trend and net worth`() {
        show(cashFlow)

        assertShown(R.string.overview_trend_title, R.string.overview_net_worth_today)
        assertGone(R.string.overview_section_buckets, R.string.overview_section_merchants, R.string.analysis_average)
        assertTrue(topOf(R.string.analysis_net_so_far) < topOf(R.string.overview_trend_title))
        rule.onNodeWithText(text(R.string.overview_net_worth_today)).performClick()
        assertEquals(listOf<AnalysisIntent>(AnalysisIntent.NetWorthClicked), intents)
    }

    @Test
    fun `the section control asks for the other section`() {
        show(populated)

        rule.onNodeWithText(text(R.string.analysis_section_cash_flow)).performClick()

        val expected = AnalysisIntent.SectionSelected(AnalysisSection.CASH_FLOW)
        assertEquals(listOf<AnalysisIntent>(expected), intents)
    }

    @Test
    fun `the month switcher stays while loading and on an error`() {
        show(populated.copy(isLoading = false, hasError = true, report = null))

        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).performClick()

        assertEquals(listOf<AnalysisIntent>(AnalysisIntent.PreviousMonth), intents)
        assertSwitcherAndSections()
    }

    @Test
    fun `the first load shows the switcher, the sections and skeleton rows`() {
        show(populated.copy(isLoading = true, report = null))

        assertSwitcherAndSections()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(3)
    }

    @Test
    fun `a month without rows keeps the switcher and the sections, with the empty text`() {
        show(emptyMonth)

        assertSwitcherAndSections()
        assertShown(R.string.analysis_empty)
        assertGone(R.string.overview_section_buckets, R.string.overview_pace_legend_this, R.string.overview_spent)
    }

    @Test
    fun `an empty month still shows the trend and net worth in cash flow`() {
        show(emptyMonth.copy(section = AnalysisSection.CASH_FLOW))

        assertShown(R.string.analysis_empty, R.string.overview_trend_title, R.string.overview_net_worth_today)
        assertGone(R.string.analysis_net_so_far)
    }

    @Test
    fun `a loading month dims the old pace card`() {
        assertTrue(isRedrawnWhileLoading(populated, R.string.overview_pace_legend_budget))
    }

    @Test
    fun `a loading month does not dim the net worth card`() {
        assertFalse(isRedrawnWhileLoading(cashFlow, R.string.overview_net_worth_today))
    }

    @Test
    fun `a loading month shows skeleton rows, not the old month's empty text`() {
        show(emptyMonth.copy(isLoading = true, month = OCTOBER))

        assertGone(R.string.analysis_empty)
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(3)
    }

    @Test
    fun `cash flow keeps the trend and net worth while an empty month is left`() {
        show(emptyMonth.copy(section = AnalysisSection.CASH_FLOW, isLoading = true, month = OCTOBER))

        assertGone(R.string.analysis_empty)
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(3)
        assertShown(R.string.overview_trend_title, R.string.overview_net_worth_today)
    }

    @Test
    fun `error shows Retry and sends RetryClicked`() {
        show(populated.copy(hasError = true, report = null))

        assertShown(R.string.load_error)
        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf<AnalysisIntent>(AnalysisIntent.RetryClicked), intents)
    }

    @Test
    fun `a budget failure leaves the pace card without its budget line`() {
        show(populated.copy(budget = MonthBudget(NOVEMBER, total = null)))

        assertShown(R.string.overview_pace_legend_this)
        assertGone(R.string.overview_pace_legend_budget)
    }

    @Test
    fun `the budget of another month draws no budget line`() {
        show(populated.copy(budget = MonthBudget(OCTOBER, attentionStatus("t", OCTOBER))))

        assertGone(R.string.overview_pace_legend_budget)
    }

    @Test
    fun `future rows hide the pace chip`() {
        show(populated.copy(report = report().copy(hasFutureRows = true)))

        assertShown(R.string.overview_pace_future_note)
        riseChips().assertCountEquals(0)
    }

    // The rows of the spending list compare with last month only while the two periods are equal.
    @Test
    fun `future rows take the change chip off the bucket rows`() {
        val baseline = mapOf<ReportFilter, Long>(ReportFilter.Uncategorized to MILLION)
        var shown by mutableStateOf(populated.copy(report = report().copy(bucketsSamePeriodLastMonth = baseline)))
        rule.setContent { FinoteTheme { AnalysisScreen(state = shown, onIntent = {}) } }
        // The summary card's change and biggest rise, the bucket row and the pace card.
        riseChips().assertCountEquals(4)

        shown = shown.copy(report = shown.report?.copy(hasFutureRows = true))
        rule.waitForIdle()

        riseChips().assertCountEquals(0)
    }

    @Test
    fun `the pace card is past-month while the report lags the current month`() {
        // The month is the current one but the report on screen is still October's: no "today" verdict on it.
        val budget = MonthBudget(OCTOBER, attentionStatus("t", OCTOBER))
        show(populated.copy(isLoading = true, report = report().copy(month = OCTOBER), budget = budget))

        val percentLine = context.getString(R.string.overview_pace_up, 20)
        rule.onNodeWithText(percentLine).assertIsDisplayed()
    }

    @Test
    fun `the buckets block is hidden without a positive bucket`() {
        show(populated.copy(report = report(buckets = listOf(BucketTotal(ReportFilter.Uncategorized, 0)))))

        assertGone(R.string.overview_section_buckets)
    }

    @Test
    fun `the trend block is hidden with fewer than two months of rows`() {
        show(cashFlow.copy(trend = trend.take(1)))

        assertGone(R.string.overview_trend_title)
    }

    @Test
    fun `the trend keeps its place while it loads`() {
        var shown by mutableStateOf(cashFlow.copy(trend = null))
        rule.setContent { FinoteTheme { AnalysisScreen(state = shown, onIntent = {}) } }

        assertShown(R.string.overview_trend_title)
        val whileLoading = topOf(R.string.overview_net_worth_today)
        shown = cashFlow
        rule.waitForIdle()

        // The placeholder is as tall as the block, so what is under it stays, within one line of the reading.
        val moved = abs(topOf(R.string.overview_net_worth_today) - whileLoading)
        assertTrue("moved by $moved px", moved <= ONE_LINE_PX)
    }

    @Test
    fun `a trend column selects its month`() {
        show(cashFlow)

        val locale = context.resources.configuration.locales[0]
        val october = formatMonthYear(OCTOBER, locale)
        val net = formatMoney(MILLION, MoneyKind.Neutral, locale)
        val description = context.getString(R.string.overview_trend_column_negative_cd, october, net)
        rule.onNodeWithContentDescription(description).performClick()

        assertEquals(listOf<AnalysisIntent>(AnalysisIntent.ColumnSelected(OCTOBER)), intents)
    }

    @Test
    fun `income shows its summary, sources and months in order`() {
        show(income)

        rule.onNodeWithText(text(R.string.analysis_section_income)).assertIsSelected()
        val summary = topOf(R.string.analysis_received)
        val sources = topOf(R.string.analysis_sources)
        val months = topOf(R.string.analysis_income_months)
        assertTrue("$summary < $sources < $months", summary < sources && sources < months)
        // The summary's chip only: no source row compares.
        riseChips().assertCountEquals(1)
        assertGone(R.string.overview_section_buckets, R.string.overview_pace_legend_this, R.string.analysis_net_so_far)
    }

    @Test
    fun `the income months draw the income and a column selects its month`() {
        show(income)
        val locale = context.resources.configuration.locales[0]

        fun reading(
            month: YearMonth,
            amount: Long,
        ) = context.getString(
            R.string.months_reading,
            formatMonthYear(month, locale),
            formatMoney(amount, MoneyKind.Income, locale),
        )

        val average = formatMoney(9 * MILLION, MoneyKind.Income, locale)
        rule.onNodeWithText(context.getString(R.string.months_average, average)).assertExists()
        rule.onNodeWithText(reading(NOVEMBER, 12 * MILLION)).assertExists()
        rule.onNodeWithContentDescription(reading(OCTOBER, 9 * MILLION)).performClick()

        assertEquals(listOf<AnalysisIntent>(AnalysisIntent.ColumnSelected(OCTOBER)), intents)
    }

    @Test
    fun `a source opens its list`() {
        show(income)

        rule.onNodeWithText("Salary").performClick()

        val expected = AnalysisIntent.BucketClicked(ReportFilter.IncomeByCategory("salary"))
        assertEquals(listOf<AnalysisIntent>(expected), intents)
    }

    @Test
    fun `sources fold to three and ask to toggle`() {
        val sources = List(5) { BucketTotal(ReportFilter.IncomeByCategory("s$it"), (5 - it) * MILLION) }
        show(income.copy(report = report().copy(incomeReport = IncomeReport(sources))))

        rule.onNodeWithText("Xem thêm 2").performClick()

        assertEquals(listOf<AnalysisIntent>(AnalysisIntent.ToggleSources), intents)
    }

    @Test
    fun `a month with no row keeps the income months`() {
        show(emptyMonth.copy(section = AnalysisSection.INCOME))

        assertShown(R.string.analysis_empty, R.string.analysis_income_months)
        assertGone(R.string.analysis_received, R.string.analysis_sources)
    }

    @Test
    fun `the income months keep their place while they load and go when the trend fails`() {
        var shown by mutableStateOf(income.copy(trend = null))
        rule.setContent { FinoteTheme { AnalysisScreen(state = shown, onIntent = {}) } }
        assertShown(R.string.analysis_income_months)

        shown = income.copy(trend = emptyList())
        rule.waitForIdle()

        assertGone(R.string.analysis_income_months)
    }

    @Test
    fun `three sections at font 2 on 360dp show their whole label`() {
        lateinit var measurer: TextMeasurer
        var locale by mutableStateOf("vi")
        var localized = context
        rule.setContent {
            measurer = rememberTextMeasurer()
            val configuration =
                Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag(locale)) }
            localized = LocalContext.current.createConfigurationContext(configuration)
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
                LocalContext provides localized,
                LocalConfiguration provides configuration,
                LocalResources provides localized.resources,
            ) {
                FinoteTheme { AnalysisScreen(state = income, onIntent = {}) }
            }
        }

        for (tag in listOf("vi", "en", "ja", "zh-CN")) {
            locale = tag
            rule.waitForIdle()
            listOf(
                R.string.analysis_section_spending,
                R.string.analysis_section_income,
                R.string.analysis_section_cash_flow,
            ).forEach { assertWholeAtSomeSize(measurer, localized.getString(it), tag) }
        }
    }

    // With autoSize the node reports the largest size it tried, so measure each smaller step down to the floor.
    private fun assertWholeAtSomeSize(
        measurer: TextMeasurer,
        label: String,
        tag: String,
    ) {
        // The section control is the first thing on the list, so its label comes before a same word under it.
        val node = rule.onAllNodesWithText(label).onFirst().fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!(results)
        val input = results.single().layoutInput
        assertEquals(2f, input.density.fontScale)
        val floor = fitFloor(input.style.fontSize, input.density.fontScale)
        val drawn =
            generateSequence(input.style.fontSize.value) { it - AUTO_SIZE_STEP }
                .takeWhile { it >= floor.value }
                .map { size ->
                    measurer.measure(
                        text = label,
                        // Semi-bold is the selected section's weight, the widest one.
                        style = input.style.copy(fontSize = size.sp, fontWeight = FontWeight.SemiBold),
                        overflow = TextOverflow.Ellipsis,
                        maxLines = fitMaxLines(label, 2),
                        constraints = Constraints(maxWidth = input.constraints.maxWidth),
                        // The node's own: the measurer sits outside the font scale override.
                        density = input.density,
                    )
                }.firstOrNull { !it.hasVisualOverflow }
        requireNotNull(drawn) { "'$label' ($tag) is cut even at $floor" }
        val breaks = (0 until drawn.lineCount - 1).map { label[drawn.getLineEnd(it) - 1] }
        assertTrue("'$label' ($tag) breaks inside a word", breaks.all { it == ' ' })
    }

    @Test
    fun `merchants fold to three and ask to toggle`() {
        val merchants = List(5) { MerchantTotal("Shop $it", (5 - it) * 100_000L) }
        show(populated.copy(report = report(merchants = merchants)))

        rule.onAllNodesWithText("Shop 3").assertCountEquals(0)
        rule.onNodeWithText("Xem thêm 2").performClick()

        assertEquals(listOf<AnalysisIntent>(AnalysisIntent.ToggleMerchants), intents)
    }
}
