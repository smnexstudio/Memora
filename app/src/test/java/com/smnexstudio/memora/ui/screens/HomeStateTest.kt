package com.smnexstudio.memora.ui.screens

import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.logic.Festival
import com.smnexstudio.memora.ui.KabuPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomeStateTest {
    private val today = LocalDate.of(2026, 10, 28)

    private fun event(
        id: Long,
        name: String,
        month: Int = 10,
        day: Int = 28,
        type: EventType = EventType.BIRTHDAY,
        year: Int? = 1999,
        lastSentYear: Int? = null,
        title: String? = null,
    ) = MemoraEvent(
        id = id, type = type, name = name, title = title, month = month, day = day, year = year,
        phone = null, email = null, message = "", offsets = listOf(1), notes = null, contactId = null,
        lastSentYear = lastSentYear,
    )

    @Test fun welcomeWhenThereAreNoEvents() {
        val state = homeState(emptyList(), today)
        assertTrue(state is HomeState.Welcome)
        assertEquals("Hi, I’m Kabu", state.title)
        assertEquals(KabuPose.HELLO, state.pose)
    }

    @Test fun toSendSingular() {
        val e = event(1, "Raghav")
        val state = homeState(listOf(e), today)
        assertEquals(HomeState.ToSend(e, 1), state)
        assertEquals("One wish to send", state.title)
        assertEquals(KabuPose.READY, state.pose)
    }

    @Test fun toSendPluralAndFirstUnsent() {
        val zara = event(1, "Zara")
        val bala = event(2, "Bala")
        val ananya = event(3, "Ananya")
        val state = homeState(listOf(zara, bala, ananya), today)
        assertEquals(HomeState.ToSend(ananya, 3), state)
        assertEquals("3 wishes to send", state.title)
        assertEquals(KabuPose.READY, state.pose)
    }

    @Test fun sentEventIsSkippedWhenAnotherTodayIsUnsent() {
        val sent = event(1, "Ananya", lastSentYear = today.year)
        val unsent = event(2, "Bala")
        val state = homeState(listOf(sent, unsent), today)
        assertEquals(HomeState.ToSend(unsent, 1), state)
        assertEquals("One wish to send", state.title)
    }

    @Test fun sentInAnotherYearStillCountsAsUnsent() {
        val e = event(1, "Ananya", lastSentYear = today.year - 1)
        val state = homeState(listOf(e), today)
        assertEquals(HomeState.ToSend(e, 1), state)
    }

    @Test fun allSent() {
        val a = event(1, "Ananya", lastSentYear = today.year)
        val b = event(2, "Bala", lastSentYear = today.year)
        val state = homeState(listOf(a, b), today)
        assertEquals(HomeState.AllSent(2, setOf(EventType.BIRTHDAY)), state)
        assertEquals("All wishes sent", state.title)
        assertEquals(KabuPose.PARTY, state.pose)
    }

    @Test fun anOtherEventKeepsItNeutral() {
        // It may be a funeral: no wishes, no party hat, even when a birthday falls on the same day.
        val other = event(1, "Rohan", type = EventType.OTHER, title = "Remembrance")
        val birthday = event(2, "Ananya")
        assertEquals("One message to send", homeState(listOf(other), today).title)
        val both = homeState(listOf(other, birthday), today)
        assertEquals("2 messages to send", both.title)
        assertEquals(KabuPose.PERCH, both.pose)
        val sent = homeState(listOf(other, birthday).map { it.copy(lastSentYear = today.year) }, today)
        assertEquals("All messages sent", sent.title)
        assertEquals(KabuPose.PERCH, sent.pose)
    }

    @Test fun eventsTodayBeatAFestivalToday() {
        val e = event(1, "Ananya")
        val state = homeState(listOf(e), today, listOf(Festival("diwali", "Diwali")))
        assertEquals(HomeState.ToSend(e, 1), state)
    }

    @Test fun festivalTodayUsesFestivalPose() {
        val e = event(1, "Ananya", month = 11, day = 6)
        val f = Festival("onam", "Onam")
        val state = homeState(listOf(e), today, listOf(f))
        assertEquals(HomeState.FestivalToday(f), state)
        assertEquals("Onam today", state.title)
        assertEquals(KabuPose.FESTIVAL, state.pose)
    }

    @Test fun diwaliAndDeepavaliUseDiwaliPose() {
        val e = event(1, "Ananya", month = 11, day = 6)
        for (name in listOf("Diwali", "diwali", "Deepavali", "DEEPAVALI")) {
            val state = homeState(listOf(e), today, listOf(Festival("diwali", name)))
            assertEquals(HomeState.FestivalToday(Festival("diwali", name)), state)
            assertEquals("$name today", state.title)
            assertEquals(KabuPose.DIWALI, state.pose)
        }
    }

    @Test fun quietShowsNextEventWithDate() {
        val later = event(1, "Zara", month = 12, day = 1)
        val sooner = event(2, "Raghav & Meera", month = 11, day = 6)
        val state = homeState(listOf(later, sooner), today)
        assertEquals(HomeState.Quiet(sooner to LocalDate.of(2026, 11, 6)), state)
        assertEquals("All quiet today", state.title)
        assertEquals(KabuPose.QUIET, state.pose)
    }

    @Test fun quietWithNoNextStillHasTitleAndPose() {
        val state = HomeState.Quiet(null)
        assertEquals("All quiet today", state.title)
        assertEquals(KabuPose.QUIET, state.pose)
    }
}
