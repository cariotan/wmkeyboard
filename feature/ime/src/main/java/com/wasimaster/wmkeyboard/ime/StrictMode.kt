package com.wasimaster.wmkeyboard.ime

import androidx.compose.runtime.mutableStateOf

/**
 * Whether Strict Mode is in force for the current field.
 *
 * Stands down in password (`secureField`), URL (`URI`), email (`EMAIL`), and
 * numeric (`NUMBER`, `PHONE`, `DATE`, `TIME`, `DATETIME`) fields, inside
 * non-prose keyboard-owned capture boxes (e.g., emoji/clipboard search,
 * calculator, passwords), and while a hardware/soft modifier (Ctrl/Alt/Meta)
 * is held. Applies in prose capture boxes (such as Notes) and note titles.
 */
internal fun strictModeAppliesToField(state: KeyboardUiState): Boolean {
    val target = state.captureTarget()
    if (target != null && !target.prose && target != CaptureTarget.NOTE_TITLE) return false
    return state.settings.strictMode &&
        !state.secureField &&
        (target != null || (state.fieldKind != FieldKind.URI &&
            state.fieldKind != FieldKind.EMAIL &&
            !state.fieldKind.isNumericPad)) &&
        state.modifiers.isEmpty
}

/**
 * Whether pressing Space right now should be blocked by Strict Mode.
 *
 * Only blocks when a manually typed word is currently composing; once a word
 * has been committed via the suggestion strip or glide typing (or when nothing
 * is being composed), Space works normally.
 */
internal fun strictModeBlocksSpace(state: KeyboardUiState, composingIsTyped: Boolean): Boolean =
    composingIsTyped && strictModeAppliesToField(state)

/** A single blocked-space event for the spacebar flash/shake and suggestion strip pulse. */
internal data class StrictModePulse(val seq: Long)

/**
 * Transient feedback state fired when Strict Mode blocks Space on a typed word.
 *
 * Stored as snapshot state (like [SpacebarCorrectionReadout]) rather than on
 * [KeyboardUiState], so only the spacebar and the suggestion strip recompose
 * when it triggers or clears — never the whole key grid.
 */
internal object StrictModeFeedback {
    const val HINT_DURATION_MS = 1500L

    private var nextSeq = 0L

    val pulse = mutableStateOf<StrictModePulse?>(null)

    fun trigger(): Long {
        val seq = ++nextSeq
        pulse.value = StrictModePulse(seq)
        return seq
    }

    fun clear() {
        if (pulse.value != null) pulse.value = null
    }
}
