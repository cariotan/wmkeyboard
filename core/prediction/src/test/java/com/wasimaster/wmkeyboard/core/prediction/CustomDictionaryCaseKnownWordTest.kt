package com.wasimaster.wmkeyboard.core.prediction

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Imported word lists — Hunspell `.dic` files and plain custom lists — preserve
 * capitals for proper nouns, acronyms and camelCase (`Naruto`, `GitHub`,
 * `iPhone`). [WordSource.containsIgnoringCase] (used by
 * [SuggestionEngine.inDictionaries] / [SuggestionEngine.isKnownWord]) must
 * still recognize them when queried in lower case so they are not flagged as
 * unknown/new words.
 */
class CustomDictionaryCaseKnownWordTest {

    @Test
    fun capitalizedProperNounInPackedTrieIsFoundIgnoringCase() {
        val trie = PackedTrie.of(listOf("Naruto" to Hunspell.STEM_FREQUENCY))

        assertFalse(trie.contains("naruto"))
        assertTrue(trie.containsIgnoringCase("Naruto"))
        assertTrue(trie.containsIgnoringCase("naruto"))
        assertTrue(trie.containsIgnoringCase("NARUTO"))
        assertFalse(trie.containsIgnoringCase("Haruto"))
        assertFalse(trie.containsIgnoringCase("haruto"))
    }

    @Test
    fun mixedCaseAndAcronymsInPackedTrieAreFoundIgnoringCase() {
        val trie = PackedTrie.of(
            listOf(
                "GitHub" to 5,
                "iPhone" to 5,
                "PostgreSQL" to 5,
            ),
        )

        assertTrue(trie.containsIgnoringCase("GitHub"))
        assertTrue(trie.containsIgnoringCase("github"))
        assertTrue(trie.containsIgnoringCase("GITHUB"))
        assertTrue(trie.containsIgnoringCase("iPhone"))
        assertTrue(trie.containsIgnoringCase("iphone"))
        assertTrue(trie.containsIgnoringCase("PostgreSQL"))
        assertTrue(trie.containsIgnoringCase("postgresql"))
        assertFalse(trie.containsIgnoringCase("GitLab"))
        assertFalse(trie.containsIgnoringCase("git"))
    }

    @Test
    fun compositeWordSourceFindsCapitalizedCustomEntry() {
        val bundled = PackedTrie.of(listOf("harbor" to 100))
        val custom = PackedTrie.of(listOf("Haus" to 2, "Naruto" to 2))
        val composite = CompositeWordSource.ofLanguage(bundled, custom)

        assertTrue(composite.containsIgnoringCase("harbor"))
        assertTrue(composite.containsIgnoringCase("haus"))
        assertTrue(composite.containsIgnoringCase("Haus"))
        assertTrue(composite.containsIgnoringCase("naruto"))
        assertFalse(composite.containsIgnoringCase("maus"))
    }

    @Test
    fun turkicCapitalizedWordIsFoundIgnoringCase() {
        val trie = PackedTrie.of(listOf("İstanbul" to 2, "Işık" to 2))

        assertTrue(trie.containsIgnoringCase("İstanbul", turkicCase = true))
        assertTrue(trie.containsIgnoringCase("istanbul", turkicCase = true))
        assertTrue(trie.containsIgnoringCase("ışık", turkicCase = true))
        assertTrue(trie.containsIgnoringCase("Işık", turkicCase = true))
        assertFalse(trie.containsIgnoringCase("izmir", turkicCase = true))
    }
}
