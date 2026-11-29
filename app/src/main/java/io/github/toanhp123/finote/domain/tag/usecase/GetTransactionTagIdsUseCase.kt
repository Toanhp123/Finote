package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import javax.inject.Inject

class GetTransactionTagIdsUseCase
    @Inject
    constructor(
        private val repository: TagRepository,
    ) {
        /** Ids of the live tags on the transaction, archived ones included. */
        suspend operator fun invoke(transactionId: String): Set<String> = repository.getTransactionTagIds(transactionId)
    }
