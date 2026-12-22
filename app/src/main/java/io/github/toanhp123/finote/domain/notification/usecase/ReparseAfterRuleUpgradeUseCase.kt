package io.github.toanhp123.finote.domain.notification.usecase

import io.github.toanhp123.finote.domain.notification.repository.RuleUpgradeRepository
import javax.inject.Inject

class ReparseAfterRuleUpgradeUseCase
    @Inject
    constructor(
        private val upgrades: RuleUpgradeRepository,
        private val reparse: ReparseFailedLogsUseCase,
    ) {
        /** Reads the failed logs again after an app update raised a system rule. A throw keeps them due. */
        suspend operator fun invoke() {
            val packages = upgrades.getPendingPackages()
            if (packages.isEmpty()) return
            reparse(packages)
            upgrades.markSeen()
        }
    }
