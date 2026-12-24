package io.github.toanhp123.finote.domain.trash.error

/** Why an undo was refused. Nothing was written. */
enum class UndoError {
    /** Something the delete depended on is no longer as it was. */
    CHANGED,
    AMOUNT_OVERFLOW,
}
