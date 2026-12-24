package io.github.toanhp123.finote.ui.settings.accountactions

import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.error.MergeRejection
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.IdentifierKind
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.settings.accountedit.MergeQuestion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class AccountActionsViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val fixture = ActionsFixture()
    private val repo = fixture.repo

    private fun TestScope.send(
        vm: AccountActionsViewModel,
        vararg intents: AccountActionsIntent,
    ) {
        intents.forEach {
            vm.onIntent(it)
            runCurrent()
        }
    }

    /** A view model whose first read is in. */
    private fun TestScope.loaded(vararg stored: Account) = fixture.viewModel(*stored).also { runCurrent() }

    private fun pick(
        id: String,
        action: AccountAction,
    ) = AccountActionsIntent.ActionPicked(id, action)

    /** What each message of a done action says: the action, the account and the lost star. */
    private fun done(effects: List<AccountActionsEffect>) =
        effects.map {
            val shown = it as AccountActionsEffect.ShowDone
            Triple(shown.done, shown.account.id, shown.isStarLost)
        }

    @Test
    fun `an action closes the sheet`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)

            send(vm, AccountActionsIntent.Opened("a"), pick("a", AccountAction.EDIT))

            assertNull(vm.state.value.openedId)
            assertEquals(listOf(AccountActionsEffect.OpenEditor("a")), effects)
        }

    @Test
    fun `the star moves and says so`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b").copy(isPrimary = true))
            val effects = effectsOf(vm)

            send(vm, pick("a", AccountAction.SET_PRIMARY))

            assertTrue(repo.stored.getValue("a").isPrimary)
            assertFalse(repo.stored.getValue("b").isPrimary)
            assertEquals(listOf(Triple(AccountDone.STARRED, "a", false)), done(effects))
        }

    @Test
    fun `archive and unarchive say so`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)

            send(vm, pick("a", AccountAction.ARCHIVE))
            assertTrue(repo.stored.getValue("a").isArchived)
            send(vm, pick("a", AccountAction.UNARCHIVE))

            assertFalse(repo.stored.getValue("a").isArchived)
            assertEquals(
                listOf(Triple(AccountDone.ARCHIVED, "a", false), Triple(AccountDone.UNARCHIVED, "a", false)),
                done(effects),
            )
        }

    @Test
    fun `archiving the primary account says the star is gone`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a").copy(isPrimary = true), bank("b"))
            val effects = effectsOf(vm)

            send(vm, pick("a", AccountAction.ARCHIVE))

            assertEquals(listOf(Triple(AccountDone.ARCHIVED, "a", true)), done(effects))
            val other = repo.stored.getValue("b")
            assertFalse(other.isArchived)
            assertFalse(other.isPrimary)
        }

    @Test
    fun `an action with no primary before does not say it is gone`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)

            send(vm, pick("a", AccountAction.ARCHIVE))

            assertEquals(listOf(Triple(AccountDone.ARCHIVED, "a", false)), done(effects))
        }

    @Test
    fun `a failed read after the write still says it worked`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a").copy(isPrimary = true), bank("b"))
            val effects = effectsOf(vm)
            fixture.accounts.shouldFailReadsAfterArchive = true

            send(vm, pick("a", AccountAction.ARCHIVE))

            assertTrue(repo.stored.getValue("a").isArchived)
            assertEquals(listOf(Triple(AccountDone.ARCHIVED, "a", false)), done(effects))
        }

    @Test
    fun `the last usable account cannot be archived`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)

            send(vm, pick("a", AccountAction.ARCHIVE))

            assertEquals(listOf(AccountActionsEffect.ShowError(AccountError.LastUsableAccount)), effects)
        }

    @Test
    fun `ignore with the box ticked trashes, follow again undoes it`() =
        runTest(mainRule.dispatcher) {
            repo.trashableCounts["a"] = 3
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)

            send(vm, pick("a", AccountAction.IGNORE))
            assertEquals(AccountQuestion.Ignore("a", trashableCount = 3), vm.state.value.question)
            send(vm, AccountActionsIntent.TrashToggled(isChecked = true))
            vm.onIntent(AccountActionsIntent.Confirmed)
            vm.onIntent(AccountActionsIntent.Confirmed)
            runCurrent()
            send(vm, pick("a", AccountAction.FOLLOW_AGAIN))

            assertEquals(
                listOf(
                    FakeAccountRepository.IgnoreCall("a", ignored = true, trash = true, now = 5_000L),
                    FakeAccountRepository.IgnoreCall("a", ignored = false, trash = false, now = 5_000L),
                ),
                repo.ignores,
            )
            assertNull(vm.state.value.question)
            assertEquals(
                listOf(AccountDone.IGNORED, AccountDone.FOLLOWED),
                done(effects).map { it.first },
            )
        }

    @Test
    fun `ignore with nothing to trash does not trash`() =
        runTest(mainRule.dispatcher) {
            val vm = loaded(bank("a"))

            send(
                vm,
                pick("a", AccountAction.IGNORE),
                AccountActionsIntent.TrashToggled(isChecked = true),
                AccountActionsIntent.Confirmed,
            )

            assertEquals(false, repo.ignores.single().trash)
        }

    @Test
    fun `merge picker lists live accounts of the same bank and type`() =
        runTest(mainRule.dispatcher) {
            val card = bank("c").copy(type = AccountType.CREDIT_CARD)
            val archived = bank("old").copy(isArchived = true)
            val vm = loaded(bank("a"), bank("b"), card, archived)

            send(vm, pick("a", AccountAction.MERGE))

            val picker = vm.state.value.question as AccountQuestion.MergeTarget
            assertEquals("a" to listOf("b"), picker.accountId to picker.targets.map { it.id })

            send(vm, AccountActionsIntent.MergeTargetPicked("b"))

            val merge = (vm.state.value.question as AccountQuestion.Merge).question
            assertEquals("a" to "b", merge.source.id to merge.target.id)
        }

    @Test
    fun `a suggestion opens the merge question`() =
        runTest(mainRule.dispatcher) {
            repo.liveCounts["a"] = 4
            fixture.mergeRepo.droppedStarts["a" to "b"] = 700L
            val vm = loaded(bank("a"), bank("b"))

            send(vm, AccountActionsIntent.MergeSuggested("a", "b"))

            assertEquals(
                AccountQuestion.Merge(MergeQuestion(bank("a"), bank("b"), count = 4, droppedStart = 700L)),
                vm.state.value.question,
            )
        }

    @Test
    fun `a suggestion whose partner is gone says so`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)

            send(vm, AccountActionsIntent.MergeSuggested("a", "gone"))

            assertEquals(listOf(AccountActionsEffect.ShowGone), effects)
            assertNull(vm.state.value.question)
        }

    @Test
    fun `a confirmed merge runs once`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            send(vm, AccountActionsIntent.MergeSuggested("a", "b"))

            vm.onIntent(AccountActionsIntent.Confirmed)
            vm.onIntent(AccountActionsIntent.Confirmed)
            runCurrent()

            assertEquals(listOf(Triple("a", "b", 5_000L)), fixture.mergeRepo.merges)
            assertEquals(listOf(Triple(AccountDone.MERGED, "a", false)), done(effects))
            assertNull(vm.state.value.question)
        }

    @Test
    fun `a refused merge shows its reason`() =
        runTest(mainRule.dispatcher) {
            fixture.mergeRepo.transferCounts[setOf("a", "b")] = 1
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)

            send(vm, AccountActionsIntent.MergeSuggested("a", "b"), AccountActionsIntent.Confirmed)

            assertEquals(
                listOf(AccountActionsEffect.ShowError(AccountError.MergeRejected(MergeRejection.HAS_TRANSFER))),
                effects,
            )
            assertTrue(fixture.mergeRepo.merges.isEmpty())
            // The account stayed, so it opens again.
            send(vm, AccountActionsIntent.Opened("a"))
            assertEquals("a", vm.state.value.openedId)
        }

    @Test
    fun `a confirmed delete says so once and never as gone`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            send(vm, pick("a", AccountAction.DELETE))

            // All three before the write runs, so neither request may open anything about "a".
            vm.onIntent(AccountActionsIntent.Confirmed)
            vm.onIntent(AccountActionsIntent.Opened("a"))
            assertNull(vm.state.value.openedId)
            vm.onIntent(pick("a", AccountAction.DELETE))
            assertNull(vm.state.value.question)
            runCurrent()

            assertEquals(listOf(Triple(AccountDone.DELETED, "a", false)), done(effects))
            assertNotNull(repo.stored.getValue("a").deletedAt)
        }

    @Test
    fun `a second delete while the first runs does nothing`() =
        runTest(mainRule.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            fixture.accounts.deleteGate = gate
            val vm = loaded(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            send(vm, pick("a", AccountAction.DELETE), AccountActionsIntent.Confirmed)

            send(vm, pick("a", AccountAction.DELETE), AccountActionsIntent.Confirmed)
            gate.complete(Unit)
            runCurrent()

            assertEquals(listOf(Triple(AccountDone.DELETED, "a", false)), done(effects))
        }

    @Test
    fun `an account being deleted takes no question and is no merge target`() =
        runTest(mainRule.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            fixture.accounts.deleteGate = gate
            val vm = loaded(bank("a"), bank("b"), bank("c"))
            val effects = effectsOf(vm)
            send(vm, pick("a", AccountAction.DELETE), AccountActionsIntent.Confirmed)

            send(vm, pick("a", AccountAction.IGNORE))
            assertNull(vm.state.value.question)
            send(vm, pick("b", AccountAction.MERGE))
            assertEquals(
                listOf("c"),
                (vm.state.value.question as AccountQuestion.MergeTarget).targets.map { it.id },
            )
            gate.complete(Unit)
            runCurrent()

            assertEquals(listOf(Triple(AccountDone.DELETED, "a", false)), done(effects))
        }

    @Test
    fun `a suggestion about an account being merged does nothing`() =
        runTest(mainRule.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            fixture.merges.mergeGate = gate
            val vm = loaded(bank("a"), bank("b"), bank("c"))
            val effects = effectsOf(vm)
            send(vm, AccountActionsIntent.MergeSuggested("a", "b"), AccountActionsIntent.Confirmed)

            send(vm, AccountActionsIntent.MergeSuggested("a", "b"))
            assertNull(vm.state.value.question)
            send(vm, AccountActionsIntent.MergeSuggested("c", "a"))
            assertNull(vm.state.value.question)
            gate.complete(Unit)
            runCurrent()

            assertEquals(listOf(Triple(AccountDone.MERGED, "a", false)), done(effects))
        }

    @Test
    fun `an own merge leaves quietly`() =
        runTest(mainRule.dispatcher) {
            val vm = loaded(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            send(
                vm,
                AccountActionsIntent.Opened("a"),
                AccountActionsIntent.MergeSuggested("a", "b"),
                AccountActionsIntent.Confirmed,
            )

            fixture.remove("a")
            runCurrent()

            assertEquals(listOf(Triple(AccountDone.MERGED, "a", false)), done(effects))
            assertNull(vm.state.value.openedId)
        }

    @Test
    fun `an open question is closed by the next request`() =
        runTest(mainRule.dispatcher) {
            val requests =
                listOf(
                    AccountActionsIntent.Opened("b"),
                    AccountActionsIntent.MenuRequested("b"),
                    pick("b", AccountAction.EDIT),
                    AccountActionsIntent.MergeSuggested("b", "c"),
                    AccountActionsIntent.ListLeft,
                )
            for (request in requests) {
                val own = ActionsFixture()
                val vm = own.viewModel(bank("a"), bank("b"), bank("c"))
                runCurrent()
                send(vm, pick("a", AccountAction.IGNORE))
                assertEquals(
                    "a",
                    vm.state.value.question
                        ?.accountId,
                )

                send(vm, request)

                assertNotEquals(
                    "$request",
                    "a",
                    vm.state.value.question
                        ?.accountId,
                )
            }
        }

    @Test
    fun `an account being deleted does not open again`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            send(vm, pick("a", AccountAction.DELETE), AccountActionsIntent.Confirmed)

            vm.onIntent(AccountActionsIntent.Opened("a"))
            // At once: the fresh read a tap forces would close an opened sheet quietly and hide it.
            assertNull(vm.state.value.openedId)
            runCurrent()

            assertNull(vm.state.value.openedId)
            assertEquals(listOf(Triple(AccountDone.DELETED, "a", false)), done(effects))
        }

    @Test
    fun `delete of an account with transactions is refused`() =
        runTest(mainRule.dispatcher) {
            repo.liveCounts["a"] = 2
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)

            send(vm, pick("a", AccountAction.DELETE), AccountActionsIntent.Confirmed)

            assertEquals(listOf(AccountActionsEffect.ShowError(AccountError.HasTransactions)), effects)
            assertNull(repo.stored.getValue("a").deletedAt)
            send(vm, AccountActionsIntent.Opened("a"))
            assertEquals("a", vm.state.value.openedId)
        }

    @Test
    fun `reconcile books the correction and closes`() =
        runTest(mainRule.dispatcher) {
            val vm = loaded(bank("a"))
            send(vm, pick("a", AccountAction.RECONCILE))
            assertEquals(AccountQuestion.Reconcile("a"), vm.state.value.question)

            send(vm, AccountActionsIntent.ReconcileSubmitted(actual = 9_000L))

            assertEquals(
                listOf(9_000L),
                fixture.transactions.fake.reconcileCalls
                    .map { it.actualBalance },
            )
            assertNull(vm.state.value.question)
        }

    @Test
    fun `a second reconcile while the first runs books once`() =
        runTest(mainRule.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            fixture.transactions.reconcileGate = gate
            val vm = loaded(bank("a"))
            send(vm, pick("a", AccountAction.RECONCILE))

            send(
                vm,
                AccountActionsIntent.ReconcileSubmitted(actual = 9_000L),
                AccountActionsIntent.ReconcileSubmitted(actual = 9_000L),
            )
            assertEquals(AccountQuestion.Reconcile("a"), vm.state.value.question)
            gate.complete(Unit)
            runCurrent()

            assertEquals(1, fixture.transactions.fake.reconcileCalls.size)
            assertNull(vm.state.value.question)
        }

    @Test
    fun `a late reconcile leaves another question open`() =
        runTest(mainRule.dispatcher) {
            val gate = CompletableDeferred<Unit>()
            fixture.transactions.reconcileGate = gate
            val vm = loaded(bank("a"), bank("b"))
            send(
                vm,
                pick("a", AccountAction.RECONCILE),
                AccountActionsIntent.ReconcileSubmitted(actual = 9_000L),
                AccountActionsIntent.QuestionDismissed,
                pick("b", AccountAction.DELETE),
            )

            gate.complete(Unit)
            runCurrent()

            assertEquals(1, fixture.transactions.fake.reconcileCalls.size)
            assertEquals(AccountQuestion.Delete("b"), vm.state.value.question)
        }

    @Test
    fun `a failed reconcile keeps the question`() =
        runTest(mainRule.dispatcher) {
            // Only "a" is among the accounts the transaction repository counts as usable.
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            send(vm, pick("b", AccountAction.RECONCILE))

            send(vm, AccountActionsIntent.ReconcileSubmitted(actual = 9_000L))

            assertEquals(listOf(AccountActionsEffect.ShowReconcileFailed), effects)
            assertEquals(AccountQuestion.Reconcile("b"), vm.state.value.question)

            fixture.transactions.fake.failWrite = storageFailure()
            send(vm, pick("a", AccountAction.RECONCILE), AccountActionsIntent.ReconcileSubmitted(actual = 9_000L))

            assertEquals(AccountActionsEffect.ShowStorageFailed, effects.last())
            assertEquals(AccountQuestion.Reconcile("a"), vm.state.value.question)

            fixture.transactions.fake.failWrite = null
            send(vm, AccountActionsIntent.ReconcileSubmitted(actual = 9_000L))

            assertNull(vm.state.value.question)
        }

    @Test
    fun `a question still reading is dropped by the next request`() =
        runTest(mainRule.dispatcher) {
            val reads = listOf(pick("a", AccountAction.IGNORE), AccountActionsIntent.MergeSuggested("a", "b"))
            val requests =
                listOf(
                    AccountActionsIntent.Opened("b"),
                    AccountActionsIntent.MenuRequested("b"),
                    pick("b", AccountAction.EDIT),
                    AccountActionsIntent.MergeSuggested("b", "c"),
                    AccountActionsIntent.ListLeft,
                    AccountActionsIntent.QuestionDismissed,
                )
            for (read in reads) {
                for (request in requests) {
                    val own = ActionsFixture()
                    val gate = CompletableDeferred<Unit>()
                    val vm = own.viewModel(bank("a"), bank("b"), bank("c"))
                    runCurrent()
                    val gates =
                        if (read is AccountActionsIntent.MergeSuggested) {
                            own.accounts.liveCountGates
                        } else {
                            own.accounts.trashableGates
                        }
                    gates.add(gate)
                    send(vm, read, request)

                    gate.complete(Unit)
                    runCurrent()

                    assertNotEquals(
                        "$read, then $request",
                        "a",
                        vm.state.value.question
                            ?.accountId,
                    )
                }
            }
        }

    @Test
    fun `a second target replaces the first read`() =
        runTest(mainRule.dispatcher) {
            val first = CompletableDeferred<Unit>()
            val second = CompletableDeferred<Unit>()
            val vm = loaded(bank("a"), bank("b"), bank("c"))
            send(vm, pick("a", AccountAction.MERGE))
            fixture.accounts.liveCountGates.addAll(listOf(first, second))

            send(vm, AccountActionsIntent.MergeTargetPicked("b"), AccountActionsIntent.MergeTargetPicked("c"))
            second.complete(Unit)
            runCurrent()
            first.complete(Unit)
            runCurrent()

            assertEquals("c", (vm.state.value.question as AccountQuestion.Merge).question.target.id)
        }

    @Test
    fun `an account that vanishes closes its sheet and question`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"), bank("c"), bank("d"))
            val effects = effectsOf(vm)

            send(vm, AccountActionsIntent.Opened("a"))
            fixture.remove("a")
            runCurrent()
            assertNull(vm.state.value.openedId)
            assertEquals(listOf(AccountActionsEffect.ShowGone), effects)

            send(vm, pick("b", AccountAction.DELETE))
            fixture.remove("b")
            runCurrent()
            assertNull(vm.state.value.question)
            assertEquals(List(2) { AccountActionsEffect.ShowGone }, effects)

            send(vm, AccountActionsIntent.MergeSuggested("c", "d"))
            assertNotNull(vm.state.value.question)
            fixture.remove("d")
            runCurrent()
            assertNull(vm.state.value.question)
            assertEquals(List(3) { AccountActionsEffect.ShowGone }, effects)
        }

    @Test
    fun `an account that vanishes while the picker reads says so once`() =
        runTest(mainRule.dispatcher) {
            for (gone in listOf("a", "b")) {
                val own = ActionsFixture()
                val gate = CompletableDeferred<Unit>()
                val vm = own.viewModel(bank("a"), bank("b"))
                val effects = effectsOf(vm)
                send(vm, pick("a", AccountAction.MERGE))
                own.accounts.liveCountGates.add(gate)
                send(vm, AccountActionsIntent.MergeTargetPicked("b"))

                own.remove(gone)
                runCurrent()
                gate.complete(Unit)
                runCurrent()

                assertNull(gone, vm.state.value.question)
                assertEquals(gone, listOf(AccountActionsEffect.ShowGone), effects)
            }
        }

    @Test
    fun `a menu alone vanishes without a message`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            send(vm, AccountActionsIntent.MenuRequested("a"))

            fixture.remove("a")
            runCurrent()

            assertTrue(effects.isEmpty())
            assertEquals(
                listOf("b"),
                vm.state.value.accounts
                    ?.map { it.id },
            )
        }

    @Test
    fun `an action that is no longer allowed does nothing`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            send(vm, AccountActionsIntent.Opened("a"))
            fixture.store(bank("a").copy(isArchived = true))
            runCurrent()

            send(vm, pick("a", AccountAction.RECONCILE))

            assertNull(vm.state.value.question)
            assertEquals("a", vm.state.value.openedId)
            assertTrue(effects.isEmpty())
        }

    @Test
    fun `a failed write shows the error and the next one works`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"), bank("b"))
            val effects = effectsOf(vm)
            fixture.accounts.isWriteFailing = true

            send(vm, pick("a", AccountAction.ARCHIVE))
            send(vm, pick("b", AccountAction.DELETE), AccountActionsIntent.Confirmed)

            assertEquals(List(2) { AccountActionsEffect.ShowStorageFailed }, effects)
            // The failed delete left the account, so it opens again.
            send(vm, AccountActionsIntent.Opened("b"))
            assertEquals("b", vm.state.value.openedId)

            fixture.accounts.isWriteFailing = false
            send(vm, pick("a", AccountAction.ARCHIVE))

            assertEquals(AccountDone.ARCHIVED, (effects.last() as AccountActionsEffect.ShowDone).done)
        }

    @Test
    fun `view transactions closes the sheet and asks once`() =
        runTest(mainRule.dispatcher) {
            val vm = fixture.viewModel(bank("a"))
            val effects = effectsOf(vm)
            send(vm, AccountActionsIntent.Opened("a"))

            send(vm, AccountActionsIntent.ViewTransactionsClicked, AccountActionsIntent.ViewTransactionsClicked)

            assertNull(vm.state.value.openedId)
            assertEquals(listOf(AccountActionsEffect.OpenTransactions("a")), effects)
        }

    @Test
    fun `toString keeps names, balances and masks out`() {
        val source = bank("a").copy(name = "Secret name", currentBalance = 987_654_321L)
        val merge = MergeQuestion(source, source, count = 1, droppedStart = 987_654_321L)
        val state =
            AccountActionsState(
                today = LocalDate.of(2026, 12, 24),
                accounts = listOf(source),
                identifiers = listOf(AccountIdentifier("vcb", IdentifierKind.ACCOUNT, "4321", "a")),
                bankNames = mapOf("vcb" to "Secret name"),
                question = AccountQuestion.Merge(merge),
            )
        val printed =
            listOf(
                state,
                merge,
                AccountQuestion.Merge(merge),
                AccountQuestion.MergeTarget("a", listOf(source)),
                AccountActionsIntent.ReconcileSubmitted(actual = 987_654_321L),
                AccountActionsEffect.ShowDone(AccountDone.STARRED, source, isStarLost = false),
            ).joinToString()

        listOf("Secret", "987654321", "4321").forEach { assertFalse(printed, printed.contains(it)) }
    }
}
