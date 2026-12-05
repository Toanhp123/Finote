package io.github.toanhp123.finote.ui.overview

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class OverviewScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val month = YearMonth.of(2026, 11)
    private val start = OverviewState(month = month, currentMonth = month)

    private fun show(state: OverviewState) =
        rule.setContent { FinoteTheme(dynamicColor = false) { OverviewScreen(state = state, onIntent = {}) } }

    @Test
    fun `before the first answer neither the month header nor the empty state shows`() {
        show(start)

        rule.onNodeWithContentDescription(context.getString(R.string.overview_month_prev_cd)).assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.transactions_empty)).assertDoesNotExist()
    }

    @Test
    fun `a fresh install shows the empty state without the month header`() {
        show(start.copy(isLoading = false, hasTransactions = false, netWorth = NetWorthCardUi.Hidden))

        rule.onNodeWithText(context.getString(R.string.transactions_empty)).assertIsDisplayed()
        rule.onNodeWithContentDescription(context.getString(R.string.overview_month_prev_cd)).assertDoesNotExist()
    }

    @Test
    fun `an error before the first answer still offers retry`() {
        show(start.copy(isLoading = false, hasError = true))

        rule.onNodeWithText(context.getString(R.string.action_retry)).assertIsDisplayed()
    }
}
