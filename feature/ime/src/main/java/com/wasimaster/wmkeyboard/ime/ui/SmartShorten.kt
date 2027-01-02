package com.wasimaster.wmkeyboard.ime.ui

import kotlin.math.abs

private const val ELLIPSIS = "\u2026"

/**
 * One slot on the suggestion strip passed into [smartShortenStrip].
 *
 * [availableWidthPx] is the horizontal room left for this word after padding
 * and any corner mark, and [measureWidth] measures a candidate string in the
 * exact fitted style the slot will draw it in. Non-[eligible] items (empty
 * slots, emoji, glide expansion previews) are returned unchanged.
 */
internal data class StripShortenItem(
    val text: String,
    val availableWidthPx: Float,
    val measureWidth: (String) -> Float,
    val eligible: Boolean = true,
)

/**
 * Shortens overflowing suggestion-strip words so no two distinct words on the
 * same strip collapse to the same visible letters.
 *
 * Every shortened word keeps at least its first and last character. Words that
 * fit their slot—or whose standard middle cut is already unique on the strip—
 * are left as clean middle cuts. When two or more visible words collide after
 * shortening, each colliding word shifts its cut (or uses a two-ellipsis window
 * `first…diff…last` when the difference lies deep in the middle) so the
 * distinguishing characters stay visible.
 */
internal fun smartShortenStrip(items: List<StripShortenItem>): List<String> {
    if (items.isEmpty()) return emptyList()

    val tokensByIndex = arrayOfNulls<List<String>>(items.size)
    val overflowing = BooleanArray(items.size)
    val result = MutableList(items.size) { items[it].text }
    var anyOverflow = false

    for (i in items.indices) {
        val item = items[i]
        if (!item.eligible || item.availableWidthPx <= 0f || item.text.isEmpty()) continue
        val tokens = codePointTokens(item.text)
        if (tokens.size <= 2) continue
        if (item.measureWidth(item.text) <= item.availableWidthPx) continue
        tokensByIndex[i] = tokens
        overflowing[i] = true
        anyOverflow = true
        result[i] = middleShorten(tokens, item.availableWidthPx, item.measureWidth)
    }

    if (!anyOverflow) return result

    // Resolve any collision groups where distinct original words produced the
    // same shortened string. At most two passes are needed in case a newly
    // chosen form collides with another group.
    repeat(2) {
        val groups = result.indices.groupBy { result[it].lowercase() }
        val collidingGroups = groups.values.filter { indices ->
            indices.map { items[it].text.lowercase() }.distinct().size > 1
        }
        if (collidingGroups.isEmpty()) return result

        val collidingSet = collidingGroups.flatten().toSet()
        val used = mutableSetOf<String>()
        for (i in result.indices) {
            if (i !in collidingSet) used.add(result[i].lowercase())
        }

        for (group in collidingGroups) {
            // Non-overflowing members of a collision group keep their full text.
            for (i in group) {
                if (!overflowing[i]) used.add(result[i].lowercase())
            }
            for (i in group) {
                if (!overflowing[i]) continue
                val tokens = tokensByIndex[i] ?: continue
                val selfLower = items[i].text.lowercase()
                val peers = group
                    .asSequence()
                    .filter { it != i && items[it].text.lowercase() != selfLower }
                    .map { tokensByIndex[it] ?: codePointTokens(items[it].text) }
                    .toList()
                val chosen = disambiguateWord(
                    tokens = tokens,
                    peers = peers,
                    maxWidth = items[i].availableWidthPx,
                    measure = items[i].measureWidth,
                    used = used,
                )
                result[i] = chosen
                used.add(chosen.lowercase())
            }
        }
    }

    return result
}

private fun codePointTokens(text: String): List<String> {
    val out = ArrayList<String>(text.length)
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val count = Character.charCount(cp)
        out.add(text.substring(i, i + count))
        i += count
    }
    return out
}

private fun joinSingle(tokens: List<String>, left: Int, right: Int): String {
    val sb = StringBuilder()
    for (i in 0 until left) sb.append(tokens[i])
    sb.append(ELLIPSIS)
    for (i in (tokens.size - right) until tokens.size) sb.append(tokens[i])
    return sb.toString()
}

private fun joinDouble(
    tokens: List<String>,
    left: Int,
    midStart: Int,
    midLen: Int,
    right: Int,
): String {
    val sb = StringBuilder()
    for (i in 0 until left) sb.append(tokens[i])
    sb.append(ELLIPSIS)
    for (i in midStart until (midStart + midLen)) sb.append(tokens[i])
    sb.append(ELLIPSIS)
    for (i in (tokens.size - right) until tokens.size) sb.append(tokens[i])
    return sb.toString()
}

/** Standard balanced middle shortening keeping at least the first and last character. */
internal fun middleShorten(
    tokens: List<String>,
    maxWidth: Float,
    measure: (String) -> Float,
): String {
    val n = tokens.size
    if (n <= 2) return tokens.joinToString("")
    var left = 1
    var right = 1
    var best = joinSingle(tokens, left, right)
    if (measure(best) > maxWidth) return best

    while (left + right + 1 < n) {
        val tryLeftFirst = left <= right
        val first = if (tryLeftFirst) joinSingle(tokens, left + 1, right) else joinSingle(tokens, left, right + 1)
        if (measure(first) <= maxWidth) {
            if (tryLeftFirst) left++ else right++
            best = first
            continue
        }
        val second = if (tryLeftFirst) joinSingle(tokens, left, right + 1) else joinSingle(tokens, left + 1, right)
        if (measure(second) <= maxWidth) {
            if (tryLeftFirst) right++ else left++
            best = second
            continue
        }
        break
    }
    return best
}

private data class DiffSpan(val start: Int, val end: Int, val lcp: Int) {
    val length: Int get() = (end - start + 1).coerceAtLeast(1)
}

private fun diffSpanAgainst(tokens: List<String>, peer: List<String>): DiffSpan {
    val n = tokens.size
    val m = peer.size
    val minLen = minOf(n, m)
    var lcp = 0
    while (lcp < minLen && tokens[lcp].equals(peer[lcp], ignoreCase = true)) {
        lcp++
    }
    var lcs = 0
    val maxSuffix = minLen - lcp
    while (lcs < maxSuffix && tokens[n - 1 - lcs].equals(peer[m - 1 - lcs], ignoreCase = true)) {
        lcs++
    }
    val start = lcp.coerceIn(0, n - 1)
    val rawEnd = n - 1 - lcs
    val end = if (rawEnd >= start) rawEnd.coerceIn(0, n - 1) else start
    return DiffSpan(start = start, end = end, lcp = lcp)
}

private data class SingleCandidate(val left: Int, val right: Int, val text: String)

private fun allMaximalSingleCandidates(
    tokens: List<String>,
    maxWidth: Float,
    measure: (String) -> Float,
): List<SingleCandidate> {
    val n = tokens.size
    if (n <= 2) return emptyList()
    val out = mutableListOf<SingleCandidate>()
    for (left in 1..(n - 2)) {
        // Quick check with minimum right = 1.
        val minText = joinSingle(tokens, left, 1)
        if (measure(minText) > maxWidth) {
            // Increasing left will only get wider (modulo rare kerning), so
            // stop once left alone with right=1 exceeds maxWidth.
            if (left > 1) break else continue
        }
        var bestRight = 1
        var bestText = minText
        var right = 2
        while (left + right < n) {
            val candidate = joinSingle(tokens, left, right)
            if (measure(candidate) <= maxWidth) {
                bestRight = right
                bestText = candidate
                right++
            } else {
                break
            }
        }
        out.add(SingleCandidate(left, bestRight, bestText))
    }
    return out
}

private fun buildDoubleCandidate(
    tokens: List<String>,
    anchor: Int,
    diffEnd: Int,
    maxWidth: Float,
    measure: (String) -> Float,
): String? {
    val n = tokens.size
    if (n < 5) return null
    val startAnchor = anchor.coerceIn(2, n - 3)
    var left = 1
    var right = 1
    var midStart = startAnchor
    var midLen = 1
    var best = joinDouble(tokens, left, midStart, midLen, right)
    if (measure(best) > maxWidth) return null

    // 1. Expand right across the differing span first so the distinguishing
    //    characters lead the middle window (e.g. "e…card…y").
    while (midStart + midLen < minOf(diffEnd + 1, n - right - 1)) {
        val next = joinDouble(tokens, left, midStart, midLen + 1, right)
        if (measure(next) <= maxWidth) {
            midLen++
            best = next
        } else {
            break
        }
    }

    // 2. Use remaining room to grow the middle window further (alternating
    //    right then left) while keeping at least one elided token on each side.
    var growRight = true
    var stalled = 0
    while (stalled < 2) {
        val grew = if (growRight && midStart + midLen < n - right - 1) {
            val next = joinDouble(tokens, left, midStart, midLen + 1, right)
            if (measure(next) <= maxWidth) {
                midLen++
                best = next
                true
            } else {
                false
            }
        } else if (!growRight && midStart - 1 > left) {
            val next = joinDouble(tokens, left, midStart - 1, midLen + 1, right)
            if (measure(next) <= maxWidth) {
                midStart--
                midLen++
                best = next
                true
            } else {
                false
            }
        } else {
            false
        }
        stalled = if (grew) 0 else stalled + 1
        growRight = !growRight
    }

    // 3. If space still remains, grow left/right context while preserving both gaps.
    var growLeftEdge = true
    var edgeStalled = 0
    while (edgeStalled < 2) {
        val grew = if (growLeftEdge && left + 1 < midStart) {
            val next = joinDouble(tokens, left + 1, midStart, midLen, right)
            if (measure(next) <= maxWidth) {
                left++
                best = next
                true
            } else {
                false
            }
        } else if (!growLeftEdge && n - (right + 1) > midStart + midLen) {
            val next = joinDouble(tokens, left, midStart, midLen, right + 1)
            if (measure(next) <= maxWidth) {
                right++
                best = next
                true
            } else {
                false
            }
        } else {
            false
        }
        edgeStalled = if (grew) 0 else edgeStalled + 1
        growLeftEdge = !growLeftEdge
    }

    return best
}

private fun disambiguateWord(
    tokens: List<String>,
    peers: List<List<String>>,
    maxWidth: Float,
    measure: (String) -> Float,
    used: Set<String>,
): String {
    val n = tokens.size
    val spans = peers
        .map { diffSpanAgainst(tokens, it) }
        .sortedByDescending { it.lcp }
        .distinctBy { it.start to it.end }

    val singles = allMaximalSingleCandidates(tokens, maxWidth, measure)

    // Phase A: Prefer a single-ellipsis cut that exposes a meaningful slice of
    // the differing span (>= 2 chars, or the whole span when it is 1 char).
    for (span in spans) {
        val required = minOf(2, span.length)
        val bestSingle = singles
            .asSequence()
            .filter { it.text.lowercase() !in used }
            .map { cand ->
                val exposed = (span.start..span.end).count { idx ->
                    idx < cand.left || idx >= n - cand.right
                }
                cand to exposed
            }
            .filter { (_, exposed) -> exposed >= required }
            .maxWithOrNull(
                compareBy<Pair<SingleCandidate, Int>>(
                    { it.second },
                    { it.first.left + it.first.right },
                    { -abs(it.first.left - it.first.right) },
                ),
            )
            ?.first
        if (bestSingle != null) return bestSingle.text
    }

    // Phase B: Two-ellipsis window anchored on the differing span (first…diff…last).
    if (n >= 5) {
        for (span in spans) {
            val anchors = listOf(span.start, (span.start + span.end) / 2, span.end).distinct()
            for (anchor in anchors) {
                val candidate = buildDoubleCandidate(tokens, anchor, span.end, maxWidth, measure)
                if (candidate != null && candidate.lowercase() !in used) {
                    return candidate
                }
            }
        }
    }

    // Phase C: Any single-ellipsis cut that exposes at least 1 differing char.
    for (span in spans) {
        val bestSingle = singles
            .asSequence()
            .filter { it.text.lowercase() !in used }
            .map { cand ->
                val exposed = (span.start..span.end).count { idx ->
                    idx < cand.left || idx >= n - cand.right
                }
                cand to exposed
            }
            .filter { (_, exposed) -> exposed >= 1 }
            .maxWithOrNull(
                compareBy<Pair<SingleCandidate, Int>>(
                    { it.second },
                    { it.first.left + it.first.right },
                    { -abs(it.first.left - it.first.right) },
                ),
            )
            ?.first
        if (bestSingle != null) return bestSingle.text
    }

    // Phase D: Sweep any unused single- or double-ellipsis cut that fits.
    singles.firstOrNull { it.text.lowercase() !in used }?.let { return it.text }
    if (n >= 5) {
        for (anchor in 2..(n - 3)) {
            val candidate = buildDoubleCandidate(tokens, anchor, n - 3, maxWidth, measure)
            if (candidate != null && candidate.lowercase() !in used) {
                return candidate
            }
        }
    }

    return middleShorten(tokens, maxWidth, measure)
}
