package io.github.toanhp123.finote.data.trash.repository

import io.github.toanhp123.finote.data.account.local.entity.AccountEntity
import io.github.toanhp123.finote.data.account.mapper.toDomain
import io.github.toanhp123.finote.data.database.FinoteDatabase
import io.github.toanhp123.finote.data.database.mapStorageErrors
import io.github.toanhp123.finote.data.database.storage
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.tag.local.entity.TagEntity
import io.github.toanhp123.finote.data.tag.mapper.toDomain
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.data.transaction.repository.LedgerWriter
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.domain.trash.repository.TrashRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import javax.inject.Inject

private val NEWEST_FIRST =
    compareByDescending<TrashItem> { it.deletedAt }.thenBy { it.key.kind }.thenBy { it.key.id }

class TrashRepositoryImpl
    @Inject
    constructor(
        private val db: FinoteDatabase,
        clock: Clock,
    ) : TrashRepository {
        private val trash = db.trashDao()
        private val accounts = db.accountDao()
        private val transactions = db.transactionDao()
        private val ledger = LedgerWriter(db, clock)

        override fun observeItems(): Flow<List<TrashItem>> =
            combine(trash.observeTransactions(), trash.observeAccounts(), trash.observeTags(), ::toItems)
                .mapStorageErrors()

        override suspend fun getItems(): List<TrashItem> =
            storage { toItems(trash.getTransactions(), trash.getAccounts(), trash.getTags()) }

        override suspend fun getLiveAdjustments(accountIds: Set<String>): List<Transaction> =
            storage { trash.getLiveAdjustments(accountIds).map { it.toDomain() } }

        override suspend fun getMergedInto(accountIds: Set<String>): List<Account> =
            storage { trash.getMergedInto(accountIds).map { it.toDomain() } }

        override suspend fun getLiveAccounts(): List<Account> =
            storage { trash.getLiveAccounts().map { it.toDomain() } }

        override suspend fun restoreLedger(
            accountIds: Set<String>,
            transactionIds: Set<String>,
            now: Long,
        ) {
            db.storageWrite {
                accountIds.forEach { id ->
                    val account = checkNotNull(accounts.getById(id))
                    accounts.update(account.copy(deletedAt = null, isPrimary = false, updatedAt = now))
                }
                val rows =
                    transactionIds.map { id ->
                        val row = checkNotNull(transactions.getById(id))
                        // `updatedAt > createdAt` marks the row as touched, so auto-pairing leaves it alone.
                        row
                            .copy(deletedAt = null, updatedAt = maxOf(now, row.createdAt + 1))
                            .also { transactions.update(it) }
                    }
                // As on first booking, a notification row cold-starts its accounts: a start may have moved without it.
                // Only once every row is live, so that a start is recomputed (and locked) from all of them.
                rows
                    .filter { it.source == TransactionSource.NOTIFICATION_PARSER }
                    .flatMap { it.accountIds() }
                    .toSet()
                    .forEach { ledger.coldStart(it) }
                ledger.rebuild(accountIds + rows.flatMap { it.accountIds() })
            }
        }

        override suspend fun purge(deletedThrough: Long) {
            db.storageWrite {
                // The order follows the foreign keys, which are RESTRICT: rows before their accounts and categories.
                trash.purgeTransactions(deletedThrough)
                trash.purgeOrphanedOriginals(deletedThrough)
                trash.clearDeadRefundLinks()
                trash.purgeIdentifiers(deletedThrough)
                trash.purgeAccounts(deletedThrough)
                do {
                    val removed = trash.purgeCategories(deletedThrough)
                } while (removed > 0)
                trash.purgeTags(deletedThrough)
            }
        }

        private fun TransactionEntity.accountIds() = setOfNotNull(accountId, toAccountId)

        private fun toItems(
            transactions: List<TransactionEntity>,
            accounts: List<AccountEntity>,
            tags: List<TagEntity>,
        ): List<TrashItem> =
            buildList {
                transactions.forEach { add(TrashItem.DeletedTransaction(it.toDomain())) }
                accounts.forEach { add(TrashItem.DeletedAccount(it.toDomain())) }
                tags.forEach { add(TrashItem.DeletedTag(it.toDomain())) }
            }.sortedWith(NEWEST_FIRST)
    }
