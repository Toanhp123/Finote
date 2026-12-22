package io.github.toanhp123.finote.data.database.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Adds the credit card columns and the log's available amount. Old rows keep `NULL`: nothing was recorded before. Also
 * clears `postBalance` of card rows: a card has no valid reading before 17, only a bank balance when a bank number was
 * linked to it by mistake.
 */
val MIGRATION_16_17: Migration =
    object : Migration(16, 17) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `accounts` ADD COLUMN `creditLimit` INTEGER")
            connection.execSQL("ALTER TABLE `accounts` ADD COLUMN `statementDay` INTEGER")
            connection.execSQL("ALTER TABLE `accounts` ADD COLUMN `dueDay` INTEGER")
            connection.execSQL("ALTER TABLE `notification_logs` ADD COLUMN `parsedAvailableCredit` INTEGER")
            connection.execSQL(
                "UPDATE `transactions` SET `postBalance` = NULL " +
                    "WHERE `accountId` IN (SELECT `id` FROM `accounts` WHERE `type` = 'CREDIT_CARD')",
            )
        }
    }
