package io.github.toanhp123.finote.data.database.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import io.github.toanhp123.finote.data.database.TRANSACTION_FTS_BACKFILL_SQL
import io.github.toanhp123.finote.data.database.createTransactionFtsTriggers

/** Adds the search index and its triggers, then indexes every row, soft-deleted ones included. */
val MIGRATION_14_15: Migration =
    object : Migration(14, 15) {
        override suspend fun migrate(connection: SQLiteConnection) {
            // Same SQL as `15.json`, or schema validation fails.
            connection.execSQL(
                "CREATE VIRTUAL TABLE IF NOT EXISTS `transaction_fts` USING FTS4(`transactionId` TEXT NOT NULL, " +
                    "`body` TEXT NOT NULL, tokenize=unicode61 `remove_diacritics=2`, notindexed=`transactionId`)",
            )
            createTransactionFtsTriggers(connection)
            // `docid` is set to the rowid, or the triggers would later delete the wrong index rows.
            connection.execSQL(TRANSACTION_FTS_BACKFILL_SQL)
        }
    }
