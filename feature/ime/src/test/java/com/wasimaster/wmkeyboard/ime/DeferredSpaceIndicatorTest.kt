package com.wasimaster.wmkeyboard.ime

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies [DeferredSpaceIndicator] state defaults and transitions used by the
 * spacebar's deferred-space outline.
 */
class DeferredSpaceIndicatorTest {

    @After
    fun resetIndicator() {
        DeferredSpaceIndicator.active.value = false
    }

    @Test
    fun `inactive by default and reflects deferred space toggles`() {
        assertFalse(DeferredSpaceIndicator.active.value)

        DeferredSpaceIndicator.active.value = true
        assertTrue(DeferredSpaceIndicator.active.value)

        DeferredSpaceIndicator.active.value = false
        assertFalse(DeferredSpaceIndicator.active.value)
    }
}
