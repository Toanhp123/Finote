package io.github.toanhp123.finote.domain.trash.model

/** The trash, newest deletion first. [startedAt] is when the 30 days began to run; null before the first purge. */
data class Trash(
    val items: List<TrashItem>,
    val startedAt: Long?,
) {
    override fun toString() = "Trash(items=${items.size})"
}
