package io.github.toanhp123.finote.domain.report.service

import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.report.model.CategoryReport
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.domain.report.model.ReportInput
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CategoryReportsTest {
    private val month = YearMonth.of(2026, 11)
    private val today = LocalDate.of(2026, 11, 25)
    private var nextId = 0

    private val categories =
        listOf(category("food"), category("coffee", "food"), category("lunch", "food"), category("fun"))

    private fun category(
        id: String,
        parent: String? = null,
    ) = Category(id, id, null, "", 0, CategoryType.EXPENSE, parent, false, false, 0, 0, 0, null)

    private fun row(
        amount: Long,
        category: String?,
        type: TransactionType = TransactionType.EXPENSE,
        fee: Long = 0,
        at: String = "2026-11-15T05:00:00Z",
    ): Transaction =
        tx(type, amount, fee = fee, at = Instant.parse(at).toEpochMilli())
            .copy(id = "t${nextId++}", categoryId = category)

    private fun report(
        categoryId: String,
        vararg rows: Transaction,
    ): CategoryReport {
        val input = ReportInput(rows.toList(), emptySet(), categories, ZoneId.of("Asia/Ho_Chi_Minh"))
        return CategoryReports.of(input, categoryId, month, today)
    }

    @Test
    fun `rows, parts and the last month have one total`() {
        val r =
            report(
                "food",
                row(100_000, "food", fee = 1_000),
                row(300_000, "coffee"),
                row(200_000, "lunch"),
                row(5_000, "fun"),
                row(6_000, "unknown"),
                row(7_000, null),
            )
        assertEquals(600_000L, r.rows.total)
        assertEquals(3, r.rows.rows.size)
        assertEquals(MonthAmount(month, 600_000, true), r.months.last())
        assertEquals(
            listOf(CategoryPart("coffee", 300_000), CategoryPart("lunch", 200_000), CategoryPart("food", 100_000)),
            r.parts,
        )
    }

    @Test
    fun `a refund lowers its own part`() {
        val r =
            report(
                "food",
                row(200_000, "lunch"),
                row(300_000, "coffee"),
                row(100_000, "coffee", type = TransactionType.REFUND),
            )
        assertEquals(400_000L, r.rows.total)
        // A tie goes by id.
        assertEquals(listOf(CategoryPart("coffee", 200_000), CategoryPart("lunch", 200_000)), r.parts)
    }

    @Test
    fun `no parts when only the parent has entries`() {
        val r = report("food", row(100_000, "food"), row(5_000, "fun"))
        assertEquals(100_000L, r.rows.total)
        assertTrue(r.parts.isEmpty())
    }

    @Test
    fun `a month without the category is zero and keeps its rows flag`() {
        val r =
            report(
                "food",
                row(50_000, "coffee", at = "2026-08-03T05:00:00Z"),
                row(9_000, "fun", at = "2026-09-03T05:00:00Z"),
            )
        assertEquals(
            listOf(
                MonthAmount(YearMonth.of(2026, 8), 50_000, true),
                MonthAmount(YearMonth.of(2026, 9), 0, true),
                MonthAmount(YearMonth.of(2026, 10), 0, false),
                MonthAmount(month, 0, false),
            ),
            r.months,
        )
        assertTrue(r.rows.rows.isEmpty())
        assertTrue(r.parts.isEmpty())
    }

    @Test
    fun `a category that became a child has no rows, no parts and only zero months`() {
        val r =
            report(
                "coffee",
                row(50_000, "coffee", at = "2026-09-03T05:00:00Z"),
                row(300_000, "coffee"),
            )
        assertTrue(r.rows.rows.isEmpty())
        assertEquals(0L, r.rows.total)
        assertTrue(r.parts.isEmpty())
        assertEquals(listOf(0L, 0L, 0L), r.months.map { it.amount })
    }

    @Test
    fun `toString hides amounts`() {
        val r = report("food", row(123_456, "food"), row(654_321, "coffee"))
        val text = "$r ${r.parts}"
        assertFalse(text.contains("123456"))
        assertFalse(text.contains("654321"))
        assertFalse(text.contains("777777")) // the total
    }
}
