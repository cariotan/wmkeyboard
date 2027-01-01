package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.layout.ClipboardKeyAction
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.settings.TextEditAction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The toolbar's Selection mode tool ([KeyboardUiState.selectionMode]) turns
 * itself off once the user acts on the selection (copy, cut, paste, delete, or
 * typing), while leaving cursor/select movements, the Text-Edit panel's own
 * [KeyboardUiState.textEditSelecting], and [KeyboardUiState.selectionHold]
 * alone.
 */
@RunWith(RobolectricTestRunner::class)
class SelectionModeAutoDisarmTest {

    private class MenuEditor(initial: String = "hello world") : RecordingEditor(initial = initial) {
        override fun performContextMenuAction(id: Int): Boolean = true
    }

    private fun keyboard(state: KeyboardUiState): GlideKeyboard =
        glideKeyboard(state = state, editor = MenuEditor()).first

    private fun armedSelectionMode() = glideReadyState().copy(selectionMode = true)

    @Test
    fun `copy and cut turn off selection mode`() {
        val copyEdit = keyboard(armedSelectionMode())
        copyEdit.onTextEdit(TextEditAction.COPY, haptic = false)
        assertFalse(copyEdit.uiState.value.selectionMode)

        val cutEdit = keyboard(armedSelectionMode())
        cutEdit.onTextEdit(TextEditAction.CUT, haptic = false)
        assertFalse(cutEdit.uiState.value.selectionMode)

        val copyKey = keyboard(armedSelectionMode())
        copyKey.onClipboardKey(ClipboardKeyAction.COPY)
        assertFalse(copyKey.uiState.value.selectionMode)

        val cutKey = keyboard(armedSelectionMode())
        cutKey.onClipboardKey(ClipboardKeyAction.CUT)
        assertFalse(cutKey.uiState.value.selectionMode)
    }

    @Test
    fun `paste turns off selection mode`() {
        val pasteEdit = keyboard(armedSelectionMode())
        pasteEdit.onTextEdit(TextEditAction.PASTE, haptic = false)
        assertFalse(pasteEdit.uiState.value.selectionMode)

        val pasteKey = keyboard(armedSelectionMode())
        pasteKey.onClipboardKey(ClipboardKeyAction.PASTE)
        assertFalse(pasteKey.uiState.value.selectionMode)
    }

    @Test
    fun `delete actions turn off selection mode`() {
        val backspaceKey = keyboard(armedSelectionMode())
        backspaceKey.onKey(Key("", action = KeyAction.Delete))
        assertFalse(backspaceKey.uiState.value.selectionMode)

        val forwardDeleteKey = keyboard(armedSelectionMode())
        forwardDeleteKey.onKey(Key("", action = KeyAction.ForwardDelete))
        assertFalse(forwardDeleteKey.uiState.value.selectionMode)

        val editBackspace = keyboard(armedSelectionMode())
        editBackspace.onTextEdit(TextEditAction.BACKSPACE, haptic = false)
        assertFalse(editBackspace.uiState.value.selectionMode)

        val editDeleteWord = keyboard(armedSelectionMode())
        editDeleteWord.onTextEdit(TextEditAction.DELETE_WORD, haptic = false)
        assertFalse(editDeleteWord.uiState.value.selectionMode)

        val clearField = keyboard(armedSelectionMode())
        clearField.onTextEdit(TextEditAction.CLEAR_FIELD, haptic = false)
        assertFalse(clearField.uiState.value.selectionMode)
    }

    @Test
    fun `typing a letter turns off selection mode`() {
        val service = keyboard(armedSelectionMode())
        service.onKey(Key("a", action = KeyAction.Text))
        assertFalse(service.uiState.value.selectionMode)
    }

    @Test
    fun `cursor movement, select all, and layer keys keep selection mode on`() {
        val service = keyboard(armedSelectionMode())
        service.onTextEdit(TextEditAction.LEFT, haptic = false)
        assertTrue(service.uiState.value.selectionMode)

        service.onTextEdit(TextEditAction.WORD_RIGHT, haptic = false)
        assertTrue(service.uiState.value.selectionMode)

        service.onTextEdit(TextEditAction.SELECT_ALL, haptic = false)
        assertTrue(service.uiState.value.selectionMode)

        service.onKey(Key("", action = KeyAction.Shift))
        assertTrue(service.uiState.value.selectionMode)

        service.onKey(Key("", action = KeyAction.Symbols))
        assertTrue(service.uiState.value.selectionMode)
    }

    @Test
    fun `panel select key and selection hold are left untouched by delete and paste`() {
        val panelOnly = keyboard(glideReadyState().copy(textEditSelecting = true, selectionHold = true))
        panelOnly.onKey(Key("", action = KeyAction.Delete))
        assertTrue(panelOnly.uiState.value.textEditSelecting)
        assertTrue(panelOnly.uiState.value.selectionHold)

        panelOnly.onTextEdit(TextEditAction.PASTE, haptic = false)
        assertTrue(panelOnly.uiState.value.textEditSelecting)
        assertTrue(panelOnly.uiState.value.selectionHold)
    }
}
