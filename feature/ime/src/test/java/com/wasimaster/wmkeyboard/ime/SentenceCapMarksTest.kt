package com.wasimaster.wmkeyboard.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.settings.AutoTextSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Extra marks listed under [AutoTextSettings.capitalizeSentenceMarks] turn
 * Shift on right after the mark and after a space, in normal sentence mode.
 */
@RunWith(RobolectricTestRunner::class)
class SentenceCapMarksTest {

    private class CapKeyboard(
        private val editor: RecordingEditor,
        private val info: EditorInfo,
    ) : WMKeyboardService() {
        override fun getCurrentInputConnection(): InputConnection = editor
        override fun getCurrentInputEditorInfo(): EditorInfo = info
    }

    @Test
    fun `extra mark capitalizes immediately without a space`() {
        val (service, editor) = keyboard(marks = "{")
        typeText(service, editor, "{")
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)
        typeText(service, editor, "w")
        assertEquals("{W", editor.text.toString())
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
    }

    @Test
    fun `extra mark still capitalizes after a space`() {
        val (service, editor) = keyboard(marks = "{")
        typeText(service, editor, "{")
        val beforeSpace = editor.text.length
        service.onKey(Key(label = " ", action = KeyAction.Space))
        service.onUpdateSelection(beforeSpace, beforeSpace, editor.text.length, editor.text.length, -1, -1)
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)
        typeText(service, editor, "w")
        assertEquals("{ W", editor.text.toString())
    }

    @Test
    fun `unlisted mark does not capitalize`() {
        val (service, editor) = keyboard(marks = "")
        typeText(service, editor, "{")
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
    }

    private fun keyboard(marks: String): Pair<WMKeyboardService, RecordingEditor> {
        val editor = RecordingEditor(initial = "")
        val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        val service = CapKeyboard(editor, info)
        plantPersonalStores(service)
        seedState(
            service,
            glideReadyState(
                settings = KeyboardSettings(
                    learnFromTyping = false,
                    autoText = AutoTextSettings(
                        capitalize = true,
                        capitalizeSentenceMarks = marks,
                    ),
                ),
                fieldNoSuggestions = true,
            ),
        )
        return service to editor
    }

    private fun typeText(service: WMKeyboardService, editor: RecordingEditor, ch: String) {
        val old = editor.text.length
        val output = if (service.uiState.value.shiftState != ShiftState.OFF) ch.uppercase() else ch
        service.onText(output)
        val now = editor.text.length
        service.onUpdateSelection(old, old, now, now, -1, -1)
        settle { false }
    }
}
