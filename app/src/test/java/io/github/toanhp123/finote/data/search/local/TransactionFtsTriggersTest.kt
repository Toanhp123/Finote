package io.github.toanhp123.finote.data.search.local

import androidx.room3.useReaderConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.database.transaction
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionFtsTriggersTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val dao get() = dbRule.db.transactionDao()

    @Before
    fun seedAccount() = runTest { dbRule.db.accountDao().insert(account()) }

    private suspend fun insertRow(
        id: String,
        merchant: String?,
        note: String = "",
    ) = dao.insert(transaction(id = id).copy(merchantName = merchant, note = note))

    /** Ids the index finds for a raw `MATCH` query, sorted. */
    private suspend fun found(match: String): List<String> =
        dbRule.db.useReaderConnection { connection ->
            connection
                .usePrepared("SELECT transactionId FROM transaction_fts WHERE transaction_fts MATCH ?") { statement ->
                    statement.bindText(1, match)
                    buildList { while (statement.step()) add(statement.getText(0)) }
                }.sorted()
        }

    @Test
    fun `remove_diacritics 2 folds stacked Vietnamese marks`() =
        runTest {
            insertRow("pho", "Phở Thìn")
            insertRow("dien", "Điện lực")
            insertRow("duong", "Đường Láng")
            insertRow("cong", "Cộng cà phê")

            assertEquals(listOf("pho"), found("pho*"))
            assertEquals(listOf("dien"), found("dien*"))
            assertEquals(listOf("duong"), found("duong*"))
            assertEquals(listOf("cong"), found("cong*"))
        }

    @Test
    fun `insert indexes merchant and note`() =
        runTest {
            insertRow("nha", merchant = null, note = "tiền nhà")

            assertEquals(listOf("nha"), found("nha*"))
        }

    @Test
    fun `a row with no merchant and no note is indexed with an empty body`() =
        runTest {
            insertRow("empty", merchant = null, note = "")

            assertEquals(emptyList<String>(), found("a*"))
            assertEquals(1L, count("SELECT COUNT(*) FROM transaction_fts"))
        }

    @Test
    fun `update of the note drops the old text and finds the new`() =
        runTest {
            insertRow("tx-1", merchant = null, note = "tiền nhà")

            dao.update(dao.getById("tx-1")!!.copy(note = "cà phê"))

            assertEquals(emptyList<String>(), found("nha*"))
            assertEquals(listOf("tx-1"), found("phe*"))
            assertEquals(1L, count("SELECT COUNT(*) FROM transaction_fts"))
        }

    @Test
    fun `setCategory rewrite of merchantName is indexed`() =
        runTest {
            dbRule.db.categoryDao().insert(category(id = "cat-1"))
            insertRow("tx-1", merchant = "Highlands")

            dao.setCategory("tx-1", "cat-1", "Grab")

            assertEquals(listOf("tx-1"), found("grab*"))
            assertEquals(emptyList<String>(), found("high*"))
        }

    @Test
    fun `hard delete removes the index row`() =
        runTest {
            insertRow("tx-1", merchant = "Grab")

            dbRule.execSql("DELETE FROM transactions WHERE id = 'tx-1'")

            assertEquals(emptyList<String>(), found("grab*"))
            assertEquals(0L, count("SELECT COUNT(*) FROM transaction_fts"))
        }

    @Test
    fun `docid equals the transactions rowid`() =
        runTest {
            insertRow("tx-1", merchant = "Grab")
            insertRow("tx-2", merchant = "Highlands")
            dbRule.execSql("DELETE FROM transactions WHERE id = 'tx-1'")
            insertRow("tx-3", merchant = "Phở")

            assertEquals(
                2L,
                count("SELECT COUNT(*) FROM transactions t JOIN transaction_fts f ON f.transactionId = t.id"),
            )
            assertEquals(
                0L,
                count(
                    "SELECT COUNT(*) FROM transactions t JOIN transaction_fts f ON f.transactionId = t.id " +
                        "WHERE f.docid != t.rowid",
                ),
            )
        }

    @Test
    fun `a fresh database has the three triggers`() =
        runTest {
            val names =
                dbRule.db.useReaderConnection { connection ->
                    connection.usePrepared("SELECT name FROM sqlite_master WHERE type = 'trigger'") { statement ->
                        buildList { while (statement.step()) add(statement.getText(0)) }
                    }
                }

            assertEquals(listOf("transaction_fts_ad", "transaction_fts_ai", "transaction_fts_au"), names.sorted())
        }

    private suspend fun count(sql: String): Long =
        dbRule.db.useReaderConnection { connection ->
            connection.usePrepared(sql) { statement ->
                statement.step()
                statement.getLong(0)
            }
        }
}
