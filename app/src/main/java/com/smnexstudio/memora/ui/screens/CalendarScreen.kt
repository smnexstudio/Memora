package com.smnexstudio.memora.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.availableFestivals
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.festivalDate
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.logic.yearsOn
import com.smnexstudio.memora.ui.CircleIconButton
import com.smnexstudio.memora.ui.FestivalLine
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.MonthGrid
import com.smnexstudio.memora.ui.NavSpacer
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.RubberStamp
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.StampRow
import com.smnexstudio.memora.ui.TabTitle
import com.smnexstudio.memora.ui.ToggleChip
import com.smnexstudio.memora.ui.dayTitle
import com.smnexstudio.memora.ui.festivalVersion
import com.smnexstudio.memora.ui.monthMarks
import com.smnexstudio.memora.ui.rememberAgenda
import com.smnexstudio.memora.ui.rowTitle
import com.smnexstudio.memora.ui.theme
import com.smnexstudio.memora.ui.whatLine
import java.time.LocalDate
import java.time.YearMonth

private enum class Show(val label: String) { ALL("Everything"), PEOPLE("People"), FESTIVALS("Festivals") }

@Composable
fun CalendarScreen(navigate: (Route) -> Unit) {
    val t = theme
    val c = t.c
    val agenda = rememberAgenda()
    val festivalIds = Prefs.festivals.current
    val festivalDates = festivalVersion()
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf<LocalDate?>(today()) }
    var show by rememberSaveable { mutableStateOf(Show.ALL) }
    val showKabu = LocalDensity.current.fontScale <= 1.3f

    val marks = remember(agenda, festivalIds, festivalDates, month, show, t) {
        monthMarks(t, agenda, festivalIds, month, people = show != Show.FESTIVALS, festivals = show != Show.PEOPLE)
    }
    val day = selected
    val dayEvents = if (day == null || show == Show.FESTIVALS) emptyList() else agenda.on(day)
    val dayFestivals = remember(festivalIds, festivalDates, day, show) {
        if (day == null || show == Show.PEOPLE) emptyList()
        else availableFestivals().filter { it.id in festivalIds && festivalDate(it, day.year) == day }
    }
    val monthTitle = "${MONTHS[month.monthValue - 1]} ${month.year}"

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TabTitle(monthTitle, Modifier.weight(1f))
            CircleIconButton(Ic.LEFT, "Previous month", { month = month.minusMonths(1); selected = null })
            CircleIconButton(Ic.RIGHT, "Next month", { month = month.plusMonths(1); selected = null })
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().padding(end = if (showKabu) 72.dp else 0.dp)
                    .horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Show.entries.forEach { s -> ToggleChip(s.label, show == s, { show = s }) }
                if (month != YearMonth.now()) ToggleChip("Back to today", false, { month = YearMonth.now(); selected = today() })
            }
            Box(Modifier.padding(top = 68.dp)) {
                MonthGrid(month, marks, selected) { d ->
                    if (YearMonth.from(d) != month) month = YearMonth.from(d)
                    selected = d
                }
            }
            if (showKabu) Kabu(
                KabuPose.PERCH, 82.dp,
                Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-13).dp),
            )
        }

        if (day != null) {
            val isToday = daysUntil(day) == 0
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(dayTitle(day), Modifier.weight(1f), size = 20)
                    LinkText(
                        "Add", { navigate(Route.Edit.on(day)) },
                        Modifier.semantics { contentDescription = "Add event on this day" },
                    )
                }
                if (dayEvents.isEmpty() && dayFestivals.isEmpty()) {
                    Text("Nothing on this day.", fontSize = 15.sp, color = c.muted)
                } else {
                    if (dayEvents.isNotEmpty()) Column {
                        dayEvents.forEachIndexed { i, e ->
                            val sent = e.lastSentYear == day.year && daysUntil(day) <= 0
                            val years = yearsOn(e, day)
                            val (stamp, caption) = when {
                                e.type == EventType.BIRTHDAY && years != null -> years.toString() to "turns"
                                e.type == EventType.ANNIVERSARY && years != null -> years.toString() to if (years == 1) "year" else "years"
                                else -> day.dayOfMonth.toString() to MONTHS[day.monthValue - 1].take(3)
                            }
                            StampRow(
                                stamp = stamp, color = t.type(e.type), title = rowTitle(e),
                                subtitle = whatLine(e, day) + if (isToday && !sent) ", wish not sent yet" else "",
                                onClick = { navigate(Route.Event(e.id)) },
                                caption = caption,
                                trailing = if (isToday && !sent) "Today" else null,
                                joinUp = i > 0,
                                joinDown = i < dayEvents.lastIndex,
                                badge = if (sent) ({ RubberStamp("Sent", c.ok) }) else null,
                            )
                        }
                    }
                    if (dayFestivals.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        dayFestivals.forEach { FestivalLine(it) }
                    }
                }
            }
        }
        NavSpacer()
    }
}
