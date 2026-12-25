package com.smnexstudio.memora.ui.screens

import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** How the People list is sorted and grouped. */
class PeopleGroupsTest {
    private fun person(id: Long, name: String, month: Int, day: Int, type: EventType = EventType.BIRTHDAY) =
        MemoraEvent(
            id = id, type = type, name = name, title = null, month = month, day = day, year = null,
            phone = null, email = null, message = "", offsets = emptyList(), notes = null, contactId = null, lastSentYear = null,
        )

    @Test fun monthGroupsAcrossYearEnd() {
        val today = LocalDate.of(2026, 12, 24)
        val rows = listOf(
            person(1, "Aarav", 1, 7) to LocalDate.of(2027, 1, 7),
            person(2, "Bina", 2, 2) to LocalDate.of(2027, 2, 2),
            person(3, "Chitra", 12, 27) to LocalDate.of(2026, 12, 27),
        )
        val groups = peopleGroups(rows, soonest = true, today = today)
        assertEquals(listOf("This month", "Next month", "Later"), groups.map { it.first })
        assertEquals(listOf(3L), groups[0].second.map { it.first.id })
        assertEquals(listOf(1L), groups[1].second.map { it.first.id })
        assertEquals(listOf(2L), groups[2].second.map { it.first.id })
    }

    @Test fun emptyGroupsAreLeftOut() {
        val today = LocalDate.of(2026, 12, 24)
        val rows = listOf(
            person(1, "Chitra", 12, 27) to LocalDate.of(2026, 12, 27),
            person(2, "Bina", 2, 2) to LocalDate.of(2027, 2, 2),
        )
        val groups = peopleGroups(rows, soonest = true, today = today)
        assertEquals(listOf("This month", "Later"), groups.map { it.first })
    }

    @Test fun lettersIgnoreCaseAndHashComesLast() {
        val today = LocalDate.of(2026, 12, 24)
        val rows = listOf(
            person(1, "zara", 1, 7) to LocalDate.of(2027, 1, 7),
            person(2, "123 Club", 1, 8) to LocalDate.of(2027, 1, 8),
            person(3, "Adam", 1, 9) to LocalDate.of(2027, 1, 9),
            person(4, "Zoe", 1, 10) to LocalDate.of(2027, 1, 10),
            person(5, "& Company", 1, 11) to LocalDate.of(2027, 1, 11),
            person(6, "bob", 1, 12) to LocalDate.of(2027, 1, 12),
        )
        val groups = peopleGroups(rows, soonest = false, today = today)
        assertEquals(listOf("A", "B", "Z", "#"), groups.map { it.first })
        assertEquals(listOf("zara", "Zoe"), groups.first { it.first == "Z" }.second.map { it.first.name })
        assertEquals(listOf("& Company", "123 Club"), groups.last().second.map { it.first.name })
    }
}
