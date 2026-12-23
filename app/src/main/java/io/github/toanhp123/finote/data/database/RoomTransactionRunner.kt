package io.github.toanhp123.finote.data.database

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import javax.inject.Inject

/**
 * Runs [TransactionRunner.write] in one Room write transaction. An `Err` result rolls back
 * by throwing a private signal from inside the transaction and catching it outside.
 *
 * Room 3.0.3: `SQLCipherDriver` and `AndroidSQLiteDriver` both report `hasConnectionPool = true`, so Room uses
 * `PassthroughConnectionPool`. A nested call sends a plain nested `BEGIN`, not a savepoint, and the driver's session
 * counts it as one more level of the same transaction. So an inner `storageWrite` joins the outer transaction.
 *
 * A nested write that fails marks the outer transaction as failed: the outer `END` then rolls everything back
 * without throwing, even when the block goes on and returns `Ok`. So after an inner `Err`, or a caught exception
 * from a nested write, a block must return `Err` or throw.
 */
class RoomTransactionRunner
    @Inject
    constructor(
        private val db: FinoteDatabase,
    ) : TransactionRunner {
        private class RollbackSignal : Throwable(null, null, false, false)

        override suspend fun <T, E> write(block: suspend () -> Outcome<T, E>): Outcome<T, E> {
            val signal = RollbackSignal()
            var rolledBack: Outcome<T, E>? = null
            return try {
                db.storageWrite {
                    val outcome = block()
                    if (outcome is Outcome.Err<*>) {
                        rolledBack = outcome
                        throw signal
                    }
                    outcome
                }
            } catch (e: RollbackSignal) {
                if (e !== signal) throw e
                checkNotNull(rolledBack)
            }
        }
    }
