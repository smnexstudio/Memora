package com.smnexstudio.memora.reminders

import com.smnexstudio.memora.data.Diagnostics
import com.smnexstudio.memora.data.Prefs
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.availableFestivals
import com.smnexstudio.memora.logic.MILESTONE_OFFSET
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.isMilestone
import com.smnexstudio.memora.logic.nextFestivalDate
import com.smnexstudio.memora.logic.nextDate
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.widget.NextEventsWidget
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class AlertStyle(val id: String, val label: String, val hint: String) {
    NOTIFICATION("notification", "Notification", "A notification at the reminder time, with buttons to send the card."),
    ALARM("alarm", "Alarm", "On the day it rings like an alarm and fills the screen until you stop it."),
    BOTH("both", "Both", "On the day you get the notification, and an alarm that rings until you stop it.");

    val notifies get() = this != ALARM
    val rings get() = this != NOTIFICATION

    companion object {
        fun of(id: String?): AlertStyle? = entries.firstOrNull { it.id == id }
    }
}

/**
 * People reminders share one alarm, set for the earliest one due ([scheduleNext]). When it
 * fires, [AlarmReceiver] sends everything due by then and sets it again for the next, so
 * reminders repeat every year. One alarm per reminder would hit Android's limit of 500
 * alarms per app at a few hundred people, and the rest would silently never ring.
 *
 * Festivals, the weekly digest and snoozes keep their own alarms; there are few of them.
 * Everything is rebuilt by [syncAll] after any change, at app start, after a reboot and
 * when the clock or time zone changes.
 */
object Reminders {
    const val CHANNEL_ID = "reminders"

    /** The alarm's notification. Silent: [AlarmSound] plays the tone. A channel's sound can't change once made, hence the version. */
    const val ALARM_CHANNEL_ID = "alarms_v2"
    const val SNOOZE_HOURS = 2

    /** Without a weekly digest to tap, a summary goes out this often, so Android doesn't put an unopened Memora to sleep. */
    const val SUMMARY_DAYS = 21
    const val SUMMARY_COVERS_DAYS = 30

    const val EXTRA_KIND = "kind"
    const val EXTRA_EVENT_ID = "eventId"
    const val EXTRA_EVENT_IDS = "memora.eventIds"
    const val EXTRA_OFFSETS = "memora.offsets"
    const val EXTRA_OFFSET = "offset"
    const val EXTRA_FESTIVAL = "festival"
    const val EXTRA_EARLY = "early"

    const val KIND_EVENT = "event"
    const val KIND_NEXT = "next"
    const val KIND_SNOOZE = "snooze"
    const val KIND_DIGEST = "digest"
    const val KIND_FESTIVAL = "festival"

    private val ALL_OFFSETS = listOf(7, 3, 2, 1, 0, MILESTONE_OFFSET)

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH))
        manager.deleteNotificationChannel("alarms_v1")
        manager.createNotificationChannel(
            NotificationChannel(ALARM_CHANNEL_ID, "Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders that ring like an alarm, if you chose Alarm in Settings"
                setSound(null, null)
                enableVibration(false)
            },
        )
    }

    /** Whether reminders must keep names off the lock screen: the user asked to, or app lock is on. */
    fun privateOnLockScreen(): Boolean = Prefs.appLock.get() || Prefs.hideOnLockScreen.get()

    /**
     * How [e]'s reminders reach you: its own choice, or the one in Settings → Reminders. Only the
     * on-the-day one ever rings; early ones, festivals and the digest are always notifications.
     */
    fun styleFor(e: MemoraEvent): AlertStyle = e.alert ?: Prefs.alertStyle.get()

    /** Android's page for letting alarms fill the screen. */
    fun openFullScreenSettings(context: Context) = context.startActivity(
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")),
    )

    /** Android 14+ lets the user stop apps from opening a full-screen alarm over the lock screen. */
    fun canShowFullScreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)

    /** One PendingIntent per reminder, told apart by its data URI. */
    private fun pending(context: Context, key: String, fill: Intent.() -> Unit = {}): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            data = Uri.parse("memora://alarm/$key")
            fill()
        }
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun canScheduleExact(context: Context): Boolean =
        alarms(context).canScheduleExactAlarms()

    /** With [ringing], a real alarm clock: Android shows the coming alarm in the status bar. */
    private fun setAlarm(context: Context, at: LocalDateTime, pi: PendingIntent, ringing: Boolean = false) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val am = alarms(context)
        try {
            if (ringing && canScheduleExact(context)) am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, openAppIntent(context, "home", 4)), pi)
            else if (canScheduleExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        } catch (e: RuntimeException) {
            // Android refuses past 500 alarms per app, or if exact alarms were revoked mid-call.
            // Record it, so Reminder checks can show it, rather than stop scheduling the rest.
            Diagnostics.note(context, "alarm refused", e.javaClass.simpleName)
        }
    }

    private fun cancel(context: Context, key: String) = alarms(context).cancel(pending(context, key))

    private fun atReminderTime(date: LocalDate): LocalDateTime = date.atTime(Prefs.reminderHour.get(), Prefs.reminderMinute.get())

    /** The same, at [e]'s own time if it has one. */
    private fun atReminderTime(date: LocalDate, e: MemoraEvent): LocalDateTime =
        e.remindAt?.let { date.atTime(it / 60, it % 60) } ?: atReminderTime(date)

    private fun eventKey(id: Long, offset: Int) = "event/$id/$offset"
    private fun snoozeKey(id: Long) = "snooze/$id"

    /** When the reminder `offset` days before the event should next fire. */
    fun nextFire(e: MemoraEvent, offset: Int, now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        var occurrence = nextDate(e, now.toLocalDate())
        repeat(3) {
            val fire = atReminderTime(occurrence.minusDays(offset.toLong()), e)
            if (fire.isAfter(now)) return fire
            occurrence = nextDate(e, occurrence.plusDays(1))
        }
        return atReminderTime(occurrence.minusDays(offset.toLong()), e)
    }

    /** One people reminder: [offset] days before event [eventId] (0 on the day), at [at]. */
    data class Due(val at: LocalDateTime, val eventId: Long, val offset: Int)

    /**
     * When each of [e]'s reminders next fires after [after]: the chosen early ones, the
     * on-the-day one, and one 2 weeks before a milestone birthday or anniversary.
     */
    fun reminders(e: MemoraEvent, after: LocalDateTime): List<Due> {
        val next = nextDate(e, after.toLocalDate())
        val milestoneFire = atReminderTime(next.minusDays(MILESTONE_OFFSET.toLong()), e)
        val milestone = isMilestone(e, next) && MILESTONE_OFFSET !in e.offsets && milestoneFire.isAfter(after)
        return (e.offsets + 0).distinct().map { Due(nextFire(e, it, after), e.id, it) } +
            listOfNotNull(Due(milestoneFire, e.id, MILESTONE_OFFSET).takeIf { milestone })
    }

    /** Every people reminder firing after [after], earliest first. */
    fun plan(events: List<MemoraEvent>, after: LocalDateTime): List<Due> =
        events.flatMap { reminders(it, after) }.sortedBy { it.at }

    /** Reminders from [events] due in ([after], [now]]: what the shared alarm sends when it fires. */
    fun due(events: List<MemoraEvent>, after: LocalDateTime, now: LocalDateTime): List<Due> =
        events.flatMap { reminders(it, after) }.filter { !it.at.isAfter(now) }.sortedBy { it.at }

    /**
     * What of [due] is still worth sending on [today], with days left as the offset. On time that is all of it.
     * Late, after the phone was off, it is one per event that hasn't passed yet, and only if its own
     * reminder for that many days ahead isn't still to come today.
     */
    fun worthSending(due: List<Due>, events: List<MemoraEvent>, today: LocalDate): List<Due> {
        val byId = events.associateBy { it.id }
        return due.groupBy { it.eventId }.mapNotNull { (id, all) ->
            val e = byId[id] ?: return@mapNotNull null
            all.mapNotNull { d ->
                val left = daysUntil(d.at.toLocalDate().plusDays(d.offset.toLong()), today).toInt()
                d.copy(offset = left).takeIf { left >= 0 && (left == d.offset || left !in e.offsets + 0) }
            }.minByOrNull { it.offset }
        }
    }

    /** Takes every people reminder due by now, marking them handled, so two callers never send the same one. */
    @Synchronized
    fun takeDue(now: LocalDateTime = LocalDateTime.now()): List<Due> {
        val events = Repo.listEvents()
        val due = due(events, handledUntil(), now)
        markHandled(now)
        return worthSending(due, events, now.toLocalDate())
    }

    /** Up to when people reminders have been sent; the next ones fire after this. */
    fun handledUntil(): LocalDateTime =
        Prefs.remindersHandledAt.get()?.let { LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), ZoneId.systemDefault()) }
            ?: LocalDateTime.now()

    fun markHandled(at: LocalDateTime) =
        Prefs.remindersHandledAt.set(at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())

    /**
     * Sets the shared alarm for the earliest people reminder, or clears it when there are none.
     *
     * One that rings is set as an alarm clock, but only in its last day: Android shows the alarm icon for
     * as long as one is set, and the next birthday may be months away. Until then the shared alarm is due
     * a day before, finds nothing to send, and comes back here.
     */
    fun scheduleNext(context: Context) {
        val plan = plan(Repo.listEvents(), handledUntil())
        val next = plan.firstOrNull() ?: return cancel(context, "next")
        val rings = plan.takeWhile { it.at == next.at }.any { d -> d.offset == 0 && Repo.getEvent(d.eventId)?.let(::styleFor)?.rings == true }
        val dayBefore = next.at.minusDays(1)
        val wait = rings && dayBefore.isAfter(LocalDateTime.now())
        setAlarm(context, if (wait) dayBefore else next.at, pending(context, "next") { putExtra(EXTRA_KIND, KIND_NEXT) }, ringing = rings && !wait)
    }

    /** Before 1.1 each reminder had its own alarm; those are cleared once, so nothing rings twice. */
    private fun clearOldAlarms(context: Context) {
        if (Prefs.rollingAlarms.get()) return
        Repo.listEvents().forEach { e -> ALL_OFFSETS.forEach { cancel(context, eventKey(e.id, it)) } }
        Prefs.rollingAlarms.set(true)
    }

    fun cancelEvent(context: Context, id: Long) {
        ALL_OFFSETS.forEach { cancel(context, eventKey(id, it)) }
        cancel(context, snoozeKey(id))
        forgetSnooze(id)
    }

    /** Shows the on-the-day reminder again in a couple of hours. */
    fun snooze(context: Context, id: Long, hours: Int = SNOOZE_HOURS) {
        val at = LocalDateTime.now().plusHours(hours.toLong())
        changeSnoozes { it + (id to at) }
        setSnooze(context, id, at)
    }

    private fun setSnooze(context: Context, id: Long, at: LocalDateTime) = setAlarm(context, at, pending(context, snoozeKey(id)) {
        putExtra(EXTRA_KIND, KIND_SNOOZE); putExtra(EXTRA_EVENT_ID, id)
    })

    fun snoozes(): Map<Long, LocalDateTime> = Prefs.snoozes.get().split(',').mapNotNull { entry ->
        val id = entry.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
        val at = entry.substringAfter(':').toLongOrNull() ?: return@mapNotNull null
        id to LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(at), ZoneId.systemDefault())
    }.toMap()

    @Synchronized
    private fun changeSnoozes(change: (Map<Long, LocalDateTime>) -> Map<Long, LocalDateTime>) {
        val before = snoozes()
        val after = change(before)
        if (after != before) Prefs.snoozes.set(after.entries.joinToString(",") { (id, at) -> "$id:${at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()}" })
    }

    fun forgetSnooze(id: Long) = changeSnoozes { it - id }

    /** Sets pending snoozes again after a restart. One that passed meanwhile rings now, if it's still that person's day. */
    private fun restoreSnoozes(context: Context) {
        val now = LocalDateTime.now()
        for ((id, at) in snoozes()) {
            val e = Repo.getEvent(id)
            if (e == null || (!at.isAfter(now) && nextDate(e, now.toLocalDate()) != now.toLocalDate())) forgetSnooze(id)
            else setSnooze(context, id, at)
        }
    }

    /**
     * How many days the Sunday summary should cover, or null to send nothing: the week when the weekly digest
     * is on and has something to say, otherwise a month once [SUMMARY_DAYS] have passed since [last].
     */
    fun summaryCovers(weekly: Boolean, thisWeek: Int, last: LocalDate, today: LocalDate): Int? = when {
        weekly && thisWeek > 0 -> 7
        !last.plusDays(SUMMARY_DAYS.toLong()).isAfter(today) -> SUMMARY_COVERS_DAYS
        else -> null
    }

    /** The day the last summary went out or Memora was last opened; today if neither is known. */
    fun lastSummary(): LocalDate = Prefs.lastSummaryAt.get()
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() } ?: today()

    fun markSummary() = Prefs.lastSummaryAt.set(System.currentTimeMillis())

    /** Next Sunday's digest. Whether to send one, and what's in it, is worked out when it fires. */
    fun scheduleDigest(context: Context) {
        if (Prefs.lastSummaryAt.get() == null) markSummary()
        var day = today()
        while (true) {
            if (day.dayOfWeek == DayOfWeek.SUNDAY && atReminderTime(day).isAfter(LocalDateTime.now())) break
            day = day.plusDays(1)
        }
        setAlarm(context, atReminderTime(day), pending(context, "digest") { putExtra(EXTRA_KIND, KIND_DIGEST) })
    }

    /** Days before a festival that the optional early reminder fires. */
    const val FESTIVAL_EARLY_DAYS = 7L

    /** On-the-day reminders for the festivals the user picked, and optionally one a week before. */
    fun scheduleFestivals(context: Context) {
        val ids = Prefs.festivals.get()
        val early = Prefs.festivalEarly.get()
        val festivals = availableFestivals().associateBy { it.id }
        // Enabled ids may belong to another country; their alarms are cancelled too.
        for (id in festivals.keys + ids) {
            val key = "festival/$id"
            val f = festivals[id]
            val date = f?.let { nextFestivalDate(it) }?.let { d ->
                if (atReminderTime(d).isAfter(LocalDateTime.now())) d else nextFestivalDate(f, d.plusDays(1))
            }
            val earlyKey = "$key/early"
            val earlyDate = f?.takeIf { early }?.let { nextFestivalDate(it) }?.let { d ->
                if (atReminderTime(d.minusDays(FESTIVAL_EARLY_DAYS)).isAfter(LocalDateTime.now())) d else nextFestivalDate(f, d.plusDays(1))
            }
            if (f == null || id !in ids || earlyDate == null) cancel(context, earlyKey)
            else setAlarm(context, atReminderTime(earlyDate.minusDays(FESTIVAL_EARLY_DAYS)), pending(context, earlyKey) {
                putExtra(EXTRA_KIND, KIND_FESTIVAL); putExtra(EXTRA_FESTIVAL, f.id); putExtra(EXTRA_EARLY, true)
            })

            if (f == null || id !in ids || date == null) {
                cancel(context, key)
                continue
            }
            setAlarm(context, atReminderTime(date), pending(context, key) {
                putExtra(EXTRA_KIND, KIND_FESTIVAL); putExtra(EXTRA_FESTIVAL, f.id)
            })
        }
    }

    /**
     * Rebuilds every reminder, digest, snooze and festival alarm and refreshes the widget.
     * With [catchUp] (after a restart, a clock change or opening the app), reminders whose time passed meanwhile
     * are sent now if they still matter. After an edit they aren't: someone just added shouldn't trigger one.
     */
    fun syncAll(context: Context, catchUp: Boolean = false) {
        Repo.init(context)
        clearOldAlarms(context)
        if (catchUp) sendLate(context) else {
            markHandled(LocalDateTime.now())
            Prefs.festivalsHandledAt.set(System.currentTimeMillis())
        }
        scheduleNext(context)
        restoreSnoozes(context)
        scheduleDigest(context)
        scheduleFestivals(context)
        NextEventsWidget.updateAll(context)
    }
}
