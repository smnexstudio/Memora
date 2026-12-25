package com.smnexstudio.memora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.logic.Agenda
import com.smnexstudio.memora.logic.Festival
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.availableFestivals
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.eventLabel
import com.smnexstudio.memora.logic.festivalDate
import com.smnexstudio.memora.logic.isMilestone
import com.smnexstudio.memora.logic.nextDate
import com.smnexstudio.memora.logic.nextFestivalDate
import com.smnexstudio.memora.logic.yearsOn
import com.smnexstudio.memora.ui.CircleIconButton
import com.smnexstudio.memora.ui.Cloud
import com.smnexstudio.memora.ui.DaySheet
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.calmFor
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.MilestoneTag
import com.smnexstudio.memora.ui.NavSpacer
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.StampRow
import com.smnexstudio.memora.ui.TOUCH
import com.smnexstudio.memora.ui.TabTitle
import com.smnexstudio.memora.ui.WeekStrip
import com.smnexstudio.memora.ui.clouds
import com.smnexstudio.memora.ui.dayTitle
import com.smnexstudio.memora.ui.daysLeft
import com.smnexstudio.memora.ui.festivalVersion
import com.smnexstudio.memora.ui.monthMarks
import com.smnexstudio.memora.ui.rememberAgenda
import com.smnexstudio.memora.ui.rowTitle
import com.smnexstudio.memora.ui.statusStrip
import com.smnexstudio.memora.ui.theme
import com.smnexstudio.memora.ui.whatLine
import java.time.LocalDate
import java.time.YearMonth

// ---- State ----

/** What Home shows today: the first-launch welcome, wishes to send, a festival, or quiet. */
internal sealed interface HomeState {
    val title: String
    val pose: KabuPose

    data object Welcome : HomeState {
        override val title = "Hi, I’m Kabu"
        override val pose = KabuPose.HELLO
    }

    /** [types] of everything still to send: with an "other" event among them the words and Kabu stay neutral. */
    data class ToSend(val event: MemoraEvent, val count: Int, val types: Set<EventType> = setOf(event.type)) : HomeState {
        private val neutral get() = EventType.OTHER in types
        override val title get() = when {
            count == 1 -> "One ${event.type.sends} to send"
            else -> "$count ${if (neutral) "messages" else "wishes"} to send"
        }
        override val pose get() = KabuPose.READY.calmFor(types)
    }

    data class AllSent(val count: Int, val types: Set<EventType> = emptySet()) : HomeState {
        val neutral get() = EventType.OTHER in types
        override val title get() = if (neutral) "All messages sent" else "All wishes sent"
        override val pose get() = KabuPose.PARTY.calmFor(types)
    }

    data class FestivalToday(val festival: Festival) : HomeState {
        override val title get() = "${festival.name} today"
        override val pose get() =
            if (festival.name.contains("Diwali", ignoreCase = true) || festival.name.contains("Deepavali", ignoreCase = true)) KabuPose.DIWALI
            else KabuPose.FESTIVAL
    }

    data class Quiet(val next: Pair<MemoraEvent, LocalDate>?) : HomeState {
        override val title = "All quiet today"
        override val pose = KabuPose.QUIET
    }
}

/** Decides Home's state from the events, the day and the switched-on festivals falling today. */
internal fun homeState(events: List<MemoraEvent>, today: LocalDate, festivalsToday: List<Festival> = emptyList()): HomeState {
    if (events.isEmpty()) return HomeState.Welcome
    val upcoming = events.map { it to nextDate(it, today) }.sortedWith(compareBy({ it.second }, { it.first.name }))
    val todays = upcoming.filter { it.second == today }
    if (todays.isNotEmpty()) {
        val unsent = todays.filter { (event, _) -> event.lastSentYear != today.year }
        return if (unsent.isEmpty()) HomeState.AllSent(todays.size, todays.map { it.first.type }.toSet())
        else HomeState.ToSend(unsent.first().first, unsent.size, unsent.map { it.first.type }.toSet())
    }
    festivalsToday.firstOrNull()?.let { return HomeState.FestivalToday(it) }
    return HomeState.Quiet(upcoming.firstOrNull())
}

// ---- Screen ----

@Composable
fun HomeScreen(navigate: (Route) -> Unit) {
    val t = theme
    val c = t.c
    val agenda = rememberAgenda()
    val events = agenda.events
    val festivalIds = Prefs.festivals.current
    val festivalDates = festivalVersion()
    var sheet by remember { mutableStateOf<LocalDate?>(null) }
    val now = agenda.today

    val enabledFestivals = remember(festivalIds, festivalDates) { availableFestivals().filter { it.id in festivalIds } }
    val festivalsToday = remember(enabledFestivals, now) { enabledFestivals.filter { festivalDate(it, now.year) == now } }
    val state = remember(events, now, festivalsToday) { homeState(events, now, festivalsToday) }
    val upcoming = agenda.upcoming
    val todayCount = upcoming.count { it.second == now }
    val nextAfterToday = upcoming.firstOrNull { it.second.isAfter(now) }
    val missed = agenda.missed
    val stops = remember(agenda, enabledFestivals, now, state) { stopsFor(agenda, enabledFestivals, now, withToday = state !is HomeState.FestivalToday) }
    val marks = remember(agenda, festivalIds, festivalDates, t) {
        val m = YearMonth.from(now)
        monthMarks(t, agenda, festivalIds, m.minusMonths(1)) + monthMarks(t, agenda, festivalIds, m) + monthMarks(t, agenda, festivalIds, m.plusMonths(1))
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 8.dp)) {
        if (state is HomeState.Welcome) {
            item { WelcomeHome(navigate) }
        } else {
            item {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TabTitle(state.title, Modifier.weight(1f), above = dayTitle(now))
                    CircleIconButton(Ic.SEARCH, "Search", { navigate(Route.Search) })
                }
            }

            item {
                Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp)) {
                    when (state) {
                        is HomeState.Welcome -> Unit
                        is HomeState.ToSend -> ToSendHero(state, now, todayCount, navigate) { sheet = now }
                        is HomeState.AllSent -> AllSentHero(state) { sheet = now }
                        is HomeState.FestivalToday -> FestivalTodayHero(state, nextAfterToday, now, navigate)
                        is HomeState.Quiet -> QuietHero(state, now, navigate)
                    }
                }
            }

            item {
                Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                    WeekStrip(marks = { marks[it].orEmpty() }, onDay = { sheet = it })
                }
            }

            if (stops.isNotEmpty() || missed.isNotEmpty()) item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionTitle("Kabu’s next stops", Modifier.weight(1f))
                    if (missed.isNotEmpty()) LinkText("${missed.size} missed", { navigate(Route.Missed) })
                }
            }

            itemsIndexed(
                stops,
                key = { i, stop -> when (stop) {
                    is Stop.Person -> "person-${stop.event.id}-$i"
                    is Stop.FestivalStop -> "festival-${stop.festival.id}-$i"
                } },
            ) { i, stop ->
                val d = stop.date
                val color = when (stop) {
                    is Stop.Person -> t.type(stop.event.type)
                    is Stop.FestivalStop -> c.festival
                }
                val title = when (stop) {
                    is Stop.Person -> rowTitle(stop.event)
                    is Stop.FestivalStop -> stop.festival.name
                }
                val subtitle = when (stop) {
                    is Stop.Person -> whatLine(stop.event, d)
                    is Stop.FestivalStop -> "Festival" + if (stop.festival.approximate) ", may shift by a day" else ""
                }
                val onClick: () -> Unit = {
                    when (stop) {
                        is Stop.Person -> navigate(Route.Event(stop.event.id))
                        is Stop.FestivalStop -> navigate(Route.Festivals)
                    }
                }
                StampRow(
                    stamp = "${d.dayOfMonth}",
                    caption = MONTHS[d.monthValue - 1].take(3),
                    color = color,
                    title = title,
                    subtitle = subtitle,
                    trailing = daysLeft(daysUntil(d, now)),
                    joinUp = i > 0,
                    joinDown = i < stops.lastIndex,
                    onClick = onClick,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            item { BackupNudge(events.size, navigate) }
        }
        item { NavSpacer() }
    }

    sheet?.let { DaySheet(it, onDismiss = { sheet = null }, navigate = navigate) }
}

// ---- Stops ----

private sealed interface Stop {
    val date: LocalDate
    data class Person(val event: MemoraEvent, override val date: LocalDate) : Stop
    data class FestivalStop(val festival: Festival, override val date: LocalDate) : Stop
}

/** Upcoming events after today and switched-on festivals in the next 30 days, merged by date, first 8. [withToday] adds today’s festivals, unless the panel above already names one. */
private fun stopsFor(agenda: Agenda, festivals: List<Festival>, now: LocalDate, withToday: Boolean): List<Stop> {
    val people = agenda.upcoming.filter { (_, d) -> d.isAfter(now) }.map { (e, d) -> Stop.Person(e, d) }
    val fests = festivals.mapNotNull { f ->
        val d = nextFestivalDate(f, now) ?: return@mapNotNull null
        if (daysUntil(d, now) in (if (withToday) 0 else 1)..30) Stop.FestivalStop(f, d) else null
    }
    fun name(s: Stop) = when (s) {
        is Stop.Person -> rowTitle(s.event)
        is Stop.FestivalStop -> s.festival.name
    }
    return (people + fests).sortedWith(compareBy({ it.date }, { if (it is Stop.Person) 0 else 1 }, { name(it) })).take(8)
}

// ---- Heroes ----

@Composable
private fun ToSendHero(state: HomeState.ToSend, now: LocalDate, todayCount: Int, navigate: (Route) -> Unit, openToday: () -> Unit) {
    val c = theme.c
    val largeText = LocalDensity.current.fontScale > 1.3f
    val panel = Modifier.fillMaxWidth().clip(Round.hero).background(c.sky)
        .clouds(c.cloud, Cloud(0.54f, 16.dp, 1f), Cloud(0.78f, 92.dp, 0.62f))
        .clickable(role = Role.Button) { navigate(Route.Event(state.event.id)) }
    if (largeText) Column(
        panel.padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Kabu(state.pose, 120.dp)
        ToSendDetails(state, now, todayCount, navigate, openToday, Modifier.fillMaxWidth())
    } else Row(
        panel.padding(start = 18.dp, top = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        ToSendDetails(state, now, todayCount, navigate, openToday, Modifier.weight(1f).padding(bottom = 18.dp))
        Kabu(state.pose, 175.dp)
    }
}

@Composable
private fun ToSendDetails(
    state: HomeState.ToSend,
    now: LocalDate,
    todayCount: Int,
    navigate: (Route) -> Unit,
    openToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = theme.c
    val e = state.event
    val label = when (e.type) {
        EventType.BIRTHDAY -> "Birthday today"
        EventType.ANNIVERSARY -> "Anniversary today"
        EventType.OTHER -> "${e.title?.ifBlank { null } ?: eventLabel(e)} today"
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
        Text(
            wishName(e, now), fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp,
            lineHeight = 34.sp, color = c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        if (isMilestone(e, now)) MilestoneTag("Milestone")
        PostButton("Write the ${e.type.sends}", { navigate(Route.Approve(e.id)) }, Modifier.fillMaxWidth())
        if (todayCount > 1) LinkText("See all $todayCount today", openToday)
    }
}

/** What the big hero line says for today's event: "Raghav turns 27", "Raghav & Meera, 10 years". */
private fun wishName(e: MemoraEvent, on: LocalDate): String {
    val name = displayName(e.name)
    val years = yearsOn(e, on)
    return when (e.type) {
        EventType.BIRTHDAY -> if (years != null) "$name turns\u00A0$years" else "$name’s birthday"
        EventType.ANNIVERSARY -> if (years != null) "$name, $years ${if (years == 1) "year" else "years"}" else name
        EventType.OTHER -> name
    }
}

private val SPACES = Regex("\\s+")

/** The first word of a name, keeping couples whole ("Raghav & Meera"). */
internal fun displayName(name: String): String {
    val trimmed = name.trim()
    if ('&' in trimmed) return trimmed
    return trimmed.split(SPACES).firstOrNull() ?: trimmed
}

@Composable
private fun AllSentHero(state: HomeState.AllSent, openToday: () -> Unit) {
    val c = theme.c
    HeroPanel(Cloud(0.06f, 18.dp, 0.85f), Cloud(0.68f, 74.dp, 1f)) {
        Kabu(state.pose, 190.dp)
        Text("All sent for today", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.ink, textAlign = TextAlign.Center)
        Text(if (state.neutral) "Nothing more to do today." else "Everyone has their wish.", fontSize = 15.sp, color = c.muted, textAlign = TextAlign.Center)
        LinkText("See today", openToday)
    }
}

@Composable
private fun FestivalTodayHero(state: HomeState.FestivalToday, next: Pair<MemoraEvent, LocalDate>?, now: LocalDate, navigate: (Route) -> Unit) {
    val c = theme.c
    HeroPanel(Cloud(0.06f, 18.dp, 0.85f), Cloud(0.68f, 82.dp, 1f)) {
        Kabu(state.pose, 190.dp)
        Text("No wishes to send today", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.ink, textAlign = TextAlign.Center)
        next?.let { NextLine(it, now, navigate) }
    }
}

@Composable
private fun QuietHero(state: HomeState.Quiet, now: LocalDate, navigate: (Route) -> Unit) {
    val c = theme.c
    HeroPanel(Cloud(0.06f, 18.dp, 0.85f), Cloud(0.68f, 82.dp, 1f)) {
        Kabu(KabuPose.QUIET, 190.dp)
        Text("Nothing to deliver", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.ink, textAlign = TextAlign.Center)
        state.next?.let { NextLine(it, now, navigate) }
    }
}

@Composable
private fun HeroPanel(vararg clouds: Cloud, content: @Composable ColumnScope.() -> Unit) {
    val c = theme.c
    Column(
        Modifier.fillMaxWidth().clip(Round.hero).background(c.sky).clouds(c.cloud, *clouds).padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun NextLine(next: Pair<MemoraEvent, LocalDate>, now: LocalDate, navigate: (Route) -> Unit) {
    val c = theme.c
    val (e, d) = next
    val n = daysUntil(d, now)
    val whenText = if (n == 1) "tomorrow" else "in\u00A0$n\u00A0days"
    Box(
        Modifier.heightIn(min = TOUCH).clip(Round.tile).clickable(role = Role.Button) { navigate(Route.Event(e.id)) }.padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("Next is ${rowTitle(e)}, $whenText", fontSize = 15.sp, lineHeight = 20.sp, color = c.muted, textAlign = TextAlign.Center)
    }
}

// ---- Welcome ----

@Composable
private fun WelcomeHome(navigate: (Route) -> Unit) {
    val c = theme.c
    DisposableEffect(c) {
        statusStrip = c.sky
        onDispose { statusStrip = null }
    }
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 400.dp).background(c.sky)
                .clouds(c.cloud, Cloud(0.05f, 36.dp, 1.1f), Cloud(0.58f, 150.dp, 1.35f))
                .statusBarsPadding(),
            contentAlignment = Alignment.BottomCenter,
        ) { Kabu(KabuPose.HELLO, 290.dp) }
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Hi, I’m Kabu", Modifier.fillMaxWidth().semantics { heading() }, fontFamily = DisplayFont,
                fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 40.sp, color = c.ink, textAlign = TextAlign.Center,
            )
            Text(
                "Tell me who matters to you. I’ll remember their days and have a wish ready to go.",
                Modifier.fillMaxWidth(), fontSize = 17.sp, lineHeight = 24.sp, color = c.muted, textAlign = TextAlign.Center,
            )
            PostButton("Add the first person", { navigate(Route.Edit()) }, Modifier.fillMaxWidth())
            PostButton("Bring in from contacts", { navigate(Route.Import) }, Modifier.fillMaxWidth(), look = Look.SOFT)
            Text("No account. Everything stays on this phone.", fontSize = 14.sp, lineHeight = 19.sp, color = c.muted, textAlign = TextAlign.Center)
            LinkText("I have a backup", { navigate(Route.Settings) })
        }
    }
}

// ---- Backup nudge ----

/** A backup older than this is worth a reminder, once there's enough in Memora to lose. */
private const val BACKUP_STALE_DAYS = 90L
private const val BACKUP_NUDGE_EVENTS = 5

/**
 * Memora keeps everything on this phone only, so a lost phone loses it all. A quiet line on
 * Home when there's no backup, or none for [BACKUP_STALE_DAYS] days, pointing to Settings.
 */
@Composable
private fun BackupNudge(eventCount: Int, navigate: (Route) -> Unit) {
    val last = Prefs.lastBackupAt.current
    val days = last?.let { java.time.Duration.ofMillis(System.currentTimeMillis() - it).toDays() }
    if (eventCount < BACKUP_NUDGE_EVENTS || (days != null && days < BACKUP_STALE_DAYS)) return
    val c = theme.c
    Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
        PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), gap = 0.dp) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LineIcon(Ic.SAVE, c.festival)
                Text(
                    if (days == null) "No backup yet. Everything is on this phone only."
                    else "Your last backup was ${days / 30} months ago.",
                    Modifier.weight(1f), fontSize = 14.sp, lineHeight = 19.sp, color = c.muted,
                )
                LinkText("Back up", { navigate(Route.Settings) })
            }
        }
    }
}
