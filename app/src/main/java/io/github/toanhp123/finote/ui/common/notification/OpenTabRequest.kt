package io.github.toanhp123.finote.ui.common.notification

/** A tap on an alert that asks for [target]. Compared by identity, so each tap is a new request. */
class OpenTabRequest(
    val target: String,
)
