package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Immutable

/**
 * The padding a screen gives its content. [bar] clears the bottom bar (which draws under the system bar): a tab
 * root's bottom. [page] clears only the system bar: a pushed screen's bottom, and what [FinoteForm] takes as its
 * `contentPadding`. [list] is for a list that is the whole page: `sm` above, and `sm` plus the system bar below.
 * A screen keeps one of the three for its whole life, so it never changes size while the bar comes or goes.
 * While a snackbar shows, [bar] and [list] grow by the card and its margins, so the last row scrolls clear of it.
 * [page] never grows: a form frames its footer with it, and the footer must not move.
 */
@Immutable
data class ScaffoldPadding(
    val bar: PaddingValues,
    val page: PaddingValues,
    val list: PaddingValues,
)
