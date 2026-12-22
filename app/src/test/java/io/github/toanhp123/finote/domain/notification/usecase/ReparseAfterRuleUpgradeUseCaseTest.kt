package io.github.toanhp123.finote.domain.notification.usecase

import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.model.NotificationStatus
import io.github.toanhp123.finote.domain.notification.repository.NotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.testLog
import io.github.toanhp123.finote.domain.notification.testRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReparseAfterRuleUpgradeUseCaseTest {
    private val capture =
        FakeNotificationCaptureRepository(
            listOf(testRule(packageName = PKG, regexPattern = "(?<sign>[+-])(?<amount>[\\d,]+)")),
        )

    private fun failedLog(id: String) =
        testLog(
            id = id,
            packageName = PKG,
            channelId = "ch",
            content = "SD TK -50,000 tai quan",
            contentHash = "hash-$id",
            status = NotificationStatus.FAILED,
            failureReason = "no_rule_matched",
        )

    private fun useCase(
        upgrades: FakeRuleUpgradeRepository,
        repo: NotificationCaptureRepository = capture,
    ) = ReparseAfterRuleUpgradeUseCase(
        upgrades,
        ReparseFailedLogsUseCase(repo, UnconfinedTestDispatcher(), FakeSettleScheduler()),
    )

    private fun statuses() = capture.logs.map { it.status }

    @Test
    fun `pending packages are re-parsed once`() =
        runTest {
            val upgrades = FakeRuleUpgradeRepository(setOf(PKG))
            val reparseAfterUpgrade = useCase(upgrades)
            capture.logs += failedLog("a")

            reparseAfterUpgrade()
            capture.logs += failedLog("b")
            reparseAfterUpgrade()

            assertEquals(listOf(NotificationStatus.PENDING, NotificationStatus.FAILED), statuses())
            assertEquals(1, upgrades.markSeenCount)
        }

    @Test
    fun `nothing pending does nothing`() =
        runTest {
            val upgrades = FakeRuleUpgradeRepository()
            capture.logs += failedLog("a")

            useCase(upgrades)()

            assertEquals(listOf(NotificationStatus.FAILED), statuses())
            assertEquals(0, upgrades.markSeenCount)
        }

    @Test
    fun `reparse failure keeps the stamp`() =
        runTest {
            val upgrades = FakeRuleUpgradeRepository(setOf(PKG))
            val failing =
                object : NotificationCaptureRepository by capture {
                    override suspend fun getReparseLogs(packages: Set<String>): List<NotificationLog> = error("boom")
                }

            val result = runCatching { useCase(upgrades, failing)() }

            assertTrue(result.isFailure)
            assertEquals(0, upgrades.markSeenCount)
        }

    private companion object {
        const val PKG = "com.bank.app"
    }
}
