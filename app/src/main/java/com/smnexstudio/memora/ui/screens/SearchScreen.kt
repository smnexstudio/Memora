package com.smnexstudio.memora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.NoteKind
import com.smnexstudio.memora.data.PersonNote
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.ui.Avatar
import com.smnexstudio.memora.ui.BoxField
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.IconTap
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.ToggleChip
import com.smnexstudio.memora.ui.historyVersion
import com.smnexstudio.memora.ui.rememberAgenda
import com.smnexstudio.memora.ui.rowTitle
import com.smnexstudio.memora.ui.theme
import java.time.LocalDate

private val NUMBER_WORDS = listOf("No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

private fun resultTitle(n: Int) = when (n) {
    0 -> "No results"
    1 -> "One result"
    else -> "${NUMBER_WORDS.getOrNull(n) ?: n} results"
}

/** Search names, notes, gifts, phone and email, with each result's reason underneath. */
@Composable
fun SearchScreen(onBack: () -> Unit, navigate: (Route) -> Unit) {
    val t = theme
    val c = t.c
    val agenda = rememberAgenda()
    val events = agenda.events
    val history = historyVersion()
    val notes = remember(history) { Repo.allNotes().groupBy { it.eventId } }
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val q = query.trim().lowercase()
    // Each hit carries where it matched, to show under the result.
    val hits = remember(events, notes, q) {
        if (q.isEmpty()) emptyList() else events.mapNotNull { e -> whyMatch(e, notes[e.id].orEmpty(), q)?.let { e to it } }
    }
    val shown = hits.filter { type == null || it.first.type.id == type }.map { (e, why) -> Triple(e, agenda.next(e), why) }.sortedBy { it.second }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTap(Ic.BACK, "Back", onBack)
            BoxField(
                query, { query = it }, "Search", Modifier.weight(1f).focusRequester(focus),
                placeholder = "Names, notes, phone", leading = Ic.SEARCH,
                trailing = { if (query.isNotEmpty()) IconTap(Ic.CLOSE, "Clear search", { query = "" }, color = c.muted, size = 16) },
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToggleChip(if (q.isEmpty()) "All" else "All ${hits.size}", type == null, { type = null })
            EventType.entries.forEach { et ->
                ToggleChip(et.label, type == et.id, { type = if (type == et.id) null else et.id }, dot = t.type(et))
            }
        }
        if (q.isNotEmpty()) {
            SectionTitle(resultTitle(shown.size), Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp))
        }
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding()) {
            if (q.isEmpty() || shown.isEmpty()) {
                item {
                    Column(
                        Modifier.fillParentMaxSize().padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    ) {
                        Kabu(KabuPose.PERCH, 120.dp)
                        Text(
                            if (q.isEmpty()) "I look through names, notes, gifts, phone and email."
                            else "Nothing for “${query.trim()}”. I look through names, notes, gifts, phone and email.",
                            fontSize = 15.sp, lineHeight = 21.sp, color = c.muted, textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                itemsIndexed(shown, key = { _, it -> it.first.id }) { i, (e, d, why) ->
                    SearchRow(
                        e = e, d = d, why = why, q = q, first = i == 0, last = i == shown.lastIndex,
                        modifier = Modifier.padding(horizontal = 20.dp),
                        onClick = { navigate(Route.Event(e.id)) },
                    )
                }
            }
        }
    }
}

/** One search result inside the single white card, rounded only at the card's ends. */
@Composable
private fun SearchRow(
    e: MemoraEvent,
    d: LocalDate,
    why: String,
    q: String,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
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
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                val reason = buildAnnotatedString {
                    append(why)
                    boldRanges(why, q).forEach { range ->
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
                    }
                }
                Text(reason, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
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

/** Where [q] appears in the event, or null if it doesn't. */
internal fun whyMatch(e: MemoraEvent, notes: List<PersonNote>, q: String): String? {
    val needle = q.trim().lowercase()
    if (needle.isEmpty()) return null
    fun has(s: String?) = s?.lowercase()?.contains(needle) == true
    fun snippet(s: String): String {
        val i = s.lowercase().indexOf(needle)
        val from = (i - 20).coerceAtLeast(0)
        val to = (i + needle.length + 20).coerceAtMost(s.length)
        return (if (from > 0) "…" else "") + s.substring(from, to) + if (to < s.length) "…" else ""
    }
    return when {
        has(e.name) -> "Matched name"
        has(e.title) -> "Matched event name"
        has(e.notes) -> "In notes: “${snippet(e.notes!!)}”"
        else -> notes.firstOrNull { has(it.text) }?.let { n ->
            val label = when (n.kind) {
                NoteKind.IDEA -> "In gift ideas"
                NoteKind.GIFT -> "In gifts given"
                NoteKind.NOTE -> "In notes"
            }
            "$label: “${snippet(n.text)}”"
        } ?: when {
            has(e.phone) || (needle.any(Char::isDigit) && e.phone?.filter(Char::isDigit)?.contains(needle.filter(Char::isDigit)) == true) ->
                "Phone: ${e.phone}"
            has(e.email) -> "Email: ${e.email}"
            has(e.type.label) -> "Matched ${e.type.label.lowercase()}"
            else -> null
        }
    }
}

/** Every stretch of a reason line where [q] appears, ignoring case: only in what was found, not in the label before it. */
internal fun boldRanges(text: String, q: String): List<IntRange> {
    val label = text.indexOf(": ")
    if (q.isEmpty() || label < 0) return emptyList()
    val out = mutableListOf<IntRange>()
    var at = label + 2
    while (at <= text.length - q.length) {
        val i = text.indexOf(q, at, ignoreCase = true)
        if (i < 0) break
        out += i until i + q.length
        at = i + q.length
    }
    return out
}
