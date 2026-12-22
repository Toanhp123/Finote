package io.github.toanhp123.finote.data.notification.repository

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.toanhp123.finote.data.notification.seed.SystemParserRules
import io.github.toanhp123.finote.domain.notification.repository.RuleUpgradeRepository
import javax.inject.Inject

private const val PREFS_NAME = "rule_upgrade"
private const val KEY_STAMP = "system_rules_stamp"

/** Keeps the ids and versions of the system rules in SharedPreferences; a different list means an upgrade. */
class RuleUpgradeRepositoryImpl
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : RuleUpgradeRepository {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        private val stamp = SystemParserRules.map { "${it.id}:${it.version}" }.sorted().joinToString()

        override suspend fun getPendingPackages(): Set<String> =
            if (prefs.getString(KEY_STAMP, null) == stamp) {
                emptySet()
            } else {
                SystemParserRules.mapTo(HashSet()) { it.packageName }
            }

        override suspend fun markSeen() = prefs.edit { putString(KEY_STAMP, stamp) }
    }
