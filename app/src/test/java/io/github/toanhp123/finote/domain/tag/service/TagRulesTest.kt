package io.github.toanhp123.finote.domain.tag.service

import io.github.toanhp123.finote.domain.tag.error.TagError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagRulesTest {
    @Test
    fun `blank name is NameBlank`() {
        assertEquals(TagError.NameBlank, TagRules.checkName("   ", emptyList()))
    }

    @Test
    fun `41 chars is NameTooLong`() {
        assertEquals(TagError.NameTooLong, TagRules.checkName("a".repeat(41), emptyList()))
    }

    @Test
    fun `40 chars passes`() {
        assertNull(TagRules.checkName("a".repeat(40), emptyList()))
    }

    @Test
    fun `same name ignoring case is NameTaken`() {
        assertEquals(TagError.NameTaken, TagRules.checkName("đà lạt", listOf("Đà Lạt")))
    }

    @Test
    fun `name is checked trimmed`() {
        assertEquals(TagError.NameTaken, TagRules.checkName(" Tết ", listOf("tết")))
    }

    @Test
    fun `decomposed and precomposed spellings are the same name`() {
        // "Da Lat" with Vietnamese marks: NFD has separate combining characters, NFC has one character per letter.
        val decomposed = "\u0110a\u0300 La\u0323t"
        val precomposed = "\u0110\u00e0 L\u1ea1t"
        assertEquals(TagError.NameTaken, TagRules.checkName(decomposed, listOf(precomposed)))
        assertEquals(TagError.NameTaken, TagRules.checkName(precomposed, listOf(decomposed)))
    }
}
