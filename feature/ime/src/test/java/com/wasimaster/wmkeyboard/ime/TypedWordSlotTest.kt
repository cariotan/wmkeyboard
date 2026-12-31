package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.settings.SuggestionStripSettings
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.plantEngine
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.settings
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.tap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Whatever the user types — single letters, numbers, symbols, unknown words —
 * gets a slot on the suggestion strip with no exceptions (unless skipTypedWord is on).
 */
@RunWith(RobolectricTestRunner::class)
class TypedWordSlotTest {

    private fun setup(skipTypedWord: Boolean = false): Pair<WMKeyboardService, RecordingEditor> {
        val base = settings(twoThumb = false).let {
            it.copy(
                learnFromTyping = false,
                suggestionStrip = it.suggestionStrip.copy(skipTypedWord = skipTypedWord),
            )
        }
        val (service, editor) = TwoThumbKit.keyboard(base)
        seedState(service, glideReadyState(settings = base, fieldNoSuggestions = false))
        val engine = SuggestionEngine(
            Trie().apply {
                for (word in listOf("do", "day", "did", "hello", "the", "and")) insert(word, 5000)
            },
            BengaliPhoneticIndex(emptyList()),
            UserLexicon(null),
        )
        plantEngine(service, engine)
        return service to editor
    }

    @Test
    fun `single unknown letter appears in suggestion slot`() {
        val (service, _) = setup()
        tap(service, "d")
        settle { "d" in service.uiState.value.suggestions }
        assertTrue("expected 'd' in ${service.uiState.value.suggestions}", "d" in service.uiState.value.suggestions)
        assertEquals("d", service.uiState.value.stripTyped)
    }

    @Test
    fun `typed numbers appear in suggestion slot and tapping does not duplicate them`() {
        val (service, editor) = setup()
        "123".forEach { tap(service, it.toString()) }
        settle { "123" in service.uiState.value.suggestions }
        assertTrue("expected '123' in ${service.uiState.value.suggestions}", "123" in service.uiState.value.suggestions)
        assertEquals("123", service.uiState.value.stripTyped)
        val beforeCommitCount = editor.commits.size
        val onSuggestion = WMKeyboardService::class.java.getDeclaredMethod("onSuggestionSelected", String::class.java)
            .also { it.isAccessible = true }
        onSuggestion.invoke(service, "123")
        assertEquals(beforeCommitCount, editor.commits.size)
        assertTrue(service.uiState.value.suggestions.isEmpty())
    }

    @Test
    fun `typed symbols appear in suggestion slot`() {
        val (service, _) = setup()
        tap(service, "@")
        settle { "@" in service.uiState.value.suggestions }
        assertTrue("expected '@' in ${service.uiState.value.suggestions}", "@" in service.uiState.value.suggestions)
        assertEquals("@", service.uiState.value.stripTyped)
    }

    @Test
    fun `skipTypedWord setting still omits typed single letter and numbers`() {
        val (service, _) = setup(skipTypedWord = true)
        tap(service, "d")
        settle { service.uiState.value.suggestions.isNotEmpty() }
        assertFalse("did not expect 'd' in ${service.uiState.value.suggestions}", "d" in service.uiState.value.suggestions)
    }

    @Test
    fun `number followed by letter shows full consecutive token in suggestion slot and tapping does not duplicate prefix`() {
        val (service, editor) = setup()
        "10x".forEach { tap(service, it.toString()) }
        settle { "10x" in service.uiState.value.suggestions }
        assertTrue("expected '10x' in ${service.uiState.value.suggestions}", "10x" in service.uiState.value.suggestions)
        assertEquals("10x", service.uiState.value.stripTyped)

        val onSuggestion = WMKeyboardService::class.java.getDeclaredMethod("onSuggestionSelected", String::class.java)
            .also { it.isAccessible = true }
        onSuggestion.invoke(service, "10x")
        assertTrue(
            "expected field to start with '10x' without duplicating '10', got '${editor.text}'",
            editor.text.toString().trimEnd() == "10x",
        )
        assertTrue(service.uiState.value.suggestions.isEmpty())
    }

    @Test
    fun `symbol or punctuation followed by letters shows full consecutive token in suggestion slot`() {
        val (service, _) = setup()
        "@hello".forEach { tap(service, it.toString()) }
        settle { "@hello" in service.uiState.value.suggestions }
        assertTrue("expected '@hello' in ${service.uiState.value.suggestions}", "@hello" in service.uiState.value.suggestions)
        assertEquals("@hello", service.uiState.value.stripTyped)
    }

    @Test
    fun `number followed by space and letter only shows the new word`() {
        val (service, _) = setup()
        "10".forEach { tap(service, it.toString()) }
        tap(service, " ")
        tap(service, "x")
        settle { "x" in service.uiState.value.suggestions }
        assertEquals("x", service.uiState.value.stripTyped)
        assertFalse("did not expect '10x' in ${service.uiState.value.suggestions}", "10x" in service.uiState.value.suggestions)
    }

    @Test
    fun `backspacing letter after number restores number in suggestion slot`() {
        val (service, _) = setup()
        "10x".forEach { tap(service, it.toString()) }
        settle { "10x" in service.uiState.value.suggestions }
        assertEquals("10x", service.uiState.value.stripTyped)

        val onDelete = WMKeyboardService::class.java.getDeclaredMethod("onDelete")
            .also { it.isAccessible = true }
        onDelete.invoke(service)
        settle { service.uiState.value.stripTyped == "10" }
        assertEquals("10", service.uiState.value.stripTyped)
        assertTrue("expected '10' in ${service.uiState.value.suggestions}", "10" in service.uiState.value.suggestions)
    }
}
