package com.wasimaster.wmkeyboard.ime

import androidx.compose.runtime.mutableStateOf

/**
 * Whether a deferred word space is currently held back waiting for the next
 * key. The service updates it whenever [WMKeyboardService.deferredWordSpace]
 * changes. A snapshot state rather than a [KeyboardUiState] field, so flipping
 * it recomposes only the spacebar's outline, not the key grid.
 */
internal object DeferredSpaceIndicator {
    val active = mutableStateOf(false)
}

/**
 * Whether a word picked in a field of [fieldKind] holds its space back for
 * whatever comes next (#679), with "Space after a pick in address bars waits"
 * [on]. Only in a browser's address bar, which is a search box and an address
 * box at once: a space typed straight after `chrome` is right for a search and
 * wrong for `chrome.google.com`, and only the next key says which it is. A
 * letter, a digit or another pick types the space first (the service's
 * deferred word space); a full stop or any other mark, a space, Enter or the
 * caret moving drops it. Never in a password box.
 */
internal fun pickSpaceWaitsInAddressBar(fieldKind: FieldKind, secureField: Boolean, on: Boolean): Boolean =
    on && fieldKind == FieldKind.URI && !secureField

/**
 * Whether a picked or glided word's space waits for whatever comes next in
 * every field words are typed in (#1682), with "Wait for the next key before
 * a space" [on]: it goes in only when a letter, a digit or another word
 * follows, so a word that ends the text leaves no space behind it and a mark
 * typed next goes straight against the word. Text fields and address bars,
 * never a password box.
 */
internal fun spaceWaitsForNextKey(fieldKind: FieldKind, secureField: Boolean, on: Boolean): Boolean =
    on && !secureField && (fieldKind == FieldKind.TEXT || fieldKind == FieldKind.URI)

/** [spaceWaitsForNextKey] for the field and settings in [this]. */
internal fun KeyboardUiState.spaceWaitsHere(): Boolean =
    spaceWaitsForNextKey(fieldKind, secureField, settings.suggestionStrip.spaceWaitsForNextKey)

/** [pickSpaceWaitsInAddressBar] or [spaceWaitsForNextKey] for the field and settings in [this]. */
internal fun KeyboardUiState.pickSpaceWaitsHere(): Boolean =
    pickSpaceWaitsInAddressBar(fieldKind, secureField, settings.suggestionStrip.addressBarSpaceWaits) ||
        spaceWaitsHere()

/**
 * Whether a non-whitespace character already stands immediately after the caret
 * (for example, typing or picking a word in front of existing text like
 * `hel|world`). Spaces, tabs, no-break spaces, and line breaks do not count.
 */
internal fun hasCharacterAfterCaret(after: CharSequence?): Boolean =
    !after.isNullOrEmpty() && !after[0].isWhitespace() && !spacedAfterCaret(after)

/**
 * Whether a picked word's space should wait for the next key under
 * [pickSpaceWaitsHere] given the text [after] the caret: when a non-whitespace
 * character already sits right after the caret, the space goes in immediately
 * so the picked word does not run into what follows.
 */
internal fun shouldDeferPickSpace(pickSpaceWaitsHere: Boolean, after: CharSequence?): Boolean =
    pickSpaceWaitsHere && !hasCharacterAfterCaret(after)

/**
 * Whether an auto-space after a punctuation mark should wait for the next key
 * under [spaceWaitsHere] given the text [after] the caret: when a
 * non-whitespace character already sits right after the caret (such as typing
 * `,` or `.` in `hello|world`), the space goes in immediately so the mark does
 * not stay glued to what follows, unless [closesUpAhead] applies (e.g.
 * `(hello|)`), which stays deferred so the closing bracket or quote isn't
 * pushed away.
 */
internal fun shouldDeferPunctuationSpace(spaceWaitsHere: Boolean, after: CharSequence?): Boolean =
    spaceWaitsHere && (!hasCharacterAfterCaret(after) || closesUpAhead(after))

/**
 * Whether a manual Space press holds its space back for the next key when
 * "Wait for the next key before a space" is on: only for an ordinary ASCII
 * space when no space is already waiting (a second press inserts the space),
 * non-whitespace text stands behind the caret (a space on an empty line or
 * after whitespace inserts immediately), and no non-whitespace character
 * already stands after the caret (a space before existing text inserts
 * immediately).
 */
internal fun shouldDeferManualSpace(
    spaceWaitsHere: Boolean,
    space: String,
    alreadyDeferred: Boolean,
    hasTextBehind: Boolean,
    hasCharAfter: Boolean = false,
): Boolean = spaceWaitsHere && space == " " && !alreadyDeferred && hasTextBehind && !hasCharAfter

/**
 * The address bar's text before the caret, [before], with the spaces between
 * its words taken out, for "Join words before a full stop in address bars"
 * (#679): "chrome web store" is "chromewebstore", so the full stop typed next
 * starts an address. Null unless the text is nothing but two or more words of
 * letters, digits and hyphens with single spaces between them (one space may
 * trail, the one a picked word left): a mark, a run of spaces or a single
 * word means it is something else, and is left as typed.
 */
internal fun addressWordsJoined(before: CharSequence): String? {
    val text = before.toString().removeSuffix(" ")
    if (!SPACED_ADDRESS_WORDS.matches(text)) return null
    return text.replace(" ", "")
}

private val SPACED_ADDRESS_WORDS = Regex("[\\p{L}\\p{M}\\p{N}-]+(?: [\\p{L}\\p{M}\\p{N}-]+)+")
