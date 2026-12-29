package io.github.toanhp123.finote.ui.analysis.component

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.attentionCategory
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// The color attentionCategory gives every category: the bar's segments are the only place it fills a run of pixels.
private const val SWATCH = 0xFFE53935.toInt()
private const val STEP = 1_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class BucketListTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val names = listOf("Alpha", "Bravo", "Charlie", "Delta", "Echo")
    private val categories = names.mapIndexed { i, name -> attentionCategory("c$i", name) }.associateBy { it.id }
    private val opened = mutableListOf<ReportFilter>()
    private var toggles = 0
    private lateinit var view: View

    private fun filter(i: Int): ReportFilter = ReportFilter.ByCategory("c$i")

    private fun buckets(vararg amounts: Long) = amounts.mapIndexed { i, amount -> BucketTotal(filter(i), amount) }

    // 820 of 1.000 in the top three.
    private val five = buckets(400 * STEP, 250 * STEP, 170 * STEP, 100 * STEP, 80 * STEP)

    private fun show(
        buckets: List<BucketTotal>,
        lastMonth: Map<ReportFilter, Long> = emptyMap(),
        isExpanded: Boolean = false,
    ) = rule.setContent {
        view = LocalView.current
        FinoteTheme {
            BucketList(
                title = text(R.string.overview_section_buckets),
                shareBarDescription = text(R.string.overview_share_bar_cd),
                buckets = buckets,
                categoriesById = categories,
                isExpanded = isExpanded,
                onToggle = { toggles++ },
                onBucketClick = { opened += it },
                samePeriodLastMonth = lastMonth,
            )
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun chips(prefix: String) = rule.onAllNodes(hasContentDescription(prefix, substring = true))

    // The runs of the swatch color along the middle of the bar: one per drawn segment, the gaps between them.
    private fun segmentCount(): Int {
        rule.waitForIdle()
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val bar = rule.onNodeWithContentDescription(text(R.string.overview_share_bar_cd))
        val bounds = bar.fetchSemanticsNode().boundsInRoot
        var runs = 0
        var isInRun = false
        for (x in bounds.left.toInt() until bounds.right.toInt()) {
            val isSwatch = bitmap.getPixel(x, bounds.center.y.toInt()) == SWATCH
            if (isSwatch && !isInRun) runs++
            isInRun = isSwatch
        }
        return runs
    }

    @Test
    fun `collapsed it shows three rows and counts the rest in view all`() {
        show(five)

        names.take(3).forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        names.drop(3).forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }
        rule.onNodeWithText("Xem thêm 2").assertIsDisplayed()
    }

    @Test
    fun `view all asks to toggle`() {
        show(five)

        rule.onNodeWithText("Xem thêm 2").performClick()

        assertEquals(1, toggles)
    }

    @Test
    fun `expanded it shows every row and a collapse action`() {
        show(five, isExpanded = true)

        names.forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onNodeWithText(text(R.string.action_collapse)).assertIsDisplayed()
    }

    @Test
    fun `three buckets have no view all action`() {
        show(five.take(3))

        rule.onAllNodesWithText("Xem thêm", substring = true).assertCountEquals(0)
    }

    @Test
    fun `a row opens its bucket`() {
        show(five)

        rule.onNodeWithText("Bravo").performClick()

        assertEquals(listOf(filter(1)), opened)
    }

    @Test
    fun `caption names the count and the share of the top three`() {
        show(five)

        rule.onNodeWithText("5 nhóm, 3 nhóm đầu chiếm 82%").assertIsDisplayed()
    }

    @Test
    fun `caption of three or fewer groups is the count alone`() {
        show(five.take(2))
        rule.onNodeWithText("2 nhóm").assertIsDisplayed()
    }

    @Test
    fun `income counts sources, not groups`() {
        show(
            five.map {
                BucketTotal(ReportFilter.IncomeByCategory((it.filter as ReportFilter.ByCategory).categoryId), it.amount)
            },
        )

        rule.onNodeWithText("5 nguồn, 3 nguồn đầu chiếm 82%").assertIsDisplayed()
    }

    @Test
    fun `a bucket at zero or below is not counted`() {
        show(five + BucketTotal(ReportFilter.Uncategorized, -5 * STEP))

        rule.onNodeWithText("5 nhóm, 3 nhóm đầu chiếm 82%").assertIsDisplayed()
    }

    @Test
    fun `each row shows its share`() {
        show(five)

        rule.onNodeWithText("40%").assertIsDisplayed()
        rule.onNodeWithText("25%").assertIsDisplayed()
        rule.onNodeWithText("17%").assertIsDisplayed()
    }

    @Test
    fun `the bar has one segment per positive bucket`() {
        show(five + BucketTotal(ReportFilter.Uncategorized, -5 * STEP), isExpanded = true)

        assertEquals(5, segmentCount())
    }

    @Test
    fun `a zero bucket draws no segment`() {
        show(buckets(3 * STEP, 0, 1 * STEP))

        assertEquals(2, segmentCount())
    }

    @Test
    fun `a chip shows each change against the same period of last month`() {
        // Alpha spent 100.000 more, Bravo 50.000 less, Charlie the same; Delta and Echo had nothing then.
        val last = mapOf(filter(0) to 300 * STEP, filter(1) to 300 * STEP, filter(2) to 170 * STEP)
        show(five, lastMonth = last, isExpanded = true)

        chips("Tăng").assertCountEquals(1)
        chips("Giảm").assertCountEquals(1)
        chips(text(R.string.delta_unchanged)).assertCountEquals(1)
    }

    @Test
    fun `a bucket that was zero last month still gets a chip`() {
        show(five, lastMonth = mapOf(filter(0) to 0L))

        chips("Tăng").assertCountEquals(1)
    }

    @Test
    fun `no baseline means no chip in any row`() {
        show(five)

        chips("Tăng").assertCountEquals(0)
        chips("Giảm").assertCountEquals(0)
        chips(text(R.string.delta_unchanged)).assertCountEquals(0)
    }

    @Test
    fun `income rows draw a plus and no change chip`() {
        val salary = BucketTotal(ReportFilter.IncomeByCategory("c0"), 18_000 * STEP)
        show(listOf(salary, BucketTotal(ReportFilter.UncategorizedIncome, 2_000 * STEP)))

        val locale = context.resources.configuration.locales[0]
        rule.onNodeWithText(formatMoney(18_000 * STEP, MoneyKind.Income, locale)).assertIsDisplayed()
        rule.onNodeWithText("Alpha").assertIsDisplayed()
        rule.onNodeWithText(text(R.string.transactions_uncategorized)).assertIsDisplayed()
        rule.onNodeWithText("90%").assertIsDisplayed()
        rule.onNodeWithText("2 nguồn").assertIsDisplayed()
        chips("Tăng").assertCountEquals(0)
        chips("Giảm").assertCountEquals(0)
    }

    @Test
    fun `no positive bucket hides the block`() {
        show(buckets(0, -5 * STEP))

        rule.onAllNodesWithText(text(R.string.overview_section_buckets)).assertCountEquals(0)
    }

    // A description on the row would make TalkBack read the change alone, without the group and its amount.
    @Test
    fun `the change chip does not take over the row's text`() {
        show(five, lastMonth = mapOf(filter(0) to 300 * STEP))
        chips("Tăng").assertCountEquals(1)
        rule.onNode(hasText("Alpha") and hasClickAction()).assert(
            SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription),
        )
    }
}
