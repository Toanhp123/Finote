package io.github.toanhp123.finote.ui.common.component.overlay

/** Where the menu and the lifted row go. [isAbove] says the menu sits above the row. */
internal data class MenuPlacement(
    val menuTop: Int,
    val rowTop: Int,
    val isAbove: Boolean,
)

/**
 * All in window px. [top] and [bottom] are the edges inside the system bars.
 * A half-scrolled row is pulled inside first. The menu then goes below, else above, else it ends at [bottom] and the
 * row moves up; only then may the row pass [top].
 */
internal fun placeMenu(
    rowTop: Int,
    rowHeight: Int,
    menuHeight: Int,
    top: Int,
    bottom: Int,
    gap: Int,
): MenuPlacement {
    // Not coerceIn: it throws when the row is taller than the space.
    val row = rowTop.coerceAtMost(bottom - rowHeight).coerceAtLeast(top)
    val below = row + rowHeight + gap
    val above = row - gap - menuHeight
    return when {
        below + menuHeight <= bottom -> {
            MenuPlacement(menuTop = below, rowTop = row, isAbove = false)
        }

        above >= top -> {
            MenuPlacement(menuTop = above, rowTop = row, isAbove = true)
        }

        else -> {
            val menuTop = bottom - menuHeight
            MenuPlacement(menuTop = menuTop, rowTop = menuTop - gap - rowHeight, isAbove = false)
        }
    }
}
