package io.github.toanhp123.finote.data.database

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import io.github.toanhp123.finote.data.account.local.dao.AccountBalanceSnapshotDao
import io.github.toanhp123.finote.data.account.local.dao.AccountDao
import io.github.toanhp123.finote.data.account.local.dao.AccountIdentifierDao
import io.github.toanhp123.finote.data.account.local.dao.AccountMergeDao
import io.github.toanhp123.finote.data.account.local.entity.AccountBalanceSnapshotEntity
import io.github.toanhp123.finote.data.account.local.entity.AccountEntity
import io.github.toanhp123.finote.data.account.local.entity.AccountIdentifierEntity
import io.github.toanhp123.finote.data.budget.local.dao.BudgetDao
import io.github.toanhp123.finote.data.budget.local.entity.BudgetEntity
import io.github.toanhp123.finote.data.budget.local.entity.BudgetMonthEntity
import io.github.toanhp123.finote.data.category.local.dao.CategoryDao
import io.github.toanhp123.finote.data.category.local.dao.CategoryKeywordRuleDao
import io.github.toanhp123.finote.data.category.local.entity.CategoryEntity
import io.github.toanhp123.finote.data.category.local.entity.CategoryKeywordRuleEntity
import io.github.toanhp123.finote.data.notification.local.dao.NotificationLogDao
import io.github.toanhp123.finote.data.notification.local.dao.ParserRuleDao
import io.github.toanhp123.finote.data.notification.local.dao.UserIgnoreKeywordDao
import io.github.toanhp123.finote.data.notification.local.entity.NotificationLogEntity
import io.github.toanhp123.finote.data.notification.local.entity.ParserRuleEntity
import io.github.toanhp123.finote.data.notification.local.entity.UserIgnoreKeywordEntity
import io.github.toanhp123.finote.data.recurring.local.dao.RecurringDao
import io.github.toanhp123.finote.data.recurring.local.entity.RecurringPeriodEntity
import io.github.toanhp123.finote.data.recurring.local.entity.RecurringPlanEntity
import io.github.toanhp123.finote.data.search.local.dao.SearchDao
import io.github.toanhp123.finote.data.search.local.entity.TransactionFtsEntity
import io.github.toanhp123.finote.data.tag.local.dao.TagDao
import io.github.toanhp123.finote.data.tag.local.entity.TagEntity
import io.github.toanhp123.finote.data.tag.local.entity.TransactionTagCrossRef
import io.github.toanhp123.finote.data.transaction.local.dao.TransactionDao
import io.github.toanhp123.finote.data.transaction.local.dao.TransferPairDao
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import io.github.toanhp123.finote.data.trash.local.dao.TrashDao

/** Schema version. Raising it needs a new `app/schemas/.../N.json` and a migration; see `MigrationPolicy.kt`. */
const val DATABASE_VERSION = 18

@Database(
    entities =
        [
            AccountEntity::class,
            AccountIdentifierEntity::class,
            AccountBalanceSnapshotEntity::class,
            CategoryEntity::class,
            TransactionEntity::class,
            TagEntity::class,
            TransactionTagCrossRef::class,
            ParserRuleEntity::class,
            NotificationLogEntity::class,
            UserIgnoreKeywordEntity::class,
            CategoryKeywordRuleEntity::class,
            BudgetEntity::class,
            BudgetMonthEntity::class,
            TransactionFtsEntity::class,
            RecurringPlanEntity::class,
            RecurringPeriodEntity::class,
        ],
    version = DATABASE_VERSION,
    autoMigrations = [AutoMigration(from = 17, to = 18)],
    exportSchema = true,
)
abstract class FinoteDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao

    abstract fun accountIdentifierDao(): AccountIdentifierDao

    abstract fun accountMergeDao(): AccountMergeDao

    abstract fun accountBalanceSnapshotDao(): AccountBalanceSnapshotDao

    abstract fun categoryDao(): CategoryDao

    abstract fun transactionDao(): TransactionDao

    abstract fun transferPairDao(): TransferPairDao

    abstract fun tagDao(): TagDao

    abstract fun searchDao(): SearchDao

    abstract fun parserRuleDao(): ParserRuleDao

    abstract fun notificationLogDao(): NotificationLogDao

    abstract fun userIgnoreKeywordDao(): UserIgnoreKeywordDao

    abstract fun keywordRuleDao(): CategoryKeywordRuleDao

    abstract fun budgetDao(): BudgetDao

    abstract fun recurringDao(): RecurringDao

    abstract fun trashDao(): TrashDao
}
