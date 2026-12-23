package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.trash.repository.TrashStartRepository

class FakeTrashStartRepository(
    var stored: Long? = null,
) : TrashStartRepository {
    override suspend fun getStart(): Long? = stored

    override suspend fun setStart(start: Long) {
        stored = start
    }
}
