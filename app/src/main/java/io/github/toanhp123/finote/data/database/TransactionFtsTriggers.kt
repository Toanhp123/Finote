package io.github.toanhp123.finote.data.database

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** The three triggers that keep `transaction_fts` in step with `transactions`. */
private val TRIGGER_NAMES = listOf("transaction_fts_ai", "transaction_fts_au", "transaction_fts_ad")

/** `đ` is a letter of its own for `unicode61`, so it is folded to `d` here. A NULL would blank the whole body. */
private fun foldedBody(prefix: String) =
    "replace(replace(coalesce(${prefix}merchantName, '') || ' ' || coalesce(${prefix}note, ''), 'đ', 'd'), 'Đ', 'D')"

/** Indexes every `transactions` row, for the migration. */
val TRANSACTION_FTS_BACKFILL_SQL =
    "INSERT INTO transaction_fts(docid, transactionId, body) SELECT rowid, id, ${foldedBody("")} FROM transactions"

/**
 * Creates the triggers. `docid` is the rowid of the transactions row, and the update and delete triggers find the
 * index row by it. `transactions` has a text primary key, so that rowid is implicit: never `VACUUM` without
 * rebuilding `transaction_fts`, or a renumbered rowid makes a trigger delete the wrong index row.
 */
fun createTransactionFtsTriggers(connection: SQLiteConnection) {
    connection.execSQL(
        "CREATE TRIGGER IF NOT EXISTS transaction_fts_ai AFTER INSERT ON transactions BEGIN " +
            "INSERT INTO transaction_fts(docid, transactionId, body) " +
            "VALUES (new.rowid, new.id, ${foldedBody("new.")}); END",
    )
    connection.execSQL(
        "CREATE TRIGGER IF NOT EXISTS transaction_fts_au AFTER UPDATE OF merchantName, note ON transactions BEGIN " +
            "DELETE FROM transaction_fts WHERE docid = old.rowid; " +
            "INSERT INTO transaction_fts(docid, transactionId, body) " +
            "VALUES (new.rowid, new.id, ${foldedBody("new.")}); END",
    )
    connection.execSQL(
        "CREATE TRIGGER IF NOT EXISTS transaction_fts_ad AFTER DELETE ON transactions BEGIN " +
            "DELETE FROM transaction_fts WHERE docid = old.rowid; END",
    )
}

/**
 * Creates the triggers on a new database in [onCreate]. A version change without a migration takes Room's destructive
 * path, which skips [onCreate] and calls `onDestructiveMigration` while the tables do not exist yet, so that path
 * creates them in [onOpen], which runs right after the schema is committed. [onOpen] also repairs a dead process.
 */
class TransactionFtsCallback : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) = createTransactionFtsTriggers(connection)

    override suspend fun onOpen(connection: SQLiteConnection) {
        if (countTriggers(connection) == TRIGGER_NAMES.size) return
        // Room runs onOpen outside a transaction, so a failure must not leave only some of the triggers.
        connection.immediateTransaction { createTransactionFtsTriggers(connection) }
    }

    private fun countTriggers(connection: SQLiteConnection): Int {
        val names = TRIGGER_NAMES.joinToString { "'$it'" }
        val sql = "SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name IN ($names)"
        return connection.prepare(sql).use {
            it.step()
            it.getLong(0).toInt()
        }
    }
}
