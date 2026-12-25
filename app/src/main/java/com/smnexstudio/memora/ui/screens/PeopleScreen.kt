package com.smnexstudio.memora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.ui.Avatar
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.NavSpacer
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.TabTitle
import com.smnexstudio.memora.ui.ToggleChip
import com.smnexstudio.memora.ui.rememberAgenda
import com.smnexstudio.memora.ui.rowTitle
import com.smnexstudio.memora.ui.theme
import com.smnexstudio.memora.ui.whatLine
import java.time.LocalDate
import java.time.YearMonth

/**
 * Sorts and groups the people list. Soonest shows This month, Next month and Later; A to Z
 * groups by the name's first letter, with digits and symbols under # at the end.
 */
internal fun peopleGroups(
    rows: List<Pair<MemoraEvent, LocalDate>>,
    soonest: Boolean,
    today: LocalDate,
): List<Pair<String, List<Pair<MemoraEvent, LocalDate>>>> {
    if (soonest) {
        val sorted = rows.sortedWith(compareBy({ it.second }, { it.first.name }))
        val thisMonth = YearMonth.from(today)
        val nextMonth = thisMonth.plusMonths(1)
        val buckets = linkedMapOf(
            "This month" to mutableListOf<Pair<MemoraEvent, LocalDate>>(),
            "Next month" to mutableListOf(),
            "Later" to mutableListOf(),
        )
        sorted.forEach { row ->
            val key = when (YearMonth.from(row.second)) {
                thisMonth -> "This month"
                nextMonth -> "Next month"
                else -> "Later"
            }
            buckets.getValue(key) += row
        }
        return buckets.filterValues { it.isNotEmpty() }.toList()
    }
    val sorted = rows.sortedBy { it.first.name.lowercase() }
    val grouped = linkedMapOf<String, MutableList<Pair<MemoraEvent, LocalDate>>>()
    sorted.forEach { row ->
        val first = row.first.name.trim().firstOrNull()
        val key = if (first != null && first.isLetter()) first.uppercaseChar().toString() else "#"
        grouped.getOrPut(key) { mutableListOf() } += row
    }
    val out = mutableListOf<Pair<String, List<Pair<MemoraEvent, LocalDate>>>>()
    grouped.keys.filter { it != "#" }.sorted().forEach { out += it to grouped.getValue(it) }
    grouped["#"]?.let { out += "#" to it }
    return out
}

@Composable
fun PeopleScreen(navigate: (Route) -> Unit) {
    val t = theme
    val c = t.c
    val agenda = rememberAgenda()
    val events = agenda.events
    var soonest by rememberSaveable { mutableStateOf(true) }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    val bigText = LocalDensity.current.fontScale > 1.3f

    val rows = remember(agenda, type) {
        agenda.upcoming.filter { type == null || it.first.type.id == type }
    }
    val groups = remember(rows, soonest, agenda.today) { peopleGroups(rows, soonest, agenda.today) }
    val people = events.map { it.name.trim().lowercase() }.distinct().size

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 8.dp)) {
        item {
            val headerModifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)
            if (bigText) Column(headerModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TabTitle("People", below = countLine(people, events.size))
                PostButton("From contacts", { navigate(Route.Import) }, look = Look.SOFT, height = 48.dp, fontSize = 15)
            } else Row(
                headerModifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TabTitle("People", Modifier.weight(1f), below = countLine(people, events.size))
                PostButton("From contacts", { navigate(Route.Import) }, look = Look.SOFT, height = 48.dp, fontSize = 15)
            }
        }
        item {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).fillMaxWidth().heightIn(min = 52.dp).clip(Round.pill)
                    .background(c.paper).clickable(role = Role.Button) { navigate(Route.Search) }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LineIcon(Ic.SEARCH, c.muted, size = 20)
                Text("Names, notes, phone", fontSize = 15.sp, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ToggleChip("Soonest", soonest, { soonest = true })
                ToggleChip("A to Z", !soonest, { soonest = false })
                ToggleChip("Birthdays", type == EventType.BIRTHDAY.id, { type = if (type == EventType.BIRTHDAY.id) null else EventType.BIRTHDAY.id }, dot = t.type(EventType.BIRTHDAY))
                ToggleChip("Anniversaries", type == EventType.ANNIVERSARY.id, { type = if (type == EventType.ANNIVERSARY.id) null else EventType.ANNIVERSARY.id }, dot = t.type(EventType.ANNIVERSARY))
                ToggleChip("Other", type == EventType.OTHER.id, { type = if (type == EventType.OTHER.id) null else EventType.OTHER.id }, dot = t.type(EventType.OTHER))
            }
        }
        if (events.isEmpty()) item {
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Kabu(KabuPose.HELLO, 150.dp)
                Text("No one here yet", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.ink)
                Text(
                    "Add a birthday, or bring in the ones saved in your contacts.",
                    fontSize = 15.sp, lineHeight = 22.sp, color = c.muted, textAlign = TextAlign.Center,
                )
                PostButton("Add someone", { navigate(Route.Edit()) }, Modifier.fillMaxWidth())
                PostButton("Bring in from contacts", { navigate(Route.Import) }, Modifier.fillMaxWidth(), look = Look.SOFT)
            }
        } else if (rows.isEmpty()) item {
            Text(
                when (type) {
                    EventType.BIRTHDAY.id -> "No birthdays yet."
                    EventType.ANNIVERSARY.id -> "No anniversaries yet."
                    else -> "No other events yet."
                },
                Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), fontSize = 15.sp, color = c.muted,
            )
        } else {
            groups.forEach { (label, list) ->
                item(key = "group-$label") {
                    SectionTitle(label, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp))
                }
                list.forEachIndexed { i, (e, d) ->
                    item(key = "event-${e.id}") {
                        PersonRow(
                            e = e, d = d, first = i == 0, last = i == list.lastIndex,
                            modifier = Modifier.padding(horizontal = 20.dp),
                            onClick = { navigate(Route.Event(e.id)) },
                        )
                    }
                }
            }
        }
        item { NavSpacer() }
    }
}

private fun countLine(people: Int, dates: Int) =
    "$people ${if (people == 1) "person" else "people"}, $dates date${if (dates == 1) "" else "s"} to remember"

/** One person inside a group's card, with rounded corners only at the card's ends. */
@Composable
private fun PersonRow(e: MemoraEvent, d: LocalDate, first: Boolean, last: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t = theme
    val c = t.c
    val shape = RoundedCornerShape(
        topStart = if (first) 24.dp else 0.dp,
        topEnd = if (first) 24.dp else 0.dp,
        bottomStart = if (last) 24.dp else 0.dp,
        bottomEnd = if (last) 24.dp else 0.dp,
    )
    Column(modifier.fillMaxWidth().clip(shape).background(c.paper)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 68.dp).clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(e.name, t.type(e.type), t.soft(e.type), size = 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    rowTitle(e), fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink,
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    whatLine(e, d) + if (e.year == null && e.type == EventType.BIRTHDAY) ", year unknown" else "",
                    fontSize = 15.sp, lineHeight = 20.sp, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            val n = daysUntil(d)
            Text(
                when (n) {
                    0 -> "Today"
                    1 -> "Tomorrow"
                    else -> "${d.dayOfMonth} ${MONTHS[d.monthValue - 1].take(3)}"
                },
                fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.ink,
                maxLines = 1, softWrap = false,
            )
        }
        if (!last) Divider(Modifier.padding(horizontal = 16.dp))
    }
}
