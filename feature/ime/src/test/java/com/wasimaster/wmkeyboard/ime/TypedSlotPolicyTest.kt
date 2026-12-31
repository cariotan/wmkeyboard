package com.wasimaster.wmkeyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypedSlotPolicyTest {

    private val sentenceEnders = charArrayOf('.', '!', '?')

    @Test
    fun `uncomposedTypedBefore extracts single digits, numbers, and symbols`() {
        assertEquals("5", uncomposedTypedBefore("5", sentenceEnders))
        assertEquals("123", uncomposedTypedBefore("hello 123", sentenceEnders))
        assertEquals("@", uncomposedTypedBefore("@", sentenceEnders))
        assertEquals("#42", uncomposedTypedBefore("tag #42", sentenceEnders))
        assertEquals("3.14", uncomposedTypedBefore("pi= 3.14", sentenceEnders))
    }

    @Test
    fun `uncomposedTypedBefore ignores whitespace and sentence enders`() {
        assertNull(uncomposedTypedBefore("", sentenceEnders))
        assertNull(uncomposedTypedBefore("hello ", sentenceEnders))
        assertNull(uncomposedTypedBefore("hello.", sentenceEnders))
        assertNull(uncomposedTypedBefore("wow!", sentenceEnders))
        assertNull(uncomposedTypedBefore("what?", sentenceEnders))
    }

    @Test
    fun `insertTypedSlot keeps single letters, numbers, and symbols with no exceptions`() {
        assertEquals(listOf("do", "d", "day"), insertTypedSlot(listOf("do", "day"), "d", skipTypedWord = false))
        assertEquals(listOf("12345", "123", "12399"), insertTypedSlot(listOf("12345", "12399"), "123", skipTypedWord = false))
        assertEquals(listOf("@"), insertTypedSlot(emptyList(), "@", skipTypedWord = false))
        assertEquals(listOf("the", "5"), insertTypedSlot(listOf("the"), "5", skipTypedWord = false))
    }

    @Test
    fun `insertTypedSlot respects skipTypedWord and avoids duplicates`() {
        assertEquals(listOf("do", "day"), insertTypedSlot(listOf("do", "day"), "d", skipTypedWord = true))
        assertEquals(listOf("Hello", "help"), insertTypedSlot(listOf("Hello", "help"), "hello", skipTypedWord = false))
    }

    @Test
    fun `composingPrefixBefore extracts trailing non-whitespace characters including punctuation`() {
        assertEquals("10", composingPrefixBefore("10"))
        assertEquals("10", composingPrefixBefore("hello 10"))
        assertEquals("@", composingPrefixBefore("hi @"))
        assertEquals("hello.", composingPrefixBefore("hello."))
        assertEquals("(", composingPrefixBefore("foo ("))
        assertEquals("", composingPrefixBefore(""))
        assertEquals("", composingPrefixBefore("hello "))
        assertEquals("", composingPrefixBefore(null))
    }

    @Test
    fun `typedSlotText combines prefix with composing word`() {
        assertEquals("10x", typedSlotText("10", "x"))
        assertEquals("@user", typedSlotText("@", "user"))
        assertEquals("hello.world", typedSlotText("hello.", "world"))
        assertEquals("x", typedSlotText("", "x"))
        assertEquals("", typedSlotText("10", ""))
    }

    @Test
    fun `resolveTypedSlotSpacing defers space when pickSpaceWaitsHere is on and caret is at end`() {
        assertEquals(
            TypedSlotSpacing.DEFER,
            resolveTypedSlotSpacing(
                autoSpace = true,
                spaceToStepOver = false,
                markHugsAfter = false,
                pickSpaceWaitsHere = true,
                after = "",
            ),
        )
        assertEquals(
            TypedSlotSpacing.DEFER,
            resolveTypedSlotSpacing(
                autoSpace = true,
                spaceToStepOver = false,
                markHugsAfter = false,
                pickSpaceWaitsHere = true,
                after = null,
            ),
        )
    }

    @Test
    fun `resolveTypedSlotSpacing inserts space immediately before existing text or when deferring is off`() {
        assertEquals(
            TypedSlotSpacing.INSERT_SPACE,
            resolveTypedSlotSpacing(
                autoSpace = true,
                spaceToStepOver = false,
                markHugsAfter = false,
                pickSpaceWaitsHere = true,
                after = "ratio",
            ),
        )
        assertEquals(
            TypedSlotSpacing.INSERT_SPACE,
            resolveTypedSlotSpacing(
                autoSpace = true,
                spaceToStepOver = false,
                markHugsAfter = false,
                pickSpaceWaitsHere = false,
                after = "",
            ),
        )
    }

    @Test
    fun `resolveTypedSlotSpacing respects disabled autoSpace, step-over, and hugging marks`() {
        assertEquals(
            TypedSlotSpacing.NONE,
            resolveTypedSlotSpacing(
                autoSpace = false,
                spaceToStepOver = true,
                markHugsAfter = true,
                pickSpaceWaitsHere = true,
                after = "",
            ),
        )
        assertEquals(
            TypedSlotSpacing.STEP_OVER,
            resolveTypedSlotSpacing(
                autoSpace = true,
                spaceToStepOver = true,
                markHugsAfter = false,
                pickSpaceWaitsHere = true,
                after = " ",
            ),
        )
        assertEquals(
            TypedSlotSpacing.DEFER,
            resolveTypedSlotSpacing(
                autoSpace = true,
                spaceToStepOver = false,
                markHugsAfter = true,
                pickSpaceWaitsHere = false,
                after = ")",
            ),
        )
    }
}
