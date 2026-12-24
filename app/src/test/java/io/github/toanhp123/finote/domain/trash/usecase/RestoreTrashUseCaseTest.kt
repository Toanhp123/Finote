package io.github.toanhp123.finote.domain.trash.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.account.repository.AccountMergeRepositoryImpl
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.database.tag
import io.github.toanhp123.finote.data.database.tagRef
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.mapper.toEntity
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.trash.repository.TrashRepositoryImpl
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.WriteDuePeriodUseCase
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.domain.trash.error.TrashError
import io.github.toanhp123.finote.domain.trash.model.Restored
import io.github.toanhp123.finote.domain.trash.model.TrashKey
import io.github.toanhp123.finote.domain.trash.model.TrashKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDate

/** Today is 2026-12-23, 15:00. Rows are dated in early December and deleted on the 20th. */
@RunWith(AndroidJUnit4::class)
class RestoreTrashUseCaseTest {
    private val clock =
        Clock.fixed(
            dec(23).atTime(15, 0).atZone(testZone).toInstant(),
            testZone,
        )

    @get:Rule
    val dbRule = InMemoryDatabaseRule(clock = clock)

    private val accounts by lazy { AccountRepositoryImpl(dbRule.db, clock) }
    private val ledger by lazy { TransactionRepositoryImpl(dbRule.db, clock) }
    private val recurring by lazy { RecurringRepositoryImpl(dbRule.db) }
    private val tags by lazy { TagRepositoryImpl(dbRule.db) }
    private val restore by lazy {
        val tx = RoomTransactionRunner(dbRule.db)
        val add = AddTransactionUseCase(ledger, tags, tx, clock)
        val write = WriteDuePeriodUseCase(recurring, accounts, add, tx, clock)
        val notifier = FakeRecurringNotifier()
        val sync =
            SyncRecurringUseCase(recurring, accounts, write, notifier, FakeRecurringScheduler(), tx, clock)
        RestoreTrashUseCase(TrashRepositoryImpl(dbRule.db, clock), accounts, ledger, recurring, tags, tx, clock, sync)
    }

    @Before
    fun insertAccounts() =
        runTest {
            insertAccount("cash")
            insertAccount("bank", bank = "fake.bank")
        }

    private fun dec(day: Int): LocalDate = LocalDate.of(2026, 12, day)

    private fun noon(day: Int): Long =
        dec(day)
            .atTime(12, 0)
            .atZone(testZone)
            .toInstant()
            .toEpochMilli()

    private suspend fun insertAccount(
        id: String,
        balance: Long = START,
        bank: String? = null,
        deletedAt: Long? = null,
    ) = dbRule.db.accountDao().insert(
        account(id = id, currentBalance = balance, bankPackageName = bank, deletedAt = deletedAt),
    )

    private suspend fun acc(id: String) = checkNotNull(accounts.getAccount(id))

    private suspend fun row(id: String) = checkNotNull(ledger.getTransaction(id))

    private suspend fun book(vararg rows: Transaction) = rows.forEach { ledger.add(it) }

    /** Books the rows and puts them in the trash. */
    private suspend fun trashed(
        vararg rows: Transaction,
        at: Long = noon(20),
    ) = rows.forEach {
        ledger.add(it)
        ledger.softDelete(it.id, at)
    }

    private fun spend(
        id: String,
        amount: Long = 200_000,
        day: Int = 10,
        accountId: String = "cash",
    ) = testRow(dec(day), id = id, amount = amount, accountId = accountId, createdAt = noon(day))

    private fun income(
        id: String,
        amount: Long = 100_000,
    ) = spend(id, amount).copy(type = TransactionType.INCOME)

    private fun refund(
        id: String,
        of: String,
        amount: Long,
        createdAt: Long = noon(11),
    ) = spend(id, amount, day = 11).copy(
        type = TransactionType.REFUND,
        refundForTransactionId = of,
        createdAt = createdAt,
    )

    private fun adjustment(
        id: String,
        accountId: String = "cash",
    ) = testRow(
        dec(21),
        id = id,
        amount = 5_000,
        type = TransactionType.ADJUSTMENT,
        accountId = accountId,
        source = TransactionSource.ADJUSTMENT,
        createdAt = noon(21),
    )

    /** A monthly plan of 1,000,000 on [accountId]; moved past its periods so the sync opens none of its own. */
    private suspend fun plan(
        vararg periods: RecurringPeriod,
        accountId: String = "cash",
    ) {
        recurring.insertPlan(testPlan(accountId = accountId, nextDue = LocalDate.of(2027, 6, 1)))
        recurring.insertPeriods(periods.toList())
    }

    private fun paid(
        day: LocalDate,
        by: String,
    ) = testPeriod(day, status = PeriodStatus.PAID, transactionId = by)

    private fun rows(vararg ids: String) = ids.mapTo(HashSet()) { TrashKey(TrashKind.TRANSACTION, it) }

    private fun accountKey(id: String) = setOf(TrashKey(TrashKind.ACCOUNT, id))

    private fun tagKeys(vararg ids: String) = ids.mapTo(HashSet()) { TrashKey(TrashKind.TAG, it) }

    private fun restored(
        count: Int = 1,
        extraAccounts: Int = 0,
        unlinkedRefunds: Int = 0,
        skippedTags: Int = 0,
    ) = Outcome.Ok(Restored(count, extraAccounts, unlinkedRefunds, skippedTags))

    private fun refused(vararg reasons: RestoreWarning) = Outcome.Err(TrashError.NeedsConfirmation(reasons.toSet()))

    @Test
    fun `an item no longer in the trash is left out`() =
        runTest {
            trashed(spend("gone"), spend("back"))
            book(spend("live"))
            restore(rows("gone"))

            val result = restore(rows("gone", "live", "purged", "back"))

            assertEquals(restored(count = 1), result)
            assertNull(row("back").deletedAt)
            assertEquals(START - 600_000, acc("cash").currentBalance)
        }

    @Test
    fun `nothing is written until confirmed`() =
        runTest {
            trashed(spend("r"))
            book(adjustment("adj"))
            val balance = acc("cash").currentBalance

            val result = restore(rows("r"))

            assertEquals(refused(RestoreWarning.CorrectedAfter(1)), result)
            assertEquals(noon(20), row("r").deletedAt)
            assertEquals(balance, acc("cash").currentBalance)
        }

    @Test
    fun `confirmed reasons restore`() =
        runTest {
            trashed(spend("r"))
            book(adjustment("adj"))

            val result = restore(rows("r"), setOf(RestoreWarning.CorrectedAfter(1)))

            assertEquals(restored(), result)
            assertNull(row("r").deletedAt)
        }

    @Test
    fun `a new reason asks again`() =
        runTest {
            insertAccount("bank-2", bank = "fake.bank", deletedAt = noon(22))
            trashed(spend("r", accountId = "bank-2"))
            book(adjustment("adj", accountId = "bank-2"))
            val seen = setOf<RestoreWarning>(RestoreWarning.CorrectedAfter(1))

            val result = restore(rows("r"), seen)

            val both = arrayOf(RestoreWarning.CorrectedAfter(1), RestoreWarning.SameBankAccount("bank-2", "bank"))
            assertEquals(refused(*both), result)
            assertEquals(noon(20), row("r").deletedAt)
            assertEquals(restored(extraAccounts = 1), restore(rows("r"), both.toSet()))
        }

    @Test
    fun `a changed number of rows asks again`() =
        runTest {
            trashed(spend("r1"), spend("r2"))
            book(adjustment("adj"))
            val balance = acc("cash").currentBalance

            val result = restore(rows("r1", "r2"), setOf(RestoreWarning.CorrectedAfter(1)))

            assertEquals(refused(RestoreWarning.CorrectedAfter(2)), result)
            assertEquals(noon(20), row("r1").deletedAt)
            assertEquals(noon(20), row("r2").deletedAt)
            assertEquals(balance, acc("cash").currentBalance)
        }

    @Test
    fun `a picked account of the same bank asks`() =
        runTest {
            insertAccount("bank-2", bank = "fake.bank", deletedAt = noon(20))

            val result = restore(accountKey("bank-2"))

            assertEquals(refused(RestoreWarning.SameBankAccount("bank-2", "bank")), result)
            assertEquals(noon(20), acc("bank-2").deletedAt)
        }

    @Test
    fun `an adjustment picked together with the row asks`() =
        runTest {
            trashed(spend("r"))
            trashed(adjustment("adj"), at = noon(22))

            val result = restore(rows("r", "adj"))

            assertEquals(refused(RestoreWarning.CorrectedAfter(1), RestoreWarning.IsCorrection(1)), result)
        }

    @Test
    fun `a row deleted before a merge asks and lands on the target`() =
        runTest {
            insertAccount("source")
            trashed(spend("r", accountId = "source"))
            AccountMergeRepositoryImpl(dbRule.db, clock).merge("source", "cash", noon(21))

            assertEquals(refused(RestoreWarning.MergedAfter(1)), restore(rows("r")))
            val result = restore(rows("r"), setOf(RestoreWarning.MergedAfter(1)))

            assertEquals(restored(), result)
            assertEquals("cash", row("r").accountId)
            assertEquals(noon(21), acc("source").deletedAt)
        }

    @Test
    fun `a row brings its deleted accounts back`() =
        runTest {
            insertAccount("spare")
            trashed(spend("move").copy(type = TransactionType.TRANSFER, toAccountId = "spare"))
            insertAccount("other")
            trashed(spend("o", accountId = "other"))
            listOf("spare", "other").forEach {
                val entity = checkNotNull(dbRule.db.accountDao().getById(it))
                dbRule.db.accountDao().update(entity.copy(deletedAt = noon(20)))
            }

            assertEquals(restored(extraAccounts = 1), restore(rows("move")))
            assertNull(acc("spare").deletedAt)

            assertEquals(restored(count = 2), restore(rows("o") + accountKey("other")))
            assertNull(acc("other").deletedAt)
        }

    @Test
    fun `an overflow restores nothing, tags included`() =
        runTest {
            insertAccount("full", balance = Long.MAX_VALUE, deletedAt = noon(20))
            val deposit = income("in", amount = 1).copy(accountId = "full", deletedAt = noon(20))
            dbRule.db.transactionDao().insert(deposit.toEntity())
            dbRule.db.tagDao().insert(tag(id = "t", deletedAt = noon(20)))

            val result = restore(rows("in") + tagKeys("t"))

            assertEquals(Outcome.Err(TrashError.AmountOverflow), result)
            assertEquals(noon(20), acc("full").deletedAt)
            assertEquals(noon(20), row("in").deletedAt)
            assertNotNull(checkNotNull(tags.getTag("t")).deletedAt)
        }

    @Test
    fun `a spend comes back with refunds that fit`() =
        runTest {
            book(spend("s", 100_000), refund("f", of = "s", amount = 40_000))
            ledger.softDelete("s", noon(20))

            val result = restore(rows("s"))

            assertEquals(restored(), result)
            assertEquals("s", row("f").refundForTransactionId)
            assertEquals(START - 60_000, acc("cash").currentBalance)
        }

    @Test
    fun `a spend comes back and the refund over it loses its link`() =
        runTest {
            book(
                spend("s", 100_000),
                refund("older", of = "s", amount = 60_000, createdAt = noon(11)),
                refund("newer", of = "s", amount = 60_000, createdAt = noon(12)),
            )
            ledger.softDelete("s", noon(20))

            val result = restore(rows("s"))

            assertEquals(restored(unlinkedRefunds = 1), result)
            assertEquals("s", row("older").refundForTransactionId)
            assertNull(row("newer").refundForTransactionId)
            assertEquals(START + 20_000, acc("cash").currentBalance)
        }

    @Test
    fun `a refund over the cap loses its link`() =
        runTest {
            book(spend("s", 100_000), refund("live", of = "s", amount = 60_000, createdAt = noon(12)))
            // Older than the live one: the live one still claims the amount first.
            trashed(refund("back", of = "s", amount = 60_000, createdAt = noon(11)))

            val result = restore(rows("back"))

            assertEquals(restored(unlinkedRefunds = 1), result)
            assertEquals("s", row("live").refundForTransactionId)
            assertNull(row("back").refundForTransactionId)
        }

    @Test
    fun `a refund whose spend is deleted keeps its link`() =
        runTest {
            trashed(spend("s", 100_000), refund("f", of = "s", amount = 40_000))

            val result = restore(rows("f"))

            assertEquals(restored(), result)
            assertEquals("s", row("f").refundForTransactionId)
        }

    @Test
    fun `a spend and its refund come back together`() =
        runTest {
            trashed(spend("s", 100_000), refund("f", of = "s", amount = 40_000))

            val result = restore(rows("s", "f"))

            assertEquals(restored(count = 2), result)
            assertEquals("s", row("f").refundForTransactionId)
            assertEquals(START - 60_000, acc("cash").currentBalance)
        }

    @Test
    fun `a refund of a spend that became an income loses its link`() =
        runTest {
            book(income("s"))
            trashed(refund("f", of = "s", amount = 40_000))

            val result = restore(rows("f"))

            assertEquals(restored(unlinkedRefunds = 1), result)
            assertNull(row("f").refundForTransactionId)
        }

    @Test
    fun `an income coming back drops a live refund that still names it`() =
        runTest {
            trashed(income("s"), refund("f", of = "s", amount = 40_000))
            assertEquals(restored(), restore(rows("f")))
            assertEquals("s", row("f").refundForTransactionId)

            val result = restore(rows("s"))

            assertEquals(restored(unlinkedRefunds = 1), result)
            assertNull(row("f").refundForTransactionId)
        }

    @Test
    fun `a kept refund takes the spend's category and flag`() =
        runTest {
            dbRule.db.categoryDao().insert(category(id = "food"))
            book(spend("s", 100_000).copy(categoryId = "food", isExcludedFromAnalytics = true))
            trashed(refund("f", of = "s", amount = 40_000))

            restore(rows("f"))

            assertEquals("food", row("f").categoryId)
            assertEquals(true, row("f").isExcludedFromAnalytics)
        }

    @Test
    fun `a refund unlinked from an excluded spend counts in reports`() =
        runTest {
            val excluded = spend("s", 100_000).copy(isExcludedFromAnalytics = true)
            val tooBig = refund("f", of = "s", amount = 150_000).copy(isExcludedFromAnalytics = true)
            book(excluded, tooBig)
            ledger.softDelete("s", noon(20))

            val result = restore(rows("s"))

            assertEquals(restored(unlinkedRefunds = 1), result)
            assertNull(row("f").refundForTransactionId)
            assertFalse(row("f").isExcludedFromAnalytics)
        }

    @Test
    fun `a refund that already matches its spend is not touched`() =
        runTest {
            book(spend("s", 100_000), refund("f", of = "s", amount = 40_000))
            ledger.softDelete("s", noon(20))
            val before = row("f")

            restore(rows("s"))

            assertEquals(before, row("f"))
        }

    @Test
    fun `a tag whose name is taken stays`() =
        runTest {
            dbRule.db.tagDao().insert(tag(id = "live", name = "Trip"))
            dbRule.db.tagDao().insert(tag(id = "old", name = "trip", deletedAt = noon(20)))
            dbRule.db.tagDao().insert(tag(id = "work", name = "Work", deletedAt = noon(20)))

            val result = restore(tagKeys("old", "work"))

            assertEquals(restored(skippedTags = 1), result)
            assertEquals(noon(20), checkNotNull(tags.getTag("old")).deletedAt)
            assertNull(checkNotNull(tags.getTag("work")).deletedAt)
        }

    @Test
    fun `of two picked tags with one name the newest comes back`() =
        runTest {
            // The ids sort against the deletion order.
            dbRule.db.tagDao().insert(tag(id = "a-old", name = "Trip", deletedAt = noon(19)))
            dbRule.db.tagDao().insert(tag(id = "b-new", name = "Trip", deletedAt = noon(20)))

            val result = restore(tagKeys("a-old", "b-new"))

            assertEquals(restored(skippedTags = 1), result)
            assertNull(checkNotNull(tags.getTag("b-new")).deletedAt)
            assertEquals(noon(19), checkNotNull(tags.getTag("a-old")).deletedAt)
        }

    @Test
    fun `a tag shows on its transactions again`() =
        runTest {
            book(spend("s"))
            dbRule.db.tagDao().insert(tag(id = "t", deletedAt = noon(20)))
            dbRule.db.tagDao().insertTagRefs(listOf(tagRef("s", "t")))

            restore(tagKeys("t"))

            assertEquals(setOf("t"), tags.getTransactionTagIds("s"))
        }

    @Test
    fun `a period paid by a live row asks`() =
        runTest {
            book(spend("other", 1_000_000, day = 1))
            trashed(spend("r", 1_000_000, day = 2))
            plan(paid(dec(1), by = "other"))

            val result = restore(rows("r"))

            assertEquals(refused(RestoreWarning.PeriodAnswered(1)), result)
        }

    @Test
    fun `a period whose payer stays in the trash does not ask`() =
        runTest {
            trashed(spend("other", 1_000_000, day = 1), spend("r", 1_000_000, day = 2))
            plan(paid(dec(1), by = "other"))

            val result = restore(rows("r"))

            assertEquals(restored(), result)
        }

    @Test
    fun `two rows for a period of an account that comes back ask once`() =
        runTest {
            insertAccount("wallet", deletedAt = noon(22))
            trashed(
                spend("r1", 1_000_000, day = 1, accountId = "wallet"),
                spend("r2", 1_000_000, day = 2, accountId = "wallet"),
            )
            plan(testPeriod(dec(1)), accountId = "wallet")

            val result = restore(rows("r1", "r2"))

            assertEquals(refused(RestoreWarning.PeriodAnswered(1)), result)
        }

    @Test
    fun `a row linked by hand to a far period does not ask`() =
        runTest {
            val october = LocalDate.of(2026, 10, 1)
            book(spend("other", 1_000_000, day = 1))
            trashed(spend("r", 1_000_000, day = 2))
            plan(paid(october, by = "r"), paid(dec(1), by = "other"))

            val result = restore(rows("r"))

            assertEquals(restored(), result)
            assertEquals("r", checkNotNull(recurring.getPeriodOfTransaction("r")).transactionId)
            assertEquals(october, checkNotNull(recurring.getPeriodOfTransaction("r")).dueDate)
        }

    @Test
    fun `an open period is paid by the restored row`() =
        runTest {
            trashed(spend("r", 1_000_000, day = 20))
            plan(testPeriod(dec(20)))

            restore(rows("r"))

            val period = checkNotNull(recurring.getPeriod("plan-2026-12-20"))
            assertEquals(PeriodStatus.PAID, period.status)
            assertEquals("r", period.transactionId)
        }

    @Test
    fun `a refused restore runs no sync`() =
        runTest {
            trashed(spend("r"))
            book(adjustment("adj"), spend("waiting", 1_000_000))
            plan(testPeriod(dec(10)))

            restore(rows("r"))

            // A sync would have linked the live row to the open period.
            assertEquals(PeriodStatus.OPEN, checkNotNull(recurring.getPeriod("plan-2026-12-10")).status)
        }

    private companion object {
        const val START = 10_000_000L
    }
}
