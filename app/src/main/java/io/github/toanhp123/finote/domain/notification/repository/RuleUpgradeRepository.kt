package io.github.toanhp123.finote.domain.notification.repository

/** Remembers which system parser rules the failed logs were last read with. */
interface RuleUpgradeRepository {
    /** The packages of the system rules when a rule was added or raised since [markSeen], else empty. */
    suspend fun getPendingPackages(): Set<String>

    suspend fun markSeen()
}
