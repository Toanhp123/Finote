package io.github.toanhp123.finote.ui.settings.trash

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.domain.trash.model.Trash
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.domain.trash.model.TrashKey
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.settings.trash.logic.TrashDay
import java.time.LocalDate
import io.github.toanhp123.finote.domain.trash.model.Restored as RestoreResult

/**
 * [days] is [trash] grouped for the list. [accountsById] holds live and trashed accounts. [selected] is null while the
 * select mode is off; an empty set is the mode with nothing picked. [opened] is the item of the open sheet and
 * [openedTags] the tags of its transaction. [pending] is what the running or asked restore is about, and [warnings]
 * why it asks: the dialog is open while they are not empty. [isLoading] is true until the first result; [hasError] is
 * a first load that failed (a reload that fails with the list on screen keeps it).
 */
data class TrashState(
    /** Today, from CurrentDay; the screen never reads a clock. */
    val today: LocalDate,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val trash: Trash = Trash(emptyList(), startedAt = null),
    val days: List<TrashDay> = emptyList(),
    val accountsById: Map<String, Account> = emptyMap(),
    val categoriesById: Map<String, Category> = emptyMap(),
    val selected: Set<TrashKey>? = null,
    val opened: TrashItem? = null,
    val openedTags: List<Tag> = emptyList(),
    val pending: Set<TrashKey> = emptySet(),
    val warnings: Set<RestoreWarning> = emptySet(),
    val isRestoring: Boolean = false,
) {
    // Names, notes and amounts must never reach a log or crash report.
    override fun toString() = "TrashState"
}

/** One long press. Not a data class: a second press on the same row is a new request. */
class TrashMenuRequest(
    val key: TrashKey,
    val source: MenuSource,
)

sealed interface TrashIntent {
    /** A row was tapped: it toggles in the select mode and opens the sheet outside it. */
    data class RowClicked(
        val key: TrashKey,
    ) : TrashIntent

    /** The select mode takes this row, and starts if it was off. */
    data class RowSelected(
        val key: TrashKey,
    ) : TrashIntent

    /** "Restore" in the menu of a row: the button of the sheet, for that row. */
    data class RowRestoreClicked(
        val key: TrashKey,
    ) : TrashIntent

    data object SelectClicked : TrashIntent

    data object SelectAllClicked : TrashIntent

    /** Close or Back in the select mode. */
    data object SelectionClosed : TrashIntent

    /** The button of the open sheet, else of the selection. */
    data object RestoreClicked : TrashIntent

    data object SheetDismissed : TrashIntent

    data object RestoreConfirmed : TrashIntent

    data object RestoreCancelled : TrashIntent

    /** The user asked to load the trash again after a storage error. */
    data object RetryClicked : TrashIntent

    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : TrashIntent
}

sealed interface TrashEffect {
    data class Restored(
        val result: RestoreResult,
    ) : TrashEffect

    /** The restore would overflow a balance: nothing was written. */
    data object RestoreRefused : TrashEffect

    /** The restore failed in storage: nothing was written. */
    data object RestoreFailed : TrashEffect

    /** A reload failed while the screen kept its list: the route offers a Retry in a snackbar. */
    data object LoadFailed : TrashEffect
}
