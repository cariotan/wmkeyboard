package com.wasimaster.wmkeyboard.ime.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The suggestion strip's fade: how far in it is, and what a key going down does to it. */
class StripFadeTest {

    @Test
    fun `a fade runs straight from one end to the other`() {
        assertEquals(0f, stripFadeAt(0f, 1f, elapsedMs = 0, durationMs = 80, touched = false), DELTA)
        assertEquals(0.5f, stripFadeAt(0f, 1f, elapsedMs = 40, durationMs = 80, touched = false), DELTA)
        assertEquals(1f, stripFadeAt(0f, 1f, elapsedMs = 80, durationMs = 80, touched = false), DELTA)
        assertEquals(0.25f, stripFadeAt(1f, 0f, elapsedMs = 60, durationMs = 80, touched = false), DELTA)
    }

    @Test
    fun `a frame stamped before the fade began does not run it backwards`() {
        assertEquals(1f, stripFadeAt(1f, 0f, elapsedMs = -5, durationMs = 80, touched = false), DELTA)
    }

    @Test
    fun `a key going down ends a fade where it was headed`() {
        assertEquals(1f, stripFadeAt(0f, 1f, elapsedMs = 8, durationMs = 80, touched = true), DELTA)
        assertEquals(0f, stripFadeAt(1f, 0f, elapsedMs = 8, durationMs = 80, touched = true), DELTA)
    }

    private companion object {
        const val DELTA = 0.001f
    }
}
