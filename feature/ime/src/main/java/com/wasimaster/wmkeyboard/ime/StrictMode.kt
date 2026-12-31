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

/** A manually typed word at the caret of a keyboard-owned capture field, for Strict Mode. */
internal data class CaptureTypedWord(val key: String, val text: String, val at: Int)

/** Whether the caret in a capture field currently sits at the end of a manually typed word. */
internal fun captureHasTypedWord(
    state: KeyboardUiState,
    before: CaretText?,
    typed: CaptureTypedWord?,
): Boolean {
    if (before == null || before.hasSelection) return false
    if (typed == null) return false
    if (typed.key != state.captureKey() || typed.text != before.text || typed.at != before.at) return false
    val word = before.wordAtCaret(state.settings.suggestionSources.compoundParts)
    return word.typed.isNotEmpty() && word.end == before.at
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

/**
 * Whether the spacebar should display the red Strict Mode outline right now.
 *
 * Matches the exact conditions under which pressing Space will be blocked by
 * Strict Mode — both in app input fields and in keyboard-owned capture fields
 * (e.g., Notes) — while standing down when Space is handled for conversion
 * candidates or non-prose capture fields.
 */
internal fun strictModeSpaceOutlineActive(
    state: KeyboardUiState,
    appTypedWord: Boolean,
    captureTypedWord: CaptureTypedWord?,
): Boolean {
    if (!strictModeAppliesToField(state)) return false
    val target = state.captureTarget()
    if (target != null) {
        if (target == CaptureTarget.TYPING_TEST ||
            target == CaptureTarget.WORD_SPELL ||
            target == CaptureTarget.LEARN_EDIT ||
            target == CaptureTarget.CONVERTER
        ) {
            return false
        }
        return captureHasTypedWord(state, state.captureCaretText(), captureTypedWord)
    }
    if (state.composer.isConversion) return false
    return appTypedWord
}

/**
 * Snapshot state tracking whether a manually typed word is currently active in
 * the app field or a keyboard-owned capture field, used to drive the spacebar's
 * Strict Mode outline without recomposing the key grid.
 */
internal object StrictModeSpaceIndicator {
    val appTypedWord = mutableStateOf(false)
    val captureTypedWord = mutableStateOf<CaptureTypedWord?>(null)

    fun clear() {
        if (appTypedWord.value) appTypedWord.value = false
        if (captureTypedWord.value != null) captureTypedWord.value = null
    }
}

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
