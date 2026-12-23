package io.github.toanhp123.finote.domain.trash.repository

/** When the 30 days of the trash began to run on this phone, epoch ms. */
interface TrashStartRepository {
    /** Null when nothing was stored yet. */
    suspend fun getStart(): Long?

    suspend fun setStart(start: Long)
}
