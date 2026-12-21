package io.github.toanhp123.finote.domain.transaction.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.domainTx
import io.github.toanhp123.finote.domain.account.usecase.FakeDriftAcknowledgementRepository
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.TransactionEdit
import io.github.toanhp123.finote.domain.transaction.model.TransactionFields
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The transaction use cases on the real Room runner: the check and the write share one transaction. */
@RunWith(AndroidJUnit4::class)
class TransactionUseCaseTransactionTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC)
    private val accounts get() = dbRule.db.accountDao()
    private val transactions get() = dbRule.db.transactionDao()
    private val snapshots get() = dbRule.db.accountBalanceSnapshotDao()
    private val repo by lazy { TransactionRepositoryImpl(dbRule.db, clock) }
    private val runner by lazy { RoomTransactionRunner(dbRule.db) }
    private val tagRepo by lazy { TagRepositoryImpl(dbRule.db) }
    private val add by lazy { AddTransactionUseCase(repo, tagRepo, runner, clock) }
    private val update by lazy { UpdateTransactionUseCase(repo, tagRepo, runner, clock) }

    @Test
    fun `add to an archived account returns AccountUnusable and writes nothing`() =
        runTest {
            accounts.insert(account(id = "acc-1").copy(isArchived = true))
            val before = checkNotNull(accounts.getById("acc-1"))

            val result = add(domainTx(at = "2026-11-02T00:00:00Z"))

            assertEquals(Outcome.Err(TransactionError.AccountUnusable), result)
            assertNull(transactions.getById("tx-1"))
            assertEquals(before, accounts.getById("acc-1"))
            assertEquals(emptyList<Any>(), snapshots.getByAccount("acc-1"))
        }

    @Test
    fun `overflowing add returns AmountOverflow and leaves balance and snapshots unchanged`() =
        runTest {
            accounts.insert(account(id = "acc-1", currentBalance = Long.MAX_VALUE - 100L))
            val before = checkNotNull(accounts.getById("acc-1"))

            val result = add(domainTx(type = TransactionType.INCOME, amount = 1_000L, at = "2026-11-02T00:00:00Z"))

            assertEquals(Outcome.Err(TransactionError.AmountOverflow), result)
            assertNull(transactions.getById("tx-1"))
            assertEquals(before, accounts.getById("acc-1"))
            assertEquals(emptyList<Any>(), snapshots.getByAccount("acc-1"))
        }

    @Test
    fun `overflowing update returns AmountOverflow and leaves the row, balance and snapshots unchanged`() =
        runTest {
            accounts.insert(account(id = "acc-1", currentBalance = Long.MAX_VALUE - 100L))
            val income = domainTx(type = TransactionType.INCOME, amount = 50L, at = "2026-11-02T00:00:00Z")
            assertEquals(Outcome.Ok(Unit), add(income))
            val accountBefore = checkNotNull(accounts.getById("acc-1"))
            val rowBefore = checkNotNull(transactions.getById("tx-1"))
            val snapshotsBefore = snapshots.getByAccount("acc-1")

            val edit = editOf(1_000L)

            val result = update("tx-1", edit)

            assertEquals(Outcome.Err(TransactionError.AmountOverflow), result)
            assertEquals(rowBefore, transactions.getById("tx-1"))
            assertEquals(accountBefore, accounts.getById("acc-1"))
            assertEquals(snapshotsBefore, snapshots.getByAccount("acc-1"))
        }

    @Test
    fun `overflowing delete returns AmountOverflow and leaves the row, balance and snapshots unchanged`() =
        runTest {
            accounts.insert(account(id = "acc-1", currentBalance = Long.MIN_VALUE + 1_000L))
            val at = "2026-11-02T00:00:00Z"
            val income = domainTx(id = "tx-1", type = TransactionType.INCOME, amount = 1_500L, at = at)
            val expense = domainTx(id = "tx-2", type = TransactionType.EXPENSE, amount = 2_000L, at = at)
            assertEquals(Outcome.Ok(Unit), add(income))
            assertEquals(Outcome.Ok(Unit), add(expense))
            val accountBefore = checkNotNull(accounts.getById("acc-1"))
            val rowBefore = checkNotNull(transactions.getById("tx-1"))
            val snapshotsBefore = snapshots.getByAccount("acc-1")

            val result = DeleteTransactionUseCase(repo, runner, clock)("tx-1")

            assertEquals(Outcome.Err(TransactionError.AmountOverflow), result)
            assertEquals(rowBefore, transactions.getById("tx-1"))
            assertEquals(accountBefore, accounts.getById("acc-1"))
            assertEquals(snapshotsBefore, snapshots.getByAccount("acc-1"))
        }

    @Test
    fun `overflowing reconcile returns AmountOverflow and writes no adjustment`() =
        runTest {
            accounts.insert(account(id = "acc-1", currentBalance = 1_000_000L))
            val accountBefore = checkNotNull(accounts.getById("acc-1"))

            val result =
                ReconcileBalanceUseCase(
                    repo,
                    FakeDriftAcknowledgementRepository(),
                    runner,
                    clock,
                )("acc-1", Long.MIN_VALUE)

            assertEquals(Outcome.Err(TransactionError.AmountOverflow), result)
            assertEquals(accountBefore, accounts.getById("acc-1"))
            assertEquals(emptyList<Any>(), transactions.getActiveByAccount("acc-1"))
            assertEquals(emptyList<Any>(), snapshots.getByAccount("acc-1"))
        }

    private fun editOf(
        amount: Long,
        tagIds: Set<String>? = null,
    ) = TransactionEdit(
        fields = TransactionFields(amount, 0L, TransactionType.INCOME, "acc-1", null, null),
        date = LocalDate.of(2026, 11, 2),
        note = "",
        isExcludedFromAnalytics = false,
        reimbursementStatus = ReimbursementStatus.NONE,
        tagIds = tagIds,
    )

    private suspend fun seedTags(vararg ids: String) = ids.forEach { tagRepo.insert(testTag(id = it, name = it)) }

    private suspend fun refs(id: String = "tx-1") =
        dbRule.db
            .tagDao()
            .getTagRefs(id)
            .map { it.tagId }
            .toSet()

    @Test
    fun `add with tags writes the row and its tags`() =
        runTest {
            accounts.insert(account(id = "acc-1"))
            seedTags("a", "b")

            val result = add(domainTx(at = "2026-11-02T00:00:00Z"), setOf("a", "b"))

            assertEquals(Outcome.Ok(Unit), result)
            assertEquals(setOf("a", "b"), refs())
        }

    @Test
    fun `add refused by the rules writes no cross-ref`() =
        runTest {
            accounts.insert(account(id = "acc-1").copy(isArchived = true))
            seedTags("a")

            val result = add(domainTx(at = "2026-11-02T00:00:00Z"), setOf("a"))

            assertEquals(Outcome.Err(TransactionError.AccountUnusable), result)
            assertEquals(emptySet<String>(), refs())
        }

    @Test
    fun `overflowing add writes no cross-ref`() =
        runTest {
            accounts.insert(account(id = "acc-1", currentBalance = Long.MAX_VALUE - 100L))
            seedTags("a")

            val result =
                add(domainTx(type = TransactionType.INCOME, amount = 1_000L, at = "2026-11-02T00:00:00Z"), setOf("a"))

            assertEquals(Outcome.Err(TransactionError.AmountOverflow), result)
            assertEquals(emptySet<String>(), refs())
        }

    @Test
    fun `update replaces the tags of the row`() =
        runTest {
            accounts.insert(account(id = "acc-1"))
            seedTags("a", "b")
            add(domainTx(type = TransactionType.INCOME, at = "2026-11-02T00:00:00Z"), setOf("a"))

            assertEquals(Outcome.Ok(Unit), update("tx-1", editOf(200_000L, tagIds = setOf("b"))))

            assertEquals(setOf("b"), refs())
        }

    @Test
    fun `update without tag ids leaves the tags of the row`() =
        runTest {
            accounts.insert(account(id = "acc-1"))
            seedTags("a")
            add(domainTx(type = TransactionType.INCOME, at = "2026-11-02T00:00:00Z"), setOf("a"))

            assertEquals(Outcome.Ok(Unit), update("tx-1", editOf(200_000L)))

            assertEquals(setOf("a"), refs())
        }

    @Test
    fun `refused update keeps the old tags`() =
        runTest {
            accounts.insert(account(id = "acc-1", currentBalance = Long.MAX_VALUE - 100L))
            seedTags("a", "b")
            add(domainTx(type = TransactionType.INCOME, amount = 50L, at = "2026-11-02T00:00:00Z"), setOf("a"))

            val result = update("tx-1", editOf(1_000L, tagIds = setOf("b")))

            assertEquals(Outcome.Err(TransactionError.AmountOverflow), result)
            assertEquals(setOf("a"), refs())
        }

    @Test
    fun `income turned into a refund keeps id, postBalance, tags and balance`() =
        runTest {
            accounts.insert(account(id = "acc-1", currentBalance = 1_000_000L))
            dbRule.db.categoryDao().insert(category(id = "cat-1"))
            seedTags("a")
            val at = "2026-11-02T00:00:00Z"
            assertEquals(
                Outcome.Ok(Unit),
                add(domainTx(id = "spend", amount = 100_000L, at = at).copy(categoryId = "cat-1")),
            )
            val income = domainTx(id = "inc", type = TransactionType.INCOME, amount = 40_000L, at = at)
            assertEquals(Outcome.Ok(Unit), add(income.copy(postBalance = 7L, notificationLogId = null), setOf("a")))
            val balanceBefore = checkNotNull(accounts.getById("acc-1")).currentBalance
            val fields = TransactionFields(40_000L, 0L, TransactionType.REFUND, "acc-1", null, null, "spend")
            val edit = editOf(40_000L).copy(fields = fields)

            assertEquals(Outcome.Ok(Unit), update("inc", edit))

            val row = checkNotNull(transactions.getById("inc"))
            assertEquals(TransactionType.REFUND, row.type)
            assertEquals("spend", row.refundForTransactionId)
            assertEquals("cat-1", row.categoryId)
            assertEquals(7L, row.postBalance)
            assertEquals(setOf("a"), refs("inc"))
            assertEquals(balanceBefore, accounts.getById("acc-1")?.currentBalance)
        }

    @Test
    fun `changing a spend category rewrites its linked refund in the same transaction`() =
        runTest {
            accounts.insert(account(id = "acc-1"))
            dbRule.db.categoryDao().insert(category(id = "cat-1"))
            dbRule.db.categoryDao().insert(category(id = "cat-2"))
            val at = "2026-11-02T00:00:00Z"
            assertEquals(
                Outcome.Ok(Unit),
                add(domainTx(id = "spend", amount = 100_000L, at = at).copy(categoryId = "cat-1")),
            )
            val refund = domainTx(id = "ref", type = TransactionType.REFUND, amount = 30_000L, at = at)
            assertEquals(Outcome.Ok(Unit), add(refund.copy(categoryId = "cat-1", refundForTransactionId = "spend")))
            val spendEdit =
                editOf(
                    100_000L,
                ).copy(fields = TransactionFields(100_000L, 0L, TransactionType.EXPENSE, "acc-1", null, "cat-2"))

            assertEquals(Outcome.Ok(Unit), update("spend", spendEdit))

            assertEquals("cat-2", transactions.getById("ref")?.categoryId)

            val tooLow = editOf(29_999L).copy(fields = spendEdit.fields.copy(amount = 29_999L))
            assertEquals(Outcome.Err(TransactionError.RefundsExceedAmount), update("spend", tooLow))
            assertEquals(100_000L, transactions.getById("spend")?.amount)
        }
}
