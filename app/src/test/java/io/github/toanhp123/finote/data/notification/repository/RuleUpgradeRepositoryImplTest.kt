package io.github.toanhp123.finote.data.notification.repository

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.notification.seed.SystemParserRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RuleUpgradeRepositoryImplTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("rule_upgrade", Context.MODE_PRIVATE)
    private val systemPackages = SystemParserRules.map { it.packageName }.toSet()

    @Before
    fun setUp() {
        prefs.edit(commit = true) { clear() }
    }

    @Test
    fun `missing stamp re-parses`() =
        runTest {
            assertEquals(systemPackages, RuleUpgradeRepositoryImpl(context).getPendingPackages())
        }

    @Test
    fun `changed stamp re-parses system packages once`() =
        runTest {
            prefs.edit(commit = true) { putString("system_rules_stamp", "vcb_account_v1:0") }
            val repo = RuleUpgradeRepositoryImpl(context)

            assertEquals(systemPackages, repo.getPendingPackages())
            repo.markSeen()
            assertEquals(emptySet<String>(), repo.getPendingPackages())
        }

    @Test
    fun `same stamp does nothing`() =
        runTest {
            RuleUpgradeRepositoryImpl(context).markSeen()

            assertEquals(emptySet<String>(), RuleUpgradeRepositoryImpl(context).getPendingPackages())
        }
}
