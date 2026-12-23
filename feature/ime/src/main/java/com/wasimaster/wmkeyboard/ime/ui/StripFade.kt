package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import com.wasimaster.wmkeyboard.core.settings.MotionBudget

/*
 * The suggestion strip's own fade: the words taking the row from the tools.
 *
 * It follows two rules: it is short, and the next key ends it. A fade asks
 * for a frame on every vsync, and enough of those in a row fill the window's
 * buffer queue: each later frame then waits for a buffer, the key bubble's
 * included. Traced on a CPH2481, the strip's old third of a second of fading
 * put the second letter's bubble on screen 66 ms after the touch, where a key
 * pressed on a still strip shows its own in 38.
 */

/** Counts keys going down, for the strip's fades to end on. Plain, as nothing composes from it. */
internal object KeyTouches {
    @Volatile
    var count = 0
        private set

    fun note() {
        count++
    }
}

/**
 * Whether the strip changes without fading: a phone with no frames to spare,
 * either by its class or by what it is doing right now.
 */
internal fun stripFadesCut(): Boolean = ThemeFramePacing.budget != MotionBudget.NORMAL

/** A number that fades, read where it is drawn, so a step of it recomposes nothing. */
@Stable
internal class StripFade(initial: Float) {
    var value by mutableFloatStateOf(initial)
        private set

    fun snapTo(target: Float) {
        value = target
    }

    /**
     * Fades to [target] over [durationMs], or straight there once a key goes
     * down. Written inside the frame callback, so each step is drawn by the
     * frame that made it.
     */
    suspend fun fadeTo(target: Float, durationMs: Int) {
        val from = value
        if (from == target) return
        val touches = KeyTouches.count
        var startedAt = -1L
        while (value != target) {
            withFrameMillis { now ->
                // The first frame already moves: one that repeats the value it
                // started from is a frame spent on nothing.
                if (startedAt < 0L) startedAt = now - FIRST_STEP_MS
                value = stripFadeAt(from, target, now - startedAt, durationMs, KeyTouches.count != touches)
            }
        }
    }

    private companion object {
        const val FIRST_STEP_MS = 8L
    }
}

/** Where a fade [from] one value to [target] is [elapsedMs] in; at its end once [touched]. */
internal fun stripFadeAt(from: Float, target: Float, elapsedMs: Long, durationMs: Int, touched: Boolean): Float =
    if (touched || elapsedMs >= durationMs) {
        target
    } else {
        from + (target - from) * (elapsedMs.coerceAtLeast(0L).toFloat() / durationMs)
    }
