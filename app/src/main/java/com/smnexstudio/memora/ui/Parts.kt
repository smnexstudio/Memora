package com.smnexstudio.memora.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.Channel
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.Agenda
import com.smnexstudio.memora.logic.CALENDARS
import com.smnexstudio.memora.logic.Festival
import com.smnexstudio.memora.logic.GoogleHolidays
import com.smnexstudio.memora.logic.MAX_CALENDARS
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.Templates
import com.smnexstudio.memora.logic.Tone
import com.smnexstudio.memora.logic.availableFestivals
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.eventLabel
import com.smnexstudio.memora.logic.festivalDate
import com.smnexstudio.memora.logic.isMilestone
import com.smnexstudio.memora.logic.ordinal
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.logic.yearsOn
import com.smnexstudio.memora.platform.ContactMatch
import com.smnexstudio.memora.platform.ContactsRepo
import com.smnexstudio.memora.platform.LabeledValue
import com.smnexstudio.memora.reminders.AlertStyle
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.reminders.tryReminder
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---- Words ----

private val WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** "Friday, 9 October" */
fun dayTitle(d: LocalDate): String = "${WEEKDAYS[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"

fun weekday(d: LocalDate): String = WEEKDAYS[d.dayOfWeek.value - 1]

/** "today", "tomorrow", "3 days" */
fun daysLeft(n: Int) = when (n) {
    0 -> "today"
    1 -> "tomorrow"
    else -> "$n days"
}

/** "Turns 30", "10th anniversary, a milestone", "Housewarming" for the occurrence on [on]. */
fun whatLine(e: MemoraEvent, on: LocalDate): String {
    val n = yearsOn(e, on)
    val base = when {
        e.type == EventType.BIRTHDAY && n != null -> "Turns $n"
        e.type == EventType.ANNIVERSARY && n != null -> "${ordinal(n)} anniversary"
        e.type == EventType.OTHER -> e.title?.ifBlank { null } ?: "Other event"
        else -> eventLabel(e)
    }
    return base + (if (isMilestone(e, on)) ", a milestone" else "") + (if (e.lunar) ", lunar date" else "")
}

/** Who the row is about: "Karthik’s Housewarming" for other events, else the name. */
fun rowTitle(e: MemoraEvent) = if (e.type == EventType.OTHER) "${e.name}’s ${e.title?.ifBlank { null } ?: "event"}" else e.name

/** What the person's stamp shows: their age or years married, else the day. */
fun stampText(e: MemoraEvent, on: LocalDate): String = yearsOn(e, on)?.toString() ?: on.dayOfMonth.toString()

// ---- Bottom navigation ----

enum class Tab(val route: Route, val label: String, val icon: Ic) {
    HOME(Route.Home, "Home", Ic.HOME),
    CALENDAR(Route.Calendar, "Calendar", Ic.CALENDAR),
    PEOPLE(Route.People, "People", Ic.PEOPLE),
    SETTINGS(Route.Settings, "Settings", Ic.SETTINGS),
}

/** Height of [BottomNav] above the system bar, for list padding. */
val BOTTOM_NAV_SPACE = 100.dp

@Composable
fun BottomNav(current: Tab?, onTab: (Tab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val c = theme.c
    // Five across leaves no room for very large labels, so they stop growing before they'd be cut.
    val label = with(LocalDensity.current) { min(13.sp.toDp(), 16.dp).toSp() }
    Column(modifier.fillMaxWidth().background(c.paper)) {
        Divider()
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 76.dp).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(Tab.HOME, Tab.CALENDAR, null, Tab.PEOPLE, Tab.SETTINGS).forEach { tab ->
                if (tab == null) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(58.dp).clip(Round.pill).background(c.stamp).clickable(role = Role.Button, onClick = onAdd)
                                .semantics { contentDescription = "Add event" },
                            contentAlignment = Alignment.Center,
                        ) { LineIcon(Ic.PLUS, c.onStamp, size = 28) }
                    }
                    return@forEach
                }
                val on = current == tab
                Column(
                    Modifier.weight(1f).heightIn(min = 60.dp).clip(Round.tile).clickable(role = Role.Tab) { onTab(tab) }.semantics { selected = on },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Box(
                        Modifier.size(56.dp, 32.dp).clip(Round.pill).background(if (on) c.stampSoft else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { LineIcon(tab.icon, if (on) c.stamp else c.muted, size = 22) }
                    Text(
                        tab.label, fontSize = label, lineHeight = label * 1.3f, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) c.stamp else c.muted, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Spacer that keeps the end of a tab's list clear of [BottomNav]. */
@Composable
fun NavSpacer() = Box(Modifier.navigationBarsPadding().height(BOTTOM_NAV_SPACE).width(1.dp))

// ---- Rows ----

/**
 * One of Kabu's stops: a date stamp, who and what, and when. Stops in a list are strung on
 * a dotted flight path, with [joinUp] and [joinDown] for the neighbours a row has.
 */
@Composable
fun StampRow(
    stamp: String,
    color: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
    trailing: String? = null,
    note: String? = null,
    joinUp: Boolean = false,
    joinDown: Boolean = false,
    badge: (@Composable () -> Unit)? = null,
) {
    val c = theme.c
    Row(
        modifier.fillMaxWidth().heightIn(min = 76.dp).clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                // The stamp covers the middle of the path.
                val x = STAMP_WIDTH.toPx() / 2
                val dots = PathEffect.dashPathEffect(floatArrayOf(0.1f, 6.dp.toPx()))
                fun path(from: Float, to: Float) = drawLine(c.route, Offset(x, from), Offset(x, to), 3.dp.toPx(), StrokeCap.Round, dots)
                if (joinUp) path(size.height / 2, 0f)
                if (joinDown) path(size.height / 2, size.height)
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Stamp(stamp, color, width = STAMP_WIDTH, caption = caption)
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            note?.let { Text(it, fontSize = 14.sp, lineHeight = 19.sp, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        trailing?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.ink) }
        badge?.invoke()
    }
}

private val STAMP_WIDTH = 50.dp

/** A festival on one day, in its own colours: used in day lists. */
@Composable
fun FestivalLine(f: Festival) {
    val c = theme.c
    Row(
        Modifier.fillMaxWidth().panel(c.festivalBg, c.festival).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Dot(c.festival, 8, square = true)
        Text(f.name + if (f.approximate) ", may shift by a day" else "", fontWeight = FontWeight.Bold, color = c.festivalInk)
    }
}

// ---- Calendar pieces ----

data class DayMark(val color: Color, val festival: Boolean)

/** Dots for each day of [month]: one per event (type colour) and a square per enabled festival. */
fun monthMarks(
    t: MemoraTheme,
    agenda: Agenda,
    festivalIds: List<String>,
    month: YearMonth,
    people: Boolean = true,
    festivals: Boolean = true,
): Map<LocalDate, List<DayMark>> {
    val out = mutableMapOf<LocalDate, MutableList<DayMark>>()
    if (people) for ((d, events) in agenda.inMonth(month)) out.getOrPut(d) { mutableListOf() } += events.map { DayMark(t.type(it.type), false) }
    if (festivals) for (f in availableFestivals().filter { it.id in festivalIds }) {
        festivalDate(f, month.year)?.takeIf { YearMonth.from(it) == month }?.let { out.getOrPut(it) { mutableListOf() } += DayMark(t.c.festival, true) }
    }
    return out
}

@Composable
fun MarkDots(marks: List<DayMark>) {
    Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        marks.take(3).forEach { Dot(it.color, 6, square = it.festival) }
    }
}

/** Day letters over a calendar, Sunday first. The days themselves say their full date to screen readers. */
@Composable
private fun DayLetters() = Row(Modifier.clearAndSetSemantics {}) {
    "SMTWTFS".forEach {
        Text("$it", Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = theme.c.muted)
    }
}

/** One day of a calendar: its number, in a red round when [on], ringed when it's only today, and its dots. */
@Composable
private fun RowScope.DayCell(d: LocalDate, on: Boolean, ring: Boolean, faint: Boolean, marks: List<DayMark>, onClick: () -> Unit) {
    val c = theme.c
    // Grows with the text so it stays a circle, but never wider than the day's column.
    val round = with(LocalDensity.current) { 30.sp.toDp() }.coerceIn(36.dp, 42.dp)
    Column(
        Modifier.weight(1f).heightIn(min = 50.dp).clip(Round.tile).clickable(role = Role.Button, onClick = onClick)
            .semantics {
                selected = on
                contentDescription = dayTitle(d) + if (marks.isEmpty()) "" else ", ${marks.size} event${if (marks.size == 1) "" else "s"}"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(round).clip(Round.pill).background(if (on) c.stamp else Color.Transparent)
                .then(if (ring) Modifier.border(1.5.dp, c.stamp, Round.pill) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${d.dayOfMonth}", fontSize = 16.sp, lineHeight = 20.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                color = if (on) c.onStamp else if (faint) c.faint else c.ink, maxLines = 1, softWrap = false,
            )
        }
        MarkDots(marks)
    }
}

/** Sunday-to-Saturday strip for the current week, on one card. */
@Composable
fun WeekStrip(marks: (LocalDate) -> List<DayMark>, onDay: (LocalDate) -> Unit) {
    val now = today()
    val start = now.minusDays((now.dayOfWeek.value % 7).toLong())
    Column(Modifier.fillMaxWidth().paper(theme.c.paper).padding(horizontal = 8.dp, vertical = 10.dp)) {
        DayLetters()
        Row(Modifier.padding(top = 2.dp)) {
            for (i in 0..6) {
                val d = start.plusDays(i.toLong())
                DayCell(d, on = d == now, ring = false, faint = false, marks(d)) { onDay(d) }
            }
        }
    }
}

/** The month on a card, Sunday first, with the neighbouring months' days greyed. */
@Composable
fun MonthGrid(month: YearMonth, marks: Map<LocalDate, List<DayMark>>, selected: LocalDate?, onSelect: (LocalDate) -> Unit) {
    val t = theme
    val c = t.c
    val first = month.atDay(1)
    val lead = first.dayOfWeek.value % 7
    val start = first.minusDays(lead.toLong())
    val weeks = (lead + month.lengthOfMonth() + 6) / 7
    Column(Modifier.fillMaxWidth().paper(c.paper).padding(horizontal = 8.dp, vertical = 14.dp)) {
        DayLetters()
        for (w in 0 until weeks) Row {
            for (i in 0..6) {
                val d = start.plusDays((w * 7 + i).toLong())
                val inMonth = YearMonth.from(d) == month
                DayCell(
                    d, on = d == selected, ring = d == today() && d != selected, faint = !inMonth,
                    if (inMonth) marks[d].orEmpty() else emptyList(),
                ) { onSelect(d) }
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                Triple("Birthday", t.type(EventType.BIRTHDAY), false),
                Triple("Anniversary", t.type(EventType.ANNIVERSARY), false),
                Triple("Other", t.type(EventType.OTHER), false),
                Triple("Festival", c.festival, true),
            ).forEach { (label, color, square) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dot(color, 8, square)
                    Text(label, fontSize = 14.sp, color = c.muted)
                }
            }
        }
    }
}

// ---- Day sheet ----

fun clock(h: Int, m: Int) = "${(h + 11) % 12 + 1}:${m.toString().padStart(2, '0')} ${if (h < 12) "AM" else "PM"}"

/** Everything on one day, as a sheet over the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySheet(date: LocalDate, onDismiss: () -> Unit, navigate: (Route) -> Unit) {
    val t = theme
    val c = t.c
    val events = rememberAgenda().on(date)
    val ids = Prefs.festivals.current
    val fests = remember(festivalVersion(), ids, date) { availableFestivals().filter { it.id in ids && festivalDate(it, date.year) == date } }
    val history = historyVersion()
    val sentByEvent = remember(history, events, date) { events.associate { e -> e.id to Repo.listHistory(e.id).firstOrNull { it.year == date.year } } }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val n = daysUntil(date)
    val toSend = events.count { sentByEvent[it.id] == null }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = c.paperAlt, shape = Round.sheet) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(dayTitle(date), fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = c.ink)
                    Text(
                        (when {
                            n == 0 -> "Today"
                            n == 1 -> "Tomorrow"
                            n < 0 -> "${-n} day${if (n == -1) "" else "s"} ago"
                            else -> "In $n days"
                        }) + when {
                            events.isEmpty() && fests.isEmpty() -> ", nothing yet"
                            toSend == 0 || n > 0 -> ""
                            toSend == 1 -> ", one card to send"
                            else -> ", $toSend cards to send"
                        },
                        fontSize = 15.sp, color = c.muted,
                    )
                }
                CircleIconButton(Ic.CLOSE, "Close", onDismiss)
            }
            events.forEach { e ->
                val sent = sentByEvent[e.id]
                PaperCard(padding = PaddingValues(16.dp), gap = 14.dp) {
                    Box(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { onDismiss(); navigate(Route.Event(e.id)) },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Stamp(stampText(e, date), t.type(e.type))
                            Column(Modifier.weight(1f)) {
                                Text(rowTitle(e), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = c.ink)
                                Text(
                                    eventLabel(e) + (e.year?.let { if (e.type == EventType.BIRTHDAY) ", born $it" else ", since $it" } ?: ""),
                                    fontSize = 14.sp, color = c.muted,
                                )
                            }
                        }
                        if (sent != null) RubberStamp(
                            if (sent.channel == "skipped") "Skipped" else "Sent",
                            if (sent.channel == "skipped") c.muted else c.ok,
                            Modifier.align(Alignment.TopEnd),
                        )
                    }
                    if (sent == null && n <= 0) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PostButton(
                            "Send card", { onDismiss(); navigate(Route.Approve(e.id, year = date.year, belated = n < 0)) },
                            Modifier.weight(1f), height = 48.dp,
                        )
                        PostButton("Skip this year", { Repo.markSent(e.id, date.year, "skipped", null) }, look = Look.SOFT, height = 48.dp)
                    } else if (sent != null && sent.channel != "skipped") {
                        val at = Instant.ofEpochMilli(sent.sentAt).atZone(ZoneId.systemDefault())
                        Text("Posted via ${Channel.from(sent.channel)?.label ?: sent.channel} at ${clock(at.hour, at.minute)}", fontSize = 14.sp, color = c.ok)
                    }
                }
            }
            fests.forEach { FestivalLine(it) }
            PostButton(
                "Add event on ${date.dayOfMonth} ${MONTHS[date.monthValue - 1]}", { onDismiss(); navigate(Route.Edit.on(date)) },
                Modifier.fillMaxWidth(), look = Look.SOFT, icon = Ic.PLUS,
            )
        }
    }
}

// ---- Ready wishes ----

/** Ready wishes by tone, as a sheet. [preview] turns a template into what the person receives. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadyWishesSheet(type: EventType, hasYear: Boolean, onPick: (String) -> Unit, onDismiss: () -> Unit, preview: (String) -> String) {
    val c = theme.c
    var tone by remember { mutableStateOf(Templates.toneFrom(Prefs.templateTone.get())) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.paperAlt, shape = Round.sheet) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle("Ready wishes", size = 22)
            ChoiceRow(Tone.entries.map { it to it.label }, tone, { tone = it; Prefs.templateTone.set(it.id) })
            Templates.templatesFor(type, tone, hasYear).forEach { text ->
                PaperCard(onClick = { onPick(text); onDismiss() }, padding = PaddingValues(14.dp)) {
                    Handwriting(preview(text), size = 22)
                }
            }
            Text("{name} and {age} fill in by themselves each year.", fontSize = 14.sp, color = c.muted)
        }
    }
}

// ---- Trying a reminder ----

/** Plays what [style] does for a few seconds. */
@Composable
fun TryReminderButton(style: AlertStyle, type: EventType = EventType.BIRTHDAY) {
    val context = LocalContext.current
    PostButton(
        "Try it",
        { if (!tryReminder(context, style, type)) Toast.makeText(context, "Notifications are off for Memora. Allow them first.", Toast.LENGTH_LONG).show() },
        look = Look.SOFT, height = 48.dp, fontSize = 15, icon = Ic.BELL,
    )
}

// ---- Contact suggestions ----

/**
 * A field with its suggestions. While typing in it, the page scrolls so the suggestions show above the
 * keyboard; when both can't fit, the field stays at the top.
 */
@Composable
fun KeepInView(content: @Composable ColumnScope.() -> Unit) {
    val view = remember { BringIntoViewRequester() }
    var typing by remember { mutableStateOf(false) }
    var height by remember { mutableIntStateOf(0) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(typing, height, keyboard) { if (typing) view.bringIntoView() }
    Column(
        Modifier.bringIntoViewRequester(view).onFocusChanged { typing = it.hasFocus }.onSizeChanged { height = it.height },
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/**
 * Phone contacts matching what's typed, so their details fill in with one tap.
 * Under the name field ([byPhone] false) it matches the name; under the phone field,
 * the digits typed so far.
 */
@Composable
fun ContactSuggestions(
    name: String,
    phone: String,
    onRequestAccess: () -> Unit,
    accessVersion: Int,
    onPick: (ContactMatch, LabeledValue?) -> Unit,
    byPhone: Boolean = false,
) {
    val c = theme.c
    val context = LocalContext.current
    var all by remember { mutableStateOf<List<ContactMatch>?>(null) }
    var dismissed by remember { mutableStateOf<String?>(null) }
    val hasAccess = ContactsRepo.hasAccess(context)

    LaunchedEffect(accessVersion, hasAccess) {
        if (hasAccess) all = withContext(Dispatchers.IO) { ContactsRepo.reachable(context) }
    }

    val typed = phone.filter(Char::isDigit)
    val key = if (byPhone) "phone|$typed" else "name|${name.trim().lowercase()}"
    if (dismissed == key) return
    if (byPhone && typed.length < 3) return
    // Under the name, stop once a full number is in the phone field.
    if (!byPhone && typed.length >= 10) return
    if (!hasAccess) {
        if (byPhone) LinkText("Search contacts for this number", onRequestAccess)
        else if (name.trim().length >= 2) LinkText("Find ${name.trim()}’s number in contacts", onRequestAccess)
        return
    }
    val matches = all?.let { if (byPhone) ContactsRepo.match(it, "", phone) else ContactsRepo.match(it, name, "") }.orEmpty()
    // Already filled from one of these contacts.
    if (typed.isNotEmpty() && matches.any { it.second?.value?.filter(Char::isDigit) == typed }) return
    if (matches.isEmpty()) return

    Column(Modifier.fillMaxWidth().clip(Round.field).background(c.paper)) {
        Row(Modifier.padding(start = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("From your contacts", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
            LinkText("Hide", { dismissed = key }, Modifier.padding(end = 12.dp))
        }
        matches.forEachIndexed { i, (contact, number) ->
            Column(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).background(if (i == 0) c.paperAlt else c.paper)
                    .clickable(role = Role.Button) { onPick(contact, number) }.padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(contact.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val detail = listOfNotNull(number?.value, contact.email?.value).joinToString(", ")
                if (detail.isNotEmpty()) Text(detail, fontSize = 14.sp, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---- Holiday calendars ----

/** Pick 1–2 holiday calendars; saving downloads their festivals. */
@Composable
fun CalendarsDialog(onDismiss: () -> Unit) {
    val c = theme.c
    val app = LocalContext.current.applicationContext
    val current = remember { Prefs.calendars.get() }
    var sel by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.paper,
        shape = Round.card,
        title = { Text("Holiday calendars", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, color = c.ink) },
        text = {
            Column {
                Text("Pick up to $MAX_CALENDARS, e.g. your country and a religious calendar.", fontSize = 14.sp, color = c.muted)
                Column(Modifier.padding(top = 8.dp).heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    CALENDARS.forEach { k ->
                        val on = k.code in sel
                        val enabled = on || sel.size < MAX_CALENDARS
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = enabled, role = Role.Checkbox) {
                                sel = if (on) sel - k.code else sel + k.code
                            },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(on, null, enabled = enabled, colors = CheckboxDefaults.colors(checkedColor = c.ink, checkmarkColor = c.onInk))
                            Text(k.name, fontSize = 15.sp, color = if (enabled) c.ink else c.faint)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                onDismiss()
                if (sel != current) {
                    Prefs.calendars.set(sel)
                    thread { GoogleHolidays.ensure(force = true); Reminders.syncAll(app) }
                }
            }, enabled = sel.isNotEmpty()) { Text("Save", fontWeight = FontWeight.Bold, color = c.ink) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = c.muted) } },
    )
}
