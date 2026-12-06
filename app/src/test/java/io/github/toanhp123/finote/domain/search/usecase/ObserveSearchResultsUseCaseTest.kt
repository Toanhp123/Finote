package io.github.toanhp123.finote.domain.search.usecase

import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.report.model.IncomeExpense
import io.github.toanhp123.finote.domain.search.model.SearchFilter
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class ObserveSearchResultsUseCaseTest {
    private val repository = FakeSearchRepository()
    private val categories = FakeCategoryRepository()
    private val accounts = FakeAccountRepository()
    private val vn = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun useCase(now: String = "2026-11-04T03:00:00Z") =
        ObserveSearchResultsUseCase(repository, categories, accounts, Clock.fixed(Instant.parse(now), vn))

    private fun category(
        id: String,
        parent: String? = null,
        isHidden: Boolean = false,
    ) = Category(id, id, null, "", 0, CategoryType.EXPENSE, parent, false, isHidden, 0, 0, 0, null)

    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()

    @Test
    fun `empty filter returns an empty result without a query`() =
        runTest {
            val result = useCase()(SearchFilter()).first()

            assertEquals(emptyList<Any>(), result.days)
            assertEquals(IncomeExpense(0, 0), result.totals)
            assertTrue(repository.criteria.isEmpty())
        }

    @Test
    fun `punctuation-only text with no filter returns an empty result`() =
        runTest {
            val result = useCase()(SearchFilter(text = " ?! - ")).first()

            assertEquals(emptyList<Any>(), result.days)
            assertTrue(repository.criteria.isEmpty())
        }

    @Test
    fun `text maps to a match expression and its amount`() =
        runTest {
            useCase()(SearchFilter(text = "50k")).first()

            assertEquals("\"50k*\"", repository.criteria.single().matchExpression)
            assertEquals(50_000L, repository.criteria.single().amount)
        }

    @Test
    fun `a filter with no text sends no amount`() =
        runTest {
            useCase()(SearchFilter(text = "?", accountId = A)).first()

            assertEquals(null, repository.criteria.single().matchExpression)
            assertEquals(null, repository.criteria.single().amount)
        }

    @Test
    fun `this month maps to local midnight bounds`() =
        runTest {
            useCase()(SearchFilter(text = "a", time = SearchTime.THIS_MONTH)).first()

            val criteria = repository.criteria.single()
            assertEquals(ms("2026-10-31T17:00:00Z"), criteria.startInclusive)
            assertEquals(ms("2026-11-30T17:00:00Z"), criteria.endExclusive)
        }

    @Test
    fun `last month in January is December of the year before`() =
        runTest {
            useCase("2027-01-15T03:00:00Z")(SearchFilter(text = "a", time = SearchTime.LAST_MONTH)).first()

            val criteria = repository.criteria.single()
            assertEquals(ms("2026-11-30T17:00:00Z"), criteria.startInclusive)
            assertEquals(ms("2026-12-31T17:00:00Z"), criteria.endExclusive)
        }

    @Test
    fun `this year and all time map to bounds and nulls`() =
        runTest {
            useCase()(SearchFilter(text = "a", time = SearchTime.THIS_YEAR)).first()
            useCase()(SearchFilter(text = "a")).first()

            val (year, all) = repository.criteria
            assertEquals(ms("2025-12-31T17:00:00Z"), year.startInclusive)
            assertEquals(ms("2026-12-31T17:00:00Z"), year.endExclusive)
            assertEquals(null, all.startInclusive)
            assertEquals(null, all.endExclusive)
        }

    @Test
    fun `parent category also matches a hidden child`() =
        runTest {
            categories.stored["p"] = category("p")
            categories.stored["c"] = category("c", parent = "p", isHidden = true)
            categories.stored["x"] = category("x")

            useCase()(SearchFilter(categoryId = "p")).first()

            assertEquals(setOf("p", "c"), repository.criteria.single().categoryIds)
        }

    @Test
    fun `a leaf category and no category give their own sets`() =
        runTest {
            categories.stored["c"] = category("c", parent = "p")

            useCase()(SearchFilter(categoryId = "c")).first()
            useCase()(SearchFilter(text = "a")).first()

            assertEquals(listOf(setOf("c"), emptySet<String>()), repository.criteria.map { it.categoryIds })
        }

    @Test
    fun `rows of an ignored account are hidden with no account filter and kept with one`() =
        runTest {
            accounts.stored[A] = testAccount(A).copy(isIgnored = true)
            accounts.stored[B] = testAccount(B)
            repository.rows.value =
                listOf(
                    tx(TransactionType.EXPENSE, 10_000, account = A).copy(id = "a"),
                    tx(TransactionType.EXPENSE, 20_000, account = B).copy(id = "b"),
                )

            val all = useCase()(SearchFilter(text = "x")).first()
            val one = useCase()(SearchFilter(text = "x", accountId = A)).first()

            assertEquals(listOf("b"), all.days.flatMap { it.transactions }.map { it.id })
            assertEquals(listOf("a", "b"), one.days.flatMap { it.transactions }.map { it.id })
        }

    @Test
    fun `totals follow the account filter`() =
        runTest {
            repository.rows.value =
                listOf(
                    tx(TransactionType.TRANSFER, 1_000_000, fee = 3_000, account = A, to = B).copy(id = "t"),
                    tx(TransactionType.INCOME, 50_000, account = B).copy(id = "i"),
                )

            val forA = useCase()(SearchFilter(text = "x", accountId = A)).first()
            val forB = useCase()(SearchFilter(text = "x", accountId = B)).first()

            assertEquals(IncomeExpense(50_000, 3_000), forA.totals)
            assertEquals(IncomeExpense(50_000, 0), forB.totals)
        }

    @Test
    fun `toString hides the text and the money`() {
        assertEquals("SearchFilter(time=ALL)", SearchFilter(text = "secret").toString())
        assertEquals("IncomeExpense", IncomeExpense(7_654_321, 1).toString())
    }
}
