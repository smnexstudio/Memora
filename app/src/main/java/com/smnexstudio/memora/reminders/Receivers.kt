package com.smnexstudio.memora.reminders

import com.smnexstudio.memora.data.Diagnostics
import com.smnexstudio.memora.data.Prefs
import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.net.Uri
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.smnexstudio.memora.MainActivity
import com.smnexstudio.memora.R
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.NoteKind
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.platform.LinkGuard
import com.smnexstudio.memora.logic.Festival
import com.smnexstudio.memora.logic.MILESTONE_OFFSET
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.festivalById
import com.smnexstudio.memora.logic.milestone
import com.smnexstudio.memora.logic.nextDate
import com.smnexstudio.memora.logic.nextFestivalDate
import com.smnexstudio.memora.logic.offsetLabel
import com.smnexstudio.memora.logic.possessiveTitle
import com.smnexstudio.memora.logic.shortDate
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.calmFor
import com.smnexstudio.memora.widget.NextEventsWidget
import kotlin.concurrent.thread

/** Opens the app at a route, e.g. "approve/5?channel=whatsapp". */
fun openAppIntent(context: Context, route: String, requestCode: Int): PendingIntent {
    val intent = LinkGuard.stamp(
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("memora://$route")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
    )
    return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

private fun post(context: Context, id: Int, n: Notification) {
    val manager = NotificationManagerCompat.from(context)
    // Android 13+ asks for the permission; the user can also turn Memora's notifications off.
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    if (!manager.areNotificationsEnabled()) return
    try {
        manager.notify(id, n)
    } catch (_: SecurityException) {
        // Permission revoked between the check and the call.
    }
}

private val CAP_RED = 0xFFB93A2B.toInt()
private const val CARD_READY = "The card is ready. Have a look and send it."

/** Kabu's face in a round of sky, for the side of a notification. */
private fun kabuFace(context: Context, pose: KabuPose): Bitmap {
    val size = 192
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val r = size / 2f
    canvas.clipPath(Path().apply { addCircle(r, r, r, Path.Direction.CW) })
    canvas.drawColor(0xFFCDDFF1.toInt())
    val h = (size * 1.75f).toInt()
    val w = h * 8 / 9
    // The party hat is tall, so that pose sits higher.
    val top = (size * if (pose == KabuPose.PARTY) -0.2f else -0.02f).toInt()
    ContextCompat.getDrawable(context, pose.res)?.run {
        setBounds((size - w) / 2, top, (size + w) / 2, top + h)
        draw(canvas)
    }
    return bitmap
}

private fun base(context: Context, pose: KabuPose): NotificationCompat.Builder {
    val b = NotificationCompat.Builder(context, Reminders.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(CAP_RED)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setLargeIcon(kabuFace(context, pose))
    // Names and wishes stay off the lock screen when the user asked, or app lock is on.
    if (Reminders.privateOnLockScreen()) {
        b.setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(
            NotificationCompat.Builder(context, Reminders.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(CAP_RED)
                .setContentTitle("You have a reminder")
                .setContentText("Unlock to see who it’s for")
                .build(),
        )
    }
    return b
}

fun dayNotificationId(eventId: Long) = (eventId * 10).toInt()

/** "Today is Ravi's birthday" with WhatsApp / SMS / Remind in 2h buttons. */
fun showDayNotification(context: Context, e: MemoraEvent, snoozed: Boolean) {
    val id = dayNotificationId(e.id)
    val snooze = PendingIntent.getBroadcast(
        context, id,
        Intent(context, ActionReceiver::class.java).apply {
            action = ActionReceiver.ACTION_SNOOZE
            putExtra(Reminders.EXTRA_EVENT_ID, e.id)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val n = base(context, alarmPose(listOf(e to 0)))
        .setContentTitle(if (snoozed) "Reminder: ${possessiveTitle(e)} is today" else "${possessiveTitle(e)} is today")
        .setContentText(
            (milestone(e, today())?.let { "${it.replaceFirstChar { c -> c.uppercase() }}. " } ?: "") + CARD_READY,
        )
        .setContentIntent(openAppIntent(context, "approve/${e.id}", id))
        .addAction(0, "WhatsApp", openAppIntent(context, "approve/${e.id}?channel=whatsapp", id + 1))
        .addAction(0, "SMS", openAppIntent(context, "approve/${e.id}?channel=sms", id + 2))
        .addAction(0, "Remind in ${Reminders.SNOOZE_HOURS}h", snooze)
        .build()
    post(context, id, n)
}

/** One alarm at a time: reminders that ring together share it, so a single Stop silences them all. */
const val ALARM_NOTIFICATION_ID = 500_000_000

/** The offset in words: "today", "in 3 days". */
internal fun alarmWhen(offset: Int): String = when (offset) {
    0 -> "today"
    MILESTONE_OFFSET -> "in 2 weeks"
    else -> "in ${offsetLabel(offset)}"
}

/** What an alarm says: "Ananya Rao’s birthday is today", "… in 3 days". */
fun alarmTitle(e: MemoraEvent, offset: Int): String = if (offset == 0) "${possessiveTitle(e)} is today" else "${possessiveTitle(e)} ${alarmWhen(offset)}"

/** Kabu for what rings: the party hat only when everything due is today and none of it is an "other" event. */
internal fun alarmPose(due: List<Pair<MemoraEvent, Int>>): KabuPose = when {
    due.any { it.second != 0 } -> if (due.size == 1) KabuPose.SOON else KabuPose.READY
    due.size == 1 -> KabuPose.PARTY
    else -> KabuPose.READY
}.calmFor(due.map { it.first.type })

/** An alarm nobody stops goes quiet after this long. */
const val ALARM_RING_MINUTES = 3L

// ---- "Try it" ----

/** How long a reminder being tried lasts, unless it's stopped first. */
const val TRY_SECONDS = 10L
private const val TRY_NOTIFICATION_ID = 700_000

/** Stands in for a person when a reminder is tried. Never saved; its negative id says so and carries the [type]. */
internal fun sampleEvent(type: EventType) = MemoraEvent(
    id = -1L - type.ordinal, type = type, name = "Someone", title = null, month = 1, day = 1, year = null, phone = null, email = null,
    message = "", offsets = emptyList(), notes = null, contactId = null, lastSentYear = null,
)

internal fun isSample(id: Long) = id < 0

/** The event behind an id that is ringing: a saved one, or the stand-in being tried. */
internal fun ringingEvent(id: Long): MemoraEvent? =
    if (isSample(id)) EventType.entries.getOrNull((-1 - id).toInt())?.let(::sampleEvent) else Repo.getEvent(id)

/** What rings once [added] joins [ringing]: a real reminder replaces one being tried, and trying never disturbs a real one. */
internal fun joinAlarm(ringing: List<Pair<Long, Int>>, added: Pair<Long, Int>): List<Pair<Long, Int>> {
    val real = ringing.filterNot { isSample(it.first) }
    return if (isSample(added.first)) real.ifEmpty { listOf(added) } else real.filter { it.first != added.first } + added
}

/** Shows what [style] does, the way Android would really let it through. False when notifications are off, so nothing can. */
fun tryReminder(context: Context, style: AlertStyle, type: EventType): Boolean {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    val e = sampleEvent(type)
    if (style.notifies) post(
        context, TRY_NOTIFICATION_ID,
        base(context, alarmPose(listOf(e to 0)))
            .setContentTitle(alarmTitle(e, 0))
            .setContentText("Just a try. The real one has buttons to send the card.")
            .setTimeoutAfter(TRY_SECONDS * 1000)
            .build(),
    )
    if (style.rings) ringAlarm(context, e, 0)
    return true
}

/**
 * Rings until stopped: an insistent notification on the alarm channel (alarm sound, repeating), which also
 * opens [AlarmActivity] full screen when the phone is locked or idle. A reminder that fires while the alarm
 * is still ringing joins it. It goes quiet by itself after [ALARM_RING_MINUTES].
 */
fun ringAlarm(context: Context, e: MemoraEvent, offset: Int) {
    // Merge with an alarm that is still ringing.
    val ringing = context.getSystemService(NotificationManager::class.java).activeNotifications
        .firstOrNull { it.id == ALARM_NOTIFICATION_ID }?.notification?.extras
    val ids = (ringing?.getLongArray(Reminders.EXTRA_EVENT_IDS)?.toList().orEmpty())
    val offsets = (ringing?.getIntArray(Reminders.EXTRA_OFFSETS)?.toList().orEmpty())
    val pairs = joinAlarm(ids.zip(offsets), e.id to offset)
    if (isSample(e.id) && pairs.none { it.first == e.id }) return
    val due = pairs.mapNotNull { (id, o) -> ringingEvent(id)?.let { it to o } }
    if (due.isEmpty()) return
    val idArray = due.map { it.first.id }.toLongArray()
    val offsetArray = due.map { it.second }.toIntArray()
    val locked = Prefs.appLock.get()
    val sample = isSample(e.id)

    fun Intent.carry() = apply {
        putExtra(Reminders.EXTRA_EVENT_IDS, idArray)
        putExtra(Reminders.EXTRA_OFFSETS, offsetArray)
    }
    val screen = PendingIntent.getActivity(
        context, ALARM_NOTIFICATION_ID,
        Intent(context, AlarmActivity::class.java).carry().apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    fun action(kind: String, code: Int) = PendingIntent.getBroadcast(
        context, ALARM_NOTIFICATION_ID + code,
        Intent(context, ActionReceiver::class.java).carry().apply { action = kind },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val title = if (due.size == 1) alarmTitle(due[0].first, due[0].second) else "${due.size} reminders"
    val text = if (due.size == 1) {
        if (sample) "Just a try." else if (due[0].second == 0) CARD_READY else "Tap to see the details."
    } else due.joinToString(" · ") { (ev, o) -> "${ev.name}, ${alarmWhen(o)}" }
    val b = NotificationCompat.Builder(context, Reminders.ALARM_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(CAP_RED)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setContentTitle(if (locked) "You have a reminder" else title)
        .setContentText(if (locked) "Unlock to see who it’s for" else text)
        .setContentIntent(screen)
        .setFullScreenIntent(screen, true)
        .setOngoing(true)
        .setAutoCancel(false)
        .addExtras(android.os.Bundle().apply { putLongArray(Reminders.EXTRA_EVENT_IDS, idArray); putIntArray(Reminders.EXTRA_OFFSETS, offsetArray) })
        .addAction(0, "Stop", action(ActionReceiver.ACTION_STOP_ALARM, 1))
        // Swiping it away (Android 14+ allows that) stops the ringing too.
        .setDeleteIntent(action(ActionReceiver.ACTION_STOP_ALARM, 3))
    if (!locked) b.setLargeIcon(kabuFace(context, alarmPose(due)))
    // Snoozing repeats the on-the-day reminder, so it's only offered when someone is due today.
    if (!sample && due.any { it.second == 0 }) b.addAction(0, "Remind in ${Reminders.SNOOZE_HOURS}h", action(ActionReceiver.ACTION_SNOOZE_ALARM, 2))
    if (locked || Reminders.privateOnLockScreen()) b.setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(
        NotificationCompat.Builder(context, Reminders.ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(CAP_RED)
            .setContentTitle("You have a reminder")
            .setContentText("Unlock to see who it’s for")
            .build(),
    )
    // Without notifications there'd be no way to stop it, so it doesn't ring either.
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
    AlarmSound.start(context, b.build())
    AlarmActivity.showAlso(idArray, offsetArray)
    // While the phone is in use Android shows a banner, not the full screen. When trying, open it if it's allowed.
    if (sample && Reminders.canShowFullScreen(context)) screen.send()
}

/** Silences the alarm; with [snooze], the ones due today ring again in a couple of hours. */
fun stopAlarm(context: Context, ids: LongArray?, offsets: IntArray?, snooze: Boolean) {
    AlarmSound.stop(context)
    AlarmActivity.closeShowing()
    if (!snooze || ids == null || offsets == null) return
    ids.zip(offsets.toTypedArray()).filter { it.second == 0 }.forEach { (id, _) ->
        NotificationManagerCompat.from(context).cancel(dayNotificationId(id))
        Reminders.snooze(context, id)
    }
}

/** Sends reminders whose time passed while the phone was off: as notifications, never ringing. */
fun sendLate(context: Context) {
    val now = java.time.LocalDateTime.now()
    val due = Reminders.takeDue(now)
    for (d in due) Repo.getEvent(d.eventId)?.let { showReminder(context, it, d.offset) }
    if (due.isNotEmpty()) Diagnostics.note(context, "reminders sent", "${due.size}, late")

    val since = Prefs.festivalsHandledAt.get()
    Prefs.festivalsHandledAt.set(System.currentTimeMillis())
    if (since == null) return
    val time = today().atTime(Prefs.reminderHour.get(), Prefs.reminderMinute.get())
    val at = time.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    if (at <= since || time.isAfter(now)) return
    Prefs.festivals.get().mapNotNull { festivalById(it) }.filter { nextFestivalDate(it) == today() }.forEach { showFestival(context, it, early = false) }
}

/** An alarm nobody stopped has gone quiet: leave ordinary notifications, unless they were shown alongside it. */
fun leaveReminders(context: Context, ids: LongArray, offsets: IntArray) {
    ids.zip(offsets.toTypedArray()).forEach { (id, offset) ->
        Repo.getEvent(id)?.takeUnless { Reminders.styleFor(it).notifies }?.let { showReminder(context, it, offset) }
    }
}

/** The notification for one people reminder: on the day, or ahead of it. */
private fun showReminder(context: Context, e: MemoraEvent, offset: Int) =
    if (offset == 0) showDayNotification(context, e, snoozed = false) else showEarly(context, e, offset)

/** Shows the notification an alarm stands for, then schedules the next one. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Repo.init(context)
        when (intent.getStringExtra(Reminders.EXTRA_KIND)) {
            Reminders.KIND_NEXT -> {
                val due = Reminders.takeDue()
                for (d in due) Repo.getEvent(d.eventId)?.let { remind(context, it, d.offset) }
                if (due.isNotEmpty()) Diagnostics.note(context, "reminders sent", due.size.toString())
                Reminders.scheduleNext(context)
            }
            // An alarm set by Memora before 1.1, still pending the first time the new version runs.
            Reminders.KIND_EVENT -> {
                val e = Repo.getEvent(intent.getLongExtra(Reminders.EXTRA_EVENT_ID, -1)) ?: return
                remind(context, e, intent.getIntExtra(Reminders.EXTRA_OFFSET, 0))
            }
            Reminders.KIND_SNOOZE -> {
                val id = intent.getLongExtra(Reminders.EXTRA_EVENT_ID, -1)
                Reminders.forgetSnooze(id)
                val e = Repo.getEvent(id) ?: return
                val style = Reminders.styleFor(e)
                if (style.notifies) showDayNotification(context, e, snoozed = true)
                if (style.rings) ringAlarm(context, e, 0)
            }
            Reminders.KIND_DIGEST -> {
                showDigest(context)
                Reminders.scheduleDigest(context)
            }
            Reminders.KIND_FESTIVAL -> {
                val f = festivalById(intent.getStringExtra(Reminders.EXTRA_FESTIVAL) ?: "") ?: return
                Prefs.festivalsHandledAt.set(System.currentTimeMillis())
                showFestival(context, f, intent.getBooleanExtra(Reminders.EXTRA_EARLY, false))
                Reminders.scheduleFestivals(context)
            }
        }
        NextEventsWidget.updateAll(context)
    }

    /** One people reminder, the way [Reminders.styleFor] says. */
    private fun remind(context: Context, e: MemoraEvent, offset: Int) {
        val style = Reminders.styleFor(e)
        if (style.notifies || offset != 0) showReminder(context, e, offset)
        if (style.rings && offset == 0) ringAlarm(context, e, offset)
    }
}

private fun showEarly(context: Context, e: MemoraEvent, offset: Int) {
    val next = nextDate(e)
    val whenText = "${next.dayOfMonth} ${MONTHS[next.monthValue - 1]}"
    val b = base(context, KabuPose.SOON.calmFor(e.type)).setContentIntent(openAppIntent(context, "event/${e.id}", dayNotificationId(e.id) + offset))
    if (offset == MILESTONE_OFFSET) {
        b.setContentTitle("★ ${e.name} – ${milestone(e, next)} in 2 weeks")
            .setContentText("A big one on $whenText. Time to plan something special?")
    } else {
        val idea = Repo.listNotes(e.id).firstOrNull { it.kind == NoteKind.IDEA }?.text
        val text = "${whenText}${milestone(e, next)?.let { ", $it" } ?: ""}." + (idea?.let { " Gift idea saved: $it." } ?: " The card will be ready on the day.")
        b.setContentTitle("${possessiveTitle(e)} in ${offsetLabel(offset)}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
    }
    // Ids run in tens per event, so a long offset mustn't reach into the next event's.
    post(context, dayNotificationId(e.id) + offset.coerceAtMost(9), b.build())
}

/** The Sunday summary: the week ahead, or the month when nothing else has gone out for a while. */
internal fun showDigest(context: Context) {
    val start = today()
    val ahead = Repo.listEvents().map { it to nextDate(it, start) }.sortedBy { it.second }
    val covers = Reminders.summaryCovers(
        Prefs.weeklyDigest.get(), ahead.count { (_, d) -> daysUntil(d, start) < 7 }, Reminders.lastSummary(), start,
    ) ?: return
    Reminders.markSummary()
    val coming = ahead.filter { (_, d) -> daysUntil(d, start) < covers }
    val lines = coming.take(5).map { (e, d) -> "${shortDate(d)} · ${possessiveTitle(e)}" }.toMutableList()
    if (coming.size > 5) lines += "and ${coming.size - 5} more"
    if (coming.isEmpty()) lines += "Know a birthday I’m missing? Tap to add it."
    post(
        context, 800_000,
        base(context, KabuPose.HELLO.calmFor(coming.map { it.first.type }))
            .setContentTitle(summaryTitle(coming.size, covers))
            .setContentText(lines.first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setContentIntent(openAppIntent(context, "home", 2))
            .build(),
    )
}

internal fun summaryTitle(count: Int, covers: Int): String = when {
    count == 0 -> "All quiet for the next month"
    else -> (if (covers == 7) "This week: " else "Next month: ") + if (count == 1) "1 event" else "$count events"
}

private fun showFestival(context: Context, f: Festival, early: Boolean) {
    val b = base(context, KabuPose.FESTIVAL).setContentIntent(openAppIntent(context, "home", 3))
    if (early) {
        b.setContentTitle("${f.name} in 1 week")
        nextFestivalDate(f)?.let { b.setContentText(shortDate(it)) }
    } else {
        b.setContentTitle("Today is ${f.name}")
    }
    post(context, 900_000 + Math.floorMod(f.id.hashCode(), 1000) + if (early) 1000 else 0, b.build())
}

/** Notification buttons that work without opening the app. */
class ActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_SNOOZE = "com.smnexstudio.memora.SNOOZE"
        const val ACTION_STOP_ALARM = "com.smnexstudio.memora.STOP_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.smnexstudio.memora.SNOOZE_ALARM"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_STOP_ALARM, ACTION_SNOOZE_ALARM -> {
                val snooze = intent.action == ACTION_SNOOZE_ALARM
                stopAlarm(context, intent.getLongArrayExtra(Reminders.EXTRA_EVENT_IDS), intent.getIntArrayExtra(Reminders.EXTRA_OFFSETS), snooze)
                if (snooze) Toast.makeText(context, "We’ll remind you again in ${Reminders.SNOOZE_HOURS} hours", Toast.LENGTH_SHORT).show()
            }
            ACTION_SNOOZE -> {
                val id = intent.getLongExtra(Reminders.EXTRA_EVENT_ID, -1)
                if (id <= 0) return
                NotificationManagerCompat.from(context).cancel(dayNotificationId(id))
                Reminders.snooze(context, id)
                Toast.makeText(context, "We’ll remind you again in ${Reminders.SNOOZE_HOURS} hours", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

/** Alarms are cleared on reboot and drift with clock changes; rebuild them. */
class BootReceiver : BroadcastReceiver() {
    private val handled = setOf(
        Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in handled) return
        // Rebuilding every alarm reads the whole database; keep it off the main thread.
        val pending = goAsync()
        thread {
            try {
                Reminders.syncAll(context.applicationContext, catchUp = true)
            } finally {
                pending.finish()
            }
        }
    }
}
