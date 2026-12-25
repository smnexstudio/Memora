package com.smnexstudio.memora.widget

import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.ui.KabuPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

class WidgetWordsTest {
    private val today = LocalDate.of(2026, 10, 12)

    private fun event(
        id: Long,
        name: String,
        type: EventType = EventType.BIRTHDAY,
        lastSent: Int? = null,
        title: String? = null,
    ) = MemoraEvent(
        id = id, type = type, name = name, title = title, month = 10, day = 12, year = 1990,
        phone = null, email = null, message = "", offsets = listOf(1), notes = null, contactId = null,
        lastSentYear = lastSent,
    )

    @Test fun headerWords() {
        assertEquals("Nothing today", largeHeaderWords(0))
        assertEquals("1 today", largeHeaderWords(1))
        assertEquals("2 today", largeHeaderWords(2))
    }

    @Test fun lockedTitles() {
        assertEquals("Nothing today", lockedTitleWords(0))
        assertEquals("1 event today", lockedTitleWords(1))
        assertEquals("2 events today", lockedTitleWords(2))
    }

    @Test fun actionButtonWords() {
        assertEquals("Wish", rowActionWord(EventType.BIRTHDAY))
        assertEquals("Wish", rowActionWord(EventType.ANNIVERSARY))
        assertEquals("Write", rowActionWord(EventType.OTHER))
    }

    @Test fun nextEventWords() {
        assertEquals("Next is Monday, 12 October", lockedNextWords(today))
        assertEquals("Nothing coming up", lockedNextWords(null))
    }

    @Test fun hiddenSmallWords() {
        val events = smallHiddenWords(LockedWidget.COUNT, 2, null)
        assertEquals("today", events.title)
        assertEquals("Tap to unlock", events.sub)

        val none = smallHiddenWords(LockedWidget.COUNT, 0, today)
        assertEquals("Nothing today", none.title)
        assertEquals("Next Mon, 12 Oct", none.sub)

        val noneNoNext = smallHiddenWords(LockedWidget.COUNT, 0, null)
        assertEquals("Nothing today", noneNoNext.title)
        assertEquals("Nothing coming up", noneNoNext.sub)

        val nothingMode = smallHiddenWords(LockedWidget.NOTHING, 2, today)
        assertEquals("Memora", nothingMode.title)
        assertEquals("Locked", nothingMode.sub)
    }

    @Test fun emptyWords() {
        assertEquals(WidgetWords("No one yet", "Tap to add someone"), smallEmptyWords())
        assertEquals(WidgetWords("Who shall I remember?", "Tap to add someone"), largeEmptyWords())
    }

    @Test fun smallSubtitleWordsStayTheSame() {
        assertEquals("Today", smallSubtitleWords(true, 1, 0))
        assertEquals("Today, +2 more", smallSubtitleWords(true, 3, 0))
        assertEquals("Tomorrow", smallSubtitleWords(false, 0, 1))
        assertEquals("In 5 days", smallSubtitleWords(false, 0, 5))
    }

    @Test fun rowHeightGrowsWithLargeText() {
        assertEquals(54f, rowHeightDp(1f), 0.001f)
        assertEquals(54f, rowHeightDp(1.15f), 0.001f)
        assertEquals(76f, rowHeightDp(2f), 0.001f)
    }

    @Test fun largeHeaderPoses() {
        assertEquals(KabuPose.QUIET, largeHeaderPose(emptyList(), 0, today))
        assertEquals(KabuPose.READY, largeHeaderPose(listOf(event(1, "Ananya")), 1, today))
        assertEquals(KabuPose.PERCH, largeHeaderPose(listOf(event(1, "Ananya", lastSent = today.year)), 1, today))
        assertEquals(KabuPose.PERCH, largeHeaderPose(emptyList(), 1, today))
        assertEquals(KabuPose.PERCH, largeHeaderPose(listOf(event(1, "Ananya", EventType.OTHER)), 1, today))
    }

    @Test fun lockedPoses() {
        assertEquals(KabuPose.PERCH, lockedPose(LockedWidget.COUNT, 2))
        assertEquals(KabuPose.QUIET, lockedPose(LockedWidget.COUNT, 0))
        assertEquals(KabuPose.QUIET, lockedPose(LockedWidget.NOTHING, 2))
    }

    @Test fun smallPoses() {
        val unsent = listOf(event(1, "Ananya"))
        val sent = listOf(event(1, "Ananya", lastSent = today.year))
        val other = listOf(event(1, "Ananya", EventType.OTHER))
        assertEquals(KabuPose.READY, smallPose(false, LockedWidget.FULL, false, true, false, unsent, today))
        assertEquals(KabuPose.PERCH, smallPose(false, LockedWidget.FULL, false, true, false, sent, today))
        assertEquals(KabuPose.PERCH, smallPose(false, LockedWidget.FULL, false, true, false, emptyList(), today))
        assertEquals(KabuPose.SOON, smallPose(false, LockedWidget.FULL, false, false, false, emptyList(), today))
        assertEquals(KabuPose.PERCH, smallPose(false, LockedWidget.FULL, false, false, true, emptyList(), today))
        assertEquals(KabuPose.HELLO, smallPose(false, LockedWidget.FULL, true, false, false, emptyList(), today))
        assertEquals(KabuPose.PERCH, smallPose(true, LockedWidget.COUNT, false, true, true, other, today))
        assertEquals(KabuPose.QUIET, smallPose(true, LockedWidget.COUNT, false, false, false, emptyList(), today))
        assertEquals(KabuPose.QUIET, smallPose(true, LockedWidget.NOTHING, false, true, true, other, today))
    }

    @Test fun otherNeverGivesKabuReady() {
        val other = event(1, "Ananya", EventType.OTHER)
        val birthday = event(2, "Bala")
        assertEquals(KabuPose.PERCH, largeHeaderPose(listOf(other, birthday), 2, today))
        assertEquals(KabuPose.PERCH, largeHeaderPose(listOf(other), 1, today))
        assertEquals(KabuPose.PERCH, smallPose(false, LockedWidget.FULL, false, true, true, listOf(other, birthday), today))
        assertEquals(KabuPose.PERCH, smallPose(false, LockedWidget.FULL, false, false, true, listOf(other), today))
    }

    @Test fun hiddenStatesNeverContainAName() {
        val e = event(1, "SecretName", EventType.OTHER, title = "SecretTitle")
        val words = listOf(
            lockedTitleWords(0), lockedTitleWords(1), lockedTitleWords(2),
            lockedNextWords(today), lockedNextWords(null),
            smallHiddenWords(LockedWidget.COUNT, 0, today).title,
            smallHiddenWords(LockedWidget.COUNT, 0, today).sub,
            smallHiddenWords(LockedWidget.COUNT, 1, null).title,
            smallHiddenWords(LockedWidget.COUNT, 1, null).sub,
            smallHiddenWords(LockedWidget.NOTHING, 1, today).title,
            smallHiddenWords(LockedWidget.NOTHING, 1, today).sub,
        )
        for (word in words) {
            assertFalse(word, word.contains(e.name))
            assertFalse(word, word.contains(e.title ?: ""))
        }
        assertEquals(KabuPose.PERCH, smallPose(true, LockedWidget.COUNT, false, true, true, listOf(e), today))
        assertEquals(KabuPose.QUIET, smallPose(true, LockedWidget.NOTHING, false, true, true, listOf(e), today))
    }
}
