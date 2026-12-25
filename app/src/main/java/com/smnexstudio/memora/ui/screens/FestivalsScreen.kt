package com.smnexstudio.memora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.logic.GoogleHolidays
import com.smnexstudio.memora.logic.Festival
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.availableFestivals
import com.smnexstudio.memora.logic.chosenCalendars
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.nextFestivalDate
import com.smnexstudio.memora.logic.shortDate
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.ui.CalendarsDialog
import com.smnexstudio.memora.ui.CardRow
import com.smnexstudio.memora.ui.Chevron
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.IconTap
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PaperSwitch
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.Stamp
import com.smnexstudio.memora.ui.SwitchRow
import com.smnexstudio.memora.ui.dayTitle
import com.smnexstudio.memora.ui.festivalVersion
import com.smnexstudio.memora.ui.theme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun FestivalsScreen(onBack: () -> Unit) {
    val c = theme.c
    val app = LocalContext.current.applicationContext
    val ids = Prefs.festivals.current
    val calendars = chosenCalendars(Prefs.calendars.current)
    val early = Prefs.festivalEarly.current
    val festivalDates = festivalVersion()
    val now = today()
    val festivals = remember(festivalDates) {
        availableFestivals().map { it to nextFestivalDate(it) }.sortedWith(compareBy(nullsLast()) { it.second })
    }
    val fetchedAt = Prefs.festivalFetchedAt.current
    var attempt by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var pickCalendars by remember { mutableStateOf(false) }

    // Download here too in case it failed at app start (e.g. offline). Tapping refresh skips the hourly retry limit.
    LaunchedEffect(attempt, calendars) {
        loading = true
        withContext(Dispatchers.IO) { if (GoogleHolidays.ensure(force = attempt > 0, refresh = refresh)) Reminders.syncAll(app) }
        refresh = false
        loading = false
    }

    fun setAll(on: Boolean) {
        val here = festivals.map { it.first.id }
        Prefs.festivals.set(if (on) (ids + here).distinct() else ids - here.toSet())
        thread { Reminders.syncAll(app) }
    }

    val nextFestival = festivals.firstOrNull { it.first.id in ids && it.second != null }?.let { it.first to it.second!! }
    val anyOn = festivals.any { it.first.id in ids }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Festivals", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (nextFestival != null) FestivalHero(nextFestival.first, nextFestival.second, now)
            else if (!anyOn && festivals.isNotEmpty()) FestivalPromptHero()

            if (festivals.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Remind me about", Modifier.weight(1f))
                    val allOn = festivals.all { it.first.id in ids }
                    LinkText(if (allOn) "All off" else "All on", { setAll(!allOn) })
                }
                PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 0.dp), gap = 0.dp) {
                    festivals.forEachIndexed { i, (f, next) ->
                        if (i > 0) Divider()
                        FestivalRow(f, next, f.id in ids, now) { on ->
                            Prefs.festivals.set(if (on) ids + f.id else ids - f.id)
                            thread { Reminders.syncAll(app) }
                        }
                    }
                }
            }

            PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp), gap = 0.dp) {
                CardRow(
                    "Holiday calendars",
                    calendars.joinToString(" and ") { it.name },
                    onClick = { pickCalendars = true },
                    trailing = { Chevron() },
                )
                Divider()
                SwitchRow("Also remind a week before", "On top of the morning-of reminder", early, { on ->
                    Prefs.festivalEarly.set(on)
                    thread { Reminders.syncAll(app) }
                })
                Divider()
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val years = GoogleHolidays.storedYears()
                    when {
                        loading -> CircularProgressIndicator(Modifier.size(18.dp), color = c.festival, strokeWidth = 2.dp)
                        festivals.isNotEmpty() -> LineIcon(Ic.CHECK, c.ok, size = 18)
                        else -> LineIcon(Ic.ALERT, c.stamp, size = 18)
                    }
                    Text(
                        when {
                            loading -> "Downloading from Google Calendar…"
                            festivals.isEmpty() -> "Couldn’t download festivals. Check your internet connection."
                            else -> "${years.joinToString(" and ")} dates downloaded from Google Calendar${fetchedAt?.let { ", ${whenText(it)}" } ?: ""}"
                        },
                        Modifier.weight(1f), fontSize = 14.sp, lineHeight = 19.sp, color = c.muted,
                    )
                    IconTap(Ic.REFRESH, "Download dates again", { refresh = true; attempt++ })
                }
            }

            if (festivals.isEmpty() && !loading) PostButton("Try again", { attempt++ }, Modifier.fillMaxWidth(), look = Look.SOFT)
        }
    }

    if (pickCalendars) CalendarsDialog { pickCalendars = false }
}

/** The line under a festival's name: "Today", "In 11 days", "Fri, 15 Jan 2027" or "Date not available yet". */
internal fun festivalLine(date: LocalDate?, today: LocalDate, approximate: Boolean): String {
    val base = if (date == null) "Date not available yet" else {
        val n = daysUntil(date, today)
        when {
            n == 0 -> "Today"
            n == 1 -> "Tomorrow"
            n in 2..60 -> "In $n days"
            else -> shortDate(date) + if (date.year != today.year) " ${date.year}" else ""
        }
    }
    return if (date != null && approximate) "$base, may shift by a day" else base
}

@Composable
private fun FestivalHero(f: Festival, date: LocalDate, now: LocalDate) {
    val c = theme.c
    val largeText = LocalDensity.current.fontScale > 1.3f
    val pose = if (f.name.contains("Diwali", ignoreCase = true) || f.name.contains("Deepavali", ignoreCase = true)) KabuPose.DIWALI
    else KabuPose.FESTIVAL
    val n = daysUntil(date, now)
    val title = "${f.name} ${when (n) {
        0 -> "today"
        1 -> "tomorrow"
        else -> "in $n days"
    }}"
    val dateLine = dayTitle(date) + if (f.approximate) ", may shift by a day" else ""
    val panel = Modifier.fillMaxWidth().clip(Round.hero).background(c.festivalBg)
    if (largeText) Column(
        panel.padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Kabu(pose, 110.dp)
        FestivalHeroText("Next festival", title, dateLine, Modifier.fillMaxWidth())
    } else Row(panel.padding(start = 18.dp, top = 16.dp, end = 8.dp), verticalAlignment = Alignment.Bottom) {
        FestivalHeroText("Next festival", title, dateLine, Modifier.weight(1f).padding(bottom = 18.dp))
        Kabu(pose, 150.dp)
    }
}

@Composable
private fun FestivalHeroText(label: String, title: String, dateLine: String, modifier: Modifier = Modifier) {
    val c = theme.c
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Text(label, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.festivalInk)
        Text(
            title, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 34.sp,
            color = c.festivalInk, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        Text(dateLine, fontSize = 15.sp, lineHeight = 20.sp, color = c.festivalInk)
    }
}

@Composable
private fun FestivalPromptHero() {
    val c = theme.c
    val largeText = LocalDensity.current.fontScale > 1.3f
    val panel = Modifier.fillMaxWidth().clip(Round.hero).background(c.festivalBg)
    if (largeText) Column(
        panel.padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Kabu(KabuPose.FESTIVAL, 110.dp)
        FestivalHeroText(
            "", "Which festivals shall I watch for?", "Switch on the ones you want a reminder about.", Modifier.fillMaxWidth(),
        )
    } else Row(panel.padding(start = 18.dp, top = 16.dp, end = 8.dp), verticalAlignment = Alignment.Bottom) {
        FestivalHeroText(
            "", "Which festivals shall I watch for?", "Switch on the ones you want a reminder about.",
            Modifier.weight(1f).padding(bottom = 18.dp),
        )
        Kabu(KabuPose.FESTIVAL, 150.dp)
    }
}

@Composable
private fun FestivalRow(f: Festival, next: LocalDate?, on: Boolean, now: LocalDate, onChange: (Boolean) -> Unit) {
    val c = theme.c
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp).toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Stamp(
            text = next?.dayOfMonth?.toString() ?: "?",
            color = if (on) c.festival else c.muted,
            caption = next?.let { MONTHS[it.monthValue - 1].take(3) },
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                f.name, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(festivalLine(next, now, f.approximate), fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
        }
        PaperSwitch(on, null)
    }
}

/** "today", "yesterday" or "on 3 October". */
private fun whenText(millis: Long): String {
    val d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (val n = -daysUntil(d)) {
        0 -> "today"
        1 -> "yesterday"
        else -> if (n < 7) "$n days ago" else "on ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
    }
}
