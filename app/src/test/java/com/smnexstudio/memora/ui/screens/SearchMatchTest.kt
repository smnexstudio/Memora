package com.smnexstudio.memora.ui.screens

import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.NoteKind
import com.smnexstudio.memora.data.PersonNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchMatchTest {
    private fun event(
        name: String = "Raghav",
        type: EventType = EventType.BIRTHDAY,
        title: String? = null,
        notes: String? = null,
        phone: String? = null,
        email: String? = null,
    ) = MemoraEvent(
        id = 1, type = type, name = name, title = title, month = 10, day = 28, year = 1999,
        phone = phone, email = email, message = "", offsets = emptyList(), notes = notes, contactId = null, lastSentYear = null,
    )

    private fun note(kind: NoteKind, text: String, id: Long = 1) =
        PersonNote(id = id, eventId = 1, kind = kind, text = text, year = null, createdAt = 0L)

    @Test fun matchesName() {
        assertEquals("Matched name", whyMatch(event(name = "Raghav"), emptyList(), "raghav"))
    }

    @Test fun matchesEventTitle() {
        assertEquals("Matched event name", whyMatch(event(type = EventType.OTHER, title = "Housewarming"), emptyList(), "house"))
    }

    @Test fun matchesOwnNotes() {
        assertEquals("In notes: “Loves filter coffee”", whyMatch(event(notes = "Loves filter coffee"), emptyList(), "filter"))
    }

    @Test fun matchesGiftIdeaNote() {
        assertEquals("In gift ideas: “Blue kettle”", whyMatch(event(), listOf(note(NoteKind.IDEA, "Blue kettle")), "kettle"))
    }

    @Test fun matchesGiftGivenNote() {
        assertEquals("In gifts given: “Silk scarf”", whyMatch(event(), listOf(note(NoteKind.GIFT, "Silk scarf")), "scarf"))
    }

    @Test fun matchesOtherNote() {
        assertEquals("In notes: “Allergic to nuts”", whyMatch(event(), listOf(note(NoteKind.NOTE, "Allergic to nuts")), "nuts"))
    }

    @Test fun matchesPhoneTypedWithSpaces() {
        val e = event(phone = "+91 98765 43210")
        assertEquals("Phone: +91 98765 43210", whyMatch(e, emptyList(), "987 65"))
    }

    @Test fun matchesEmail() {
        val e = event(email = "ravi@example.com")
        assertEquals("Email: ravi@example.com", whyMatch(e, emptyList(), "example"))
    }

    @Test fun matchesType() {
        assertEquals("Matched birthday", whyMatch(event(type = EventType.BIRTHDAY), emptyList(), "birth"))
    }

    @Test fun noMatchIsNull() {
        assertNull(whyMatch(event(notes = "Loves filter coffee"), listOf(note(NoteKind.IDEA, "Blue kettle")), "zzz"))
    }

    @Test fun snippetAddsDotsWhenClipped() {
        val long = "a".repeat(30) + " needle " + "b".repeat(30)
        val reason = whyMatch(event(notes = long), emptyList(), "needle")
        assertTrue(reason!!.startsWith("In notes: “…"))
        assertTrue(reason.endsWith("…”"))
        assertTrue("needle" in reason)
    }

    @Test fun boldRangesMarkWhatWasFoundButNotTheLabel() {
        val text = "In notes: “Notes on Coffee, coffee”"
        assertEquals(listOf("Coffee", "coffee"), boldRanges(text, "coffee").map { text.substring(it) })
        assertEquals(listOf("Notes"), boldRanges(text, "notes").map { text.substring(it) })
        assertEquals(emptyList<IntRange>(), boldRanges("Matched name", "na"))
        assertEquals(emptyList<IntRange>(), boldRanges(text, "zzz"))
        assertEquals(emptyList<IntRange>(), boldRanges(text, ""))
    }
}
