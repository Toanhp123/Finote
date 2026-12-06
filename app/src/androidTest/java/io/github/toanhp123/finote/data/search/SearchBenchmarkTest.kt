package io.github.toanhp123.finote.data.search

import android.content.Context
import android.util.Log
import androidx.room3.withWriteTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.toanhp123.finote.data.account.local.entity.AccountEntity
import io.github.toanhp123.finote.data.database.FinoteDatabase
import io.github.toanhp123.finote.data.database.createFinoteDatabase
import io.github.toanhp123.finote.data.search.repository.SearchRepositoryImpl
import io.github.toanhp123.finote.data.security.DatabaseKeyStore
import io.github.toanhp123.finote.data.security.KeystoreKeyCipher
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.search.model.SearchCriteria
import io.github.toanhp123.finote.domain.search.service.SearchText
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

/**
 * Times the search query over 50,000 rows on a real SQLCipher file. It asserts nothing about time: read the median in
 * Logcat under `SearchBenchmark`. It is not in `qualityGate`; run it on a device when the search query changes.
 */
@RunWith(AndroidJUnit4::class)
class SearchBenchmarkTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock: Clock = Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC)

    // Its own file, prefs and alias, so the cleanup never touches the installed app's key or database.
    private fun keyStore() = DatabaseKeyStore(context, KeystoreKeyCipher(TEST_ALIAS), DB_NAME, PREFS_NAME)

    // Also before: a killed run skips @After and leaves its seeded file behind.
    @Before
    @After
    fun cleanUp() {
        context.deleteDatabase(DB_NAME)
        context.deleteSharedPreferences(PREFS_NAME)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(TEST_ALIAS)
    }

    private fun account() =
        AccountEntity(
            id = ACCOUNT_ID,
            name = "Bench account",
            nameKey = null,
            type = AccountType.BANK,
            initialBalance = 0L,
            currentBalance = 0L,
            currency = "VND",
            icon = "account_balance",
            color = 0,
            sortOrder = 0,
            isExcludedFromNetWorth = false,
            isArchived = false,
            isIgnored = false,
            isInitialized = true,
            createdAt = 1L,
            updatedAt = 1L,
            deletedAt = null,
            bankPackageName = null,
            mergedIntoId = null,
        )

    private fun row(
        index: Int,
        random: Random,
    ): TransactionEntity {
        fun words(count: Int) = List(count) { WORDS[random.nextInt(WORDS.size)] }.joinToString(" ")
        return TransactionEntity(
            id = "bench-$index",
            amount = random.nextLong(1_000L, 5_000_000L),
            feeAmount = 0L,
            type = TransactionType.EXPENSE,
            adjustmentDirection = null,
            accountId = ACCOUNT_ID,
            toAccountId = null,
            categoryId = null,
            timestamp = BASE_TIME + index * MINUTE_MS,
            merchantName = words(random.nextInt(1, 3)),
            note = words(random.nextInt(2, 5)),
            source = TransactionSource.MANUAL,
            isExcludedFromAnalytics = false,
            reimbursementStatus = ReimbursementStatus.NONE,
            createdAt = 1L,
            updatedAt = 1L,
            deletedAt = null,
            postBalance = null,
            notificationLogId = null,
        )
    }

    private suspend fun FinoteDatabase.seed() {
        val random = Random(SEED)
        accountDao().insert(account())
        // One write transaction: the insert triggers fill the search index in the same pass.
        withWriteTransaction {
            repeat(ROWS) { transactionDao().insert(row(it, random)) }
            // The one row the diacritic check looks for: "dien" must find "Điện" through the index.
            transactionDao().insert(row(ROWS, random).copy(id = DIACRITIC_ID, merchantName = "Điện lực"))
        }
    }

    private fun criteriaFor(text: String) =
        SearchCriteria(
            matchExpression = SearchText.matchExpression(text),
            amount = null,
            startInclusive = null,
            endExclusive = null,
            accountId = null,
            categoryIds = emptySet(),
            tagIds = emptySet(),
        )

    /** Median of [RUNS] timed queries, after one warm-up that opens the pool and fills the page cache. */
    private suspend fun SearchRepositoryImpl.medianMillis(criteria: SearchCriteria): Long {
        observeSearch(criteria).first()
        return List(RUNS) {
            val start = System.nanoTime()
            observeSearch(criteria).first()
            (System.nanoTime() - start) / NANOS_PER_MS
        }.sorted()[RUNS / 2]
    }

    @Test
    fun searchOver50000Rows() =
        // JUnit needs a void test; without the type the try/finally value becomes the return type.
        runBlocking<Unit> {
            val db = createFinoteDatabase(context, clock, DB_NAME, keyStore())
            try {
                db.seed()
                val repository = SearchRepositoryImpl(db)

                // Proves remove_diacritics=2 on SQLCipher: an unaccented query finds the accented row.
                val found = repository.observeSearch(criteriaFor("dien")).first()
                assertTrue(found.any { it.id == DIACRITIC_ID })

                // Time only: the rows' text must never reach Logcat.
                Log.i("SearchBenchmark", "median=${repository.medianMillis(criteriaFor("pho"))}ms")
                Log.i("SearchBenchmark", "median_a=${repository.medianMillis(criteriaFor("a"))}ms")
            } finally {
                db.close()
            }
        }

    private companion object {
        const val DB_NAME = "search-bench.db"
        const val PREFS_NAME = "db_key_search_bench"

        // Never the app alias: cleanUp deletes it, and the installed app's key must survive.
        const val TEST_ALIAS = "finote_db_key_wrapper_search_bench"
        const val ACCOUNT_ID = "bench-account"
        const val DIACRITIC_ID = "bench-diacritic"
        const val ROWS = 50_000
        const val RUNS = 10
        const val SEED = 20_261_206
        const val BASE_TIME = 1_700_000_000_000L
        const val MINUTE_MS = 60_000L
        const val NANOS_PER_MS = 1_000_000L
        val WORDS =
            listOf(
                "pho",
                "bun",
                "com",
                "tam",
                "banh",
                "mi",
                "ca",
                "phe",
                "tra",
                "sua",
                "grab",
                "xe",
                "xang",
                "dien",
                "nuoc",
                "cho",
                "sieu",
                "thi",
                "an",
                "sang",
                "trua",
                "toi",
                "quan",
                "nha",
                "hang",
                "mua",
                "ban",
                "chuyen",
                "khoan",
                "luong",
                "thuong",
                "ve",
                "phim",
                "sach",
                "thuoc",
                "kham",
                "hoc",
                "phi",
                "thue",
                "tien",
            )
    }
}
