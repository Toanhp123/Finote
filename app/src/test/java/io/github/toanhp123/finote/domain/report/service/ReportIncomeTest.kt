package io.github.toanhp123.finote.domain.report.service

import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportInput
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class ReportIncomeTest {
    private val vn = ZoneId.of("Asia/Ho_Chi_Minh")
    private val month = YearMonth.of(2026, 11)
    private val today = LocalDate.of(2026, 11, 15)
    private val salary = listOf(category("salary"), category("salary-main", parent = "salary"))
    private var nextId = 0

    private fun category(
        id: String,
        parent: String? = null,
    ): Category = testCategory(id, id, CategoryType.INCOME, parent)

    private fun at(date: String) = Instant.parse("${date}T05:00:00Z").toEpochMilli()

    private fun row(
        type: TransactionType,
        amount: Long,
        category: String? = null,
        fee: Long = 0,
        date: String = "2026-11-10",
    ): Transaction = tx(type, amount, fee = fee, at = at(date)).copy(id = "t${nextId++}", categoryId = category)

    private fun income(
        amount: Long,
        category: String? = null,
        fee: Long = 0,
        date: String = "2026-11-10",
    ) = row(TransactionType.INCOME, amount, category, fee, date)

    private fun input(
        vararg rows: Transaction,
        categories: List<Category> = salary,
        ignored: Set<String> = emptySet(),
    ) = ReportInput(rows.toList(), ignored, categories, vn)

    private fun report(input: ReportInput) = ReportCalculator.monthReport(input, month, today)

    private fun rows(
        input: ReportInput,
        filter: ReportFilter,
    ) = ReportCalculator.rows(input, month, filter)

    private fun source(
        id: String,
        amount: Long,
    ) = BucketTotal(ReportFilter.IncomeByCategory(id), amount)

    private fun uncategorized(amount: Long) = BucketTotal(ReportFilter.UncategorizedIncome, amount)

    @Test
    fun `sources add up to the income`() {
        val r =
            report(
                input(
                    income(10_000_000, "salary-main"),
                    income(500_000, "salary"),
                    income(200_000),
                ),
            )

        assertEquals(listOf(source("salary", 10_500_000), uncategorized(200_000)), r.incomeReport.sources)
        assertEquals(10_700_000L, r.income)
    }

    @Test
    fun `a refund is not income`() {
        val data = input(row(TransactionType.REFUND, 50_000, "salary"))

        val r = report(data)

        assertEquals(emptyList<BucketTotal>(), r.incomeReport.sources)
        assertEquals(0L, r.income)
        assertEquals(0, rows(data, ReportFilter.IncomeByCategory("salary")).rows.size)
    }

    @Test
    fun `an income row with a fee counts its amount as income and its fee as spending`() {
        val data = input(income(1_000_000, "salary", fee = 1_100))

        val r = report(data)

        assertEquals(listOf(source("salary", 1_000_000)), r.incomeReport.sources)
        assertEquals(1_000_000L, r.income)
        assertEquals(listOf(BucketTotal(ReportFilter.TransferFees, 1_100)), r.buckets)
        assertEquals(1_000_000L, rows(data, ReportFilter.IncomeByCategory("salary")).total)
        assertEquals(1_100L, rows(data, ReportFilter.TransferFees).total)
    }

    @Test
    fun `deleted, excluded and ignored rows are not income`() {
        val data =
            input(
                income(1).copy(deletedAt = 1),
                income(2).copy(isExcludedFromAnalytics = true),
                income(3).copy(accountId = B),
                ignored = setOf(B),
            )

        val r = report(data)

        assertEquals(emptyList<BucketTotal>(), r.incomeReport.sources)
        assertEquals(0L, r.income)
        assertEquals(0, rows(data, ReportFilter.UncategorizedIncome).rows.size)
    }

    @Test
    fun `an unknown category is uncategorized income`() {
        val r = report(input(income(7_000, "gone")))

        assertEquals(listOf(uncategorized(7_000)), r.incomeReport.sources)
    }

    @Test
    fun `the rows of each source total its amount`() {
        val data =
            input(
                income(10_000_000, "salary-main"),
                income(500_000, "salary", date = "2026-11-12"),
                income(200_000),
                income(9, date = "2026-10-10"),
            )

        val byCategory = rows(data, ReportFilter.IncomeByCategory("salary"))
        val rest = rows(data, ReportFilter.UncategorizedIncome)

        assertEquals(10_500_000L, byCategory.total)
        assertEquals(listOf("t1", "t0"), byCategory.rows.map { it.transaction.id })
        assertEquals(200_000L, rest.total)
        assertEquals(listOf("t2"), rest.rows.map { it.transaction.id })
    }

    @Test
    fun `income rows are in no spending list and spending rows in no income list`() {
        val data =
            input(
                income(100, "salary"),
                income(200),
                row(TransactionType.EXPENSE, 30, "salary"),
                row(TransactionType.EXPENSE, 40),
            )

        fun ids(filter: ReportFilter) = rows(data, filter).rows.map { it.transaction.id }.toSet()

        assertEquals(setOf("t0"), ids(ReportFilter.IncomeByCategory("salary")))
        assertEquals(setOf("t1"), ids(ReportFilter.UncategorizedIncome))
        assertEquals(setOf("t2"), ids(ReportFilter.ByCategory("salary")))
        assertEquals(setOf("t3"), ids(ReportFilter.Uncategorized))
        assertEquals(setOf("t2", "t3"), ids(ReportFilter.AllSpending))
        assertEquals(
            listOf(ReportFilter.Uncategorized, ReportFilter.ByCategory("salary")),
            report(data).buckets.map { it.filter },
        )
    }

    @Test
    fun `last month counts the same days`() {
        val r =
            report(
                input(
                    income(150),
                    income(100, date = "2026-10-15"),
                    income(999, date = "2026-10-16"),
                ),
            )

        assertEquals(100L, r.incomeReport.lastMonth)
        assertEquals(50, r.incomeReport.percent)
    }

    @Test
    fun `a month compares with all of the one before it from its last day on`() {
        val paidOnTheLastDay = input(income(20, date = "2026-11-30"), income(20, date = "2026-10-31"))

        listOf(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 5)).forEach { day ->
            val r = ReportCalculator.monthReport(paidOnTheLastDay, month, day)

            assertEquals("on $day", 20L, r.incomeReport.lastMonth)
            assertEquals("on $day", 0, r.incomeReport.percent)
        }
    }

    @Test
    fun `the percent is null without a baseline`() {
        val none = report(input(income(150)))
        val tooSmall = report(input(income(Long.MAX_VALUE / 2), income(1, date = "2026-10-01")))

        assertEquals(0L, none.incomeReport.lastMonth)
        assertNull(none.incomeReport.percent)
        assertNull(tooSmall.incomeReport.percent)
    }

    @Test
    fun `two equal sources are ordered by id`() {
        val categories = listOf(category("z"), category("m"))

        val r = report(input(income(5), income(5, "z"), income(5, "m"), categories = categories))

        assertEquals(listOf(source("m", 5), source("z", 5), uncategorized(5)), r.incomeReport.sources)
    }
}
