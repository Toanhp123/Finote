package io.github.toanhp123.finote.domain.notification.usecase

import io.github.toanhp123.finote.domain.notification.repository.RuleUpgradeRepository

/**
 * Copies from the real repository: packages stay pending until `markSeen`.
 * Does not copy: the rule stamp and its storage, so a test says what is pending.
 */
class FakeRuleUpgradeRepository(
    private var pending: Set<String> = emptySet(),
) : RuleUpgradeRepository {
    var markSeenCount = 0
        private set

    override suspend fun getPendingPackages(): Set<String> = pending

    override suspend fun markSeen() {
        markSeenCount++
        pending = emptySet()
    }
}
