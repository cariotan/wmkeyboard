package com.wasimaster.wmkeyboard.ime.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelFitTest {

    @Test
    fun `a fitting label stays at full scale and is never hidden`() {
        val fit = LabelFit()
        fit.onLayout(
            maxWidth = 90,
            maxHeight = 140,
            laidOutScale = 1f,
            didOverflowWidth = false,
            didOverflowHeight = false,
            intrinsicWidth = 42f,
            intrinsicHeight = 88f,
        )
        assertEquals(1f, fit.scale, 1e-4f)
        assertFalse(fit.pending)
    }

    @Test
    fun `an overflowing label hides until laid out at its shrunk scale`() {
        val fit = LabelFit()
        fit.onLayout(
            maxWidth = 60,
            maxHeight = 140,
            laidOutScale = 1f,
            didOverflowWidth = true,
            didOverflowHeight = false,
            intrinsicWidth = 80f,
            intrinsicHeight = 88f,
        )
        val shrunk = fit.scale
        assertTrue(shrunk < 1f)
        assertTrue(fit.pending)

        // Next frame lays out at the shrunk scale and fits.
        fit.onLayout(
            maxWidth = 60,
            maxHeight = 140,
            laidOutScale = shrunk,
            didOverflowWidth = false,
            didOverflowHeight = false,
            intrinsicWidth = 58f,
            intrinsicHeight = 65f,
        )
        assertEquals(shrunk, fit.scale, 1e-4f)
        assertFalse(fit.pending)
    }

    @Test
    fun `a transient tight pass followed by a fitting pass before recomposition clears pending`() {
        val fit = LabelFit()
        // Pass 1: transient tight height before the window settles, measured at composed scale 1f.
        fit.onLayout(
            maxWidth = 90,
            maxHeight = 18,
            laidOutScale = 1f,
            didOverflowWidth = false,
            didOverflowHeight = true,
            intrinsicWidth = 42f,
            intrinsicHeight = 88f,
        )
        assertTrue(fit.scale < 1f)
        assertTrue(fit.pending)

        // Pass 2: full key room arrives before recomposition, so laidOutScale is still 1f.
        fit.onLayout(
            maxWidth = 90,
            maxHeight = 140,
            laidOutScale = 1f,
            didOverflowWidth = false,
            didOverflowHeight = false,
            intrinsicWidth = 42f,
            intrinsicHeight = 88f,
        )
        assertEquals(1f, fit.scale, 1e-4f)
        assertFalse(fit.pending)
    }

    @Test
    fun `a transient tight pass followed by a larger still-overflowing pass before recomposition shrinks for the second pass`() {
        val fit = LabelFit()
        // Pass 1: transient tiny room, measured at composed scale 1f.
        fit.onLayout(
            maxWidth = 10,
            maxHeight = 10,
            laidOutScale = 1f,
            didOverflowWidth = true,
            didOverflowHeight = true,
            intrinsicWidth = 80f,
            intrinsicHeight = 88f,
        )
        assertEquals(0.5f, fit.scale, 1e-4f)
        assertTrue(fit.pending)

        // Pass 2: larger room before recomposition (still laid out at 1f), where width still overflows.
        fit.onLayout(
            maxWidth = 60,
            maxHeight = 140,
            laidOutScale = 1f,
            didOverflowWidth = true,
            didOverflowHeight = false,
            intrinsicWidth = 80f,
            intrinsicHeight = 88f,
        )
        val target = fit.scale
        assertTrue(target in 0.7f..0.76f)
        assertTrue(fit.pending)

        // Recomposition lays out at target scale and clears pending.
        fit.onLayout(
            maxWidth = 60,
            maxHeight = 140,
            laidOutScale = target,
            didOverflowWidth = false,
            didOverflowHeight = false,
            intrinsicWidth = 58f,
            intrinsicHeight = 65f,
        )
        assertFalse(fit.pending)
    }

    @Test
    fun `zero-sized transient measure pass does not shrink or hide the label`() {
        val fit = LabelFit()
        fit.onLayout(
            maxWidth = 90,
            maxHeight = 0,
            laidOutScale = 1f,
            didOverflowWidth = false,
            didOverflowHeight = true,
            intrinsicWidth = 42f,
            intrinsicHeight = 88f,
        )
        assertEquals(1f, fit.scale, 1e-4f)
        assertFalse(fit.pending)
    }

    @Test
    fun `growth on the non-overflowing axis keeps the settled shrink`() {
        val fit = LabelFit()
        fit.onLayout(
            maxWidth = 60,
            maxHeight = 120,
            laidOutScale = 1f,
            didOverflowWidth = true,
            didOverflowHeight = false,
            intrinsicWidth = 80f,
            intrinsicHeight = 88f,
        )
        val shrunk = fit.scale
        fit.onLayout(
            maxWidth = 60,
            maxHeight = 120,
            laidOutScale = shrunk,
            didOverflowWidth = false,
            didOverflowHeight = false,
            intrinsicWidth = 58f,
            intrinsicHeight = 65f,
        )
        assertFalse(fit.pending)

        // Height grows while width stays constrained: must not reset to 1f.
        fit.onLayout(
            maxWidth = 60,
            maxHeight = 140,
            laidOutScale = shrunk,
            didOverflowWidth = false,
            didOverflowHeight = false,
            intrinsicWidth = 58f,
            intrinsicHeight = 65f,
        )
        assertEquals(shrunk, fit.scale, 1e-4f)
        assertFalse(fit.pending)

        // Width grows: resets to 1f without hiding the already-fitting shrunk glyph.
        fit.onLayout(
            maxWidth = 90,
            maxHeight = 140,
            laidOutScale = shrunk,
            didOverflowWidth = false,
            didOverflowHeight = false,
            intrinsicWidth = 58f,
            intrinsicHeight = 65f,
        )
        assertEquals(1f, fit.scale, 1e-4f)
        assertFalse(fit.pending)
    }

    @Test
    fun `shrunk label seeing wide then tight pass before recomposition never latches pending at composed scale`() {
        val fit = LabelFit()
        fit.onLayout(60, 120, 1f, didOverflowWidth = true, didOverflowHeight = false, intrinsicWidth = 80f, intrinsicHeight = 88f)
        val shrunk = fit.scale
        fit.onLayout(60, 120, shrunk, didOverflowWidth = false, didOverflowHeight = false, intrinsicWidth = 58f, intrinsicHeight = 65f)
        assertFalse(fit.pending)

        // Two passes before recomposition while composed at `shrunk`: wide pass then narrower overflowing pass.
        fit.onLayout(100, 120, shrunk, didOverflowWidth = false, didOverflowHeight = false, intrinsicWidth = 58f, intrinsicHeight = 65f)
        assertEquals(1f, fit.scale, 1e-4f)
        assertFalse(fit.pending)

        fit.onLayout(50, 120, shrunk, didOverflowWidth = true, didOverflowHeight = false, intrinsicWidth = 58f, intrinsicHeight = 65f)
        assertTrue(fit.scale < shrunk)
        assertTrue(fit.pending)
    }

    @Test
    fun `floor scale clears pending even when still overflowing`() {
        val fit = LabelFit()
        fit.onLayout(20, 120, 1f, didOverflowWidth = true, didOverflowHeight = false, intrinsicWidth = 100f, intrinsicHeight = 88f)
        assertEquals(0.5f, fit.scale, 1e-4f)
        assertTrue(fit.pending)

        // Laid out at the 0.5f floor and still overflowing: draws with ellipsis rather than staying hidden,
        // even if width nudges slightly wider while still overflowing at 0.5f.
        fit.onLayout(25, 120, 0.5f, didOverflowWidth = true, didOverflowHeight = false, intrinsicWidth = 50f, intrinsicHeight = 44f)
        assertEquals(0.5f, fit.scale, 1e-4f)
        assertFalse(fit.pending)
    }
}
