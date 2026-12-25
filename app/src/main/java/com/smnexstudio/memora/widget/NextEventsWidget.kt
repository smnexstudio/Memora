package com.smnexstudio.memora.widget

import com.smnexstudio.memora.logic.Agenda
import com.smnexstudio.memora.data.Prefs
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.smnexstudio.memora.MainActivity
import com.smnexstudio.memora.R
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.Festival
import com.smnexstudio.memora.logic.GoogleHolidays
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.availableFestivals
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.nextFestivalDate
import com.smnexstudio.memora.logic.ordinal
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.logic.yearsOn
import com.smnexstudio.memora.platform.LinkGuard
import com.smnexstudio.memora.ui.KabuPose
import java.time.LocalDate

/** What the widget shows while Memora has app lock on. */
enum class LockedWidget(val id: String) {
    COUNT("count"),     // how many events today, and the next date
    NOTHING("nothing"), // just the Memora name
    FULL("full");       // names and events, as with the lock off

    companion object {
        fun from(id: String?) = entries.firstOrNull { it.id == id } ?: COUNT
    }
}

/** Widget preferences, from Settings → Widget. */
object WidgetPrefs {
    fun locked() = Prefs.widgetLocked.get()
    fun ages() = Prefs.widgetAges.get()
    fun festivals() = Prefs.widgetFestivals.get()
    fun rows() = Prefs.widgetRows.get()
}

/** A short pair of widget words: a title and the line under it. */
internal data class WidgetWords(val title: String, val sub: String)

/** The large header's count. */
internal fun largeHeaderWords(todayCount: Int) =
    if (todayCount > 0) "$todayCount today" else "Nothing today"

/** The locked card's title. */
internal fun lockedTitleWords(todayCount: Int) = when {
    todayCount <= 0 -> "Nothing today"
    todayCount == 1 -> "1 event today"
    else -> "$todayCount events today"
}

/** A row's action button word. */
internal fun rowActionWord(type: EventType) = if (type == EventType.OTHER) "Write" else "Wish"

/** The locked card's next event line. */
internal fun lockedNextWords(next: LocalDate?) =
    next?.let { "Next is ${fullDay(it)}" } ?: "Nothing coming up"

/** The small widget's words while names are hidden. */
internal fun smallHiddenWords(mode: LockedWidget, todayCount: Int, next: LocalDate?): WidgetWords = when {
    mode == LockedWidget.NOTHING -> WidgetWords("Memora", "Locked")
    todayCount > 0 -> WidgetWords("today", "Tap to unlock")
    else -> WidgetWords("Nothing today", next?.let { "Next ${shortDay(it)}" } ?: "Nothing coming up")
}

/** The small widget's words with nothing saved. */
internal fun smallEmptyWords() = WidgetWords("No one yet", "Tap to add someone")

/** The large widget's words with nothing saved. */
internal fun largeEmptyWords() = WidgetWords("Who shall I remember?", "Tap to add someone")

/** The small widget's second line with names showing. */
internal fun smallSubtitleWords(isToday: Boolean, todayCount: Int, days: Int) =
    if (isToday) (if (todayCount > 1) "Today, +${todayCount - 1} more" else "Today")
    else inDays(days).replaceFirstChar { it.uppercase() }

/** Row height in dp: two lines of text need more than the stamp once the text is large. */
internal fun rowHeightDp(fontScale: Float) = maxOf(54f, 38f * fontScale)

/** At a large text size the cards leave out what isn't needed, so nothing is cut off at the bottom. */
private fun largeText(context: Context) = context.resources.configuration.fontScale > 1.3f

/** Kabu's pose in the large header. */
internal fun largeHeaderPose(todayPeople: List<MemoraEvent>, todayCount: Int, today: LocalDate) = when {
    todayCount <= 0 -> KabuPose.QUIET
    todayPeople.any { it.type == EventType.OTHER } -> KabuPose.PERCH
    todayPeople.any { it.lastSentYear != today.year } -> KabuPose.READY
    else -> KabuPose.PERCH
}

/** Kabu's pose on a card with names hidden. */
internal fun lockedPose(mode: LockedWidget, todayCount: Int) = when {
    mode == LockedWidget.NOTHING -> KabuPose.QUIET
    todayCount > 0 -> KabuPose.PERCH
    else -> KabuPose.QUIET
}

/** Kabu's pose on the small widget. */
internal fun smallPose(
    hidden: Boolean,
    mode: LockedWidget,
    nothingSaved: Boolean,
    firstIsToday: Boolean,
    firstIsOther: Boolean,
    todayPeople: List<MemoraEvent>,
    today: LocalDate,
): KabuPose = when {
    hidden -> lockedPose(mode, todayPeople.size)
    nothingSaved -> KabuPose.HELLO
    firstIsToday && todayPeople.any { it.type == EventType.OTHER } -> KabuPose.PERCH
    firstIsToday && todayPeople.any { it.lastSentYear != today.year } -> KabuPose.READY
    firstIsToday -> KabuPose.PERCH
    firstIsOther -> KabuPose.PERCH
    else -> KabuPose.SOON
}

private val WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** "Sat 10 Oct" */
private fun short(d: LocalDate) = "${WEEKDAYS[d.dayOfWeek.value - 1].take(3)} ${d.dayOfMonth} ${MONTHS[d.monthValue - 1].take(3)}"

/** "Mon, 12 Oct" */
private fun shortDay(d: LocalDate) = "${WEEKDAYS[d.dayOfWeek.value - 1].take(3)}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1].take(3)}"

/** "Monday, 12 October" */
private fun fullDay(d: LocalDate) = "${WEEKDAYS[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"

private fun inDays(n: Int) = when (n) {
    0 -> "today"
    1 -> "tomorrow"
    else -> "in $n days"
}

/**
 * "Coming up" home screen widget. Large: today's events with a Wish button, then what's next.
 * Small (2 × 2): the first of those. With app lock on it shows only a count and the next date,
 * or nothing, as chosen in Settings → Widget.
 */
class NextEventsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        render(context, manager, intArrayOf(id))
    }

    /** One line on the widget: a person's event or an enabled festival. */
    private sealed interface Entry {
        val date: LocalDate
        data class Person(val e: MemoraEvent, override val date: LocalDate) : Entry
        data class Fest(val f: Festival, override val date: LocalDate) : Entry
    }

    companion object {
        private data class RowIds(
            val row: Int, val div: Int, val line: Int, val stamp: Int, val name: Int, val sub: Int,
            val whenView: Int, val wish: Int, val wishText: Int, val sent: Int,
        )

        private val ROWS = listOf(
            RowIds(R.id.row0, R.id.div0, R.id.line0, R.id.stamp0, R.id.name0, R.id.sub0, R.id.when0, R.id.wish0, R.id.wish_text0, R.id.sent0),
            RowIds(R.id.row1, R.id.div1, R.id.line1, R.id.stamp1, R.id.name1, R.id.sub1, R.id.when1, R.id.wish1, R.id.wish_text1, R.id.sent1),
            RowIds(R.id.row2, R.id.div2, R.id.line2, R.id.stamp2, R.id.name2, R.id.sub2, R.id.when2, R.id.wish2, R.id.wish_text2, R.id.sent2),
            RowIds(R.id.row3, R.id.div3, R.id.line3, R.id.stamp3, R.id.name3, R.id.sub3, R.id.when3, R.id.wish3, R.id.wish_text3, R.id.sent3),
            RowIds(R.id.row4, R.id.div4, R.id.line4, R.id.stamp4, R.id.name4, R.id.sub4, R.id.when4, R.id.wish4, R.id.wish_text4, R.id.sent4),
        )

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NextEventsWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        private fun open(context: Context, route: String, code: Int) = PendingIntent.getActivity(
            context, code,
            LinkGuard.stamp(
                Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = Uri.parse("memora://$route")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun dp(manager: AppWidgetManager, id: Int, key: String, fallback: Int) =
            manager.getAppWidgetOptions(id).getInt(key).takeIf { it > 0 } ?: fallback

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            Repo.init(context)
            GoogleHolidays.load()
            val lockOn = Prefs.appLock.get()
            val mode = if (lockOn) WidgetPrefs.locked() else LockedWidget.FULL
            val now = today()
            val people = Agenda.current().upcoming.map { (e, d) -> Entry.Person(e, d) }
            val fests = if (WidgetPrefs.festivals()) {
                val on = Prefs.festivals.get()
                availableFestivals().filter { it.id in on }.mapNotNull { f -> nextFestivalDate(f)?.let { Entry.Fest(f, it) } }
            } else emptyList()
            val entries = (people + fests).sortedWith(compareBy({ it.date }, { (it as? Entry.Person)?.e?.name ?: "" }))
            val todayPeople = people.filter { it.date == now }
            val nextPerson = people.filter { it.date > now }.minByOrNull { it.date }

            for (id in ids) {
                // A 2 × 2 widget is about 110–180 dp wide.
                val small = dp(manager, id, AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) < 220
                val views = if (small) small(context, id, mode, lockOn, entries, todayPeople, nextPerson, people.isEmpty())
                else large(context, manager, id, mode, lockOn, entries, todayPeople, nextPerson, people.isEmpty() && fests.isEmpty())
                manager.updateAppWidget(id, views)
            }
        }

        // ---- Large ----

        private fun large(
            context: Context, manager: AppWidgetManager, id: Int, mode: LockedWidget, lockOn: Boolean,
            entries: List<Entry>, todayPeople: List<Entry.Person>, nextPerson: Entry.Person?, nothingSaved: Boolean,
        ): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_next_events)
            val now = today()
            ROWS.forEach { v.setViewVisibility(it.row, View.GONE) }
            v.setViewVisibility(R.id.full_panel, View.VISIBLE)
            v.setViewVisibility(R.id.sky_card, View.GONE)
            v.setViewVisibility(R.id.lock_line1, View.VISIBLE)

            if (mode != LockedWidget.FULL) {
                // Unlocking lands on today in the calendar.
                v.setViewVisibility(R.id.full_panel, View.GONE)
                v.setViewVisibility(R.id.sky_card, View.VISIBLE)
                v.setOnClickPendingIntent(R.id.root, open(context, "calendar", id * 100))
                val n = todayPeople.size
                v.setViewVisibility(R.id.lock_icon1, View.VISIBLE)
                v.setViewVisibility(R.id.lock_button, View.GONE)
                v.setViewVisibility(R.id.lock_line2, View.GONE)
                when (mode) {
                    LockedWidget.NOTHING -> {
                        v.setTextViewText(R.id.lock_title, "Memora")
                        v.setTextViewText(R.id.lock_sub, "Locked")
                    }
                    else -> {
                        v.setTextViewText(R.id.lock_title, lockedTitleWords(n))
                        if (n > 0) {
                            v.setTextViewText(R.id.lock_sub, "Names are hidden")
                            if (largeText(context)) v.setViewVisibility(R.id.lock_line1, View.GONE)
                            v.setViewVisibility(R.id.lock_button, View.VISIBLE)
                            v.setTextViewText(R.id.lock_button_text, "Unlock")
                            v.setOnClickPendingIntent(R.id.lock_button, open(context, "calendar", id * 100 + 1))
                        } else {
                            v.setViewVisibility(R.id.lock_icon1, View.GONE)
                            v.setTextViewText(R.id.lock_sub, lockedNextWords(nextPerson?.date))
                            v.setViewVisibility(R.id.lock_line2, if (largeText(context)) View.GONE else View.VISIBLE)
                            v.setTextViewText(R.id.lock_line2_text, "Names are hidden")
                        }
                    }
                }
                v.setImageViewResource(R.id.lock_kabu, lockedPose(mode, n).res)
                return v
            }

            v.setOnClickPendingIntent(R.id.root, open(context, "home", id * 100))
            if (nothingSaved) {
                v.setViewVisibility(R.id.full_panel, View.GONE)
                v.setViewVisibility(R.id.sky_card, View.VISIBLE)
                val words = if (largeText(context)) smallEmptyWords() else largeEmptyWords()
                v.setTextViewText(R.id.lock_title, words.title)
                v.setTextViewText(R.id.lock_sub, words.sub)
                v.setViewVisibility(R.id.lock_icon1, View.GONE)
                v.setViewVisibility(R.id.lock_button, View.GONE)
                v.setViewVisibility(R.id.lock_line2, View.GONE)
                v.setImageViewResource(R.id.lock_kabu, KabuPose.HELLO.res)
                return v
            }

            val todayCount = entries.count { it.date == now }
            v.setTextViewText(R.id.header_sub, largeHeaderWords(todayCount))
            v.setImageViewResource(R.id.header_kabu, largeHeaderPose(todayPeople.map { it.e }, todayCount, now).res)

            // Header and padding take 56 dp.
            val rowHeight = rowHeightDp(context.resources.configuration.fontScale)
            val h = dp(manager, id, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, dp(manager, id, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180))
            val fit = ((h - 56) / rowHeight).toInt().coerceIn(1, ROWS.size)
            val shown = entries.take(minOf(fit, WidgetPrefs.rows()))
            val ages = WidgetPrefs.ages()
            shown.forEachIndexed { i, entry ->
                val r = ROWS[i]
                v.setViewVisibility(r.row, View.VISIBLE)
                v.setViewLayoutHeight(r.line, rowHeight, TypedValue.COMPLEX_UNIT_DIP)
                // A solid line where today's events end and the later ones begin.
                v.setViewVisibility(r.div, if (i > 0 && shown[i - 1].date == now && entry.date != now) View.VISIBLE else View.GONE)
                v.setViewVisibility(r.whenView, View.GONE)
                v.setViewVisibility(r.wish, View.GONE)
                v.setViewVisibility(r.sent, View.GONE)
                val isToday = entry.date == now
                val days = daysUntil(entry.date, now)
                when (entry) {
                    is Entry.Person -> {
                        val e = entry.e
                        val years = yearsOn(e, entry.date)?.takeIf { ages }
                        v.setInt(r.stamp, "setBackgroundResource", stampBg(e.type))
                        v.setTextViewText(r.stamp, if (isToday && years != null) "$years" else "${entry.date.dayOfMonth}")
                        v.setTextViewText(r.name, if (e.type == EventType.OTHER) "${e.name}’s ${e.title ?: "event"}" else e.name)
                        val what = label(e, years)
                        v.setTextViewText(r.sub, if (isToday) what else "$what, ${if (days <= 6) inDays(days) else short(entry.date)}")
                        v.setOnClickPendingIntent(r.row, open(context, "event/${e.id}", id * 100 + 10 + i))
                        if (isToday) {
                            if (e.lastSentYear == entry.date.year) v.setViewVisibility(r.sent, View.VISIBLE)
                            else {
                                v.setViewVisibility(r.wish, View.VISIBLE)
                                v.setTextViewText(r.wishText, rowActionWord(e.type))
                                v.setOnClickPendingIntent(r.wish, open(context, "approve/${e.id}", id * 100 + 20 + i))
                            }
                        } else if (days > 6) {
                            v.setViewVisibility(r.whenView, View.VISIBLE)
                            v.setTextViewText(r.whenView, "$days days")
                        }
                    }
                    is Entry.Fest -> {
                        v.setInt(r.stamp, "setBackgroundResource", R.drawable.widget_stamp_festival)
                        v.setTextViewText(r.stamp, "${entry.date.dayOfMonth}")
                        v.setTextViewText(r.name, entry.f.name)
                        v.setTextViewText(r.sub, if (isToday) "Festival, today" else "Festival, ${short(entry.date)}")
                        if (!isToday) {
                            v.setViewVisibility(r.whenView, View.VISIBLE)
                            v.setTextViewText(r.whenView, if (days == 1) "tomorrow" else "$days days")
                        }
                    }
                }
            }
            return v
        }

        // ---- Small (2 × 2) ----

        private fun small(
            context: Context, id: Int, mode: LockedWidget, lockOn: Boolean,
            entries: List<Entry>, todayPeople: List<Entry.Person>, nextPerson: Entry.Person?, nothingSaved: Boolean,
        ): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_small)
            val now = today()
            val hidden = lockOn && mode != LockedWidget.FULL
            v.setViewVisibility(R.id.small_stamp, View.GONE)
            v.setViewVisibility(R.id.small_count, View.GONE)
            v.setViewVisibility(R.id.small_sub, View.VISIBLE)
            v.setViewVisibility(R.id.small_lock, if (hidden) View.VISIBLE else View.GONE)
            v.setOnClickPendingIntent(R.id.root, open(context, if (hidden) "calendar" else "home", id * 100))

            fun stampText(text: String, bg: Int) {
                if (largeText(context)) return
                v.setViewVisibility(R.id.small_stamp, View.VISIBLE)
                v.setTextViewText(R.id.small_stamp, text)
                v.setInt(R.id.small_stamp, "setBackgroundResource", bg)
            }

            var pose = KabuPose.QUIET
            when {
                hidden -> {
                    val todayCount = todayPeople.size
                    val words = smallHiddenWords(mode, todayCount, nextPerson?.date)
                    if (mode != LockedWidget.NOTHING && todayCount > 0) {
                        v.setViewVisibility(R.id.small_count, View.VISIBLE)
                        v.setTextViewText(R.id.small_count, todayCount.toString())
                    }
                    v.setTextViewText(R.id.small_title, words.title)
                    v.setTextViewText(R.id.small_sub, words.sub)
                    if (largeText(context) && todayCount > 0 && mode != LockedWidget.NOTHING) v.setViewVisibility(R.id.small_sub, View.GONE)
                    pose = lockedPose(mode, todayCount)
                }
                nothingSaved -> {
                    val words = smallEmptyWords()
                    v.setTextViewText(R.id.small_title, words.title)
                    v.setTextViewText(R.id.small_sub, words.sub)
                    pose = KabuPose.HELLO
                }
                else -> {
                    val first = entries.firstOrNull { it is Entry.Person && it.date == now } ?: entries.first()
                    val isToday = first.date == now
                    val todayCount = entries.count { it.date == now }
                    var firstOther = false
                    when (first) {
                        is Entry.Person -> {
                            val years = yearsOn(first.e, first.date)?.takeIf { WidgetPrefs.ages() }
                            stampText(if (isToday && years != null) "$years" else "${first.date.dayOfMonth}", stampBg(first.e.type))
                            v.setTextViewText(R.id.small_title, first.e.name)
                            v.setOnClickPendingIntent(R.id.root, open(context, "event/${first.e.id}", id * 100 + 1))
                            firstOther = first.e.type == EventType.OTHER
                        }
                        is Entry.Fest -> {
                            stampText("${first.date.dayOfMonth}", R.drawable.widget_stamp_festival)
                            v.setTextViewText(R.id.small_title, first.f.name)
                        }
                    }
                    v.setTextViewText(R.id.small_sub, smallSubtitleWords(isToday, todayCount, daysUntil(first.date, now)))
                    pose = smallPose(
                        hidden = false, mode = mode, nothingSaved = false,
                        firstIsToday = isToday, firstIsOther = firstOther,
                        todayPeople = todayPeople.map { it.e }, today = now,
                    )
                }
            }
            v.setImageViewResource(R.id.small_kabu, pose.res)
            return v
        }

        // ---- Words and stamps ----

        private fun label(e: MemoraEvent, years: Int?) = when (e.type) {
            EventType.BIRTHDAY -> if (years != null) "Birthday, turns $years" else "Birthday"
            EventType.ANNIVERSARY -> if (years != null) "${ordinal(years)} anniversary" else "Anniversary"
            EventType.OTHER -> e.title?.ifBlank { null } ?: "Other event"
        }

        private fun stampBg(t: EventType) = when (t) {
            EventType.BIRTHDAY -> R.drawable.widget_stamp_birthday
            EventType.ANNIVERSARY -> R.drawable.widget_stamp_anniversary
            EventType.OTHER -> R.drawable.widget_stamp_other
        }
    }
}
