package io.github.toanhp123.finote.domain.transaction.service

import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

/** Every account the row touches (source, and destination of a transfer) is in [liveAccountIds]. */
fun Transaction.isOpenable(liveAccountIds: Set<String>): Boolean =
    accountId in liveAccountIds && (toAccountId == null || toAccountId in liveAccountIds)

/** Openable, and no balance correction. */
fun Transaction.isSwipeable(usableAccountIds: Set<String>): Boolean =
    type != TransactionType.ADJUSTMENT && isOpenable(usableAccountIds)
