package com.wasimaster.wmkeyboard.ime.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartShortenTest {

    // Fixed-width ruler: 1f per code point (including the ellipsis).
    private val mono: (String) -> Float = { s -> s.codePointCount(0, s.length).toFloat() }

    private fun shorten(words: List<String>, maxChars: Float): List<String> =
        smartShortenStrip(words.map { StripShortenItem(it, maxChars, mono) })

    @Test
    fun `words that fit are returned unchanged`() {
        val words = listOf("hello", "world", "keyboard")
        assertEquals(words, shorten(words, maxChars = 10f))
    }

    @Test
    fun `non-colliding overflowing words keep clean middle cut`() {
        val result = shorten(listOf("international", "internationally", "internationalization"), maxChars = 9f)
        assertEquals(3, result.map { it.lowercase() }.distinct().size)
        result.forEach { s ->
            assertTrue("Should fit in 9 chars: $s", mono(s) <= 9f)
            assertEquals("Single ellipsis expected for non-colliding words: $s", 1, s.count { it == '\u2026' })
        }
        assertEquals("inte\u2026onal", result[0])
        assertEquals("inte\u2026ally", result[1])
        assertEquals("inte\u2026tion", result[2])
    }

    @Test
    fun `colliding words with middle difference shift single ellipsis when reachable`() {
        val words = listOf("uncomfortable", "uncontrollable")
        val result = shorten(words, maxChars = 9f)
        assertEquals(2, result.map { it.lowercase() }.distinct().size)
        result.forEachIndexed { idx, s ->
            assertTrue("Should fit in 9 chars: $s", mono(s) <= 9f)
            assertEquals("Keep first letter for ${words[idx]}", words[idx].first(), s.first())
            assertEquals("Keep last letter for ${words[idx]}", words[idx].last(), s.last())
            assertEquals("Prefer 1 ellipsis when reachable: $s", 1, s.count { it == '\u2026' })
        }
    }

    @Test
    fun `colliding words with deep interior difference use two ellipses and stay unique`() {
        val words = listOf("electrocardiography", "electroencephalography", "electromyography")
        val result = shorten(words, maxChars = 8f)
        assertEquals("All three must be distinct: $result", 3, result.map { it.lowercase() }.distinct().size)
        result.forEachIndexed { idx, s ->
            assertTrue("Should fit in 8 chars: $s", mono(s) <= 8f)
            assertEquals("Keep first letter for ${words[idx]}", 'e', s.first())
            assertEquals("Keep last letter for ${words[idx]}", 'y', s.last())
        }
        assertTrue("Expected cardio slice in ${result[0]}", result[0].contains("card"))
        assertTrue("Expected ence slice in ${result[1]}", result[1].contains("ence"))
        assertTrue("Expected my slice in ${result[2]}", result[2].contains("my"))
    }

    @Test
    fun `single differing letter deep in middle is exposed`() {
        val words = listOf("aaaaaaaaaaBaaaaaaaaaa", "aaaaaaaaaaCaaaaaaaaaa")
        val result = shorten(words, maxChars = 9f)
        assertNotEquals(result[0].lowercase(), result[1].lowercase())
        assertTrue("Should contain B: ${result[0]}", result[0].contains('B'))
        assertTrue("Should contain C: ${result[1]}", result[1].contains('C'))
        result.forEach { s ->
            assertTrue("Should fit in 9 chars: $s", mono(s) <= 9f)
            assertEquals('a', s.first())
            assertEquals('a', s.last())
        }
    }

    @Test
    fun `non-colliding sibling alongside colliding pair stays untouched`() {
        val words = listOf("uncomfortable", "uncontrollable", "supercalifragilistic")
        val result = shorten(words, maxChars = 9f)
        assertEquals(3, result.map { it.lowercase() }.distinct().size)
        // Third word didn't collide, so it keeps its balanced middle cut.
        assertEquals("supe\u2026stic", result[2])
    }

    @Test
    fun `very narrow slot still preserves first and last letter`() {
        val result = shorten(listOf("international"), maxChars = 2f)
        assertEquals("i\u2026l", result[0])
    }

    @Test
    fun `ineligible items like emoji are passed through unchanged`() {
        val items = listOf(
            StripShortenItem("\uD83D\uDE00", availableWidthPx = 0.5f, measureWidth = mono, eligible = false),
            StripShortenItem("uncomfortable", availableWidthPx = 9f, measureWidth = mono, eligible = true),
            StripShortenItem("uncontrollable", availableWidthPx = 9f, measureWidth = mono, eligible = true),
        )
        val result = smartShortenStrip(items)
        assertEquals("\uD83D\uDE00", result[0])
        assertNotEquals(result[1].lowercase(), result[2].lowercase())
    }

    @Test
    fun `handles non-BMP characters without splitting surrogate pairs`() {
        val a = "\uD835\uDC00\uD835\uDC01\uD835\uDC02\uD835\uDC03\uD835\uDC04\uD835\uDC05\uD835\uDC06\uD835\uDC07\uD835\uDC08\uD835\uDC09"
        val b = "\uD835\uDC00\uD835\uDC01\uD835\uDC02\uD835\uDC03\uD835\uDC19\uD835\uDC05\uD835\uDC06\uD835\uDC07\uD835\uDC08\uD835\uDC09"
        val result = shorten(listOf(a, b), maxChars = 6f)
        assertNotEquals(result[0], result[1])
        result.forEach { s ->
            assertTrue("Should fit in 6 code points: $s", mono(s) <= 6f)
            // No lone surrogates
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (Character.isHighSurrogate(c)) {
                    assertTrue(i + 1 < s.length && Character.isLowSurrogate(s[i + 1]))
                    i += 2
                } else {
                    assertTrue(!Character.isLowSurrogate(c))
                    i++
                }
            }
        }
    }
}
