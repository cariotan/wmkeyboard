package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.drain
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.keyboard
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.plantEngine
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Tapping an unknown word on the suggestion bar adds it to the personal
 * dictionary the same way holding it and tapping "Add {word}" does, and
 * surfaces an undo chip on the strip to reverse the add.
 */
@RunWith(RobolectricTestRunner::class)
class UnknownSuggestionPickAddTest {

    private fun setup(): Triple<WMKeyboardService, RecordingEditor, UserLexicon> {
        val (service, editor) = keyboard(settings(twoThumb = false))
        val lexicon = service.userLexiconForTest()
        val engine = SuggestionEngine(
            Trie().apply { insert("hello", 500) },
            BengaliPhoneticIndex(emptyList()),
            lexicon,
        ).apply {
            primaryLanguageId = "en"
        }
        plantEngine(service, engine)
        return Triple(service, editor, lexicon)
    }

    private fun WMKeyboardService.userLexiconForTest(): UserLexicon {
        val field = WMKeyboardService::class.java.getDeclaredField("userLexicon")
        field.isAccessible = true
        return field.get(this) as UserLexicon
    }

    @Test
    fun `tapping an unknown suggestion adds it by hand and shows undo chip`() {
        val (service, editor, lexicon) = setup()

        service.onSuggestionTapped("Florbix")
        drain(service)

        assertEquals("Florbix ", editor.text.toString())
        assertTrue(lexicon.contains("florbix"))
        assertTrue(lexicon.isAddedByHand("florbix"))
        assertEquals("Florbix", lexicon.displayOf("florbix"))
        assertEquals("Florbix", service.uiState.value.wordAddUndo)
    }

    @Test
    fun `undoing the add removes the word and clears the chip`() {
        val (service, _, lexicon) = setup()

        service.onSuggestionTapped("Florbix")
        drain(service)
        assertTrue(lexicon.contains("florbix"))
        assertEquals("Florbix", service.uiState.value.wordAddUndo)

        service.onStripOfferAction(StripOfferAction.UndoWordAdd)
        drain(service)

        assertFalse(lexicon.contains("florbix"))
        assertNull(service.uiState.value.wordAddUndo)
    }

    @Test
    fun `dismissing the undo chip keeps the added word`() {
        val (service, _, lexicon) = setup()

        service.onSuggestionTapped("Florbix")
        drain(service)

        service.onStripOfferAction(StripOfferAction.DismissWordAddUndo)
        drain(service)

        assertTrue(lexicon.contains("florbix"))
        assertTrue(lexicon.isAddedByHand("florbix"))
        assertNull(service.uiState.value.wordAddUndo)
    }

    @Test
    fun `tapping a known dictionary word does not show the undo add chip`() {
        val (service, _, lexicon) = setup()

        service.onSuggestionTapped("hello")
        drain(service)

        assertFalse(lexicon.isAddedByHand("hello"))
        assertNull(service.uiState.value.wordAddUndo)
    }

    @Test
    fun `tapping an unknown suggestion still adds it when passive learnFromTyping is off`() {
        val (service, editor) = keyboard(settings(twoThumb = false).copy(learnFromTyping = false))
        val lexicon = service.userLexiconForTest()
        val engine = SuggestionEngine(
            Trie().apply { insert("hello", 500) },
            BengaliPhoneticIndex(emptyList()),
            lexicon,
        ).apply { primaryLanguageId = "en" }
        plantEngine(service, engine)

        service.onSuggestionTapped("dsfsdfsdfsdf")
        drain(service)

        assertEquals("dsfsdfsdfsdf ", editor.text.toString())
        assertTrue(lexicon.contains("dsfsdfsdfsdf"))
        assertTrue(lexicon.isAddedByHand("dsfsdfsdfsdf"))
        assertEquals("dsfsdfsdfsdf", service.uiState.value.wordAddUndo)
    }
}
