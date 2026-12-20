package io.github.toanhp123.finote.domain.tag.service

import io.github.toanhp123.finote.domain.tag.error.TagError
import java.text.Normalizer
import java.util.Locale

object TagRules {
    const val MAX_NAME_LENGTH = 40

    /** The trimmed name in NFC, so a name typed with combining marks equals the same name typed precomposed. */
    fun normalize(name: String): String = Normalizer.normalize(name.trim(), Normalizer.Form.NFC)

    /** Checks the trimmed [name] against the names of the other live tags (the tag being saved is not in the list). */
    fun checkName(
        name: String,
        otherLiveNames: List<String>,
    ): TagError? {
        val trimmed = normalize(name)
        val key = trimmed.lowercase(Locale.ROOT)
        return when {
            trimmed.isEmpty() -> TagError.NameBlank
            trimmed.length > MAX_NAME_LENGTH -> TagError.NameTooLong
            otherLiveNames.any { normalize(it).lowercase(Locale.ROOT) == key } -> TagError.NameTaken
            else -> null
        }
    }
}
