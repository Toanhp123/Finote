package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.trash.model.Trash
import io.github.toanhp123.finote.domain.trash.repository.TrashRepository
import io.github.toanhp123.finote.domain.trash.repository.TrashStartRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ObserveTrashUseCase
    @Inject
    constructor(
        private val repository: TrashRepository,
        private val starts: TrashStartRepository,
    ) {
        /** The start is read on each emission: the first purge may store it while the screen is open. */
        operator fun invoke(): Flow<Trash> = repository.observeItems().map { Trash(it, starts.getStart()) }
    }
