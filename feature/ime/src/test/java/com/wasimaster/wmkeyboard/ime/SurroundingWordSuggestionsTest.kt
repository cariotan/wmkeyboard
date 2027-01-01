package com.wasimaster.wmkeyboard.ime

import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Suggestions while the caret touches existing word characters on either side:
 * - Cursor at start (`|eek`): suggests for `eek`; typing `sl` (`sl|eek`)
 *   suggests `sleek` rather than just `sl`.
 * - Cursor in the middle (`s|ek`): typing `l` (`sl|ek`) suggests `sleek`
 *   using both the head `s` and tail `ek`.
 * - Tapping a suggestion replaces the entire surrounding word cleanly.
 * - Backspacing back to empty restores the surrounding `caretWord` strip.
 * - Pressing Space inserts a space immediately (never deferred) without
 *   autocorrecting across the surrounding characters.
 */
@RunWith(RobolectricTestRunner::class)
class SurroundingWordSuggestionsTest {

    private class FieldEditor(initial: String, caret: Int) :
        BaseInputConnection(View(RuntimeEnvironment.getApplication()), true) {
        private val content: Editable = Editable.Factory.getInstance().newEditable(initial)
            .also { Selection.setSelection(it, caret) }
        override fun getEditable(): Editable = content

        val shown: String
            get() = StringBuilder(content.toString()).insert(Selection.getSelectionStart(content), CARET).toString()
    }

    private class FieldKeyboard(private val editor: InputConnection) : WMKeyboardService() {
        init { attachBaseContext(RuntimeEnvironment.getApplication()) }
        override fun getCurrentInputConnection(): InputConnection = editor
        override fun getCurrentInputEditorInfo(): EditorInfo = EditorInfo().also {
            it.inputType = InputType.TYPE_CLASS_TEXT
        }
    }

    private fun on(field: String, waitForSpace: Boolean = false): Pair<FieldEditor, WMKeyboardService> {
        val caret = field.indexOf(CARET)
        val editor = FieldEditor(field.replace(CARET, ""), caret)
        val service = FieldKeyboard(editor)
        plantPersonalStores(service)
        val words = Trie().apply {
            for (word in WORDS) insert(word, 2_000)
        }
        TwoThumbKit.plantEngine(
            service,
            SuggestionEngine(words, BengaliPhoneticIndex(emptyList()), UserLexicon(null)).apply {
                primaryLanguageId = "en"
            },
        )
        val base = glideReadyState()
        val settings = if (waitForSpace) {
            base.settings.copy(
                suggestionStrip = base.settings.suggestionStrip.copy(spaceWaitsForNextKey = true),
            )
        } else {
            base.settings
        }
        seedState(service, base.copy(settings = settings))
        service.settleCaretAt(caret)
        return editor to service
    }

    private fun WMKeyboardService.settleCaretAt(caret: Int) {
        WMKeyboardService::class.java.getDeclaredField("expectedSelStart")
            .apply { isAccessible = true }.setInt(this, caret)
        WMKeyboardService::class.java.getDeclaredField("expectedSelEnd")
            .apply { isAccessible = true }.setInt(this, caret)
        val restart = WMKeyboardService::class.java.declaredMethods.first {
            it.name == "restartSuggestionsAtCursor" && it.parameterCount == 5
        }
        restart.isAccessible = true
        restart.invoke(this, currentInputConnection, caret, false, null, null)
        awaitSuggestions()
    }

    private fun WMKeyboardService.awaitSuggestions() {
        val job = WMKeyboardService::class.java.getDeclaredField("suggestionJob")
            .apply { isAccessible = true }.get(this) as? Job
        if (job != null) runBlocking { job.join() }
    }

    private fun WMKeyboardService.type(text: String) {
        text.forEach { onText(it.toString()) }
        awaitSuggestions()
    }

    private val backspace = Key("", action = KeyAction.Delete)
    private val space = Key(" ", action = KeyAction.Space)

    @Test
    fun `cursor at start of eek suggests for eek then sleek when typing sl`() {
        val (editor, service) = on("|eek")
        assertTrue(
            "expected 'eek' on strip when cursor is at |eek, got ${service.uiState.value.suggestions}",
            "eek" in service.uiState.value.suggestions,
        )

        service.type("sl")
        assertEquals("sl|eek", editor.shown)
        assertEquals("sleek", service.uiState.value.stripTyped)
        assertTrue(
            "expected 'sleek' in suggestions for sl|eek, got ${service.uiState.value.suggestions}",
            "sleek" in service.uiState.value.suggestions,
        )

        service.onSuggestionTapped("sleek")
        assertEquals("sleek |", editor.shown)
    }

    @Test
    fun `cursor in middle of word uses characters on both sides for suggestions and splice`() {
        val (editor, service) = on("the s|ek cat")
        assertTrue(
            "expected 'sek' on strip when cursor is at s|ek, got ${service.uiState.value.suggestions}",
            "sek" in service.uiState.value.suggestions,
        )

        service.type("l")
        assertEquals("the sl|ek cat", editor.shown)
        assertEquals("slek", service.uiState.value.stripTyped)
        assertTrue(
            "expected 'sleek' in suggestions for sl|ek, got ${service.uiState.value.suggestions}",
            "sleek" in service.uiState.value.suggestions,
        )

        service.onSuggestionTapped("sleek")
        assertEquals("the sleek |cat", editor.shown)
    }

    @Test
    fun `backspace back to empty restores caretWord so retyping still sees tail`() {
        val (editor, service) = on("|eek")
        service.type("sl")
        assertEquals("sleek", service.uiState.value.stripTyped)

        service.onKey(backspace)
        service.awaitSuggestions()
        assertEquals("s|eek", editor.shown)
        assertEquals("seek", service.uiState.value.stripTyped)

        service.onKey(backspace)
        service.awaitSuggestions()
        assertEquals("|eek", editor.shown)
        assertTrue("eek" in service.uiState.value.suggestions)

        service.type("sl")
        assertEquals("sl|eek", editor.shown)
        assertEquals("sleek", service.uiState.value.stripTyped)
        assertTrue("sleek" in service.uiState.value.suggestions)
    }

    @Test
    fun `space inserts immediately without deferring when typing in front of or inside a word`() {
        val (editor1, service1) = on("|eek", waitForSpace = true)
        service1.type("sl")
        service1.onKey(space)
        assertEquals("sl |eek", editor1.shown)

        val (editor2, service2) = on("s|ek", waitForSpace = true)
        service2.type("l")
        service2.onKey(space)
        assertEquals("sl |ek", editor2.shown)
    }

    @Test
    fun `typing before a known word offers boundary split as primary while keeping typed slot`() {
        val (editor, service) = on("|wrist")
        service.type("left")
        assertEquals("left|wrist", editor.shown)
        assertEquals("leftwrist", service.uiState.value.stripTyped)
        val suggestions = service.uiState.value.suggestions
        assertEquals("expected 'left wrist' as best suggestion, got $suggestions", "left wrist", suggestions.firstOrNull())
        assertTrue("expected 'leftwrist' kept in typed slot, got $suggestions", "leftwrist" in suggestions)

        service.onSuggestionTapped("left wrist")
        assertEquals("left wrist |", editor.shown)
    }

    @Test
    fun `unknown prefix typed before a known word offers boundary split`() {
        val (editor, service) = on("|wrist")
        service.type("l")
        assertEquals("l|wrist", editor.shown)
        assertEquals("lwrist", service.uiState.value.stripTyped)
        val suggestions = service.uiState.value.suggestions
        assertEquals("expected 'l wrist' as best suggestion, got $suggestions", "l wrist", suggestions.firstOrNull())
        assertTrue("expected 'lwrist' kept in typed slot, got $suggestions", "lwrist" in suggestions)
    }

    @Test
    fun `known compound word typed before tail does not offer split`() {
        val (editor, service) = on("|flower")
        service.type("sun")
        assertEquals("sun|flower", editor.shown)
        val suggestions = service.uiState.value.suggestions
        assertTrue("expected 'sunflower' in $suggestions", "sunflower" in suggestions)
        assertTrue("did not expect 'sun flower' in $suggestions", "sun flower" !in suggestions)
    }

    private companion object {
        const val CARET = "|"
        val WORDS = listOf("eek", "seek", "sleek", "sleeker", "sleep", "week", "the", "cat", "left", "wrist", "sun", "flower", "sunflower")
    }
}
