package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.OverviewState

/** The budget on the hero, or null while there is none or its read failed. */
fun budgetForBlocks(state: OverviewState): BudgetUi.Loaded? = state.hero?.budget as? BudgetUi.Loaded
