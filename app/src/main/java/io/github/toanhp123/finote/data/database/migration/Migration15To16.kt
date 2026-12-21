package io.github.toanhp123.finote.data.database.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Adds `transactions.refundForTransactionId`. Old rows keep `NULL`: no refund was linked before. */
val MIGRATION_15_16: Migration =
    object : Migration(15, 16) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `transactions` ADD COLUMN `refundForTransactionId` TEXT")
            // Same SQL as `16.json`, or schema validation fails.
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_refundForTransactionId` " +
                    "ON `transactions` (`refundForTransactionId`)",
            )
        }
    }
