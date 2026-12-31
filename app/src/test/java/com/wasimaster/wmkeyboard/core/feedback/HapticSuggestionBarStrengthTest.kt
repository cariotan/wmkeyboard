package com.wasimaster.wmkeyboard.core.feedback

import com.wasimaster.wmkeyboard.core.settings.HapticSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class HapticSuggestionBarStrengthTest {

    @Test
    fun `default suggestion bar strength follows key press`() {
        assertEquals(HapticSettings.SUGGESTION_BAR_STRENGTH_SAME, HapticSettings().suggestionBarStrength)
    }

    @Test
    fun `scaled amplitude maps percentage to Android amplitude range`() {
        assertEquals(2, HapticPlayer.scaledAmplitude(1))
        assertEquals(127, HapticPlayer.scaledAmplitude(50))
        assertEquals(255, HapticPlayer.scaledAmplitude(100))
    }

    @Test
    fun `scaled amplitude clamps out of range percentages`() {
        assertEquals(HapticPlayer.scaledAmplitude(1), HapticPlayer.scaledAmplitude(0))
        assertEquals(HapticPlayer.scaledAmplitude(1), HapticPlayer.scaledAmplitude(-10))
        assertEquals(255, HapticPlayer.scaledAmplitude(150))
    }

    @Test
    fun `scaled duration maps percentage to 5 to 40 ms fallback range`() {
        assertEquals(5, HapticPlayer.scaledDurationMs(1))
        assertEquals(22, HapticPlayer.scaledDurationMs(50))
        assertEquals(40, HapticPlayer.scaledDurationMs(100))
    }
}
