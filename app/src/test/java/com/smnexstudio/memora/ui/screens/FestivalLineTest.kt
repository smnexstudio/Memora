package com.smnexstudio.memora.ui.screens

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** The line under a festival's name on the Festivals screen. */
class FestivalLineTest {
    private val today = LocalDate.of(2026, 10, 1)

    @Test fun today() {
        assertEquals("Today", festivalLine(today, today, approximate = false))
    }

    @Test fun tomorrow() {
        assertEquals("Tomorrow", festivalLine(today.plusDays(1), today, approximate = false))
    }

    @Test fun inElevenDays() {
        assertEquals("In 11 days", festivalLine(today.plusDays(11), today, approximate = false))
    }

    @Test fun inSixtyDays() {
        assertEquals("In 60 days", festivalLine(today.plusDays(60), today, approximate = false))
    }

    @Test fun afterSixtyDaysShowsWeekdayAndDate() {
        assertEquals("Tue, 1 Dec", festivalLine(today.plusDays(61), today, approximate = false))
    }

    @Test fun nextYearIncludesTheYear() {
        val date = LocalDate.of(2027, 1, 15)
        assertEquals("Fri, 15 Jan 2027", festivalLine(date, today, approximate = false))
    }

    @Test fun noDate() {
        assertEquals("Date not available yet", festivalLine(null, today, approximate = false))
    }

    @Test fun approximate() {
        assertEquals("In 11 days, may shift by a day", festivalLine(today.plusDays(11), today, approximate = true))
    }
}
