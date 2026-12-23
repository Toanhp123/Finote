package io.github.toanhp123.finote.domain.trash.model

/**
 * What a restore did: [count] is the picked items that came back, [extraAccounts] the deleted accounts that came along
 * with their transactions. [skippedTags] stayed in the trash because a live tag has the name.
 */
data class Restored(
    val count: Int,
    val extraAccounts: Int,
    val unlinkedRefunds: Int,
    val skippedTags: Int,
)
