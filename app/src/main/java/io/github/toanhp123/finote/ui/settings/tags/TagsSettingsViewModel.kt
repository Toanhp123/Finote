package io.github.toanhp123.finote.ui.settings.tags

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.tag.usecase.ArchiveTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.DeleteTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.SaveTagUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TagsSettingsViewModel
    @Inject
    constructor(
        observeTags: ObserveTagsUseCase,
        private val saveTag: SaveTagUseCase,
        private val archiveTag: ArchiveTagUseCase,
        private val deleteTag: DeleteTagUseCase,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<TagsSettingsState, TagsSettingsIntent, TagsSettingsEffect>(TagsSettingsState(), isDebuggable) {
        private val retry = LoadRetry { sendEffect(TagsSettingsEffect.LoadFailed) }

        init {
            viewModelScope.launch {
                // Each Retry restarts the chain, so a cold source that failed is subscribed again.
                retry.collectRuns {
                    observeTags()
                        .catchStorage {
                            // Ends this run only; the user's Retry starts the next. The key is fixed, so a failure
                            // with the list on screen is a reload failure (same-key rule).
                            if (isShown()) retry.loadFailed() else setState { copy(isLoading = false, hasError = true) }
                        }.collect { setState { copy(tags = it, isLoading = false, hasError = false) } }
                }
            }
        }

        // The list is on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }

        override fun onIntent(intent: TagsSettingsIntent) {
            when (intent) {
                TagsSettingsIntent.AddClicked -> {
                    setState { copy(dialog = TagsDialog.Edit(null, TagEditDraft("", CategoryPaletteArgb.first()))) }
                }

                is TagsSettingsIntent.TagClicked -> {
                    sendEffect(TagsSettingsEffect.OpenSearch(intent.id))
                }

                is TagsSettingsIntent.EditClicked -> {
                    openEdit(intent.id)
                }

                is TagsSettingsIntent.ArchiveClicked -> {
                    toggleArchived(intent.id)
                }

                is TagsSettingsIntent.DeleteClicked -> {
                    setState { copy(dialog = TagsDialog.Delete(intent.id)) }
                }

                TagsSettingsIntent.DeleteConfirmed -> {
                    deleteAsked()
                }

                TagsSettingsIntent.DeleteDismissed -> {
                    setState { copy(dialog = null) }
                }

                TagsSettingsIntent.TagDraftDismissed -> {
                    dismissDraft()
                }

                is TagsSettingsIntent.TagDraftNameChanged -> {
                    setState { withDraft { copy(name = intent.name, error = null, hasSaveFailed = false) } }
                }

                is TagsSettingsIntent.TagDraftColorPicked -> {
                    setState { withDraft { copy(color = intent.color) } }
                }

                TagsSettingsIntent.TagDraftSaved -> {
                    saveDraft()
                }

                TagsSettingsIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                TagsSettingsIntent.Resumed -> {
                    retry.restartIfFailed()
                }
            }
        }

        private fun openEdit(id: String) {
            val tag = state.value.tags.firstOrNull { it.id == id } ?: return
            setState { copy(dialog = TagsDialog.Edit(id, TagEditDraft(tag.name, tag.color))) }
        }

        private fun toggleArchived(id: String) {
            val tag = state.value.tags.firstOrNull { it.id == id } ?: return
            // A missing tag (Outcome.Err) is already gone from the list, so there is nothing to tell the user.
            launchCatching(onStorageError = { sendEffect(TagsSettingsEffect.ActionFailed) }) {
                archiveTag(id, !tag.isArchived)
            }
        }

        private fun deleteAsked() {
            val dialog = state.value.dialog as? TagsDialog.Delete ?: return
            setState { copy(dialog = null) }
            launchCatching(onStorageError = { sendEffect(TagsSettingsEffect.ActionFailed) }) { deleteTag(dialog.id) }
        }

        // A dismiss while the write runs would hide the refusal or the failure, so it does nothing.
        private fun dismissDraft() {
            if ((state.value.dialog as? TagsDialog.Edit)?.draft?.isSaving != true) setState { copy(dialog = null) }
        }

        // A refusal or a storage failure keeps the dialog open. A second tap while the write runs does nothing.
        private fun saveDraft() {
            val dialog = state.value.dialog as? TagsDialog.Edit ?: return
            if (dialog.draft.isSaving) return
            setState { withDraft { copy(error = null, isSaving = true, hasSaveFailed = false) } }
            launchCatching(
                onStorageError = { setState { withDraft { copy(isSaving = false, hasSaveFailed = true) } } },
            ) {
                when (val outcome = saveTag(dialog.id, dialog.draft.name, dialog.draft.color)) {
                    is Outcome.Ok -> setState { copy(dialog = null) }
                    is Outcome.Err -> setState { withDraft { copy(error = outcome.error, isSaving = false) } }
                }
            }
        }
    }

/** Changes the draft of the open edit dialog; does nothing when another dialog or none is open. */
private fun TagsSettingsState.withDraft(change: TagEditDraft.() -> TagEditDraft): TagsSettingsState =
    copy(dialog = (dialog as? TagsDialog.Edit)?.let { it.copy(draft = it.draft.change()) } ?: dialog)
