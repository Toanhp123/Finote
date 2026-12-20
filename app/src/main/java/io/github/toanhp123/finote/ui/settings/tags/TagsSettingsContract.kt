package io.github.toanhp123.finote.ui.settings.tags

import io.github.toanhp123.finote.domain.tag.error.TagError
import io.github.toanhp123.finote.domain.tag.model.Tag

/**
 * [tags] holds every live tag, archived ones included, in display order. [dialog] is the open dialog, if any.
 * [isLoading] is true until the first result; [hasError] is a first load that failed (a reload that fails with the
 * list on screen keeps it).
 */
data class TagsSettingsState(
    val tags: List<Tag> = emptyList(),
    val dialog: TagsDialog? = null,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
) {
    val live get() = tags.filterNot { it.isArchived }
    val archived get() = tags.filter { it.isArchived }
}

sealed interface TagsDialog {
    /** Names and colors a tag: a new one when [id] is null, else the tag [id]. */
    data class Edit(
        val id: String?,
        val draft: TagEditDraft,
    ) : TagsDialog

    data class Delete(
        val id: String,
    ) : TagsDialog
}

/**
 * The edit dialog's fields. [error] is the domain's reason for the last refusal; [hasSaveFailed] means the last write
 * failed in storage. [isSaving] ignores a second Save while the write runs.
 */
data class TagEditDraft(
    val name: String,
    val color: Int,
    val error: TagError? = null,
    val isSaving: Boolean = false,
    val hasSaveFailed: Boolean = false,
) {
    // The name is the user's own text; it must not reach a log.
    override fun toString() = "TagEditDraft"
}

sealed interface TagsSettingsIntent {
    data object AddClicked : TagsSettingsIntent

    /** A row was tapped. It opens the search screen with this tag chosen. */
    data class TagClicked(
        val id: String,
    ) : TagsSettingsIntent

    data class EditClicked(
        val id: String,
    ) : TagsSettingsIntent

    /** Archives the tag, or restores it when it is archived. */
    data class ArchiveClicked(
        val id: String,
    ) : TagsSettingsIntent

    data class DeleteClicked(
        val id: String,
    ) : TagsSettingsIntent

    data object DeleteConfirmed : TagsSettingsIntent

    data object DeleteDismissed : TagsSettingsIntent

    data class TagDraftNameChanged(
        val name: String,
    ) : TagsSettingsIntent

    data class TagDraftColorPicked(
        val color: Int,
    ) : TagsSettingsIntent

    data object TagDraftSaved : TagsSettingsIntent

    data object TagDraftDismissed : TagsSettingsIntent

    /** The user asked to load the tags again after a storage error. */
    data object RetryClicked : TagsSettingsIntent

    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : TagsSettingsIntent
}

sealed interface TagsSettingsEffect {
    /** A write failed; the route shows a snackbar. */
    data object ActionFailed : TagsSettingsEffect

    /** The route opens the search screen filtered by this tag. */
    data class OpenSearch(
        val tagId: String,
    ) : TagsSettingsEffect

    /** A reload failed while the list on screen kept its tags: the route offers a Retry in a snackbar. */
    data object LoadFailed : TagsSettingsEffect
}
