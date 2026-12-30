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
}
