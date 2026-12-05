package io.github.toanhp123.finote.ui.budget.component

import android.content.Context
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class BudgetRowTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var opened = 0
    private var edited = 0

    private fun show(onEdit: (() -> Unit)?) {
        val status = BudgetStatus(testBudget("b", YearMonth.of(2026, 11)), 400, 0, 1_000, BudgetState.NORMAL, 40)
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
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

    @Test
    fun `tapping the card edge opens the budget`() {
        show(onEdit = null)

        // The left edge lies in the card padding, so only a clickable card (not its text column) takes it.
        rule.onNodeWithTag("card").performTouchInput { click(Offset(2f, centerY)) }

        assertEquals(1, opened)
    }

    @Test
    fun `tapping edit edits and does not open the budget`() {
        show(onEdit = { edited++ })

        rule.onNodeWithContentDescription(context.getString(R.string.budget_edit_cd, "Food")).performClick()

        assertEquals(1, edited)
        assertEquals(0, opened)
    }
}
