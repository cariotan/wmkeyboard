package com.wasimaster.wmkeyboard.ime

/**
 * Frozen suggestion-bar session created when Auto Insert Mode replaces what the
 * user typed after a pause.
 *
 * While active:
 * - [insertedWord] is the word currently in the text field (committed with no
 *   trailing space).
 * - [originalTyped] is what the user originally typed, always preserved as a
 *   selectable chip inside [suggestions].
 * - [suggestions] stays frozen so tapping any other chip swaps [insertedWord]
 *   in place without changing the remaining suggestions.
 */
internal data class AutoInsertSession(
    val originalTyped: String,
    val insertedWord: String,
    val suggestions: List<String>,
    val stripTyped: String,
) {
    /** Returns the updated session after swapping the inserted word to [replacement]. */
    fun swappedTo(replacement: String): AutoInsertSession = copy(insertedWord = replacement)
}

/**
 * Selects the best suggestion for Auto Insert Mode to commit for [typed], or
 * `null` if there is no non-blank candidate.
 *
 * Prefers an explicit [autocorrectWord] when present; otherwise takes the top
 * suggestion from [suggestions]. Even when the top suggestion matches [typed],
 * it is returned so Auto Insert Mode still commits the word, shows the green
 * outline, and keeps the bar ready to swap.
 */
internal fun chooseAutoInsertCandidate(
    typed: String,
    suggestions: List<String>,
    autocorrectWord: String?,
): String? {
    if (typed.isEmpty()) return null
    return autocorrectWord?.takeIf { it.isNotBlank() }
        ?: suggestions.firstOrNull { it.isNotBlank() }
}

/**
 * Builds the frozen suggestion-bar list shown after Auto Insert Mode replaces
 * [typed] with [best]:
 * - [best] is guaranteed to be present (at index 0 if missing).
 * - [typed] (exactly as the user typed it, case-sensitive) is always kept in
 *   the bar so the user can tap it to revert to what they typed.
 */
internal fun buildAutoInsertSuggestions(
    typed: String,
    best: String,
    currentSuggestions: List<String>,
): List<String> {
    val withBest = if (best in currentSuggestions) {
        currentSuggestions
    } else {
        listOf(best) + currentSuggestions
    }
    return insertTypedSlot(
        list = withBest,
        typed = typed,
        skipTypedWord = false,
        ignoreCase = false,
    )
}
