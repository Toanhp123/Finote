package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.isIncome
import io.github.toanhp123.finote.ui.overview.attentionCategory
import io.github.toanhp123.finote.ui.overview.attentionQuestion
import io.github.toanhp123.finote.ui.overview.attentionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AttentionRowTest {
    private val categories = List(4) { attentionCategory("c$it", "Name $it") }.associateBy { it.id }

    private fun rows(
        isCaptureOff: Boolean = false,
        questions: List<PeriodItem> = emptyList(),
        attention: List<BudgetStatus> = emptyList(),
        uncategorizedCount: Int = 0,
        incomeCount: Int = 0,
    ) = attentionRows(isCaptureOff, questions, attention, uncategorizedCount, incomeCount, categories)

    private fun statuses(count: Int) = List(count) { attentionStatus("c$it") }

    private fun ids(rows: List<AttentionRow>) =
        rows.map {
            when (it) {
                AttentionRow.CaptureOff -> "capture"
                is AttentionRow.Recurring -> "recurring"
                is AttentionRow.Budget -> it.category.id
                is AttentionRow.Uncategorized -> if (it.filter.isIncome) "income" else "uncategorized"
            }
        }

    @Test
    fun `each row alone`() {
        val questions = listOf(attentionQuestion())

        assertEquals(listOf("capture"), ids(rows(isCaptureOff = true)))
        assertEquals(listOf<AttentionRow>(AttentionRow.Recurring(questions)), rows(questions = questions))
        assertEquals(listOf("c0"), ids(rows(attention = statuses(1))))
        assertEquals(
            listOf<AttentionRow>(AttentionRow.Uncategorized(ReportFilter.Uncategorized, 2)),
            rows(uncategorizedCount = 2),
        )
        assertEquals(
            listOf<AttentionRow>(AttentionRow.Uncategorized(ReportFilter.UncategorizedIncome, 3)),
            rows(incomeCount = 3),
        )
    }

    @Test
    fun `nothing to flag is no row`() = assertTrue(rows().isEmpty())

    @Test
    fun `the budgets take what the other three leave, in order`() {
        val rows =
            rows(
                isCaptureOff = true,
                questions = listOf(attentionQuestion()),
                attention = statuses(3),
                uncategorizedCount = 9,
            )

        assertEquals(listOf("capture", "recurring", "c0", "uncategorized"), ids(rows))
    }

    @Test
    fun `at most 4 rows`() {
        assertEquals(listOf("c0", "c1", "c2", "c3"), ids(rows(attention = statuses(4))))
        val withUncategorized = rows(attention = statuses(4), uncategorizedCount = 1)

        assertEquals(listOf("c0", "c1", "c2", "uncategorized"), ids(withUncategorized))
    }

    @Test
    fun `the uncategorized row follows the categories`() {
        val rows = rows(attention = statuses(2), uncategorizedCount = 5)

        assertEquals(listOf("c0", "c1", "uncategorized"), ids(rows))
    }

    @Test
    fun `uncategorized income has its own row, and four other rows leave no budget`() {
        val rows = rows(attention = statuses(3), uncategorizedCount = 1, incomeCount = 2)
        val full = rows(true, listOf(attentionQuestion()), statuses(3), uncategorizedCount = 1, incomeCount = 2)

        assertEquals(listOf("c0", "c1", "uncategorized", "income"), ids(rows))
        assertEquals(listOf("capture", "recurring", "uncategorized", "income"), ids(full))
    }

    @Test
    fun `a budget whose category is missing or null is skipped`() {
        val noCategory = attentionStatus("c0").let { it.copy(budget = it.budget.copy(categoryId = null)) }
        val rows = rows(attention = listOf(attentionStatus("gone"), noCategory, attentionStatus("c1")))

        assertEquals(listOf("c1"), ids(rows))
        assertTrue(rows(attention = listOf(attentionStatus("gone"))).isEmpty())
    }

    @Test
    fun `the recurring row prints a count only`() {
        val row = AttentionRow.Recurring(listOf(attentionQuestion("Secret plan", amount = 246_813)))

        assertEquals("Recurring(count=1)", row.toString())
    }

    @Test
    fun `capture is off only for a usable account fed by a bank app`() {
        val cash = testAccount(id = "cash", type = AccountType.CASH)
        val bank = testAccount(id = "bank").copy(bankPackageName = "com.example.bank")

        assertTrue(isCaptureOff(isListenerOff = true, accounts = listOf(cash, bank)))
        assertFalse(isCaptureOff(isListenerOff = false, accounts = listOf(bank)))
        assertFalse(isCaptureOff(true, accounts = emptyList()))
        assertFalse(isCaptureOff(true, accounts = listOf(cash)))
        assertFalse(isCaptureOff(true, accounts = listOf(bank.copy(isIgnored = true))))
        assertFalse(isCaptureOff(true, accounts = listOf(bank.copy(isArchived = true))))
        assertFalse(isCaptureOff(true, accounts = null))
    }
}
