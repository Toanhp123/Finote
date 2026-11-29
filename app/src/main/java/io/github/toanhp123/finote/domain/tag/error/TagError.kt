package io.github.toanhp123.finote.domain.tag.error

/** Why a tag change was refused. Decided in the domain, before anything is written. */
sealed interface TagError {
    /** Empty after trimming. */
    data object NameBlank : TagError

    /** Longer than `TagRules.MAX_NAME_LENGTH` after trimming. */
    data object NameTooLong : TagError

    /** Another live tag has the same name, ignoring case. */
    data object NameTaken : TagError

    /** The tag is missing or soft-deleted. */
    data object NotFound : TagError
}
