package io.github.toanhp123.finote.ui.settings.trash

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.WriteDuePeriodUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.GetTransactionTagIdsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.domain.trash.model.Restored
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.domain.trash.model.TrashKey
import io.github.toanhp123.finote.domain.trash.model.TrashKind
import io.github.toanhp123.finote.domain.trash.service.trashDaysLeft
import io.github.toanhp123.finote.domain.trash.usecase.FakeTrashRepository
import io.github.toanhp123.finote.domain.trash.usecase.FakeTrashStartRepository
import io.github.toanhp123.finote.domain.trash.usecase.ObserveTrashUseCase
import io.github.toanhp123.finote.domain.trash.usecase.RestoreTrashUseCase
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Today is 2026-12-23, 12:00 in Vietnam. Rows are dated in early December. */
@OptIn(ExperimentalCoroutinesApi::class)
class TrashViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = MutableClock(Instant.parse("2026-12-23T05:00:00Z"), zone)
    private val currentDay = CurrentDay(clock)
    private val trash = FakeTrashRepository()
    private val starts = FakeTrashStartRepository()
    private val accounts = FakeAccountRepository()
    private val categories = FakeCategoryRepository()
    private val tags = FakeTagRepository(listOf(testTag(id = "trip", name = "Trip")))
    private val ledger = FakeTransactionRepository()

    private fun at(day: Int): Long =
        LocalDate
            .of(2026, 12, day)
            .atTime(12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    private fun row(
        id: String,
        deletedDay: Int = 20,
        type: TransactionType = TransactionType.EXPENSE,
    ) = TrashItem.DeletedTransaction(
        testRow(LocalDate.of(2026, 12, 10), id = id, type = type, deletedAt = at(deletedDay)),
    )

    private fun key(id: String) = TrashKey(TrashKind.TRANSACTION, id)

    private fun TestScope.open(vararg items: TrashItem): TrashViewModel {
        trash.items.value = items.toList()
        val recurring = FakeRecurringRepository()
        val tx = FakeTransactionRunner()
        val add = AddTransactionUseCase(ledger, tags, tx, clock)
        val write = WriteDuePeriodUseCase(recurring, accounts, add, tx, clock)
        val sync =
            SyncRecurringUseCase(
                recurring,
                accounts,
                write,
                FakeRecurringNotifier(),
                FakeRecurringScheduler(),
                tx,
                clock,
            )
        val vm =
            TrashViewModel(
                ObserveTrashUseCase(trash, starts),
                ObserveAccountsUseCase(accounts),
                ObserveCategoriesUseCase(categories),
                ObserveTagsUseCase(tags),
                GetTransactionTagIdsUseCase(tags),
                RestoreTrashUseCase(trash, accounts, ledger, recurring, tags, tx, clock, sync),
                currentDay,
                clock,
                isDebuggable = true,
            )
        runCurrent()
        return vm
    }

    private fun TestScope.send(
        vm: TrashViewModel,
        vararg intents: TrashIntent,
    ) {
        intents.forEach(vm::onIntent)
        runCurrent()
    }

    private fun restored(
        count: Int = 1,
        skippedTags: Int = 0,
    ) = TrashEffect.Restored(Restored(count, extraAccounts = 0, unlinkedRefunds = 0, skippedTags = skippedTags))

    private fun TrashViewModel.ids() =
        state.value.trash.items
            .map { it.key.id }

    @Test
    fun `rows group by the day they were deleted and names cover trashed accounts`() =
        runTest(mainRule.dispatcher) {
            accounts.stored["cash"] = testAccount(id = "cash")
            categories.stored["food"] = testCategory(id = "food")
            val old = TrashItem.DeletedAccount(testAccount(id = "old").copy(deletedAt = at(12)))

            val vm = open(row("a", 23), row("b", 23), old)

            val state = vm.state.value
            assertFalse(state.isLoading)
            assertEquals(listOf(LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 12)), state.days.map { it.date })
            assertEquals(
                listOf(listOf("a", "b"), listOf("old")),
                state.days.map { day -> day.items.map { it.key.id } },
            )
            assertEquals(setOf("cash", "old"), state.accountsById.keys)
            assertEquals(setOf("food"), state.categoriesById.keys)
        }

    @Test
    fun `a tap outside the mode opens the sheet with the transaction's tags`() =
        runTest(mainRule.dispatcher) {
            tags.insert(testTag(id = "other", name = "Other"))
            tags.replaceTransactionTags("a", setOf("trip"))
            val vm = open(row("a"))

            send(vm, TrashIntent.RowClicked(key("a")))

            assertEquals(
                key("a"),
                vm.state.value.opened
                    ?.key,
            )
            assertEquals(
                listOf("trip"),
                vm.state.value.openedTags
                    .map { it.id },
            )
            assertNull(vm.state.value.selected)

            send(vm, TrashIntent.SheetDismissed)

            assertNull(vm.state.value.opened)
            assertTrue(
                vm.state.value.openedTags
                    .isEmpty(),
            )
        }

    @Test
    fun `selecting a row starts the mode with it`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"), row("b"))

            send(vm, TrashIntent.RowSelected(key("b")))

            assertEquals(setOf(key("b")), vm.state.value.selected)
            assertNull(vm.state.value.opened)
        }

    @Test
    fun `Select starts the mode with nothing picked`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"))

            send(vm, TrashIntent.SelectClicked)

            assertEquals(emptySet<TrashKey>(), vm.state.value.selected)

            send(vm, TrashIntent.RestoreClicked)

            assertEquals(0, trash.reads)

            send(vm, TrashIntent.SelectionClosed)

            assertNull(vm.state.value.selected)
        }

    @Test
    fun `a tap in the mode toggles and opens no sheet`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"), row("b"))

            send(vm, TrashIntent.SelectClicked, TrashIntent.RowClicked(key("a")))

            assertEquals(setOf(key("a")), vm.state.value.selected)
            assertNull(vm.state.value.opened)

            send(vm, TrashIntent.RowClicked(key("a")))

            assertEquals(emptySet<TrashKey>(), vm.state.value.selected)
        }

    @Test
    fun `select all picks every row`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"), row("b"))

            send(vm, TrashIntent.SelectClicked, TrashIntent.SelectAllClicked)

            assertEquals(setOf(key("a"), key("b")), vm.state.value.selected)
        }

    @Test
    fun `an item that disappears leaves the selection`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"), row("b"))
            send(vm, TrashIntent.RowClicked(key("a")))
            send(vm, TrashIntent.SelectClicked, TrashIntent.SelectAllClicked)

            trash.items.value = listOf(row("b"))
            runCurrent()

            assertEquals(setOf(key("b")), vm.state.value.selected)
            assertNull(vm.state.value.opened)
        }

    @Test
    fun `an empty list ends the select mode`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"))
            send(vm, TrashIntent.SelectClicked, TrashIntent.SelectAllClicked)

            trash.items.value = emptyList()
            runCurrent()

            assertNull(vm.state.value.selected)
        }

    @Test
    fun `a failed tag read keeps the sheet and stays silent`() =
        runTest(mainRule.dispatcher) {
            tags.replaceTransactionTags("a", setOf("trip"))
            val vm = open(row("a"))

            vm.effects.test {
                tags.observeFailure = StorageException(IllegalStateException("disk"))
                send(vm, TrashIntent.RowClicked(key("a")))

                assertEquals(
                    key("a"),
                    vm.state.value.opened
                        ?.key,
                )
                assertTrue(
                    vm.state.value.openedTags
                        .isEmpty(),
                )
                expectNoEvents()
            }
        }

    @Test
    fun `a second tap while restoring does nothing`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"), row("adj", type = TransactionType.ADJUSTMENT))

            vm.effects.test {
                send(vm, TrashIntent.RowSelected(key("a")))
                send(vm, TrashIntent.RestoreClicked, TrashIntent.RestoreClicked)

                assertEquals(1, trash.reads)
                assertEquals(restored(), awaitItem())
                expectNoEvents()

                // The dialog: the second tap lands while the confirmed restore runs.
                send(vm, TrashIntent.RowSelected(key("adj")), TrashIntent.RestoreClicked)
                assertEquals(2, trash.reads)
                vm.onIntent(TrashIntent.RestoreConfirmed)
                assertTrue(vm.state.value.isRestoring)
                vm.onIntent(TrashIntent.RestoreConfirmed)
                vm.onIntent(TrashIntent.RestoreCancelled)
                assertEquals(setOf(key("adj")), vm.state.value.pending)
                runCurrent()

                assertEquals(3, trash.reads)
                assertEquals(restored(), awaitItem())
                expectNoEvents()

                // The dialog can still be tapped while it closes.
                send(vm, TrashIntent.RestoreConfirmed)
                assertEquals(3, trash.reads)
                expectNoEvents()
            }
        }

    @Test
    fun `warnings open the dialog and confirming restores`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("adj", type = TransactionType.ADJUSTMENT))

            vm.effects.test {
                send(vm, TrashIntent.RowSelected(key("adj")), TrashIntent.RestoreClicked)

                assertEquals(setOf(RestoreWarning.IsCorrection(1)), vm.state.value.warnings)
                assertFalse(vm.state.value.isRestoring)
                assertEquals(setOf(key("adj")), vm.state.value.pending)
                expectNoEvents()

                send(vm, TrashIntent.RestoreConfirmed)

                assertEquals(restored(), awaitItem())
                assertTrue(
                    vm.state.value.warnings
                        .isEmpty(),
                )
                assertTrue(
                    vm.state.value.pending
                        .isEmpty(),
                )
                assertNull(vm.state.value.selected)
                assertFalse(vm.state.value.isRestoring)
                assertTrue(vm.ids().isEmpty())
            }
        }

    @Test
    fun `a new reason while the dialog is open asks again`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("adj", type = TransactionType.ADJUSTMENT))
            vm.effects.test {
                send(vm, TrashIntent.RowSelected(key("adj")), TrashIntent.RestoreClicked)

                // Corrected after the delete, while the dialog is up.
                trash.liveAdjustments =
                    listOf(row("later", type = TransactionType.ADJUSTMENT).transaction.copy(createdAt = at(21)))
                send(vm, TrashIntent.RestoreConfirmed)

                assertEquals(
                    setOf(RestoreWarning.IsCorrection(1), RestoreWarning.CorrectedAfter(1)),
                    vm.state.value.warnings,
                )
                assertEquals(listOf("adj"), vm.ids())
                expectNoEvents()

                send(vm, TrashIntent.RestoreConfirmed)

                assertEquals(restored(), awaitItem())
            }
        }

    @Test
    fun `cancelling keeps the selection`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("adj", type = TransactionType.ADJUSTMENT))
            send(vm, TrashIntent.RowSelected(key("adj")), TrashIntent.RestoreClicked)

            send(vm, TrashIntent.RestoreCancelled)

            assertTrue(
                vm.state.value.warnings
                    .isEmpty(),
            )
            assertTrue(
                vm.state.value.pending
                    .isEmpty(),
            )
            assertEquals(setOf(key("adj")), vm.state.value.selected)
        }

    @Test
    fun `restoring from the sheet closes it and still asks`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("adj", type = TransactionType.ADJUSTMENT))
            send(vm, TrashIntent.RowClicked(key("adj")))

            send(vm, TrashIntent.RestoreClicked)

            assertNull(vm.state.value.opened)
            assertEquals(setOf(key("adj")), vm.state.value.pending)
            assertEquals(setOf(RestoreWarning.IsCorrection(1)), vm.state.value.warnings)
        }

    @Test
    fun `restore from the menu asks like the sheet`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("adj", type = TransactionType.ADJUSTMENT), row("a"))

            vm.effects.test {
                send(vm, TrashIntent.RowRestoreClicked(key("adj")))

                assertEquals(setOf(key("adj")), vm.state.value.pending)
                assertEquals(setOf(RestoreWarning.IsCorrection(1)), vm.state.value.warnings)
                assertNull(vm.state.value.selected)
                expectNoEvents()

                send(vm, TrashIntent.RestoreConfirmed)

                assertEquals(restored(), awaitItem())
                assertEquals(listOf("a"), vm.ids())
            }
        }

    @Test
    fun `restore from the menu does nothing while one runs`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"), row("b"))

            vm.effects.test {
                vm.onIntent(TrashIntent.RowRestoreClicked(key("a")))
                assertTrue(vm.state.value.isRestoring)
                vm.onIntent(TrashIntent.RowRestoreClicked(key("b")))
                assertEquals(setOf(key("a")), vm.state.value.pending)
                runCurrent()

                assertEquals(restored(), awaitItem())
                expectNoEvents()
                assertEquals(1, trash.reads)
                assertEquals(listOf("b"), vm.ids())
            }
        }

    @Test
    fun `confirming works after the list dropped the item`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("adj", type = TransactionType.ADJUSTMENT))
            vm.effects.test {
                send(vm, TrashIntent.RowSelected(key("adj")), TrashIntent.RestoreClicked)

                trash.items.value = emptyList()
                runCurrent()
                send(vm, TrashIntent.RestoreConfirmed)

                assertEquals(restored(count = 0), awaitItem())
                assertTrue(
                    vm.state.value.pending
                        .isEmpty(),
                )
            }
        }

    @Test
    fun `a restore with a skipped tag reports it and ends the mode`() =
        runTest(mainRule.dispatcher) {
            val taken = TrashItem.DeletedTag(testTag(id = "old", name = "Trip", deletedAt = at(20)))
            val vm = open(row("a"), taken)

            vm.effects.test {
                send(vm, TrashIntent.SelectClicked, TrashIntent.SelectAllClicked, TrashIntent.RestoreClicked)

                assertEquals(restored(count = 1, skippedTags = 1), awaitItem())
                assertNull(vm.state.value.selected)
                assertEquals(listOf("old"), vm.ids())
            }
        }

    @Test
    fun `a storage failure keeps the selection`() =
        runTest(mainRule.dispatcher) {
            trash.restoreFailure = StorageException(IllegalStateException("disk"))
            val vm = open(row("a"))

            vm.effects.test {
                send(vm, TrashIntent.RowSelected(key("a")), TrashIntent.RestoreClicked)

                assertEquals(TrashEffect.RestoreFailed, awaitItem())
                assertEquals(setOf(key("a")), vm.state.value.selected)
                assertTrue(
                    vm.state.value.pending
                        .isEmpty(),
                )
                assertFalse(vm.state.value.isRestoring)
            }
        }

    @Test
    fun `an overflow is refused and keeps the selection`() =
        runTest(mainRule.dispatcher) {
            trash.restoreFailure = ArithmeticException()
            val vm = open(row("a"))

            vm.effects.test {
                send(vm, TrashIntent.RowSelected(key("a")), TrashIntent.RestoreClicked)

                assertEquals(TrashEffect.RestoreRefused, awaitItem())
                assertEquals(setOf(key("a")), vm.state.value.selected)
                assertFalse(vm.state.value.isRestoring)
            }
        }

    @Test
    fun `a first load failure shows the error and retry loads`() =
        runTest(mainRule.dispatcher) {
            trash.observeFailure = StorageException(IllegalStateException("disk"))
            val vm = open(row("a"))

            assertTrue(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)

            trash.observeFailure = null
            vm.onIntent(TrashIntent.RetryClicked)
            assertTrue(vm.state.value.isLoading)
            runCurrent()

            assertFalse(vm.state.value.hasError)
            assertFalse(vm.state.value.isLoading)
            assertEquals(listOf("a"), vm.ids())
        }

    @Test
    fun `a reload failure keeps the list`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"))

            vm.effects.test {
                trash.observeFailure = StorageException(IllegalStateException("disk"))
                trash.items.value = listOf(row("a"), row("b"))
                runCurrent()

                assertEquals(TrashEffect.LoadFailed, awaitItem())
                assertEquals(listOf("a"), vm.ids())
                assertFalse(vm.state.value.hasError)

                trash.observeFailure = null
                send(vm, TrashIntent.Resumed)

                assertEquals(listOf("a", "b"), vm.ids())
            }
        }

    @Test
    fun `a new day moves the days left`() =
        runTest(mainRule.dispatcher) {
            val vm = open(row("a"))
            assertEquals(LocalDate.of(2026, 12, 23), vm.state.value.today)
            assertNull(vm.state.value.trash.startedAt)
            // The first purge stores the start while the screen is open; nothing in the list changes.
            starts.stored = at(23)

            clock.now += Duration.ofDays(1)
            currentDay.refresh()
            runCurrent()

            val state = vm.state.value
            assertEquals(LocalDate.of(2026, 12, 24), state.today)
            assertEquals(at(23), state.trash.startedAt)
            assertEquals(29, trashDaysLeft(at(20), state.trash.startedAt, state.today, zone))
        }
}
