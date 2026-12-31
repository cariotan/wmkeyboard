package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.notes.Note
import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
import com.wasimaster.wmkeyboard.core.settings.AutoTextSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.settings.SuggestionStripSettings
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.drain
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.keyboard
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.plantEngine
import com.wasimaster.wmkeyboard.ime.TwoThumbKit.settings
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Verifies that personal typing settings (wait-for-next-key space deferral +
 * spacebar outline, sentence auto-cap + extra sentence marks, auto-add unknown
 * picked words, and Strict Mode) apply inside the Notes tool's capture fields.
 */
@RunWith(RobolectricTestRunner::class)
class NotesCaptureSettingsTest {

    @After
    fun tearDown() {
        DeferredSpaceIndicator.active.value = false
        StrictModeFeedback.clear()
        StrictModeSpaceIndicator.clear()
    }

    private fun setupNotes(
        kbSettings: KeyboardSettings = settings(twoThumb = false),
        field: NoteEditField = NoteEditField.BODY,
        body: String = "",
        title: String = "",
    ): Pair<WMKeyboardService, UserLexicon> {
        val (service, _) = keyboard(kbSettings)
        val lexicon = service.userLexiconForTest()
        val engine = SuggestionEngine(
            Trie().apply { insert("hello", 500); insert("world", 500) },
            BengaliPhoneticIndex(emptyList()),
            lexicon,
        ).apply { primaryLanguageId = "en" }
        plantEngine(service, engine)

        val note = Note(id = 1L, title = title, body = body, createdAt = 1L, updatedAt = 1L)
        val target = when (field) {
            NoteEditField.TITLE -> CaptureTarget.NOTE_TITLE
            NoteEditField.BODY -> CaptureTarget.NOTE_BODY
            NoteEditField.TAG -> CaptureTarget.NOTE_TAG
        }
        val text = when (field) {
            NoteEditField.TITLE -> title
            NoteEditField.BODY -> body
            NoteEditField.TAG -> ""
        }
        service.uiStateFlowForTest().value = service.uiState.value.copy(
            panel = PanelMode.NOTES,
            notes = NotesPanelUi(
                open = note.id,
                editing = NoteEdit(
                    id = note.id,
                    isNew = true,
                    original = note,
                    titleDraft = title,
                    bodyDraft = body,
                    focused = field,
                ),
            ),
            captureCaret = CaptureCaret(target.name, text.length, text),
            shiftState = ShiftState.OFF,
        )
        return service to lexicon
    }

    @Suppress("UNCHECKED_CAST")
    private fun WMKeyboardService.uiStateFlowForTest(): MutableStateFlow<KeyboardUiState> {
        val field = WMKeyboardService::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        return field.get(this) as MutableStateFlow<KeyboardUiState>
    }

    private fun WMKeyboardService.userLexiconForTest(): UserLexicon {
        val field = WMKeyboardService::class.java.getDeclaredField("userLexicon")
        field.isAccessible = true
        return field.get(this) as UserLexicon
    }

    private fun WMKeyboardService.typeChars(chars: String) {
        for (c in chars) {
            onKey(Key(c.toString()))
        }
        drain(this)
    }

    private fun WMKeyboardService.pressSpace() {
        onKey(Key(label = " ", action = KeyAction.Space))
        drain(this)
    }

    private fun WMKeyboardService.pressBackspace() {
        onKey(Key(label = "", action = KeyAction.Delete))
        drain(this)
    }

    @Test
    fun `wait for next key defers manual space and shows spacebar outline in notes`() {
        val (service, _) = setupNotes(
            kbSettings = settings(twoThumb = false).copy(
                suggestionStrip = SuggestionStripSettings(spaceWaitsForNextKey = true),
                autoText = AutoTextSettings(capitalize = false),
            ),
        )

        service.typeChars("hello")
        service.pressSpace()

        assertEquals("hello", service.uiState.value.notes.editing?.bodyDraft)
        assertTrue(DeferredSpaceIndicator.active.value)

        // Next letter spends the deferred space.
        service.typeChars("w")
        assertEquals("hello w", service.uiState.value.notes.editing?.bodyDraft)
        assertFalse(DeferredSpaceIndicator.active.value)

        // Backspace cancels a deferred manual space without deleting the letter behind it.
        service.pressSpace()
        assertTrue(DeferredSpaceIndicator.active.value)
        service.pressBackspace()
        assertEquals("hello w", service.uiState.value.notes.editing?.bodyDraft)
        assertFalse(DeferredSpaceIndicator.active.value)

        // Pressing space twice inserts a real space on the second press.
        service.pressSpace()
        service.pressSpace()
        assertEquals("hello w ", service.uiState.value.notes.editing?.bodyDraft)
        assertFalse(DeferredSpaceIndicator.active.value)
    }

    @Test
    fun `wait for next key defers pick space at end but inserts immediately before text`() {
        val (service, _) = setupNotes(
            kbSettings = settings(twoThumb = false).copy(
                suggestionStrip = SuggestionStripSettings(spaceWaitsForNextKey = true),
                autoText = AutoTextSettings(capitalize = false),
            ),
        )

        service.typeChars("hel")
        service.onCaptureSuggestion("hello")
        drain(service)

        assertEquals("hello", service.uiState.value.notes.editing?.bodyDraft)
        assertTrue(DeferredSpaceIndicator.active.value)

        // Next suggestion pick spends the owed space in front of itself.
        service.onCaptureSuggestion("world")
        drain(service)
        assertEquals("hello world", service.uiState.value.notes.editing?.bodyDraft)
        assertTrue(DeferredSpaceIndicator.active.value)

        // Picking with text right after the caret inserts the space immediately.
        val (midService, _) = setupNotes(
            kbSettings = settings(twoThumb = false).copy(
                suggestionStrip = SuggestionStripSettings(spaceWaitsForNextKey = true),
                autoText = AutoTextSettings(capitalize = false),
            ),
            body = "helworld",
        )
        midService.onCaptureCaretTap(3)
        midService.onCaptureSuggestion("hello")
        drain(midService)

        assertEquals("hello world", midService.uiState.value.notes.editing?.bodyDraft)
        assertFalse(DeferredSpaceIndicator.active.value)
    }

    @Test
    fun `deferred punctuation space and extra sentence marks trigger auto capitalization in notes`() {
        val (service, _) = setupNotes(
            kbSettings = settings(twoThumb = false).copy(
                suggestionStrip = SuggestionStripSettings(spaceWaitsForNextKey = true),
                autoText = AutoTextSettings(
                    capitalize = true,
                    spaceAfterPunctuation = true,
                    capitalizeSentenceMarks = ":",
                ),
            ),
        )

        service.typeChars("hi.")
        assertEquals("hi.", service.uiState.value.notes.editing?.bodyDraft)
        assertTrue(DeferredSpaceIndicator.active.value)
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)

        // Extra sentence cap mark ':' also triggers shift in Notes.
        service.typeChars("note:")
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)
    }

    @Test
    fun `punctuation before existing text inserts space immediately under wait for next key`() {
        val (service, _) = setupNotes(
            kbSettings = settings(twoThumb = false).copy(
                suggestionStrip = SuggestionStripSettings(spaceWaitsForNextKey = true),
                autoText = AutoTextSettings(spaceAfterPunctuation = true),
            ),
            body = "helloworld",
        )

        service.onCaptureCaretTap(5)
        service.typeChars(",")

        assertEquals("hello, world", service.uiState.value.notes.editing?.bodyDraft)
        assertFalse(DeferredSpaceIndicator.active.value)
    }

    @Test
    fun `picking an unknown word in notes auto adds it and offers undo chip`() {
        val (service, lexicon) = setupNotes()

        service.onCaptureSuggestion("Florbix")
        drain(service)

        assertTrue(lexicon.contains("florbix"))
        assertTrue(lexicon.isAddedByHand("florbix"))
        assertEquals("Florbix", service.uiState.value.wordAddUndo)
    }

    @Test
    fun `strict mode blocks space on manually typed word in notes body`() {
        val (service, _) = setupNotes(
            kbSettings = settings(twoThumb = false).copy(strictMode = true),
        )

        // Before typing, Space can be pressed: no red outline.
        assertFalse(
            strictModeSpaceOutlineActive(
                service.uiState.value,
                StrictModeSpaceIndicator.appTypedWord.value,
                StrictModeSpaceIndicator.captureTypedWord.value,
            ),
        )

        service.typeChars("hello")
        // Manually typed word active: Space can't be pressed -> red outline shown.
        assertTrue(
            strictModeSpaceOutlineActive(
                service.uiState.value,
                StrictModeSpaceIndicator.appTypedWord.value,
                StrictModeSpaceIndicator.captureTypedWord.value,
            ),
        )

        service.pressSpace()

        assertEquals("hello", service.uiState.value.notes.editing?.bodyDraft)
        assertNotNull(StrictModeFeedback.pulse.value)

        // Picking from the suggestion strip clears Strict Mode feedback and removes the red outline.
        service.onCaptureSuggestion("hello")
        drain(service)
        assertNull(StrictModeFeedback.pulse.value)
        assertEquals("hello ", service.uiState.value.notes.editing?.bodyDraft)
        assertFalse(
            strictModeSpaceOutlineActive(
                service.uiState.value,
                StrictModeSpaceIndicator.appTypedWord.value,
                StrictModeSpaceIndicator.captureTypedWord.value,
            ),
        )
    }
}
