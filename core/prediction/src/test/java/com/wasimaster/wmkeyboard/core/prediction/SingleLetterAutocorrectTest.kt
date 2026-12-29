package com.wasimaster.wmkeyboard.core.prediction

import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Single letters must never be autocorrected to different words for any reason. */
class SingleLetterAutocorrectTest {

    private fun engine(): SuggestionEngine = SuggestionEngine(
        Trie().apply {
            for ((word, freq) in listOf(
                "the" to 500_000,
                "to" to 400_000,
                "in" to 350_000,
                "on" to 300_000,
                "is" to 280_000,
                "so" to 250_000,
                "at" to 240_000,
                "a" to 450_000,
                "i" to 420_000,
            )) {
                insert(word, freq)
            }
        },
        BengaliPhoneticIndex(emptyList()),
        UserLexicon(null),
    ).apply {
        autocorrectConfidence = SuggestionEngine.MIN_AUTOCORRECT_CONFIDENCE
        readWholePhrases = true
        correctTwoLetterWords = true
        touchModel = KeyTouchModel(
            mapOf(
                'q' to TouchPoint(0.5f, 0.5f), 'w' to TouchPoint(1.5f, 0.5f), 'e' to TouchPoint(2.5f, 0.5f),
                'r' to TouchPoint(3.5f, 0.5f), 't' to TouchPoint(4.5f, 0.5f), 'y' to TouchPoint(5.5f, 0.5f),
                'u' to TouchPoint(6.5f, 0.5f), 'i' to TouchPoint(7.5f, 0.5f), 'o' to TouchPoint(8.5f, 0.5f),
                'p' to TouchPoint(9.5f, 0.5f),
                'a' to TouchPoint(1.0f, 1.5f), 's' to TouchPoint(2.0f, 1.5f), 'd' to TouchPoint(3.0f, 1.5f),
                'f' to TouchPoint(4.0f, 1.5f), 'g' to TouchPoint(5.0f, 1.5f), 'h' to TouchPoint(6.0f, 1.5f),
                'j' to TouchPoint(7.0f, 1.5f), 'k' to TouchPoint(8.0f, 1.5f), 'l' to TouchPoint(9.0f, 1.5f),
                'z' to TouchPoint(1.5f, 2.5f), 'x' to TouchPoint(2.5f, 2.5f), 'c' to TouchPoint(3.5f, 2.5f),
                'v' to TouchPoint(4.5f, 2.5f), 'b' to TouchPoint(5.5f, 2.5f), 'n' to TouchPoint(6.5f, 2.5f),
                'm' to TouchPoint(7.5f, 2.5f),
            ),
        )
    }

    @Test
    fun `decideCorrection never autocorrects single letters to other words`() {
        val e = engine()
        for (letter in listOf("s", "t", "o", "n", "m", "x", "q", "b", "u", "a")) {
            val decision = e.decideCorrection(
                letter,
                touch = listOf(TouchPoint(1.0f, 1.5f)),
                previousWord = "call",
                fastTyping = true,
            )
            assertNull("expected no autocorrect for '$letter' but got ${decision.apply}", decision.apply)
        }
    }

    @Test
    fun `edgeLetter never turns a single letter into a two-letter word`() {
        val e = engine()
        e.decideCorrection("i", touch = listOf(TouchPoint(7.5f, 0.5f)))
        e.noteCommit("I", alternatives = emptyList(), typed = "i")
        assertNull(e.edgeLetter(TouchPoint(6.5f, 3.5f), TouchPoint(5.0f, 3.5f)))
    }

    @Test
    fun `lone lowercase i still capitalizes via elide`() {
        val e = engine()
        assertEquals("I", e.elide("i"))
    }
}
