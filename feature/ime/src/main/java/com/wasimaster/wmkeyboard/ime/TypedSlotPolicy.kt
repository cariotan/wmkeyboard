package com.wasimaster.wmkeyboard.ime

/**
 * Pure policy helpers for keeping a suggestion-strip slot for whatever the user
 * typed — single letters, numbers, symbols, unknown words — without exceptions.
 */
internal const val UNCOMPOSED_TYPED_MAX = 32

/**
 * Extracts the trailing non-whitespace token right before the caret when
 * nothing is composing, returning null for empty text, trailing whitespace,
 * or trailing sentence enders.
 */
internal fun uncomposedTypedBefore(before: CharSequence?, sentenceEnders: CharArray): String? {
    if (before.isNullOrEmpty()) return null
    val last = before[before.length - 1]
    if (last.isWhitespace() || last in sentenceEnders) return null
    val s = before.toString()
    val token = s.substring(s.indexOfLast { it.isWhitespace() } + 1)
    return token.takeIf { it.isNotEmpty() && it.length <= UNCOMPOSED_TYPED_MAX }
}

/**
 * Extracts the consecutive non-whitespace characters immediately preceding the
 * start of a composing region (e.g. `"10"` before `"x"` in `"10x"`, `"@"`
 * before `"user"`, `"hello."` before `"world"`), returning `""` when preceded
 * by whitespace or empty text.
 */
internal fun composingPrefixBefore(before: CharSequence?): String {
    if (before.isNullOrEmpty()) return ""
    if (before[before.length - 1].isWhitespace()) return ""
    val s = before.toString()
    val token = s.substring(s.indexOfLast { it.isWhitespace() } + 1)
    return token.takeIf { it.isNotEmpty() && it.length <= UNCOMPOSED_TYPED_MAX }.orEmpty()
}

/**
 * Combines any consecutive non-whitespace [prefix] immediately before the
 * composing region with [typedWord] so the typed-word slot always reflects the
 * full consecutive token being typed regardless of character type.
 */
internal fun typedSlotText(prefix: String, typedWord: String): String =
    if (prefix.isEmpty() || typedWord.isEmpty()) typedWord else prefix + typedWord

/**
 * Ensures [typed] occupies a slot in [list] (inserted at index 1 when [list] is
 * non-empty so centre-primary places it in the left slot, or index 0 when [list]
 * is empty), unless [skipTypedWord] is enabled or [typed] is already present.
 */
internal fun insertTypedSlot(
    list: List<String>,
    typed: String,
    skipTypedWord: Boolean,
    ignoreCase: Boolean = true,
): List<String> {
    if (skipTypedWord || typed.isEmpty()) return list
    val alreadyPresent = list.any {
        if (ignoreCase) it.equals(typed, ignoreCase = true) else it == typed
    }
    if (alreadyPresent) return list
    val at = minOf(1, list.size)
    return list.take(at) + typed + list.drop(at)
}

internal enum class TypedSlotSpacing {
    NONE,
    STEP_OVER,
    DEFER,
    INSERT_SPACE,
}

/**
 * Spacing outcome when tapping the typed-word slot for an [uncomposedTyped]
 * token (e.g. `9:16`) or a prefixed composing token (e.g. `10x`).
 */
internal fun resolveTypedSlotSpacing(
    autoSpace: Boolean,
    spaceToStepOver: Boolean,
    markHugsAfter: Boolean,
    pickSpaceWaitsHere: Boolean,
    after: CharSequence?,
): TypedSlotSpacing = when {
    !autoSpace -> TypedSlotSpacing.NONE
    spaceToStepOver -> TypedSlotSpacing.STEP_OVER
    markHugsAfter || shouldDeferPickSpace(pickSpaceWaitsHere, after) -> TypedSlotSpacing.DEFER
    else -> TypedSlotSpacing.INSERT_SPACE
}
