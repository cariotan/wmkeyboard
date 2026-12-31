package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.settings.ActionOnlyTools
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.settings.OptInOnlyTools
import com.wasimaster.wmkeyboard.core.settings.ToolbarTool
import com.wasimaster.wmkeyboard.core.settings.isDirectBootSafeTool
import com.wasimaster.wmkeyboard.core.settings.toolOpensScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrictModeTest {

    @After
    fun tearDown() {
        StrictModeFeedback.clear()
        StrictModeSpaceIndicator.clear()
    }

    private fun state(
        strictMode: Boolean = true,
        fieldKind: FieldKind = FieldKind.TEXT,
        secureField: Boolean = false,
        modifiers: Modifiers = Modifiers.None,
    ) = KeyboardUiState(
        settings = KeyboardSettings(strictMode = strictMode),
        fieldKind = fieldKind,
        secureField = secureField,
        modifiers = modifiers,
    )

    @Test
    fun `blocks space on manually typed word in plain text field`() {
        assertTrue(strictModeBlocksSpace(state(strictMode = true), composingIsTyped = true))
    }

    @Test
    fun `allows space when strict mode is off`() {
        assertFalse(strictModeBlocksSpace(state(strictMode = false), composingIsTyped = true))
    }

    @Test
    fun `allows space when nothing is manually composing`() {
        assertFalse(strictModeBlocksSpace(state(strictMode = true), composingIsTyped = false))
    }

    @Test
    fun `stands down in password, URL, email, and numeric fields`() {
        assertFalse(strictModeBlocksSpace(state(secureField = true), composingIsTyped = true))
        val exemptKinds = listOf(
            FieldKind.URI,
            FieldKind.EMAIL,
            FieldKind.NUMBER,
            FieldKind.PHONE,
            FieldKind.DATE,
            FieldKind.TIME,
            FieldKind.DATETIME,
        )
        for (kind in exemptKinds) {
            assertFalse("Expected strict mode to stand down in $kind", strictModeBlocksSpace(state(fieldKind = kind), composingIsTyped = true))
        }
    }

    @Test
    fun `stands down when a modifier shortcut is held`() {
        assertFalse(
            strictModeBlocksSpace(
                state(modifiers = Modifiers(ctrl = ModifierState.ARMED)),
                composingIsTyped = true,
            ),
        )
    }

    @Test
    fun `feedback pulse triggers monotonically and clears`() {
        StrictModeFeedback.clear()
        assertNull(StrictModeFeedback.pulse.value)

        val first = StrictModeFeedback.trigger()
        assertEquals(first, StrictModeFeedback.pulse.value?.seq)

        val second = StrictModeFeedback.trigger()
        assertTrue(second > first)
        assertNotNull(StrictModeFeedback.pulse.value)
        assertEquals(second, StrictModeFeedback.pulse.value?.seq)

        StrictModeFeedback.clear()
        assertNull(StrictModeFeedback.pulse.value)
    }

    @Test
    fun `applies in notes prose and title capture targets but stands down in search`() {
        val note = com.wasimaster.wmkeyboard.core.notes.Note(
            id = 1L,
            title = "",
            body = "",
            createdAt = 1L,
            updatedAt = 1L,
        )
        val noteBodyState = state(strictMode = true).copy(
            panel = PanelMode.NOTES,
            notes = NotesPanelUi(
                open = 1L,
                editing = NoteEdit(id = 1L, isNew = true, original = note, focused = NoteEditField.BODY),
            ),
        )
        val noteTitleState = noteBodyState.copy(
            notes = noteBodyState.notes.copy(
                editing = noteBodyState.notes.editing?.copy(focused = NoteEditField.TITLE),
            ),
        )
        val noteSearchState = state(strictMode = true).copy(
            panel = PanelMode.NOTES,
            notes = NotesPanelUi(searchActive = true),
        )
        assertTrue(strictModeBlocksSpace(noteBodyState, composingIsTyped = true))
        assertTrue(strictModeBlocksSpace(noteTitleState, composingIsTyped = true))
        assertFalse(strictModeBlocksSpace(noteSearchState, composingIsTyped = true))
    }

    @Test
    fun `tool metadata marks strict mode as direct-boot safe inline toggle`() {
        assertTrue(isDirectBootSafeTool(ToolbarTool.STRICT_MODE))
        assertFalse(toolOpensScreen(ToolbarTool.STRICT_MODE))
        assertFalse(ToolbarTool.STRICT_MODE in OptInOnlyTools)
        assertFalse(ToolbarTool.STRICT_MODE in ActionOnlyTools)
    }

    @Test
    fun `space outline is active only when strict mode blocks space in app fields`() {
        assertTrue(strictModeSpaceOutlineActive(state(strictMode = true), appTypedWord = true, captureTypedWord = null))
        assertFalse(strictModeSpaceOutlineActive(state(strictMode = true), appTypedWord = false, captureTypedWord = null))
        assertFalse(strictModeSpaceOutlineActive(state(strictMode = false), appTypedWord = true, captureTypedWord = null))
        assertFalse(strictModeSpaceOutlineActive(state(strictMode = true, secureField = true), appTypedWord = true, captureTypedWord = null))
        assertFalse(strictModeSpaceOutlineActive(state(strictMode = true, fieldKind = FieldKind.URI), appTypedWord = true, captureTypedWord = null))
        assertFalse(
            strictModeSpaceOutlineActive(
                state(strictMode = true, modifiers = Modifiers(ctrl = ModifierState.ARMED)),
                appTypedWord = true,
                captureTypedWord = null,
            ),
        )
    }

    @Test
    fun `space outline tracks typed word in notes capture field and clears when caret moves`() {
        val note = com.wasimaster.wmkeyboard.core.notes.Note(
            id = 1L,
            title = "",
            body = "",
            createdAt = 1L,
            updatedAt = 1L,
        )
        val noteBodyState = state(strictMode = true).copy(
            panel = PanelMode.NOTES,
            notes = NotesPanelUi(
                open = 1L,
                editing = NoteEdit(
                    id = 1L,
                    isNew = true,
                    original = note,
                    bodyDraft = "hello",
                    focused = NoteEditField.BODY,
                ),
            ),
        )
        val key = noteBodyState.captureKey()!!
        val typed = CaptureTypedWord(key = key, text = "hello", at = 5)

        assertTrue(strictModeSpaceOutlineActive(noteBodyState, appTypedWord = false, captureTypedWord = typed))
        assertFalse(strictModeSpaceOutlineActive(noteBodyState, appTypedWord = false, captureTypedWord = null))

        // Caret moved away from the typed word: Space can be pressed again.
        val movedCaret = noteBodyState.copy(
            captureCaret = CaptureCaret(key = key, text = "hello", at = 2),
        )
        assertFalse(strictModeSpaceOutlineActive(movedCaret, appTypedWord = false, captureTypedWord = typed))

        // Strict mode turned off: outline is removed.
        val strictOff = noteBodyState.copy(settings = KeyboardSettings(strictMode = false))
        assertFalse(strictModeSpaceOutlineActive(strictOff, appTypedWord = false, captureTypedWord = typed))
    }

    @Test
    fun `space indicator clears both app and capture state`() {
        StrictModeSpaceIndicator.appTypedWord.value = true
        StrictModeSpaceIndicator.captureTypedWord.value = CaptureTypedWord("k", "hi", 2)

        StrictModeSpaceIndicator.clear()

        assertFalse(StrictModeSpaceIndicator.appTypedWord.value)
        assertNull(StrictModeSpaceIndicator.captureTypedWord.value)
    }
}
