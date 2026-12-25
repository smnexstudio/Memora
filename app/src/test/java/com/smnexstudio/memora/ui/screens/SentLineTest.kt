package com.smnexstudio.memora.ui.screens

import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import org.junit.Assert.assertEquals
import org.junit.Test

/** What "Off it goes" says about the wish. */
class SentLineTest {
    private fun line(type: EventType, name: String, title: String? = null) = sentLine(
        MemoraEvent(
            id = 1, type = type, name = name, title = title, month = 10, day = 9, year = null, phone = null, email = null,
            message = "", offsets = emptyList(), notes = null, contactId = null, lastSentYear = null,
        ),
        2026,
    )

    @Test fun namesThePersonAndTheOccasion() {
        assertEquals("Ananya’s birthday is marked as sent for 2026. The wish is kept in Ananya’s history.", line(EventType.BIRTHDAY, "Ananya Rao"))
        assertEquals("Raghav & Meera’s anniversary is marked as sent for 2026. The wish is kept in Raghav & Meera’s history.", line(EventType.ANNIVERSARY, "Raghav & Meera"))
        assertEquals("Rohan’s Farewell is marked as sent for 2026. The message is kept in Rohan’s history.", line(EventType.OTHER, "Rohan Kulkarni", "Farewell"))
        assertEquals("Rohan’s event is marked as sent for 2026. The message is kept in Rohan’s history.", line(EventType.OTHER, "Rohan Kulkarni", " "))
    }
}
