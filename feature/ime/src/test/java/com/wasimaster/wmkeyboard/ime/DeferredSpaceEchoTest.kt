package com.wasimaster.wmkeyboard.ime

import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
import com.wasimaster.wmkeyboard.core.settings.HapticSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.settings.SuggestionStripSettings
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowSystemClock

/**
 * Regression test for the deferred-space + stale selection echo race:
 *
 * Picking a suggestion in a URL/search bar defers the trailing space until the
 * next word starts. Typing the first letter of the next word (`c`) used to emit
 * an unbatched `commitText(" ", 1)` followed by `setComposingText("c", 1)`.
 * When the editor's stale `onUpdateSelection(..., newSelStart = 8, candidatesStart = -1)`
 * echo for the space arrived while `composing` already held `"c"` — in an editor
 * where `getExtractedText` returned `null` — `updateSelection` read the live
 * `"c"` before the caret at 9 and called `setComposingRegion(7, 8)` onto the
 * space. Typing `o`, `s`, `t` then overwrote the space and stranded `c` at the
 * end (`minimumcostc`).
 */
@RunWith(RobolectricTestRunner::class)
class DeferredSpaceEchoTest {

    private class EchoField(
        initial: String = "",
        var supportsExtractedText: Boolean = false,
    ) : BaseInputConnection(View(RuntimeEnvironment.getApplication()), true) {
        private val content: Editable = Editable.Factory.getInstance().newEditable(initial)
            .also { Selection.setSelection(it, it.length) }

        override fun getEditable(): Editable = content

        val text: String get() = content.toString()
        val selStart: Int get() = Selection.getSelectionStart(content)
        val selEnd: Int get() = Selection.getSelectionEnd(content)
        val regionStart: Int get() = BaseInputConnection.getComposingSpanStart(content)
        val regionEnd: Int get() = BaseInputConnection.getComposingSpanEnd(content)

        private var batchDepth = 0
        private var dirty = false
        private var lastReportedSel = initial.length
        val queuedEchoes = ArrayDeque<Echo>()

        data class Echo(
            val oldSel: Int,
            val newSel: Int,
            val candidatesStart: Int,
            val candidatesEnd: Int,
        )

        private fun noteChange() {
            if (batchDepth > 0) {
                dirty = true
                return
            }
            dirty = false
            val now = selStart
            queuedEchoes.addLast(Echo(lastReportedSel, now, regionStart, regionEnd))
            lastReportedSel = now
        }

        override fun beginBatchEdit(): Boolean {
            batchDepth++
            return super.beginBatchEdit()
        }

        override fun endBatchEdit(): Boolean {
            val result = super.endBatchEdit()
            if (batchDepth > 0) batchDepth--
            if (batchDepth == 0 && dirty) noteChange()
            return result
        }

        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            val ok = super.commitText(text, newCursorPosition)
            noteChange()
            return ok
        }

        override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
            val ok = super.setComposingText(text, newCursorPosition)
            noteChange()
            return ok
        }

        override fun setComposingRegion(start: Int, end: Int): Boolean {
            val ok = super.setComposingRegion(start, end)
            noteChange()
            return ok
        }

        override fun finishComposingText(): Boolean {
            val ok = super.finishComposingText()
            noteChange()
            return ok
        }

        override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText? {
            if (!supportsExtractedText) return null
            return ExtractedText().also {
                it.text = content.toString()
                it.startOffset = 0
                it.selectionStart = selStart
                it.selectionEnd = selEnd
            }
        }
    }

    private fun keyboardOn(field: EchoField): GlideKeyboard {
        val service = GlideKeyboard(field)
        plantPersonalStores(service)
        WMKeyboardService::class.java.getDeclaredField("suggestionEngine")
            .apply { isAccessible = true }
            .set(
                service,
                SuggestionEngine(
                    Trie().apply {
                        insert("minimum", 200)
                        insert("cost", 200)
                    },
                    BengaliPhoneticIndex(emptyList()),
                    UserLexicon(null),
                ),
            )
        seedState(
            service,
            glideReadyState(
                settings = KeyboardSettings(
                    learnFromTyping = false,
                    haptics = HapticSettings(enabled = false),
                    suggestionStrip = SuggestionStripSettings(addressBarSpaceWaits = true),
                ),
                fieldNoSuggestions = false,
            ).copy(fieldKind = FieldKind.URI),
        )
        ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
        return service
    }

    private fun deliverAll(service: GlideKeyboard, field: EchoField) {
        while (field.queuedEchoes.isNotEmpty()) {
            val e = field.queuedEchoes.removeFirst()
            service.onUpdateSelection(e.oldSel, e.oldSel, e.newSel, e.newSel, e.candidatesStart, e.candidatesEnd)
        }
    }

    @Test
    fun `deferred space and first letter are batched without an intermediate uncomposed echo`() {
        val field = EchoField(supportsExtractedText = false)
        val service = keyboardOn(field)

        for (ch in "minimu") {
            service.onKey(Key(label = ch.toString()))
            deliverAll(service, field)
        }
        service.onSuggestionTapped("minimum")
        deliverAll(service, field)
        assertEquals("minimum", field.text)

        // Typing 'c' flushes the deferred space and starts composing "c" in a single batch.
        service.onKey(Key(label = "c"))
        assertEquals("minimum c", field.text)
        assertFalse(
            "expected no uncomposed space-only echo between deferred space and 'c': ${field.queuedEchoes}",
            field.queuedEchoes.any { it.candidatesStart < 0 && it.newSel == 8 },
        )
        deliverAll(service, field)

        for (ch in "ost") {
            service.onKey(Key(label = ch.toString()))
            deliverAll(service, field)
        }
        assertEquals("minimum cost", field.text)
        assertEquals(8 to 12, field.regionStart to field.regionEnd)
    }

    @Test
    fun `stale uncomposed echo does not shift composing region onto the preceding space when extracted text is null`() {
        val field = EchoField(supportsExtractedText = false)
        val service = keyboardOn(field)

        for (ch in "minimu") {
            service.onKey(Key(label = ch.toString()))
            deliverAll(service, field)
        }
        service.onSuggestionTapped("minimum")
        deliverAll(service, field)

        service.onKey(Key(label = "c"))
        assertEquals("minimum c", field.text)
        assertEquals(8 to 9, field.regionStart to field.regionEnd)

        // Simulate a stale echo from the space commit (caret at 8, no candidates)
        // arriving after "c" is already in the field at 8..9.
        service.onUpdateSelection(7, 7, 8, 8, -1, -1)
        assertEquals("composing region must stay on 'c' (8..9), not move onto the space (7..8)", 8 to 9, field.regionStart to field.regionEnd)

        for (ch in "ost") {
            service.onKey(Key(label = ch.toString()))
            deliverAll(service, field)
        }
        assertEquals("minimum cost", field.text)
    }

    @Test
    fun `legitimate dropped composing span is still re-armed when extracted text proves the live caret`() {
        val field = EchoField(supportsExtractedText = true)
        val service = keyboardOn(field)

        service.onKey(Key(label = "c"))
        deliverAll(service, field)
        assertEquals(0 to 1, field.regionStart to field.regionEnd)

        // Editor drops the composing span (e.g. TextWatcher restyle) at the live caret 1.
        BaseInputConnection.removeComposingSpans(field.editable)
        assertEquals(-1, field.regionStart)
        service.onUpdateSelection(1, 1, 1, 1, -1, -1)

        assertEquals("live caret proven by getExtractedText should re-arm the region", 0 to 1, field.regionStart to field.regionEnd)
    }
}
