package io.github.toanhp123.finote.ui.settings.keywordrules

import io.github.toanhp123.finote.ui.navigation.EditKeywordRule
import io.github.toanhp123.finote.ui.settings.keywordrules.logic.KeywordRuleItem

/**
 * [user] rules come newest first, [system] rules by keyword. The screen draws the user rules above the system ones.
 * [isLoading] is true until the first result; [hasError] is a first load that failed (a reload that fails with the
 * rules on screen keeps them).
 */
data class KeywordRulesState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val user: List<KeywordRuleItem> = emptyList(),
    val system: List<KeywordRuleItem> = emptyList(),
)

sealed interface KeywordRulesIntent {
    data object AddClicked : KeywordRulesIntent

    /** A user rule was tapped: open it. A system rule has no edit screen, only a switch. */
    data class RuleClicked(
        val id: String,
    ) : KeywordRulesIntent

    data class SystemRuleToggled(
        val id: String,
        val isActive: Boolean,
    ) : KeywordRulesIntent

    /** The user asked to load the rules again after a storage error. */
    data object RetryClicked : KeywordRulesIntent

    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : KeywordRulesIntent
}

sealed interface KeywordRulesEffect {
    data class OpenEditRule(
        val key: EditKeywordRule,
    ) : KeywordRulesEffect

    /** A write failed; the route shows a snackbar. */
    data object ActionFailed : KeywordRulesEffect

    /** A reload failed while the rules on screen kept their data: the route offers a Retry in a snackbar. */
    data object LoadFailed : KeywordRulesEffect
}
