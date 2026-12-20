package io.github.toanhp123.finote.data.search.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.database.tag
import io.github.toanhp123.finote.data.database.tagRef
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.data.transaction.repository.LedgerWriter
import io.github.toanhp123.finote.domain.search.model.SearchCriteria
import io.github.toanhp123.finote.domain.search.service.SearchText
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class SearchRepositoryImplTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val db get() = dbRule.db
    private val search get() = SearchRepositoryImpl(db)

    @Before
    fun seedAccounts() =
        runTest {
            db.accountDao().insert(account(id = "acc-1"))
            db.accountDao().insert(account(id = "acc-2"))
        }

    /** Criteria the way the search screen builds them: [text] gives the match expression and the amount. */
    private fun criteria(
        text: String? = null,
        startInclusive: Long? = null,
        endExclusive: Long? = null,
        accountId: String? = null,
        categoryIds: Set<String> = emptySet(),
        tagIds: Set<String> = emptySet(),
    ) = SearchCriteria(
        matchExpression = text?.let(SearchText::matchExpression),
        amount = text?.let(SearchText::amountOf),
        startInclusive = startInclusive,
        endExclusive = endExclusive,
        accountId = accountId,
        categoryIds = categoryIds,
        tagIds = tagIds,
    )

    private suspend fun insertRow(
        id: String,
        merchant: String? = null,
        note: String = "",
        amount: Long = 150_000L,
        row: TransactionEntity = transaction(id = id),
    ) = db.transactionDao().insert(row.copy(merchantName = merchant, note = note, amount = amount))

    private suspend fun ids(criteria: SearchCriteria): List<String> =
        search.observeSearch(criteria).first().map { it.id }

    @Test
    fun `text finds by merchant and by note without accents`() =
        runTest {
            insertRow("pho", merchant = "Phở Thìn")
            insertRow("dien", note = "Điện lực")
            insertRow("other", merchant = "Highlands")

            assertEquals(listOf("pho"), ids(criteria("pho")))
            assertEquals(listOf("dien"), ids(criteria("dien luc")))
        }

    @Test
    fun `prefix finds Highlands by high`() =
        runTest {
            insertRow("coffee", merchant = "Highlands Coffee")
            insertRow("other", merchant = "Phở Thìn")

            assertEquals(listOf("coffee"), ids(criteria("high")))
        }

    @Test
    fun `all tokens must match`() =
        runTest {
            insertRow("bo", merchant = "Phở bò")
            insertRow("ga", merchant = "Phở gà")

            assertEquals(listOf("bo"), ids(criteria("pho bo")))
        }

    @Test
    fun `an amount query also matches the exact amount`() =
        runTest {
            insertRow("fifty", merchant = "Grab", amount = 50_000L)
            insertRow("big", merchant = "Grab", amount = 500_000L)

            assertEquals(listOf("fifty"), ids(criteria("50k")))
        }

    @Test
    fun `a row with no text is found by amount and by filters only`() =
        runTest {
            insertRow("blank", amount = 50_000L)

            assertEquals(listOf("blank"), ids(criteria("50k")))
            assertEquals(listOf("blank"), ids(criteria(accountId = "acc-1")))
            assertEquals(emptyList<String>(), ids(criteria("pho")))
        }

    @Test
    fun `filters with no text return the filtered rows`() =
        runTest {
            insertRow("a1-old", row = transaction(id = "a1-old", timestamp = 1_000L))
            insertRow("a1-new", row = transaction(id = "a1-new", timestamp = 5_000L))
            insertRow("a2", row = transaction(id = "a2", accountId = "acc-2", timestamp = 5_000L))

            assertEquals(listOf("a1-new", "a1-old"), ids(criteria(accountId = "acc-1")))
            assertEquals(
                listOf("a1-new"),
                ids(criteria(accountId = "acc-1", startInclusive = 2_000L, endExclusive = 6_000L)),
            )
            assertEquals(
                emptyList<String>(),
                ids(criteria(accountId = "acc-1", startInclusive = 5_000L, endExclusive = 5_000L)),
            )
        }

    @Test
    fun `account filter keeps a transfer into that account`() =
        runTest {
            insertRow("expense", row = transaction(id = "expense", accountId = "acc-1", timestamp = 1_000L))
            insertRow(
                "in",
                row =
                    transaction(
                        id = "in",
                        accountId = "acc-2",
                        toAccountId = "acc-1",
                        type = TransactionType.TRANSFER,
                        timestamp = 2_000L,
                    ),
            )
            insertRow("elsewhere", row = transaction(id = "elsewhere", accountId = "acc-2", timestamp = 3_000L))

            assertEquals(listOf("in", "expense"), ids(criteria(accountId = "acc-1")))
        }

    @Test
    fun `category filter matches the given ids only`() =
        runTest {
            listOf("cat-1", "cat-2", "cat-3").forEach { db.categoryDao().insert(category(id = it)) }
            insertRow("one", row = transaction(id = "one", categoryId = "cat-1", timestamp = 3_000L))
            insertRow("two", row = transaction(id = "two", categoryId = "cat-2", timestamp = 2_000L))
            insertRow("three", row = transaction(id = "three", categoryId = "cat-3", timestamp = 1_000L))
            insertRow("none", row = transaction(id = "none", timestamp = 500L))

            assertEquals(listOf("one", "two"), ids(criteria(categoryIds = setOf("cat-1", "cat-2"))))
        }

    @Test
    fun `a row with two selected tags shows once`() =
        runTest {
            db.tagDao().insert(tag(id = "tag-1"))
            db.tagDao().insert(tag(id = "tag-2"))
            insertRow("both")
            insertRow("untagged")
            db.tagDao().insertTagRefs(listOf(tagRef("both", "tag-1"), tagRef("both", "tag-2")))

            assertEquals(listOf("both"), ids(criteria(tagIds = setOf("tag-1", "tag-2"))))
        }

    @Test
    fun `soft-deleted rows are left out`() =
        runTest {
            insertRow("live", merchant = "Phở")
            insertRow("gone", merchant = "Phở", row = transaction(id = "gone").copy(deletedAt = 1L))

            assertEquals(listOf("live"), ids(criteria("pho")))
            assertEquals(listOf("live"), ids(criteria()))
        }

    @Test
    fun `an auto-paired transfer is found and its hidden origin rows are not`() =
        runTest {
            val now = 1_700_000_500_000L
            val original = transaction(id = "origin").copy(note = "chuyen tien")
            val partner = transaction(id = "partner", accountId = "acc-2").copy(note = "chuyen tien")
            val transfer =
                transaction(
                    id = "transfer",
                    accountId = "acc-1",
                    toAccountId = "acc-2",
                    type = TransactionType.TRANSFER,
                ).copy(note = "chuyen tien")
            db.transactionDao().insert(partner)
            val writer = LedgerWriter(db, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))

            db.storageWrite { writer.insertPaired(transfer.toDomain(), original.toDomain(), partner.toDomain(), now) }

            assertEquals(listOf("transfer"), ids(criteria("chuyen")))
        }

    @Test
    fun `results refresh when a note changes`() =
        runTest {
            insertRow("row")

            search.observeSearch(criteria("pho")).test {
                assertEquals(emptyList<String>(), awaitItem().map { it.id })

                db.transactionDao().update(checkNotNull(db.transactionDao().getById("row")).copy(note = "pho bo"))

                assertEquals(listOf("row"), awaitItem().map { it.id })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `results are ordered newest first with createdAt and id as tie breakers`() =
        runTest {
            fun row(
                id: String,
                timestamp: Long,
                createdAt: Long,
            ) = transaction(id = id, timestamp = timestamp).copy(createdAt = createdAt)
            insertRow("newest", row = row("newest", timestamp = 3_000L, createdAt = 1L))
            insertRow("b", row = row("b", timestamp = 2_000L, createdAt = 5L))
            insertRow("z", row = row("z", timestamp = 2_000L, createdAt = 5L))
            insertRow("older-created", row = row("older-created", timestamp = 2_000L, createdAt = 4L))

            assertEquals(listOf("newest", "z", "b", "older-created"), ids(criteria()))
        }

    @Test
    fun `user text with quotes, minus and star does not throw`() =
        runTest {
            insertRow("a", merchant = "a b")

            assertEquals(listOf("a"), ids(criteria("\"-*a")))
        }
}
