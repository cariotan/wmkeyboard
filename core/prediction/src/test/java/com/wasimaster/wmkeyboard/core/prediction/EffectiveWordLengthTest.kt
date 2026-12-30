package com.wasimaster.wmkeyboard.core.prediction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectiveWordLengthTest {

    @Test fun ignoresApostrophesAndHyphensInsideWords() {
        assertEquals(4, SuggestionEngine.effectiveWordLength("cant"))
        assertEquals(4, SuggestionEngine.effectiveWordLength("can't"))
        assertEquals(4, SuggestionEngine.effectiveWordLength("can\u2019t"))
        assertEquals(6, SuggestionEngine.effectiveWordLength("tshirt"))
        assertEquals(6, SuggestionEngine.effectiveWordLength("t-shirt"))
        assertEquals(7, SuggestionEngine.effectiveWordLength("t-shirts"))
        assertEquals(11, SuggestionEngine.effectiveWordLength("motherinlaw"))
        assertEquals(11, SuggestionEngine.effectiveWordLength("mother-in-law"))
        assertEquals(2, SuggestionEngine.effectiveWordLength("a.m."))
    }

    @Test fun withinLengthLimitMatchesContractionsAndHyphenatedWords() {
        assertTrue(SuggestionEngine.withinLengthLimit("can't", "cant", maxDiff = 0))
        assertTrue(SuggestionEngine.withinLengthLimit("can\u2019t", "cant", maxDiff = 0))
        assertTrue(SuggestionEngine.withinLengthLimit("cant", "can't", maxDiff = 0))
        assertTrue(SuggestionEngine.withinLengthLimit("t-shirt", "tshirt", maxDiff = 0))
        assertTrue(SuggestionEngine.withinLengthLimit("mother-in-law", "motherinlaw", maxDiff = 0))

        assertFalse(SuggestionEngine.withinLengthLimit("cannot", "cant", maxDiff = 0))
        assertFalse(SuggestionEngine.withinLengthLimit("t-shirts", "tshirt", maxDiff = 0))
        assertTrue(SuggestionEngine.withinLengthLimit("t-shirts", "tshirt", maxDiff = 1))
    }

    @Test fun preservesCombiningMarksAndSymbolOnlyFallback() {
        // Combining vowel marks in Bengali still count as characters.
        assertEquals(4, SuggestionEngine.effectiveWordLength("\u09AC\u09BE\u0982\u09B2"))
        // All-symbol or emoji tokens fall back to full code-point length.
        assertEquals(3, SuggestionEngine.effectiveWordLength("---"))
        assertEquals(1, SuggestionEngine.effectiveWordLength("\uD83D\uDE0A"))
    }
}
