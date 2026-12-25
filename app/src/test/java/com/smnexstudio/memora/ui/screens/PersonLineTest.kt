package com.smnexstudio.memora.ui.screens

import androidx.compose.ui.text.font.FontWeight
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.HistoryEntry
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.ui.KabuPose
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Kabu's one line on the person screen: what the day is, and what already went out. */
class PersonLineTest {
    private fun event(type: EventType, year: Int? = null, title: String? = null) = MemoraEvent(
        id = 1, type = type, name = "Ravi", title = title, month = 10, day = 9, year = year,
        phone = null, email = null, message = "", offsets = emptyList(), notes = null, contactId = null, lastSentYear = null,
    )

    private fun sent(year: Int, channel: String) = HistoryEntry(1, 1, year, channel, null, 0L)

    private fun check(
        e: MemoraEvent,
        date: LocalDate = LocalDate.of(2027, 10, 9),
        days: Int = 0,
        lastSent: HistoryEntry? = null,
        expected: String,
        pose: KabuPose,
    ) {
        val (text, actualPose) = kabuLine(e, date, days, lastSent)
        assertEquals(expected, text.text)
        assertEquals(pose, actualPose)
    }

    @Test fun todaySaysAgeYearsOrEventName() {
        val date = LocalDate.of(2027, 10, 9)
        check(event(EventType.BIRTHDAY, 2000), date, expected = "27 today.", pose = KabuPose.PARTY)
        check(event(EventType.ANNIVERSARY, 2017), date, expected = "10 years today.", pose = KabuPose.PARTY)
        check(event(EventType.BIRTHDAY), date, expected = "Birthday today.", pose = KabuPose.PARTY)
        check(event(EventType.ANNIVERSARY), date, expected = "Anniversary today.", pose = KabuPose.PARTY)
        check(event(EventType.OTHER, title = "Farewell"), date, expected = "Farewell today.", pose = KabuPose.PERCH)
    }

    @Test fun laterSaysInDaysAndTomorrow() {
        val date = LocalDate.of(2027, 10, 12)
        check(event(EventType.BIRTHDAY, 2000), date, days = 3, expected = "Turns 27 in 3 days.", pose = KabuPose.SOON)
        check(event(EventType.ANNIVERSARY, 2017), date, days = 3, expected = "10 years in 3 days.", pose = KabuPose.SOON)
        check(event(EventType.BIRTHDAY), date, days = 3, expected = "Birthday in 3 days.", pose = KabuPose.SOON)
        check(event(EventType.ANNIVERSARY), date, days = 3, expected = "Anniversary in 3 days.", pose = KabuPose.SOON)
        check(event(EventType.OTHER, title = "Farewell"), date, days = 3, expected = "Farewell in 3 days.", pose = KabuPose.PERCH)
        check(
            event(EventType.BIRTHDAY, 2000), LocalDate.of(2027, 10, 10), days = 1,
            expected = "Turns 27 tomorrow.", pose = KabuPose.SOON,
        )
    }

    @Test fun oneYearAndATitleWithFullStops() {
        check(event(EventType.ANNIVERSARY, 2026), expected = "1 year today.", pose = KabuPose.PARTY)
        val (text, _) = kabuLine(event(EventType.OTHER, title = "B.Sc. party"), LocalDate.of(2027, 10, 9), 0, null)
        assertEquals("B.Sc. party today".length, text.spanStyles.single().end)
    }

    @Test fun soonUpToSevenDaysThenHello() {
        val e = event(EventType.BIRTHDAY, 2000)
        check(e, LocalDate.of(2027, 10, 16), days = 7, expected = "Turns 27 in 7 days.", pose = KabuPose.SOON)
        check(e, LocalDate.of(2027, 10, 17), days = 8, expected = "Turns 27 in 8 days.", pose = KabuPose.HELLO)
    }

    @Test fun pastWishAddsYearAndChannel() {
        val e = event(EventType.BIRTHDAY, 2000)
        val date = LocalDate.of(2027, 10, 12)
        check(
            e, date, days = 3, lastSent = sent(2025, "whatsapp"),
            expected = "Turns 27 in 3 days. In 2025 you sent a wish on WhatsApp.", pose = KabuPose.SOON,
        )
        check(
            e, date, days = 3, lastSent = sent(2025, "sms"),
            expected = "Turns 27 in 3 days. In 2025 you sent a wish by SMS.", pose = KabuPose.SOON,
        )
        check(
            e, date, days = 3, lastSent = sent(2025, "email"),
            expected = "Turns 27 in 3 days. In 2025 you sent a wish by email.", pose = KabuPose.SOON,
        )
        check(
            e, date, days = 3, lastSent = sent(2027, "whatsapp"),
            expected = "Turns 27 in 3 days. In 2027 you sent a wish on WhatsApp.", pose = KabuPose.SOON,
        )
    }

    @Test fun todayAddsThisYearsWishOrLastYearsChannel() {
        val e = event(EventType.BIRTHDAY, 2000)
        val date = LocalDate.of(2027, 10, 9)
        check(
            e, date, lastSent = sent(2027, "whatsapp"),
            expected = "27 today. You’ve sent this year’s wish.", pose = KabuPose.PARTY,
        )
        check(
            e, date, lastSent = sent(2025, "whatsapp"),
            expected = "27 today. In 2025 you sent a wish on WhatsApp.", pose = KabuPose.PARTY,
        )
    }

    @Test fun skippedHistoryIsIgnored() {
        val e = event(EventType.BIRTHDAY, 2000)
        check(
            e, LocalDate.of(2027, 10, 12), days = 3, lastSent = sent(2025, "skipped"),
            expected = "Turns 27 in 3 days.", pose = KabuPose.SOON,
        )
    }

    @Test fun onlyThePartBeforeTheFirstFullStopIsBold() {
        val e = event(EventType.BIRTHDAY, 2000)
        val (text, _) = kabuLine(e, LocalDate.of(2027, 10, 12), 3, sent(2025, "whatsapp"))
        val span = text.spanStyles.single()
        assertEquals(0, span.start)
        assertEquals("Turns 27 in 3 days", text.text.substring(span.start, span.end))
        assertEquals(FontWeight.Bold, span.item.fontWeight)

        val (today, _) = kabuLine(e, LocalDate.of(2027, 10, 9), 0, sent(2027, "whatsapp"))
        val todaySpan = today.spanStyles.single()
        assertEquals("27 today", today.text.substring(todaySpan.start, todaySpan.end))
        assertEquals(FontWeight.Bold, todaySpan.item.fontWeight)
    }
}
