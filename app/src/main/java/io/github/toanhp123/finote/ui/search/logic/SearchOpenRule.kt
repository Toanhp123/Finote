package io.github.toanhp123.finote.ui.search.logic

import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.transactions.logic.isOpenable

/** The edit sheet refuses an adjustment and closes at once, so a result row of one stays read-only. */
fun Transaction.isOpenableFromSearch(liveAccountIds: Set<String>): Boolean =
    type != TransactionType.ADJUSTMENT && isOpenable(liveAccountIds)
