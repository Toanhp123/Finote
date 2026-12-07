package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionDay
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionDaysTest {
    @get:Rule
    val rule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 5)

    private fun tx(id: String) =
        Transaction(
            id = id,
            amount = 1_000,
            feeAmount = 0,
            type = TransactionType.EXPENSE,
            adjustmentDirection = null,
            accountId = "acc",
            toAccountId = null,
            timestamp = 0,
            deletedAt = null,
            createdAt = 0,
            updatedAt = 0,
        )

    private val days =
        listOf(
            TransactionDay(today, -3_000, listOf(tx("a"), tx("b"), tx("c"))),
            TransactionDay(today.minusDays(1), -1_000, listOf(tx("d"))),
        )

    private fun show() {
        rule.setContent {
            FinoteTheme {
                LazyColumn {
                    transactionDays(days, today, showNet = true) { Text(it.id) }
                }
            }
        }
    }

    @Test
    fun `one header per day`() {
        show()

        rule.onAllNodes(isHeading()).assertCountEquals(2)
    }

    @Test
    fun `every transaction is a row`() {
        show()

        listOf("a", "b", "c", "d").forEach { rule.onNodeWithText(it).assertExists() }
    }

    @Test
    fun `a day's rows are divided, the last is not`() {
        show()

        // Day one has three rows and so two dividers; day two has one row and none.
        rule.onAllNodesWithTag("finoteListDivider").assertCountEquals(2)
    }
}
