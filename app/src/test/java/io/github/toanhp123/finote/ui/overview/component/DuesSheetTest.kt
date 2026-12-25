package io.github.toanhp123.finote.ui.overview.component

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class DuesSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 11, 15)
    private var opened = 0

    private fun day(dayOfMonth: Int) = LocalDate.of(2026, 11, dayOfMonth)

    private fun bill(
        name: String,
        amount: Long,
        vararg dates: LocalDate,
    ) = DueBill(testPlan(id = name, name = name, amount = amount), dates.toList())

    private fun show(vararg bills: DueBill) =
        rule.setContent {
            FinoteTheme {
                DuesSheet(
                    dues = MonthDues(YearMonth.of(2026, 11), bills.toList()),
                    isVisible = true,
                    today = today,
                    onRecurring = { opened++ },
                    onDismiss = {},
                )
            }
        }

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun assertOnce(vararg texts: String) =
        texts.forEach { rule.onAllNodesWithText(it, useUnmergedTree = true).assertCountEquals(1) }

    @Test
    fun `rows add up to the total`() {
        show(bill("Rent", 3_000_000, day(20)), bill("Gym", 100_000, day(18), day(25)))

        assertOnce(context.getString(R.string.overview_dues_title), context.getString(R.string.overview_dues_total))
        assertOnce("Rent", "Gym", money(3_000_000), money(200_000), money(3_200_000))
    }

    @Test
    fun `one date shows it, several show a count, a late one says so`() {
        show(
            bill("Rent", 3_000_000, day(20)),
            bill("Gym", 100_000, day(18), day(22), day(25)),
            bill("Water", 90_000, day(10)),
            // Due today is not late.
            bill("Net", 220_000, today),
        )

        val times = context.resources.getQuantityString(R.plurals.overview_dues_times, 3, 3)
        assertOnce("20/11", times, "10/11", "15/11", context.getString(R.string.overview_dues_late))
    }

    @Test
    fun `the link opens the recurring page`() {
        show(bill("Rent", 3_000_000, day(20)))

        rule.onNodeWithText(context.getString(R.string.overview_open_recurring)).performClick()

        assertEquals(1, opened)
    }
}
