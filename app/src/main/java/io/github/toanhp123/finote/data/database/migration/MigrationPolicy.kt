package io.github.toanhp123.finote.data.database.migration

import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import io.github.toanhp123.finote.data.database.FinoteDatabase

/** First version that may hold real data. Versions below it never left a developer's phone. */
private const val FIRST_KEPT_VERSION = 8

/** Hand-written migrations. Simple changes use `AutoMigration` on [FinoteDatabase] instead. */
val FINOTE_MIGRATIONS: List<Migration> =
    listOf(
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11,
        MIGRATION_11_12,
        MIGRATION_12_13,
        MIGRATION_13_14,
        MIGRATION_14_15,
        MIGRATION_15_16,
        MIGRATION_16_17,
    )

/**
 * Versions below [FIRST_KEPT_VERSION] may be dropped. From it on, a missing migration or a downgrade throws and
 * keeps the file: a crash is recoverable with a fixed build, a wiped ledger is not.
 */
fun RoomDatabase.Builder<FinoteDatabase>.applyMigrationPolicy(): RoomDatabase.Builder<FinoteDatabase> =
    apply {
        // One call per item: Room's builder accumulates both lists, and a loop avoids a vararg spread.
        FINOTE_MIGRATIONS.forEach { addMigrations(it) }
        for (version in 1 until FIRST_KEPT_VERSION) fallbackToDestructiveMigrationFrom(dropAllTables = true, version)
    }
