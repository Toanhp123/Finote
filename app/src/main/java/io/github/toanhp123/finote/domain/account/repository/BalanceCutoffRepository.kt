package io.github.toanhp123.finote.domain.account.repository

/** The balance cutoff that the stored balances were last refreshed to, epoch ms. */
interface BalanceCutoffRepository {
    /** Null when nothing was stored yet. */
    suspend fun getCutoff(): Long?

    suspend fun setCutoff(cutoff: Long)
}
