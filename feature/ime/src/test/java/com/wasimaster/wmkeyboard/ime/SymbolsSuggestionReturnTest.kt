package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.drain
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.keyboard
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.plantEngine
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.settings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Tapping a word in the suggestion bar while on the symbols layout returns
 * the keyboard to the letters layout.
 */
@RunWith(RobolectricTestRunner::class)
class SymbolsSuggestionReturnTest {

    private val symbolsKey = Key("?123", action = KeyAction.Symbols)

    private fun setup(): Pair<WMKeyboardService, RecordingEditor> {
        val (service, editor) = keyboard(settings(twoThumb = false))
        val engine = SuggestionEngine(
            Trie().apply { insert("hello", 500) },
            BengaliPhoneticIndex(emptyList()),
            UserLexicon(null),
        ).apply {
            primaryLanguageId = "en"
        }
        plantEngine(service, engine)
        return service to editor
    }

    @Test
    fun `tapping a suggestion from symbols returns to letters`() {
        val (service, editor) = setup()

        service.onKey(symbolsKey)
        assertEquals(LayoutMode.SYMBOLS, service.uiState.value.layoutMode)

        service.onSuggestionTapped("hello")
        drain(service)

        assertEquals("hello ", editor.text.toString())
        assertEquals(LayoutMode.LETTERS, service.uiState.value.layoutMode)
    }

    @Test
    fun `tapping a suggestion from shifted symbols returns to letters`() {
        val (service, editor) = setup()

        service.onKey(symbolsKey)
        service.onKey(symbolsKey)
        assertEquals(LayoutMode.SYMBOLS_SHIFTED, service.uiState.value.layoutMode)

        service.onSuggestionTapped("hello")
        drain(service)

        assertEquals("hello ", editor.text.toString())
        assertEquals(LayoutMode.LETTERS, service.uiState.value.layoutMode)
    }
}
