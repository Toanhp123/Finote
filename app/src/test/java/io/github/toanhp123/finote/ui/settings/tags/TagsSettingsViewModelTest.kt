package io.github.toanhp123.finote.ui.settings.tags

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.tag.error.TagError
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import io.github.toanhp123.finote.domain.tag.usecase.ArchiveTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.DeleteTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.SaveTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.testTag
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class TagsSettingsViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.ofEpochMilli(5_000L), ZoneOffset.UTC)

    private class FailingUpdatesRepository(
        fake: FakeTagRepository,
    ) : TagRepository by fake {
        override suspend fun update(tag: Tag): Unit = throw StorageException(IllegalStateException("disk"))
    }

    private fun TestScope.viewModel(
        vararg seeded: Tag,
        wrap: (FakeTagRepository) -> TagRepository = { it },
    ): Pair<TagsSettingsViewModel, FakeTagRepository> {
        val fake = FakeTagRepository(seeded.toList())
        val repo = wrap(fake)
        val tx = FakeTransactionRunner()
        val vm =
            TagsSettingsViewModel(
                ObserveTagsUseCase(repo),
                SaveTagUseCase(repo, tx, clock),
                ArchiveTagUseCase(repo, tx, clock),
                DeleteTagUseCase(repo, tx, clock),
                isDebuggable = true,
            )
        runCurrent()
        return vm to fake
    }

    private fun TagsSettingsViewModel.edit() = state.value.dialog as TagsDialog.Edit

    private fun TestScope.type(
        vm: TagsSettingsViewModel,
        name: String,
    ) {
        vm.onIntent(TagsSettingsIntent.TagDraftNameChanged(name))
        vm.onIntent(TagsSettingsIntent.TagDraftSaved)
        runCurrent()
    }

    @Test
    fun `archived tags are listed after live ones`() =
        runTest(mainRule.dispatcher) {
            val (vm, _) =
                viewModel(
                    testTag(id = "a", name = "Anh", isArchived = true),
                    testTag(id = "b", name = "Bay"),
                    testTag(id = "c", name = "Cau"),
                )

            assertEquals(
                listOf("b", "c"),
                vm.state.value.live
                    .map { it.id },
            )
            assertEquals(
                listOf("a"),
                vm.state.value.archived
                    .map { it.id },
            )
        }

    @Test
    fun `add saves a new tag and closes the dialog`() =
        runTest(mainRule.dispatcher) {
            val (vm, repo) = viewModel()

            vm.onIntent(TagsSettingsIntent.AddClicked)
            assertEquals("", vm.edit().draft.name)
            assertNull(vm.edit().id)
            type(vm, "  Tết  ")

            assertNull(vm.state.value.dialog)
            assertEquals(listOf("Tết"), repo.stored.values.map { it.name })
            assertEquals(
                listOf("Tết"),
                vm.state.value.tags
                    .map { it.name },
            )
        }

    @Test
    fun `taken name keeps the dialog with NameTaken`() =
        runTest(mainRule.dispatcher) {
            val (vm, repo) = viewModel(testTag(id = "t", name = "Tết"))

            vm.onIntent(TagsSettingsIntent.AddClicked)
            type(vm, "tết")

            assertEquals(TagError.NameTaken, vm.edit().draft.error)
            assertFalse(vm.edit().draft.isSaving)
            assertEquals(1, repo.stored.size)
            // Typing again clears the refusal.
            vm.onIntent(TagsSettingsIntent.TagDraftNameChanged("Tết 2"))
            assertNull(vm.edit().draft.error)
        }

    @Test
    fun `edit opens the dialog with the tag and Save renames it`() =
        runTest(mainRule.dispatcher) {
            val (vm, repo) = viewModel(testTag(id = "t", name = "Tết"))

            vm.onIntent(TagsSettingsIntent.EditClicked("t"))
            assertEquals("t", vm.edit().id)
            assertEquals("Tết", vm.edit().draft.name)
            vm.onIntent(TagsSettingsIntent.TagDraftColorPicked(0xFF00FF00.toInt()))
            type(vm, "Tết 2")

            assertNull(vm.state.value.dialog)
            assertEquals("Tết 2", repo.stored.getValue("t").name)
            assertEquals(0xFF00FF00.toInt(), repo.stored.getValue("t").color)
        }

    @Test
    fun `tag click opens search with that tag`() =
        runTest(mainRule.dispatcher) {
            val (vm, _) = viewModel(testTag(id = "t", name = "Tết"))

            vm.effects.test {
                vm.onIntent(TagsSettingsIntent.TagClicked("t"))
                runCurrent()

                assertEquals(TagsSettingsEffect.OpenSearch("t"), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertNull(vm.state.value.dialog)
        }

    @Test
    fun `dismiss closes the dialog without a write`() =
        runTest(mainRule.dispatcher) {
            val (vm, repo) = viewModel(testTag(id = "t"))

            vm.onIntent(TagsSettingsIntent.EditClicked("t"))
            vm.onIntent(TagsSettingsIntent.TagDraftDismissed)

            assertNull(vm.state.value.dialog)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `dismiss while the draft saves leaves the dialog open`() =
        runTest(mainRule.dispatcher) {
            val (vm, _) = viewModel(testTag(id = "t"))

            vm.onIntent(TagsSettingsIntent.EditClicked("t"))
            vm.onIntent(TagsSettingsIntent.TagDraftNameChanged("Mới"))
            vm.onIntent(TagsSettingsIntent.TagDraftSaved)
            vm.onIntent(TagsSettingsIntent.TagDraftDismissed)

            assertTrue(vm.edit().draft.isSaving)
            runCurrent()
            assertNull(vm.state.value.dialog)
        }

    @Test
    fun `delete asks, then removes the tag from the list`() =
        runTest(mainRule.dispatcher) {
            val (vm, repo) = viewModel(testTag(id = "t"), testTag(id = "u", name = "Du lịch"))

            vm.onIntent(TagsSettingsIntent.DeleteClicked("t"))
            runCurrent()
            assertEquals(TagsDialog.Delete("t"), vm.state.value.dialog)
            assertEquals(2, vm.state.value.tags.size)

            vm.onIntent(TagsSettingsIntent.DeleteConfirmed)
            runCurrent()

            assertNull(vm.state.value.dialog)
            assertEquals(
                listOf("u"),
                vm.state.value.tags
                    .map { it.id },
            )
            assertTrue(repo.stored.getValue("t").deletedAt != null)
        }

    @Test
    fun `declining the delete keeps the tag`() =
        runTest(mainRule.dispatcher) {
            val (vm, repo) = viewModel(testTag(id = "t"))

            vm.onIntent(TagsSettingsIntent.DeleteClicked("t"))
            vm.onIntent(TagsSettingsIntent.DeleteDismissed)
            vm.onIntent(TagsSettingsIntent.DeleteConfirmed)
            runCurrent()

            assertNull(vm.state.value.dialog)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `archive moves the tag to the archived section and a second tap restores it`() =
        runTest(mainRule.dispatcher) {
            val (vm, _) = viewModel(testTag(id = "t"), testTag(id = "u", name = "Du lịch"))

            vm.onIntent(TagsSettingsIntent.ArchiveClicked("t"))
            runCurrent()
            assertEquals(
                listOf("u"),
                vm.state.value.live
                    .map { it.id },
            )
            assertEquals(
                listOf("t"),
                vm.state.value.archived
                    .map { it.id },
            )

            vm.onIntent(TagsSettingsIntent.ArchiveClicked("t"))
            runCurrent()
            assertTrue(
                vm.state.value.archived
                    .isEmpty(),
            )
        }

    @Test
    fun `a failed archive sends ActionFailed`() =
        runTest(mainRule.dispatcher) {
            val (vm, _) = viewModel(testTag(id = "t"), wrap = ::FailingUpdatesRepository)

            vm.effects.test {
                vm.onIntent(TagsSettingsIntent.ArchiveClicked("t"))
                runCurrent()

                assertEquals(TagsSettingsEffect.ActionFailed, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a failed save keeps the dialog and says so`() =
        runTest(mainRule.dispatcher) {
            val (vm, _) = viewModel(testTag(id = "t"), wrap = ::FailingUpdatesRepository)

            vm.onIntent(TagsSettingsIntent.EditClicked("t"))
            type(vm, "Mới")

            assertTrue(vm.edit().draft.hasSaveFailed)
            assertFalse(vm.edit().draft.isSaving)
        }
}
