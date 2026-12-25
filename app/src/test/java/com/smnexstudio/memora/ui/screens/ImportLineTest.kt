package com.smnexstudio.memora.ui.screens

import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.platform.ContactDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportLineTest {
    @Test fun noneFound() {
        assertEquals(
            "No birthdays or anniversaries are saved in your contacts.",
            importLine(0, 0),
        )
    }

    @Test fun allNewSingularAndPlural() {
        assertEquals("I found one date on your phone.", importLine(1, 0))
        assertEquals("I found two dates on your phone.", importLine(2, 0))
        assertEquals("I found ten dates on your phone.", importLine(10, 0))
        assertEquals("I found 11 dates on your phone.", importLine(11, 0))
    }

    @Test fun someAlreadyHere() {
        assertEquals("I found five dates on your phone. One is already here.", importLine(5, 1))
        assertEquals("I found five dates on your phone. Two are already here.", importLine(5, 2))
        assertEquals("I found 12 dates on your phone. 11 are already here.", importLine(12, 11))
    }

    @Test fun allAlreadyHere() {
        assertEquals("The one date on your phone is already here.", importLine(1, 1))
        assertEquals("All five dates on your phone are already here.", importLine(5, 5))
        assertEquals("All 11 dates on your phone are already here.", importLine(11, 11))
    }

    @Test fun listOverloadCountsFiledKeys() {
        val items = listOf(
            ContactDate("1:birthday", "Asha", EventType.BIRTHDAY, 10, 8, 1994, null, null),
            ContactDate("2:anniversary", "Bala", EventType.ANNIVERSARY, 5, 2, 2018, null, null),
        )
        assertEquals(
            "I found two dates on your phone. One is already here.",
            importLine(items, setOf("1:birthday")),
        )
    }
}
