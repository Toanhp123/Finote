package io.github.toanhp123.finote.data.account.local.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import io.github.toanhp123.finote.data.account.local.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

// The one rule for which accounts are live and in what order, watched here and read inside the ledger snapshot.
private const val LIVE_ACCOUNTS =
    "SELECT * FROM accounts WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC, id ASC"

@Dao
interface AccountDao {
    @Insert
    suspend fun insert(account: AccountEntity)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: String): AccountEntity?

    @Query(LIVE_ACCOUNTS)
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query(LIVE_ACCOUNTS)
    suspend fun getAccounts(): List<AccountEntity>

    @Query("SELECT COUNT(*) FROM recurring_plans WHERE accountId = :id OR toAccountId = :id")
    suspend fun countRecurringPlans(id: String): Int

    /** Live accounts with a live row in `[from, until)`. Same touch rule as `TransactionDao.getActiveByAccount`. */
    @Query(
        "SELECT id FROM accounts WHERE deletedAt IS NULL AND EXISTS (SELECT 1 FROM transactions AS t " +
            "WHERE t.deletedAt IS NULL AND t.timestamp >= :from AND t.timestamp < :until " +
            "AND (t.accountId = accounts.id OR (t.type = 'TRANSFER' AND t.toAccountId = accounts.id))) " +
            "ORDER BY id",
    )
    suspend fun getIdsWithRowsBetween(
        from: Long,
        until: Long,
    ): List<String>

    @Query("SELECT MAX(sortOrder) FROM accounts")
    suspend fun getMaxSortOrder(): Int?

    @Query("SELECT * FROM accounts WHERE bankPackageName IS NOT NULL")
    suspend fun getWithBankKey(): List<AccountEntity>

    @Query("UPDATE accounts SET isPrimary = 0, updatedAt = :now WHERE isPrimary = 1 AND id != :id")
    suspend fun clearPrimaryExcept(
        id: String,
        now: Long,
    )

    @Query("UPDATE accounts SET sortOrder = :sortOrder, updatedAt = :now WHERE id = :id")
    suspend fun setSortOrder(
        id: String,
        sortOrder: Int,
        now: Long,
    )
}
