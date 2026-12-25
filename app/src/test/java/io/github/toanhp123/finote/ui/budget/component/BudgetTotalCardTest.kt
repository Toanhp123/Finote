package io.github.toanhp123.finote.ui.budget.component

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.ui.common.component.textLayout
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
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class BudgetTotalCardTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val today = LocalDate.of(2026, 11, 15)

    // 600.000 left over the 16 days from 15 November to the 30th, today included.
    private val perDay = 37_500L

    private fun status(
        spent: Long,
        state: BudgetState = BudgetState.NORMAL,
    ) = BudgetStatus(testBudget("t", YearMonth.of(2026, 11)), spent, 0, 1_000_000, state, percent = null)

    private var warning = Color.Unspecified

    private fun show(
        status: BudgetStatus,
        isCurrentMonth: Boolean = true,
    ) {
        rule.setContent {
            FinoteTheme {
                warning = FinoteTheme.colors.warning.color
                BudgetTotalCard(status = status, today = today, isCurrentMonth = isCurrentMonth, onClick = {})
            }
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun assertShown(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(1) }

    private fun assertGone(vararg texts: String) = texts.forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }

    @Test
    fun `normal says remaining and what is left`() {
        show(status(spent = 400_000))

        assertShown(text(R.string.budget_left_label), money(600_000))
        assertGone(text(R.string.budget_word_over), text(R.string.budget_word_used_up))
    }

    @Test
    fun `warning says almost out with what is left`() {
        show(status(spent = 850_000, state = BudgetState.WARNING))

        assertShown(text(R.string.budget_left_label), text(R.string.budget_word_near), money(150_000))
        // The word never leaves its color: warning, not the plain text color.
        assertEquals(
            warning,
            rule
                .textLayout(text(R.string.budget_word_near), useUnmergedTree = true)
                .layoutInput.style.color,
        )
    }

    @Test
    fun `over says over and by how much`() {
        show(status(spent = 1_500_000, state = BudgetState.OVER))

        assertShown(text(R.string.budget_left_label), text(R.string.budget_word_over), money(-500_000))
    }

    @Test
    fun `used up says used up with zero`() {
        show(status(spent = 1_000_000, state = BudgetState.OVER))

        assertShown(text(R.string.budget_left_label), text(R.string.budget_word_used_up), money(0))
        assertGone(text(R.string.budget_word_over))
    }

    @Test
    fun `spent over available is on the card`() {
        show(status(spent = 400_000))

        assertShown("${text(R.string.budget_spent)} ${money(400_000)} / ${money(1_000_000)}")
    }

    @Test
    fun `the pencil adds no height to the card`() {
        var onEdit by mutableStateOf<(() -> Unit)?>(null)
        rule.setContent {
            FinoteTheme {
                BudgetTotalCard(status(spent = 400_000), today, isCurrentMonth = true, onClick = {}, onEdit = onEdit)
            }
        }
        val height = rule.onRoot().getBoundsInRoot().height
        onEdit = {}
        rule.waitForIdle()

        assertEquals(height, rule.onRoot().getBoundsInRoot().height)
    }

    @Test
    fun `per day shows in the current month`() {
        show(status(spent = 400_000))

        assertShown(context.getString(R.string.budget_per_day_line, money(perDay)))
    }

    @Test
    fun `per day is hidden in another month`() {
        show(status(spent = 400_000), isCurrentMonth = false)

        assertGone(context.getString(R.string.budget_per_day_line, money(perDay)))
    }
}
