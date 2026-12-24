package io.github.toanhp123.finote.data.trash.repository

import android.content.Context
import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.account.local.entity.AccountIdentifierEntity
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.category.repository.CategoryRepositoryImpl
import io.github.toanhp123.finote.data.database.FinoteDatabase
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.TransactionFtsCallback
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.database.tag
import io.github.toanhp123.finote.data.notification.mapper.toEntity
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.LedgerWriter
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransferPairRepositoryImpl
import io.github.toanhp123.finote.domain.account.model.IdentifierKind
import io.github.toanhp123.finote.domain.account.usecase.DeleteAccountUseCase
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.model.NotificationStatus
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.WriteDuePeriodUseCase
import io.github.toanhp123.finote.domain.tag.usecase.DeleteTagUseCase
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.service.buildPairedTransfer
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.RecordRefundUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UnpairTransferUseCase
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.domain.trash.error.TrashError
import io.github.toanhp123.finote.domain.trash.usecase.DeleteWithUndoUseCase
import io.github.toanhp123.finote.domain.trash.usecase.FakeTrashStartRepository
import io.github.toanhp123.finote.domain.trash.usecase.PurgeTrashUseCase
import io.github.toanhp123.finote.domain.trash.usecase.RestoreTrashUseCase
import io.github.toanhp123.finote.domain.trash.usecase.UndoDeleteUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

private const val SEQUENCES = 200
private const val STEPS = 30
private const val START_BALANCE = 1_000_000_000L

private typealias Row = Map<String, String?>

private enum class Step(
    val weight: Int,
) {
    ADD_ENTRY(6),
    ADD_TRANSFER(2),
    PAIR(3),
    SPLIT(2),
    REFUND(5),
    DELETE_ROW(7),
    DELETE_ACCOUNT(2),
    DELETE_TAG(2),
    ADD_ACCOUNT(2),
    ADD_TAG(2),
    RESTORE(5),
    PURGE(4),
    UNDO(4),
}

/** Its message names the broken rule only: no value of a row may reach the output. */
private class Broken(
    rule: String,
) : AssertionError(rule)

private fun ensure(
    holds: Boolean,
    rule: String,
) {
    if (!holds) throw Broken(rule)
}

/** Random use of the whole ledger, checked after every step by sums and links read with plain SQL. */
@RunWith(AndroidJUnit4::class)
class TrashRandomTest {
    @Test
    fun `random ledgers stay right through delete, restore and purge`() =
        runTest(timeout = 5.minutes) {
            val tookEffect = mutableSetOf<Step>()
            for (seed in 1..SEQUENCES) runSequence(seed, tookEffect)
            // A run in which a kind of step is always refused proves nothing about it.
            assertEquals(Step.entries.toSet(), tookEffect)
        }

    private suspend fun runSequence(
        seed: Int,
        tookEffect: MutableSet<Step>,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db =
            Room
                .inMemoryDatabaseBuilder<FinoteDatabase>(context)
                .setDriver(AndroidSQLiteDriver())
                .addCallback(TransactionFtsCallback())
                .build()
        val steps = mutableListOf<Step>()
        runCatching {
            val world = World(db, Random(seed))
            world.setUp()
            repeat(STEPS) {
                val step = world.nextStep()
                steps += step
                if (world.act(step)) tookEffect += step
                world.check()
            }
        }.onFailure {
            val what = (it as? Broken)?.message ?: it.javaClass.simpleName
            throw AssertionError("seed $seed: $what after $steps", it)
        }
        db.close()
    }
}

/** One ledger and the real use cases over it. Ids are counted or read in insert order, so a seed replays. */
private class World(
    private val db: FinoteDatabase,
    private val random: Random,
) {
    private val clock = MutableClock(Instant.parse("2026-01-01T03:00:00Z"), testZone)
    private val accounts = AccountRepositoryImpl(db, clock)
    private val ledger = TransactionRepositoryImpl(db, clock)
    private val tags = TagRepositoryImpl(db)
    private val trash = TrashRepositoryImpl(db, clock)
    private val tx = RoomTransactionRunner(db)
    private val add = AddTransactionUseCase(ledger, tags, tx, clock)
    private val recordRefund = RecordRefundUseCase(tx, ledger, add, clock)
    private val deleteTransaction = DeleteTransactionUseCase(ledger, tx, clock)
    private val removeAccount = DeleteAccountUseCase(accounts, tx, clock)
    private val removeTag = DeleteTagUseCase(tags, tx, clock)
    private val unpair = UnpairTransferUseCase(ledger, TransferPairRepositoryImpl(db, clock), tx, clock)
    private val trashStart = FakeTrashStartRepository()
    private val purgeTrash = PurgeTrashUseCase(trash, trashStart, clock)
    private val restoreTrash = restoreUseCase()
    private val deleteWithUndo =
        DeleteWithUndoUseCase(
            deleteTransaction,
            ledger,
            accounts,
            CategoryRepositoryImpl(db),
            RecurringRepositoryImpl(db),
            tx,
        )
    private val undoDelete = UndoDeleteUseCase(ledger, accounts, RecurringRepositoryImpl(db), trash, tx, clock)
    private val transferIds = mutableListOf<String>()
    private var ids = 0

    private fun restoreUseCase(): RestoreTrashUseCase {
        val recurring = RecurringRepositoryImpl(db)
        val write = WriteDuePeriodUseCase(recurring, accounts, add, tx, clock)
        val notifier = FakeRecurringNotifier()
        val sync =
            SyncRecurringUseCase(recurring, accounts, write, notifier, FakeRecurringScheduler(), tx, clock)
        return RestoreTrashUseCase(trash, accounts, ledger, recurring, tags, tx, clock, sync)
    }

    private fun newId(prefix: String) = "$prefix-${ids++}"

    private fun amount() = random.nextLong(1_000, 100_000)

    suspend fun setUp() = repeat(3) { addAccount() }

    /** Moves the clock, then picks. The clock never stands still, so creation and deletion times stay distinct. */
    fun nextStep(): Step {
        clock.now = clock.now.plusMillis(random.nextLong(1, Duration.ofDays(10).toMillis()))
        var left = random.nextInt(Step.entries.sumOf { it.weight })
        return Step.entries.first {
            left -= it.weight
            left < 0
        }
    }

    /** False when the step found nothing to do or was refused. */
    suspend fun act(step: Step): Boolean =
        when (step) {
            Step.ADD_ENTRY -> addEntry()
            Step.ADD_TRANSFER -> addTransfer()
            Step.PAIR -> pair()
            Step.SPLIT -> split()
            Step.REFUND -> refund()
            Step.DELETE_ROW -> deleteRow()
            Step.DELETE_ACCOUNT -> deleteAccount()
            Step.DELETE_TAG -> deleteTag()
            Step.ADD_ACCOUNT -> addAccount()
            Step.ADD_TAG -> addTag()
            Step.RESTORE -> restore()
            Step.PURGE -> purge()
            Step.UNDO -> undo()
        }

    private suspend fun rows(sql: String): List<Row> =
        db.useWriterConnection { connection ->
            connection.usePrepared(sql) { statement ->
                buildList {
                    while (statement.step()) {
                        add(
                            (0 until statement.getColumnCount()).associate {
                                statement.getColumnName(it) to
                                    if (statement.isNull(it)) null else statement.getText(it)
                            },
                        )
                    }
                }
            }
        }

    /** A live row of [table] matching [where]; now and then any row, so that refusals are walked too. */
    private suspend fun pick(
        table: String,
        where: String = "1",
    ): String? {
        val live = if (random.nextInt(10) == 0) "1" else "deletedAt IS NULL AND ($where)"
        return rows("SELECT id FROM $table WHERE $live ORDER BY rowid").randomOrNull(random)?.get("id")
    }

    private suspend fun twoAccounts(): Pair<String, String>? {
        val live = rows("SELECT id FROM accounts WHERE deletedAt IS NULL ORDER BY rowid").map { it.getValue("id")!! }
        if (live.size < 2) return null
        val (first, second) = live.shuffled(random)
        return first to second
    }

    private suspend fun someTags(): Set<String> =
        listOfNotNull(pick("tags"), pick("tags")).filterTo(mutableSetOf()) { random.nextBoolean() }

    /** A time in the last 20 days: every row counts at once. */
    private fun recently() = clock.millis() - random.nextLong(Duration.ofDays(20).toMillis())

    private suspend fun addEntry(): Boolean {
        val accountId = pick("accounts") ?: return false
        val type = if (random.nextInt(4) == 0) TransactionType.INCOME else TransactionType.EXPENSE
        val row = testRow(today(), newId("tx"), amount(), type, accountId, at = recently())
        return add(row, someTags()) is Outcome.Ok
    }

    private suspend fun addTransfer(): Boolean {
        val (from, to) = twoAccounts() ?: return false
        val row =
            testRow(today(), newId("tx"), amount(), TransactionType.TRANSFER, from, to, at = recently())
                .copy(feeAmount = random.nextLong(0, 2) * 1_000)
        return add(row, someTags()) is Outcome.Ok
    }

    private fun today() = clock.instant().atZone(testZone).toLocalDate()

    private suspend fun bankRow(
        type: TransactionType,
        accountId: String,
        amount: Long,
    ): Transaction {
        val id = newId("tx")
        val log =
            NotificationLog(
                id = "log-$id",
                packageName = "fake.bank",
                channelId = null,
                title = "t",
                content = "c",
                contentHash = "h-$id",
                postTime = clock.millis(),
                receivedAt = clock.millis(),
                status = NotificationStatus.CONFIRMED,
                failureReason = null,
            )
        db.notificationLogDao().insert(log.toEntity())
        return testRow(today(), id, amount, type, accountId, at = clock.millis(), createdAt = clock.millis())
            .copy(source = TransactionSource.NOTIFICATION_PARSER, notificationLogId = log.id)
    }

    /** Two bank rows folded into a transfer, written as the settlement writes them. */
    private suspend fun pair(): Boolean {
        val (from, to) = twoAccounts() ?: return false
        val amount = amount()
        val debit = bankRow(TransactionType.EXPENSE, from, amount)
        val credit = bankRow(TransactionType.INCOME, to, amount)
        val id = newId("transfer")
        ledger.add(debit)
        tags.replaceTransactionTags(debit.id, someTags())
        db.storageWrite {
            LedgerWriter(db, clock)
                .insertPaired(buildPairedTransfer(debit, credit, id, clock.millis()), credit, debit, clock.millis())
        }
        transferIds += id
        return true
    }

    private suspend fun split(): Boolean {
        val id = transferIds.randomOrNull(random) ?: return false
        return unpair(id) is Outcome.Ok
    }

    private suspend fun refund(): Boolean {
        val spend = pick("transactions", "type = 'EXPENSE'")
        val accountId = spend?.let { pick("accounts") }
        if (spend == null || accountId == null) return false
        val room = rows("SELECT amount FROM transactions WHERE id = '$spend'").single().getValue("amount")!!.toLong()
        val part = random.nextLong(1, room * 2 / 3 + 2)
        val date = today().minusDays(random.nextLong(5))
        return recordRefund(spend, part, accountId, date, "", someTags()) is Outcome.Ok
    }

    private suspend fun deleteRow(): Boolean {
        val id = pick("transactions") ?: return false
        return deleteTransaction(id) is Outcome.Ok
    }

    /** Half the time the account's rows are deleted first, as a user must before the account can go. */
    private suspend fun deleteAccount(): Boolean {
        val id = pick("accounts") ?: return false
        if (random.nextBoolean()) {
            rows(
                "SELECT id FROM transactions WHERE deletedAt IS NULL AND (accountId = '$id' OR toAccountId = '$id') " +
                    "ORDER BY rowid",
            ).forEach {
                deleteTransaction(it.getValue("id")!!)
                clock.now = clock.now.plusMillis(1)
            }
        }
        return removeAccount(id) is Outcome.Ok
    }

    private suspend fun deleteTag(): Boolean {
        val id = pick("tags") ?: return false
        return removeTag(id) is Outcome.Ok
    }

    private suspend fun addAccount(): Boolean {
        val id = newId("acc")
        val bank = "fake.bank".takeIf { random.nextInt(3) == 0 }
        db.accountDao().insert(account(id = id, currentBalance = START_BALANCE, bankPackageName = bank))
        db.accountIdentifierDao().insert(AccountIdentifierEntity("fake.bank", IdentifierKind.ACCOUNT, id, id))
        return true
    }

    private suspend fun addTag(): Boolean {
        // Few names, so that a restore meets a taken one.
        val name = "t${random.nextInt(8)}"
        if (tags.getLiveTags().any { it.name == name }) return false
        db.tagDao().insert(tag(id = newId("tag"), name = name))
        return true
    }

    private suspend fun restore(): Boolean {
        val items = trash.getItems()
        if (items.isEmpty()) return false
        val count = if (random.nextInt(5) == 0) items.size else random.nextInt(1, 5)
        val keys = items.shuffled(random).take(count).mapTo(LinkedHashSet()) { it.key }
        var confirmed = emptySet<RestoreWarning>()
        var result = restoreTrash(keys, confirmed)
        val asked = (result as? Outcome.Err)?.error as? TrashError.NeedsConfirmation
        if (asked != null) {
            confirmed = asked.reasons
            result = restoreTrash(keys, confirmed)
            val again = (result as? Outcome.Err)?.error is TrashError.NeedsConfirmation
            ensure(!again, "restore asked again after every reason was confirmed")
        }
        return result is Outcome.Ok
    }

    /** Deletes a live row and undoes that at once: every row must be as before. */
    private suspend fun undo(): Boolean {
        clock.now = clock.now.plusSeconds(1)
        val picked =
            rows(
                "SELECT id, accountId, toAccountId FROM transactions " +
                    "WHERE deletedAt IS NULL AND type != 'ADJUSTMENT' ORDER BY rowid",
            ).randomOrNull(random) ?: return false
        // A rebuild also writes the months that passed since the last one.
        listOfNotNull(picked["accountId"], picked["toAccountId"]).forEach { accounts.rebuildBalance(it) }
        val before = ledgerRows()
        val deleted = deleteWithUndo(picked.getValue("id")!!) as? Outcome.Ok
        val receipt = deleted?.value?.receipt
        ensure(receipt != null, "delete with undo gave no receipt")
        ensure(undoDelete(receipt!!) is Outcome.Ok, "undo was refused")
        ensure(ledgerRows() == before, "undo did not give the ledger back")
        return true
    }

    /** Every rebuild stamps `updatedAt` of accounts and snapshots, so it is left out. */
    private suspend fun ledgerRows(): List<List<Row>> =
        listOf(
            rows("SELECT * FROM transactions ORDER BY id"),
            rows("SELECT * FROM accounts ORDER BY id").map { it - "updatedAt" },
            rows("SELECT * FROM account_balance_snapshots ORDER BY id").map { it - "updatedAt" },
            rows("SELECT * FROM transaction_tag_cross_ref ORDER BY transactionId, tagId"),
        )

    /** What a purge must leave exactly as it was, the links it may touch, and what it may take. */
    private inner class State(
        val transactions: List<Row>,
        val accounts: List<Row>,
        val tags: List<Row>,
        val snapshots: List<Row>,
    ) {
        val ids = transactions.mapTo(HashSet()) { it["id"] }
        val live = transactions.filter { it.isLive() }
        val liveAccounts = accounts.filter { it.isLive() }
        val liveTags = tags.filter { it.isLive() }

        private fun Row.isLive() = this["deletedAt"] == null
    }

    private suspend fun state() =
        State(
            rows("SELECT * FROM transactions ORDER BY id"),
            rows("SELECT * FROM accounts ORDER BY id"),
            rows("SELECT * FROM tags ORDER BY id"),
            rows(
                "SELECT s.* FROM account_balance_snapshots AS s JOIN accounts AS a ON a.id = s.accountId " +
                    "WHERE a.deletedAt IS NULL ORDER BY s.id",
            ),
        )

    private suspend fun purge(): Boolean {
        val before = state()
        purgeTrash()
        val after = state()
        val expected =
            before.live.map {
                val target = it["refundForTransactionId"]
                if (target != null && target !in after.ids) it + ("refundForTransactionId" to null) else it
            }
        ensure(after.live == expected, "purge changed a live transaction")
        ensure(after.liveAccounts == before.liveAccounts, "purge changed a live account")
        ensure(after.liveTags == before.liveTags, "purge changed a live tag")
        ensureNothingWentEarly(before, after)
        ensure(after.snapshots == before.snapshots, "purge changed a live snapshot")
        val lost =
            before.transactions.any {
                val transfer = it["pairedIntoId"]
                transfer != null && transfer in after.ids && it["id"] !in after.ids
            }
        ensure(!lost, "purge took an original of a transfer that is still there")
        val dangling =
            after.transactions.any { row ->
                listOfNotNull(row["pairedIntoId"], row["refundForTransactionId"]).any { it !in after.ids }
            }
        ensure(!dangling, "purge left a link to a missing row")
        return after.ids.size < before.ids.size
    }

    /** An item may go only 30 days after `max(deletedAt, start)`. */
    private fun ensureNothingWentEarly(
        before: State,
        after: State,
    ) {
        val start = checkNotNull(trashStart.stored)
        val gone =
            listOf(
                before.transactions to after.transactions,
                before.accounts to after.accounts,
                before.tags to after.tags,
            ).flatMap { (old, new) ->
                val kept = new.mapTo(HashSet()) { it["id"] }
                old.filter { it["id"] !in kept }
            }
        val early =
            gone.any {
                val deletedAt = it["deletedAt"]?.toLong()
                deletedAt == null || maxOf(deletedAt, start) + Duration.ofDays(30).toMillis() > clock.millis()
            }
        ensure(!early, "purge took an item before it was due")
    }

    suspend fun check() {
        val live = rows("SELECT * FROM transactions WHERE deletedAt IS NULL")
        val endOfToday =
            today()
                .plusDays(1)
                .atStartOfDay(testZone)
                .toInstant()
                .toEpochMilli()
        val counted = live.filter { it.getValue("timestamp")!!.toLong() < endOfToday }
        rows("SELECT id, initialBalance, currentBalance FROM accounts WHERE deletedAt IS NULL").forEach { account ->
            val sum = counted.sumOf { effect(it, account.getValue("id")!!) }
            val expected = account.getValue("initialBalance")!!.toLong() + sum
            ensure(account.getValue("currentBalance")!!.toLong() == expected, "balance of a live account")
        }
        ensure(rows("PRAGMA foreign_key_check").isEmpty(), "foreign keys")
        val refunded =
            live
                .filter { it["type"] == "REFUND" && it["refundForTransactionId"] != null }
                .groupBy { it["refundForTransactionId"] }
        live.filter { it["type"] == "EXPENSE" }.forEach { spend ->
            val sum = refunded[spend["id"]].orEmpty().sumOf { it.getValue("amount")!!.toLong() }
            ensure(sum <= spend.getValue("amount")!!.toLong(), "refunds above their spend")
        }
    }

    /** What [row] does to the balance of [accountId], written here on purpose and not taken from the app. */
    private fun effect(
        row: Row,
        accountId: String,
    ): Long {
        val amount = row.getValue("amount")!!.toLong()
        var effect = 0L
        if (row["accountId"] == accountId) {
            val isIn =
                row["type"] == "INCOME" || row["type"] == "REFUND" || row["adjustmentDirection"] == "IN"
            effect += (if (isIn) amount else -amount) - row.getValue("feeAmount")!!.toLong()
        }
        if (row["type"] == "TRANSFER" && row["toAccountId"] == accountId) effect += amount
        return effect
    }
}
