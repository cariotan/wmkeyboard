package com.wasimaster.wmkeyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a pick's space waits for the next key (#679): a browser's address bar, and only with the switch on. */
class AddressBarSpaceTest {

    @Test
    fun `only an address bar with the switch on holds the space back`() {
        assertTrue(pickSpaceWaitsInAddressBar(FieldKind.URI, secureField = false, on = true))
        assertFalse(pickSpaceWaitsInAddressBar(FieldKind.URI, secureField = false, on = false))
        for (kind in FieldKind.entries.filter { it != FieldKind.URI }) {
            assertFalse(kind.name, pickSpaceWaitsInAddressBar(kind, secureField = false, on = true))
        }
    }

    @Test
    fun `never in a password box`() {
        assertFalse(pickSpaceWaitsInAddressBar(FieldKind.URI, secureField = true, on = true))
    }

    @Test
    fun `off by default`() {
        assertFalse(KeyboardUiState().copy(fieldKind = FieldKind.URI).pickSpaceWaitsHere())
        assertFalse(KeyboardUiState().copy(fieldKind = FieldKind.TEXT).spaceWaitsHere())
    }

    @Test
    fun `waiting for the next key everywhere covers text fields and address bars only`() {
        // #1682: FUTO's delayed space, for picks and glides alike.
        assertTrue(spaceWaitsForNextKey(FieldKind.TEXT, secureField = false, on = true))
        assertTrue(spaceWaitsForNextKey(FieldKind.URI, secureField = false, on = true))
        assertFalse(spaceWaitsForNextKey(FieldKind.TEXT, secureField = false, on = false))
        assertFalse(spaceWaitsForNextKey(FieldKind.TEXT, secureField = true, on = true))
        for (kind in FieldKind.entries.filter { it != FieldKind.TEXT && it != FieldKind.URI }) {
            assertFalse(kind.name, spaceWaitsForNextKey(kind, secureField = false, on = true))
        }
    }

    @Test
    fun `a full stop joins only a bar of plain spaced words`() {
        assertEquals("chromewebstore", addressWordsJoined("chrome web store"))
        assertEquals("wmkeyboard", addressWordsJoined("wm keyboard "))
        assertEquals("my-site2", addressWordsJoined("my-site 2"))
        assertNull(addressWordsJoined("chrome"))
        assertNull(addressWordsJoined("what is a.b"))
        assertNull(addressWordsJoined("chrome  web"))
        assertNull(addressWordsJoined("is it, now"))
    }

    @Test
    fun `manual space waits on first press after text and inserts on second press or empty line`() {
        assertTrue(
            shouldDeferManualSpace(
                spaceWaitsHere = true,
                space = " ",
                alreadyDeferred = false,
                hasTextBehind = true,
            ),
        )
        // Second space press inserts immediately.
        assertFalse(
            shouldDeferManualSpace(
                spaceWaitsHere = true,
                space = " ",
                alreadyDeferred = true,
                hasTextBehind = true,
            ),
        )
        // Empty line / after whitespace inserts immediately.
        assertFalse(
            shouldDeferManualSpace(
                spaceWaitsHere = true,
                space = " ",
                alreadyDeferred = false,
                hasTextBehind = false,
            ),
        )
        // Setting off or non-ASCII full-width space inserts immediately.
        assertFalse(
            shouldDeferManualSpace(
                spaceWaitsHere = false,
                space = " ",
                alreadyDeferred = false,
                hasTextBehind = true,
            ),
        )
        assertFalse(
            shouldDeferManualSpace(
                spaceWaitsHere = true,
                space = "\u3000",
                alreadyDeferred = false,
                hasTextBehind = true,
            ),
        )
        // A non-whitespace character already after the caret inserts immediately.
        assertFalse(
            shouldDeferManualSpace(
                spaceWaitsHere = true,
                space = " ",
                alreadyDeferred = false,
                hasTextBehind = true,
                hasCharAfter = true,
            ),
        )
    }

    @Test
    fun `character after caret is detected only for non-whitespace`() {
        assertFalse(hasCharacterAfterCaret(null))
        assertFalse(hasCharacterAfterCaret(""))
        assertFalse(hasCharacterAfterCaret(" "))
        assertFalse(hasCharacterAfterCaret("\u00A0"))
        assertFalse(hasCharacterAfterCaret("\t"))
        assertFalse(hasCharacterAfterCaret("\n"))
        assertFalse(hasCharacterAfterCaret("\r"))
        assertTrue(hasCharacterAfterCaret("w"))
        assertTrue(hasCharacterAfterCaret("1"))
        assertTrue(hasCharacterAfterCaret("("))
        assertTrue(hasCharacterAfterCaret("."))
    }

    @Test
    fun `pick space does not wait when a non-whitespace character already follows`() {
        assertTrue(shouldDeferPickSpace(pickSpaceWaitsHere = true, after = null))
        assertTrue(shouldDeferPickSpace(pickSpaceWaitsHere = true, after = ""))
        assertTrue(shouldDeferPickSpace(pickSpaceWaitsHere = true, after = "\n"))
        assertTrue(shouldDeferPickSpace(pickSpaceWaitsHere = true, after = " "))
        assertFalse(shouldDeferPickSpace(pickSpaceWaitsHere = true, after = "w"))
        assertFalse(shouldDeferPickSpace(pickSpaceWaitsHere = true, after = "("))
        assertFalse(shouldDeferPickSpace(pickSpaceWaitsHere = false, after = ""))
    }

    @Test
    fun `punctuation space does not wait when a non-whitespace character follows except pair closers`() {
        assertTrue(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = null))
        assertTrue(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = ""))
        assertTrue(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = "\n"))
        assertTrue(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = " "))
        assertFalse(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = "w"))
        assertFalse(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = "1"))
        assertFalse(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = "("))
        assertTrue(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = ")"))
        assertTrue(shouldDeferPunctuationSpace(spaceWaitsHere = true, after = "\""))
        assertFalse(shouldDeferPunctuationSpace(spaceWaitsHere = false, after = ""))
        assertFalse(shouldDeferPunctuationSpace(spaceWaitsHere = false, after = "w"))
    }
}
