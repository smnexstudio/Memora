package com.smnexstudio.memora.reminders

import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.logic.CardDesign
import com.smnexstudio.memora.ui.KabuPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Which Kabu rings. An "other" event may be a funeral, so it never gets the hat or the letter with a heart. */
class AlarmPoseTest {
    private fun event(type: EventType, id: Long = 1) = MemoraEvent(
        id = id, type = type, name = "Rohan", title = "Remembrance", month = 10, day = 9, year = null, phone = null, email = null,
        message = "", offsets = emptyList(), notes = null, contactId = null, lastSentYear = null,
    )

    @Test fun birthdaysAndAnniversariesCelebrate() {
        assertEquals(KabuPose.PARTY, alarmPose(listOf(event(EventType.BIRTHDAY) to 0)))
        assertEquals(KabuPose.PARTY, alarmPose(listOf(event(EventType.ANNIVERSARY) to 0)))
        assertEquals(KabuPose.SOON, alarmPose(listOf(event(EventType.BIRTHDAY) to 3)))
        assertEquals(KabuPose.READY, alarmPose(listOf(event(EventType.BIRTHDAY) to 0, event(EventType.ANNIVERSARY, 2) to 3)))
    }

    @Test fun anOtherEventIsAlwaysCalm() {
        for (offset in listOf(0, 1, 3, 7)) assertEquals(KabuPose.PERCH, alarmPose(listOf(event(EventType.OTHER) to offset)))
        assertEquals(KabuPose.PERCH, alarmPose(listOf(event(EventType.BIRTHDAY) to 0, event(EventType.OTHER, 2) to 0)))
    }

    @Test fun otherEventsAreOfferedNoFestiveCard() {
        val festive = setOf(CardDesign.PARTY, CardDesign.CONFETTI, CardDesign.RIBBONS, CardDesign.MARIGOLD, CardDesign.BIG_NUMBER)
        assertFalse(CardDesign.forType(EventType.OTHER).any { it in festive })
    }

    @Test fun tryingAReminderKeepsOutOfTheWayOfRealOnes() {
        for (type in EventType.entries) assertEquals(type, ringingEvent(sampleEvent(type).id)?.type)
        val sample = sampleEvent(EventType.BIRTHDAY).id to 0
        assertEquals(listOf(sample), joinAlarm(emptyList(), sample))
        assertEquals(listOf(5L to 0), joinAlarm(listOf(5L to 0), sample))
        assertEquals(listOf(5L to 0), joinAlarm(listOf(sample), 5L to 0))
        assertEquals(listOf(5L to 0, 6L to 0), joinAlarm(listOf(5L to 0), 6L to 0))
    }

    @Test fun titlesSayWhen() {
        assertEquals("Rohan’s birthday is today", alarmTitle(event(EventType.BIRTHDAY), 0))
        assertEquals("Rohan’s Remembrance in 3 days", alarmTitle(event(EventType.OTHER), 3))
    }
}
