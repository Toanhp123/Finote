package io.github.toanhp123.finote.domain.tag.model

/** A label the user puts on transactions. [color] is an ARGB int. An archived tag stays on its transactions. */
data class Tag(
    val id: String,
    val name: String,
    val color: Int,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
) {
    // The name must never reach a log or crash report.
    override fun toString() = "Tag(id=$id)"
}
