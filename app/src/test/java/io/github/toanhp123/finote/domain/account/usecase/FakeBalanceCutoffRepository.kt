package io.github.toanhp123.finote.domain.account.usecase

import io.github.toanhp123.finote.domain.account.repository.BalanceCutoffRepository

class FakeBalanceCutoffRepository(
    var stored: Long? = null,
) : BalanceCutoffRepository {
    override suspend fun getCutoff(): Long? = stored

    override suspend fun setCutoff(cutoff: Long) {
        stored = cutoff
    }
}
