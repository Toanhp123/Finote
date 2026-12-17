package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.OverviewState

/** The hero still shows another month than the one on screen: its report and budget have not both answered yet. */
fun isHeroStale(state: OverviewState): Boolean = state.hero != null && state.hero.month != state.month

/** The budget of the month on screen, or null while the hero is stale or the budget read failed. */
fun budgetForBlocks(state: OverviewState): BudgetUi.Loaded? =
    (state.hero?.budget as? BudgetUi.Loaded)?.takeIf { state.hero.month == state.month }
