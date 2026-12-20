package io.github.toanhp123.finote.ui.cashentry.logic

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.tag.error.TagError
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import io.github.toanhp123.finote.ui.cashentry.TagDraft
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb

/** The live unarchived tags, plus the archived ones in [keptIds]: the row's own tags are never hidden from it. */
internal fun List<Tag>.offeredTags(keptIds: Set<String>): List<Tag> = filter { !it.isArchived || it.id in keptIds }

internal fun CashEntryState.withLiveTags(all: List<Tag>): CashEntryState = copy(tags = all.offeredTags(keptTagIds))

/** Edit mode, first fill: the row's tags are ticked, and the archived ones among them stay offered. */
internal fun CashEntryState.withRowTags(
    rowTagIds: Set<String>,
    all: List<Tag>,
): CashEntryState =
    copy(
        selectedTagIds = rowTagIds,
        keptTagIds = all.filter { it.isArchived && it.id in rowTagIds }.mapTo(HashSet()) { it.id },
    )

/** Every tag intent but [CashEntryIntent.TagDraftSaved], which writes and so lives in the ViewModel. */
internal fun CashEntryState.afterTag(intent: CashEntryIntent.TagStep): CashEntryState =
    when (intent) {
        is CashEntryIntent.TagToggled -> {
            val toggled = if (intent.id in selectedTagIds) selectedTagIds - intent.id else selectedTagIds + intent.id
            copy(selectedTagIds = toggled)
        }

        CashEntryIntent.NewTagOpened -> {
            copy(tagDraft = TagDraft("", CategoryPaletteArgb.first(), error = null, isSaving = false))
        }

        is CashEntryIntent.TagDraftNameChanged -> {
            copy(tagDraft = tagDraft?.copy(name = intent.name, error = null, hasSaveFailed = false))
        }

        is CashEntryIntent.TagDraftColorPicked -> {
            copy(tagDraft = tagDraft?.copy(color = intent.color))
        }

        CashEntryIntent.TagDraftDismissed -> {
            // A dismiss while the write runs would leave the saved tag ticked behind a closed dialog.
            if (tagDraft?.isSaving == true) this else copy(tagDraft = null)
        }

        CashEntryIntent.TagDraftSaved -> {
            this
        }
    }

internal fun CashEntryState.draftSaving(): CashEntryState =
    copy(tagDraft = tagDraft?.copy(error = null, isSaving = true, hasSaveFailed = false))

internal fun CashEntryState.draftWriteFailed(): CashEntryState =
    copy(tagDraft = tagDraft?.copy(isSaving = false, hasSaveFailed = true))

/** A saved tag is ticked at once and the dialog closes; a refusal keeps the dialog open with its reason. */
internal fun CashEntryState.afterTagSaved(outcome: Outcome<Tag, TagError>): CashEntryState =
    when (outcome) {
        is Outcome.Ok -> copy(tagDraft = null, selectedTagIds = selectedTagIds + outcome.value.id)
        is Outcome.Err -> copy(tagDraft = tagDraft?.copy(error = outcome.error, isSaving = false))
    }
