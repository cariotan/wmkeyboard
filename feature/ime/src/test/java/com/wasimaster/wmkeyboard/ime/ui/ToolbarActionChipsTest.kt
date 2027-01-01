package com.wasimaster.wmkeyboard.ime.ui

import com.wasimaster.wmkeyboard.core.clipboard.ClipItem
import com.wasimaster.wmkeyboard.core.clipboard.ClipKind
import com.wasimaster.wmkeyboard.core.settings.AiSettings
import com.wasimaster.wmkeyboard.core.settings.AiSuggestDisplay
import com.wasimaster.wmkeyboard.core.settings.ClipboardSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.settings.ToolbarPlacement
import com.wasimaster.wmkeyboard.ime.DeletionChip
import com.wasimaster.wmkeyboard.ime.KeyboardUiState
import com.wasimaster.wmkeyboard.ime.PanelMode
import com.wasimaster.wmkeyboard.ime.UndoChips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolbarActionChipsTest {

    @Test
    fun `actionChipsOnToolbar is true for ALWAYS_ROW when toolbar row is hosted`() {
        assertTrue(
            actionChipsOnToolbar(
                toolsRowHost = true,
                placement = ToolbarPlacement.ALWAYS_ROW,
                toolsRowOpen = false,
                stripGivenToCapture = false,
                panel = PanelMode.NONE,
            ),
        )
    }

    @Test
    fun `actionChipsOnToolbar follows open state for ON_DEMAND_ROW`() {
        assertFalse(
            actionChipsOnToolbar(
                toolsRowHost = true,
                placement = ToolbarPlacement.ON_DEMAND_ROW,
                toolsRowOpen = false,
                stripGivenToCapture = false,
                panel = PanelMode.NONE,
            ),
        )
        assertTrue(
            actionChipsOnToolbar(
                toolsRowHost = true,
                placement = ToolbarPlacement.ON_DEMAND_ROW,
                toolsRowOpen = true,
                stripGivenToCapture = false,
                panel = PanelMode.NONE,
            ),
        )
    }

    @Test
    fun `actionChipsOnToolbar falls back to strip when not hosted or in shared modes or toolbox`() {
        assertFalse(
            actionChipsOnToolbar(
                toolsRowHost = false,
                placement = ToolbarPlacement.ALWAYS_ROW,
                toolsRowOpen = true,
                stripGivenToCapture = false,
                panel = PanelMode.NONE,
            ),
        )
        assertFalse(
            actionChipsOnToolbar(
                toolsRowHost = true,
                placement = ToolbarPlacement.STRIP,
                toolsRowOpen = false,
                stripGivenToCapture = false,
                panel = PanelMode.NONE,
            ),
        )
        assertFalse(
            actionChipsOnToolbar(
                toolsRowHost = true,
                placement = ToolbarPlacement.ALWAYS_ROW,
                toolsRowOpen = true,
                stripGivenToCapture = false,
                panel = PanelMode.TOOLBOX,
            ),
        )
    }

    @Test
    fun `toolbarChipAreaMaxWidthDp scales and clamps for narrow phones and tablets`() {
        assertEquals(150f, toolbarChipAreaMaxWidthDp(280), 0.01f)
        assertEquals(192f, toolbarChipAreaMaxWidthDp(400), 0.01f)
        assertEquals(260f, toolbarChipAreaMaxWidthDp(700), 0.01f)
    }

    @Test
    fun `hasToolbarActionChip is false at rest and true for undo, clipboard, and AI chips`() {
        val base = KeyboardUiState()
        assertFalse(hasToolbarActionChip(base, suggestionsShowing = false, hasClipStripActions = false))

        val withWordAdd = base.copy(undoChips = UndoChips(wordAddUndo = "foobar"))
        assertTrue(hasToolbarActionChip(withWordAdd, suggestionsShowing = true, hasClipStripActions = false))
        assertFalse(wordAddUndoBusy(withWordAdd))

        val withDeleteAndWordAdd = withWordAdd.copy(
            undoChips = UndoChips(wordAddUndo = "foobar", deletionUndo = DeletionChip("hello", redo = false)),
        )
        assertTrue(wordAddUndoBusy(withDeleteAndWordAdd))

        val withAiChip = base.copy(
            aiSuggest = "next words",
            settings = KeyboardSettings(ai = AiSettings(stripSuggestDisplay = AiSuggestDisplay.STRIP)),
        )
        assertTrue(hasToolbarActionChip(withAiChip, suggestionsShowing = true, hasClipStripActions = false))

        val withInlineAi = base.copy(
            aiSuggest = "next words",
            aiSuggestInline = true,
            settings = KeyboardSettings(ai = AiSettings(stripSuggestDisplay = AiSuggestDisplay.INLINE)),
        )
        assertFalse(hasToolbarActionChip(withInlineAi, suggestionsShowing = true, hasClipStripActions = false))

        val clip = ClipItem(id = 1L, text = "copied", timestamp = 1L, kind = ClipKind.TEXT)
        val withClip = base.copy(
            clipboardSuggestion = clip,
            settings = KeyboardSettings(clipboard = ClipboardSettings(suggestRecent = true)),
        )
        assertTrue(hasToolbarActionChip(withClip, suggestionsShowing = false, hasClipStripActions = false))
        assertTrue(wordAddUndoBusy(withClip.copy(undoChips = UndoChips(wordAddUndo = "foobar"))))
    }
}
