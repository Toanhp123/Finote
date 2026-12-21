package io.github.toanhp123.finote.ui.cashentry.logic

import io.github.toanhp123.finote.ui.cashentry.CashEntryEffect
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import java.time.Clock

/** What the sheet was opened for; it decides what a value of the live lists does. */
internal enum class SheetMode { CREATE, EDIT, FROM_LOG, REFUND }

/** What one value of the live lists does: the [state] after it, and what the host is told. */
internal class ListsStep(
    val state: CashEntryState,
    val effects: List<CashEntryEffect> = emptyList(),
)

private val CLOSE = listOf(CashEntryEffect.Close)

/**
 * The sheet after one value of the live [lists]. [isFirst] is true for the first value. The first value of an edit
 * or a refund fills the form, or closes the sheet when there is nothing to fill it with; later values keep the lists
 * live.
 */
internal fun CashEntryState.afterLists(
    mode: SheetMode,
    lists: CashEntryLists,
    isFirst: Boolean,
    clock: Clock,
): ListsStep {
    val accounts = lists.accounts
    val categories = lists.categories
    return when (mode) {
        SheetMode.CREATE -> {
            ListsStep(withCreateLists(lists.start.choices, isFirst, accounts, categories))
        }

        SheetMode.FROM_LOG -> {
            afterInboxLists(lists, clock)
        }

        SheetMode.REFUND -> {
            if (isLoading) {
                fillOrClose(
                    filledForRefund(lists.start, accounts, categories),
                )
            } else {
                ListsStep(withInboxLists(accounts, categories))
            }
        }

        SheetMode.EDIT -> {
            if (isLoading) {
                fillOrClose(
                    filledForEdit(lists.start, accounts, categories, lists.tags, clock),
                )
            } else {
                afterLaterEditLists(lists)
            }
        }
    }
}

private fun CashEntryState.fillOrClose(filled: CashEntryState?): ListsStep =
    if (filled == null) ListsStep(this, CLOSE) else ListsStep(filled)

// Never picks another account: a source that left the list ends the edit. Close goes out on the visible to hidden
// step only, so it goes out once; the sheet may never report "settled hidden" itself.
private fun CashEntryState.afterLaterEditLists(lists: CashEntryLists): ListsStep {
    val next = withEditLists(lists.accounts, lists.categories)
    return ListsStep(next, if (isVisible && lists.accounts.none { it.id == selectedAccountId }) CLOSE else emptyList())
}

// The item fills the form once. An item that is gone ends the sheet with the "already handled" message.
private fun CashEntryState.afterInboxLists(
    lists: CashEntryLists,
    clock: Clock,
): ListsStep {
    val inbox = lists.start.inbox
    return when {
        inbox == null -> {
            if (isVisible) {
                ListsStep(copy(isVisible = false), listOf(CashEntryEffect.ShowAlreadyHandled, CashEntryEffect.Close))
            } else {
                ListsStep(this)
            }
        }

        isLoading -> {
            val offered = lists.categories.offeredFor(inbox.prefill.type, keptCategoryId)
            ListsStep(filledFromInbox(inbox, lists.accounts, offered, clock))
        }

        else -> {
            ListsStep(withInboxLists(lists.accounts, lists.categories))
        }
    }
}
