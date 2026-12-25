package com.smnexstudio.memora.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.MILESTONE_OFFSET
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDate
import java.time.LocalDateTime

/** People reminders share one alarm, so hundreds of people can't hit Android's limit of 500. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemindersTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun freshDatabase() {
        Repo.resetForTests(context)
        Repo.eraseAll()
    }

    private fun event(id: Long, month: Int, day: Int, year: Int? = 1996, offsets: List<Int> = listOf(3, 1)) = MemoraEvent(
        id = id, type = EventType.BIRTHDAY, name = "Person $id", title = null, month = month, day = day, year = year,
        phone = null, email = null, message = "", offsets = offsets, notes = null, contactId = null, lastSentYear = null,
    )

    @Test fun planListsEachReminderAtTheReminderTime() {
        // Default reminder time is 9:00. Dev turns 30 on 6 Nov 2026, a milestone.
        val dev = event(1, 11, 6)
        val plan = Reminders.plan(listOf(dev), LocalDateTime.of(2026, 10, 1, 12, 0))
        assertEquals(
            listOf(
                Reminders.Due(LocalDateTime.of(2026, 10, 23, 9, 0), 1, MILESTONE_OFFSET),
                Reminders.Due(LocalDateTime.of(2026, 11, 3, 9, 0), 1, 3),
                Reminders.Due(LocalDateTime.of(2026, 11, 5, 9, 0), 1, 1),
                Reminders.Due(LocalDateTime.of(2026, 11, 6, 9, 0), 1, 0),
            ),
            plan,
        )
    }

    @Test fun dueIsWhatFellBetweenTheLastRunAndNow() {
        val events = listOf(event(1, 11, 6), event(2, 11, 3, year = null, offsets = listOf(1)))
        val due = Reminders.due(events, LocalDateTime.of(2026, 11, 3, 8, 59), LocalDateTime.of(2026, 11, 3, 9, 0, 5))
        assertEquals(setOf(1L to 3, 2L to 0), due.map { it.eventId to it.offset }.toSet())
        // The run after that starts from its own time, so nothing is sent twice.
        assertTrue(Reminders.due(events, LocalDateTime.of(2026, 11, 3, 9, 0, 5), LocalDateTime.of(2026, 11, 3, 9, 0, 6)).isEmpty())
    }

    private fun worth(e: MemoraEvent, after: LocalDateTime, now: LocalDateTime) =
        Reminders.worthSending(Reminders.due(listOf(e), after, now), listOf(e), now.toLocalDate()).map { it.offset }

    @Test fun onTimeRemindersAreSentAsTheyAre() {
        val e = event(1, 11, 6)
        assertEquals(listOf(3), worth(e, LocalDateTime.of(2026, 11, 3, 8, 59), LocalDateTime.of(2026, 11, 3, 9, 0)))
        assertEquals(listOf(MILESTONE_OFFSET), worth(e, LocalDateTime.of(2026, 10, 23, 8, 0), LocalDateTime.of(2026, 10, 23, 9, 0)))
    }

    @Test fun afterThePhoneWasOffOnlyWhatStillMattersIsSent() {
        val e = event(1, 11, 6)
        val off = LocalDateTime.of(2026, 11, 1, 12, 0)
        // Missed the one 3 days ahead; now 2 days are left.
        assertEquals(listOf(2), worth(e, off, LocalDateTime.of(2026, 11, 4, 18, 0)))
        // The one a day ahead is still to come this morning, so nothing goes out twice.
        assertEquals(emptyList<Int>(), worth(e, off, LocalDateTime.of(2026, 11, 5, 7, 0)))
        // Before the reminder time on the day, the day's own reminder is still to come.
        assertEquals(emptyList<Int>(), worth(e, off, LocalDateTime.of(2026, 11, 6, 7, 0)))
        // Later that day: one reminder, for today.
        assertEquals(listOf(0), worth(e, off, LocalDateTime.of(2026, 11, 6, 18, 0)))
        // The day has passed: it's in the Missed list, not a reminder.
        assertEquals(emptyList<Int>(), worth(e, off, LocalDateTime.of(2026, 11, 7, 7, 0)))
    }

    private fun today(days: Long = 0) = LocalDate.now().plusDays(days)
    private fun shown() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
        .map { it.extras.getCharSequence("android.title").toString() }
    private fun allowNotifications() = shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test fun aRestartSendsWhatWasMissedOnceButAnEditDoesNot() {
        allowNotifications()
        Prefs.reminderHour.set(0) // Midnight, so today's reminder time has always passed.
        Repo.saveEvents(listOf(event(0, today().monthValue, today().dayOfMonth, year = null)))
        Reminders.markHandled(today(-1).atTime(12, 0))
        Reminders.syncAll(context, catchUp = true)
        assertEquals(1, shown().size)
        Reminders.syncAll(context, catchUp = true)
        assertEquals(1, shown().size)

        context.getSystemService(NotificationManager::class.java).cancelAll()
        Reminders.markHandled(today(-1).atTime(12, 0))
        Reminders.syncAll(context)
        assertEquals(0, shown().size)
    }

    @Test fun aSnoozeOutlivesARestart() {
        Repo.saveEvents(listOf(event(0, today().monthValue, today().dayOfMonth, year = null)))
        val id = Repo.listEvents().single().id
        Reminders.snooze(context, id)
        val manager = context.getSystemService(AlarmManager::class.java)
        val at = Reminders.snoozes().getValue(id)
        // A restart clears every alarm.
        shadowOf(manager).scheduledAlarms.mapNotNull { it.operation }.forEach { manager.cancel(it) }
        Reminders.syncAll(context, catchUp = true)
        val millis = at.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertTrue(shadowOf(manager).scheduledAlarms.any { it.triggerAtMs == millis })
        Reminders.cancelEvent(context, id)
        assertTrue(Reminders.snoozes().isEmpty())
    }

    @Test fun anAlarmNobodyStopsLeavesANotification() {
        allowNotifications()
        Repo.saveEvents(listOf(event(0, today().monthValue, today().dayOfMonth, year = null)))
        val id = Repo.listEvents().single().id
        Prefs.alertStyle.set(AlertStyle.BOTH)
        leaveReminders(context, longArrayOf(id), intArrayOf(0))
        assertEquals(0, shown().size)
        Prefs.alertStyle.set(AlertStyle.ALARM)
        leaveReminders(context, longArrayOf(id), intArrayOf(0))
        assertEquals(1, shown().size)
    }

    @Test fun aPersonsOwnTimeAndStyleWinOverSettings() {
        val own = event(1, 11, 6).copy(remindAt = 7 * 60 + 30, alert = AlertStyle.ALARM)
        val at = Reminders.plan(listOf(own), LocalDateTime.of(2026, 11, 5, 12, 0)).first().at
        assertEquals(LocalDateTime.of(2026, 11, 6, 7, 30), at)
        assertEquals(AlertStyle.ALARM, Reminders.styleFor(own))
        Prefs.alertStyle.set(AlertStyle.BOTH)
        assertEquals(AlertStyle.BOTH, Reminders.styleFor(event(2, 11, 6)))
    }

    private fun nextAlarm() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
        .single { shadowOf(it.operation).savedIntent.dataString == "memora://alarm/next" }

    @Test fun onlyARingingReminderInItsLastDayIsAnAlarmClock() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val soon = LocalDateTime.now().plusHours(2)
        fun save(days: Long, style: AlertStyle) {
            Repo.eraseAll()
            val d = soon.toLocalDate().plusDays(days)
            Repo.saveEvents(listOf(event(0, d.monthValue, d.dayOfMonth, year = null, offsets = listOf(200)).copy(alert = style, remindAt = soon.hour * 60 + soon.minute)))
            Reminders.syncAll(context)
        }
        save(0, AlertStyle.ALARM)
        assertTrue(nextAlarm().alarmClockInfo != null)
        save(0, AlertStyle.NOTIFICATION)
        assertTrue(nextAlarm().alarmClockInfo == null)
        // Further off, it comes back a day before to set the alarm clock then.
        save(5, AlertStyle.ALARM)
        assertTrue(nextAlarm().alarmClockInfo == null)
        val due = soon.withSecond(0).withNano(0).plusDays(4).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(due, nextAlarm().triggerAtMs)
    }

    @Test fun aSummaryGoesOutEveryThreeWeeksWhateverTheDigestSetting() {
        val sunday = LocalDate.of(2026, 11, 29)
        fun covers(weekly: Boolean, week: Int, daysAgo: Long) = Reminders.summaryCovers(weekly, week, sunday.minusDays(daysAgo), sunday)
        assertEquals(7, covers(weekly = true, week = 2, daysAgo = 7))
        assertEquals(null, covers(weekly = true, week = 0, daysAgo = 14))
        assertEquals(30, covers(weekly = true, week = 0, daysAgo = 21))
        assertEquals(null, covers(weekly = false, week = 2, daysAgo = 20))
        assertEquals(30, covers(weekly = false, week = 2, daysAgo = 21))
    }

    @Test fun theSummaryRestartsItsThreeWeeks() {
        allowNotifications()
        Prefs.weeklyDigest.set(false)
        Prefs.lastSummaryAt.set(System.currentTimeMillis() - 22L * 24 * 3600 * 1000)
        showDigest(context)
        assertEquals(listOf("All quiet for the next month"), shown())
        context.getSystemService(NotificationManager::class.java).cancelAll()
        showDigest(context)
        assertEquals(emptyList<String>(), shown())
    }

    @Test fun hundredsOfPeopleUseOneAlarm() {
        Repo.saveEvents((1..400).map { event(0, it % 12 + 1, it % 28 + 1) })
        Reminders.syncAll(context)
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
        // One shared people alarm plus the weekly digest; festivals are off.
        assertTrue("${alarms.size} alarms", alarms.size <= 3)
    }
}
