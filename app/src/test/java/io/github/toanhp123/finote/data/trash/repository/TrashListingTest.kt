package io.github.toanhp123.finote.data.trash.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.toanhp123.finote.data.account.repository.AccountMergeRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.database.tag
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.data.notification.mapper.toEntity
import io.github.toanhp123.finote.data.tag.mapper.toDomain
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.data.transaction.repository.LedgerWriter
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransferPairRepositoryImpl
import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.model.NotificationStatus
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.service.buildPairedTransfer
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.domain.trash.model.TrashKey
import io.github.toanhp123.finote.domain.trash.model.TrashKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** What the trash lists. Pairs and splits come from the real writers: the predicate reads what they leave behind. */
@RunWith(AndroidJUnit4::class)
class TrashListingTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC)
    private lateinit var trash: TrashRepositoryImpl
    private lateinit var transactions: TransactionRepositoryImpl
    private lateinit var pairs: TransferPairRepositoryImpl

    @Before
    fun setUp() {
        trash = TrashRepositoryImpl(dbRule.db, clock)
        transactions = TransactionRepositoryImpl(dbRule.db, clock)
        pairs = TransferPairRepositoryImpl(dbRule.db, clock)
    }

    private suspend fun keys() = trash.getItems().map { it.key }

    private fun transactionKey(id: String) = TrashKey(TrashKind.TRANSACTION, id)

    private suspend fun notificationRow(
        id: String,
        accountId: String,
        type: TransactionType,
    ) = transaction(id = id, accountId = accountId, type = type, notificationLogId = "log-$id")
        .copy(source = TransactionSource.NOTIFICATION_PARSER)
        .toDomain()
        .also {
            val log =
                NotificationLog(
                    id = "log-$id",
                    packageName = "com.test.bank",
                    channelId = null,
                    title = "t",
                    content = "c",
                    contentHash = "h-$id",
                    postTime = 1L,
                    receivedAt = 1L,
                    status = NotificationStatus.CONFIRMED,
                    failureReason = null,
                )
            dbRule.db.notificationLogDao().insert(log.toEntity())
        }

    /** A stored debit on acc-a, then the credit on acc-b that pairs with it, as the settlement writes them. */
    private suspend fun pair() {
        dbRule.db.accountDao().insert(account(id = "acc-a"))
        dbRule.db.accountDao().insert(account(id = "acc-b"))
        val debit = notificationRow("out", "acc-a", TransactionType.EXPENSE)
        val credit = notificationRow("in", "acc-b", TransactionType.INCOME)
        transactions.add(debit)
        dbRule.db.storageWrite {
            LedgerWriter(dbRule.db, clock)
                .insertPaired(buildPairedTransfer(debit, credit, TRANSFER_ID, NOW), credit, debit, NOW)
        }
    }

    private suspend fun assertSplitStaysHidden() {
        pairs.unpair(TRANSFER_ID, NOW + 1)

        assertNotNull(checkNotNull(dbRule.db.transactionDao().getById(TRANSFER_ID)).deletedAt)
        assertEquals(emptyList<TrashKey>(), keys())
        // A revived original that the user deletes is a normal notification row again.
        transactions.softDelete("out", NOW + 2)
        assertEquals(listOf(transactionKey("out")), keys())
    }

    @Test
    fun `lists a deleted transaction, account and tag, newest first`() =
        runTest {
            dbRule.db.accountDao().insert(account(id = "acc-1"))
            dbRule.db.accountDao().insert(account(id = "acc-new", deletedAt = 200L))
            dbRule.db.accountDao().insert(account(id = "acc-old", deletedAt = 100L))
            dbRule.db.transactionDao().insert(transaction(id = "tx-1").copy(deletedAt = 100L))
            dbRule.db.tagDao().insert(tag(id = "tag-b", name = "B", deletedAt = 100L))
            dbRule.db.tagDao().insert(tag(id = "tag-a", name = "A", deletedAt = 100L))
            dbRule.db.tagDao().insert(tag(id = "tag-new", name = "New", deletedAt = 300L))

            val items = trash.getItems()

            assertEquals(
                listOf(
                    TrashKey(TrashKind.TAG, "tag-new"),
                    TrashKey(TrashKind.ACCOUNT, "acc-new"),
                    transactionKey("tx-1"),
                    TrashKey(TrashKind.ACCOUNT, "acc-old"),
                    TrashKey(TrashKind.TAG, "tag-a"),
                    TrashKey(TrashKind.TAG, "tag-b"),
                ),
                items.map { it.key },
            )
            assertEquals(listOf(300L, 200L, 100L, 100L, 100L, 100L), items.map { it.deletedAt })
            assertEquals(items, trash.observeItems().first())
        }

    @Test
    fun `a live row is not listed`() =
        runTest {
            dbRule.db.accountDao().insert(account())
            dbRule.db.transactionDao().insert(transaction())
            dbRule.db.tagDao().insert(tag())

            assertEquals(emptyList<TrashKey>(), keys())
        }

    @Test
    fun `a deleted auto-paired transfer shows and its originals do not`() =
        runTest {
            pair()

            transactions.softDelete(TRANSFER_ID, NOW + 1)

            assertEquals(listOf(transactionKey(TRANSFER_ID)), keys())
        }

    @Test
    fun `a split transfer does not show`() =
        runTest {
            pair()

            assertSplitStaysHidden()
        }

    @Test
    fun `a split transfer edited in date, account and type before the split does not show`() =
        runTest {
            pair()
            dbRule.db.accountDao().insert(account(id = "acc-x"))
            val transfer = checkNotNull(transactions.getTransaction(TRANSFER_ID))
            transactions.update(
                transfer.copy(
                    timestamp = transfer.timestamp + 86_400_000L,
                    accountId = "acc-x",
                    type = TransactionType.EXPENSE,
                    toAccountId = null,
                    toPostBalance = null,
                    toTimestamp = null,
                ),
            )

            assertSplitStaysHidden()
        }

    @Test
    fun `a merged account and a deleted category do not show`() =
        runTest {
            dbRule.db.accountDao().insert(account(id = "acc-a"))
            dbRule.db.accountDao().insert(account(id = "acc-b"))
            dbRule.db.categoryDao().insert(category(deletedAt = NOW))

            AccountMergeRepositoryImpl(dbRule.db, clock).merge("acc-a", "acc-b", NOW)

            assertNotNull(checkNotNull(dbRule.db.accountDao().getById("acc-a")).deletedAt)
            assertEquals(emptyList<TrashKey>(), keys())
        }

    @Test
    fun `observeItems emits again after a delete`() =
        runTest {
            dbRule.db.tagDao().insert(tag())

            trash.observeItems().test {
                assertEquals(emptyList<TrashItem>(), awaitItem())
                TagRepositoryImpl(dbRule.db).update(tag(deletedAt = NOW).toDomain())
                assertEquals(listOf(TrashKey(TrashKind.TAG, "tag-1")), awaitItem().map { it.key })
                cancelAndIgnoreRemainingEvents()
            }
        }

    private companion object {
        const val TRANSFER_ID = "transfer"
        const val NOW = 1_800_000_000_000L
    }
}
