package io.github.toanhp123.finote.domain.trash.model

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.transaction.model.Transaction

/** A soft-deleted row the user may bring back. [deletedAt] is epoch ms. */
sealed interface TrashItem {
    val key: TrashKey
    val deletedAt: Long

    data class DeletedTransaction(
        val transaction: Transaction,
    ) : TrashItem {
        override val key get() = TrashKey(TrashKind.TRANSACTION, transaction.id)
        override val deletedAt get() = checkNotNull(transaction.deletedAt)
    }

    data class DeletedAccount(
        val account: Account,
    ) : TrashItem {
        override val key get() = TrashKey(TrashKind.ACCOUNT, account.id)
        override val deletedAt get() = checkNotNull(account.deletedAt)
    }

    data class DeletedTag(
        val tag: Tag,
    ) : TrashItem {
        override val key get() = TrashKey(TrashKind.TAG, tag.id)
        override val deletedAt get() = checkNotNull(tag.deletedAt)
    }
}

/** Identifies an item across the three tables. */
data class TrashKey(
    val kind: TrashKind,
    val id: String,
)

enum class TrashKind { TRANSACTION, ACCOUNT, TAG }
