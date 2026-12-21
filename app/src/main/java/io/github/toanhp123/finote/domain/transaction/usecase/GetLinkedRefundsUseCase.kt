package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import javax.inject.Inject

class GetLinkedRefundsUseCase
    @Inject
    constructor(
        private val repository: TransactionRepository,
    ) {
        /** The live refunds of the spend [originalId], newest first. */
        suspend operator fun invoke(originalId: String): List<Transaction> = repository.getLinkedRefunds(originalId)
    }
