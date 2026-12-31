package com.wasimaster.wmkeyboard.ime.ui

import com.wasimaster.wmkeyboard.core.settings.ToolbarRowOpacityRange
import com.wasimaster.wmkeyboard.core.settings.ToolbarTool
import com.wasimaster.wmkeyboard.core.settings.contains
import com.wasimaster.wmkeyboard.core.settings.decodeToolKeyList
import com.wasimaster.wmkeyboard.core.settings.encodeToolKeyList
import com.wasimaster.wmkeyboard.core.settings.key
import com.wasimaster.wmkeyboard.ime.KeyboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The second toolbar (#1217): its tools leave the toolbox while the row is on. */
class SecondToolbarToolboxTest {

    private fun state(on: Boolean): KeyboardUiState {
        val base = KeyboardUiState()
        return base.copy(
            settings = base.settings.copy(
                toolbarTools = emptyList(),
                toolbarBehavior = base.settings.toolbarBehavior.copy(
                    secondRow = on,
                    secondRowTools = listOf(ToolbarTool.COPY.key, ToolbarTool.PASTE.key),
                ),
            ),
        )
    }

    @Test
    fun aToolOnTheSecondToolbarIsNotInTheToolbox() {
        val s = state(on = true)
        assertFalse(ToolbarTool.COPY in visibleToolboxTools(s))
        assertFalse(ToolbarTool.PASTE in visibleToolboxTools(s))
        assertTrue(ToolbarTool.CUT in visibleToolboxTools(s))
        assertEquals(listOf(ToolbarTool.COPY.key, ToolbarTool.PASTE.key), secondToolbarTools(s))
    }

    @Test
    fun withTheRowOffItsToolsGoBackToTheToolbox() {
        val s = state(on = false)
        assertTrue(ToolbarTool.COPY in visibleToolboxTools(s))
        assertTrue(ToolbarTool.PASTE in visibleToolboxTools(s))
    }

    @Test
    fun anEmptyRowStillShowsSoThereIsSomewhereToDrop() {
        val base = state(on = true)
        val empty = base.copy(
            settings = base.settings.copy(
                toolbarBehavior = base.settings.toolbarBehavior.copy(secondRowTools = emptyList()),
            ),
        )
        assertTrue(secondToolbarShown(empty))
    }

    @Test
    fun duplicateToolsStayInOrderOnTheSecondToolbar() {
        val base = state(on = true)
        val dupes = listOf(ToolbarTool.COPY.key, ToolbarTool.PASTE.key, ToolbarTool.COPY.key)
        val s = base.copy(
            settings = base.settings.copy(
                toolbarBehavior = base.settings.toolbarBehavior.copy(secondRowTools = dupes),
            ),
        )
        assertEquals(dupes, secondToolbarTools(s))
        assertEquals(dupes, decodeToolKeyList(encodeToolKeyList(dupes)))
        assertEquals(dupes, decodeToolKeyList("COPY,UNKNOWN_TOOL,PASTE,COPY"))
    }

    @Test
    fun thirdToolbarDefaultsAndToolboxExclusion() {
        val base = KeyboardUiState()
        val off = base.copy(
            settings = base.settings.copy(
                toolbarTools = emptyList(),
                toolbarBehavior = base.settings.toolbarBehavior.copy(thirdRow = false),
            ),
        )
        assertFalse(thirdToolbarShown(off))
        assertTrue(ToolbarTool.CURSOR_DOC_START in visibleToolboxTools(off))
        assertTrue(ToolbarTool.NEW_LINE in visibleToolboxTools(off))

        val on = off.copy(
            settings = off.settings.copy(
                toolbarBehavior = off.settings.toolbarBehavior.copy(thirdRow = true),
            ),
        )
        assertTrue(thirdToolbarShown(on))
        val expected = listOf(
            ToolbarTool.CURSOR_DOC_START, ToolbarTool.CURSOR_DOC_END,
            ToolbarTool.CURSOR_LEFT, ToolbarTool.CURSOR_RIGHT,
            ToolbarTool.CURSOR_UP, ToolbarTool.CURSOR_DOWN,
            ToolbarTool.SELECT_MODE, ToolbarTool.SELECT_ALL,
            ToolbarTool.COPY, ToolbarTool.PASTE,
            ToolbarTool.DELETE, ToolbarTool.NEW_LINE,
        ).map { it.key }
        assertEquals(expected, thirdToolbarTools(on))
        assertFalse(ToolbarTool.CURSOR_DOC_START in visibleToolboxTools(on))
        assertFalse(ToolbarTool.DELETE in visibleToolboxTools(on))
        assertFalse(ToolbarTool.NEW_LINE in visibleToolboxTools(on))
    }

    @Test
    fun secondAndThirdToolbarOpacityDefaultsAndClamps() {
        val base = KeyboardUiState().settings
        assertEquals(1f, secondToolbarOpacity(base), 1e-6f)
        assertEquals(1f, thirdToolbarOpacity(base), 1e-6f)

        val mid = base.copy(
            toolbarBehavior = base.toolbarBehavior.copy(
                secondRowOpacity = 0.55f,
                thirdRowOpacity = 0.35f,
            ),
        )
        assertEquals(0.55f, secondToolbarOpacity(mid), 1e-6f)
        assertEquals(0.35f, thirdToolbarOpacity(mid), 1e-6f)

        val clamped = base.copy(
            toolbarBehavior = base.toolbarBehavior.copy(
                secondRowOpacity = 0f,
                thirdRowOpacity = 2f,
            ),
        )
        assertEquals(ToolbarRowOpacityRange.start, secondToolbarOpacity(clamped), 1e-6f)
        assertEquals(ToolbarRowOpacityRange.endInclusive, thirdToolbarOpacity(clamped), 1e-6f)
    }
}
