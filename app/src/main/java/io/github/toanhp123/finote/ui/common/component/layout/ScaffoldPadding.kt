package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Immutable

/**
 * The bottom padding a screen gives its content. [bar] clears the bottom bar (which draws under the system bar);
 * [page] clears only the system bar. A screen keeps one of the two for its whole life, so it never changes size
 * while the bar comes or goes.
 */
@Immutable
data class ScaffoldPadding(
    val bar: PaddingValues,
    val page: PaddingValues,
)
