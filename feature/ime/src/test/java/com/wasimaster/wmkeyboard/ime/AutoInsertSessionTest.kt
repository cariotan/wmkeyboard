package com.wasimaster.wmkeyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoInsertSessionTest {

    @Test
    fun `chooseAutoInsertCandidate prefers autocorrectWord when distinct`() {
        val candidate = chooseAutoInsertCandidate(
            typed = "teh",
            suggestions = listOf("tea", "the", "teh"),
            autocorrectWord = "the",
        )
        assertEquals("the", candidate)
    }

    @Test
    fun `chooseAutoInsertCandidate falls back to first suggestion`() {
        val candidate = chooseAutoInsertCandidate(
            typed = "hel",
            suggestions = listOf("hello", "help", "hel"),
            autocorrectWord = null,
        )
        assertEquals("hello", candidate)
    }

    @Test
    fun `chooseAutoInsertCandidate still selects best when it matches typed`() {
        val candidate = chooseAutoInsertCandidate(
            typed = "hello",
            suggestions = listOf("hello", "help"),
            autocorrectWord = null,
        )
        assertEquals("hello", candidate)
    }

    @Test
    fun `chooseAutoInsertCandidate triggers on case change`() {
        val candidate = chooseAutoInsertCandidate(
            typed = "i",
            suggestions = listOf("I", "in", "is"),
            autocorrectWord = null,
        )
        assertEquals("I", candidate)
    }

    @Test
    fun `chooseAutoInsertCandidate returns null for empty typed or empty suggestions`() {
        assertNull(chooseAutoInsertCandidate("", listOf("hello"), null))
        assertNull(chooseAutoInsertCandidate("hel", emptyList(), null))
    }

    @Test
    fun `buildAutoInsertSuggestions always retains typed word verbatim`() {
        val frozen = buildAutoInsertSuggestions(
            typed = "teh",
            best = "the",
            currentSuggestions = listOf("the", "tea", "ten"),
        )
        assertEquals(listOf("the", "teh", "tea", "ten"), frozen)
    }

    @Test
    fun `buildAutoInsertSuggestions keeps lowercase typed alongside capitalized best`() {
        val frozen = buildAutoInsertSuggestions(
            typed = "i",
            best = "I",
            currentSuggestions = listOf("I", "in", "is"),
        )
        assertEquals(listOf("I", "i", "in", "is"), frozen)
    }

    @Test
    fun `buildAutoInsertSuggestions prepends best if missing and avoids duplicates`() {
        val frozen = buildAutoInsertSuggestions(
            typed = "teh",
            best = "the",
            currentSuggestions = listOf("tea", "teh"),
        )
        assertEquals(listOf("the", "tea", "teh"), frozen)
    }

    @Test
    fun `swappedTo updates insertedWord without changing frozen suggestions`() {
        val frozen = listOf("hello", "hel", "help")
        val session = AutoInsertSession(
            originalTyped = "hel",
            insertedWord = "hello",
            suggestions = frozen,
            stripTyped = "hel",
        )
        val swapped = session.swappedTo("help")
        assertEquals("help", swapped.insertedWord)
        assertEquals("hel", swapped.originalTyped)
        assertEquals(frozen, swapped.suggestions)
        assertTrue(swapped.originalTyped in swapped.suggestions)

        val reverted = swapped.swappedTo("hel")
        assertEquals("hel", reverted.insertedWord)
        assertEquals(frozen, reverted.suggestions)
    }
}
