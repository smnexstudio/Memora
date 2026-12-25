package com.smnexstudio.memora.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.Channel
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.HistoryEntry
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.NoteKind
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.MILESTONE_OFFSET
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.eventLabel
import com.smnexstudio.memora.logic.isMilestone
import com.smnexstudio.memora.logic.longDate
import com.smnexstudio.memora.logic.lunarLabel
import com.smnexstudio.memora.logic.milestone
import com.smnexstudio.memora.logic.nextDate
import com.smnexstudio.memora.logic.offsetLabel
import com.smnexstudio.memora.logic.shortDate
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.logic.yearsOn
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.ui.Avatar
import com.smnexstudio.memora.ui.BodyFont
import com.smnexstudio.memora.ui.BoxField
import com.smnexstudio.memora.ui.ChoiceRow
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.FitRow
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.IconTap
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.calmFor
import com.smnexstudio.memora.ui.KabuSays
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.MilestoneTag
import com.smnexstudio.memora.ui.NoteField
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.RubberStamp
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.TOUCH
import com.smnexstudio.memora.ui.clock
import com.smnexstudio.memora.ui.historyVersion
import com.smnexstudio.memora.ui.theme
import java.time.LocalDate
import kotlin.concurrent.thread
import kotlinx.coroutines.delay

private val ACTION_LABEL = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp)

/**
 * The one line Kabu says beside the person, and the pose for it: what the day is,
 * then a quiet note if a wish already went out before.
 */
internal fun kabuLine(e: MemoraEvent, date: LocalDate, days: Int, lastSent: HistoryEntry?): Pair<AnnotatedString, KabuPose> {
    val n = yearsOn(e, date)
    val base = when {
        e.type == EventType.BIRTHDAY && n != null -> if (days == 0) "$n" else "Turns $n"
        e.type == EventType.ANNIVERSARY && n != null -> if (n == 1) "1 year" else "$n years"
        else -> eventLabel(e)
    }
    val first = when {
        days == 0 -> "$base today."
        days == 1 -> "$base tomorrow."
        else -> "$base in $days days."
    }
    var line = first
    if (lastSent != null && lastSent.channel != "skipped") {
        line += if (days == 0 && lastSent.year == date.year) {
            " You’ve sent this year’s ${e.type.sends}."
        } else {
            val how = when (lastSent.channel) {
                Channel.WHATSAPP.id -> "on WhatsApp"
                Channel.SMS.id -> "by SMS"
                Channel.EMAIL.id -> "by email"
                else -> "on ${Channel.from(lastSent.channel)?.label ?: lastSent.channel}"
            }
            " In ${lastSent.year} you sent a ${e.type.sends} $how."
        }
    }
    val text = buildAnnotatedString {
        append(line)
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), 0, first.length - 1)
    }
    val pose = when {
        days == 0 -> KabuPose.PARTY
        days <= 7 -> KabuPose.SOON
        else -> KabuPose.HELLO
    }
    return text to pose.calmFor(e.type)
}

@Composable
fun EventScreen(id: Long, onBack: () -> Unit, navigate: (Route) -> Unit) {
    val t = theme
    val c = t.c
    val context = LocalContext.current
    val events by Repo.events.collectAsState()
    val e = remember(events, id) { Repo.getEvent(id) }
    val changes = historyVersion()
    val history = remember(changes, id) { Repo.listHistory(id) }
    val notes = remember(changes, id) { Repo.listNotes(id) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showReminders by remember { mutableStateOf(false) }
    var noteKind by rememberSaveable { mutableStateOf(NoteKind.IDEA) }
    var noteText by rememberSaveable { mutableStateOf("") }
    var about by rememberSaveable(id) { mutableStateOf(e?.notes ?: "") }

    if (e == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    // Save "About" a moment after typing stops, and when leaving the screen.
    val saveAbout = {
        Repo.getEvent(id)?.let { cur ->
            val text = about.trim().ifEmpty { null }
            if (text != cur.notes) Repo.saveEvent(cur.copy(notes = text), id)
        }
    }
    LaunchedEffect(about) {
        delay(600)
        saveAbout()
    }
    DisposableEffect(Unit) { onDispose { saveAbout() } }

    val date = nextDate(e)
    val days = daysUntil(date)
    val big = isMilestone(e, date)
    val first = e.name.trim().split(Regex("\\s+|&")).firstOrNull()?.ifBlank { null } ?: e.name
    val offsets = if (big && MILESTONE_OFFSET !in e.offsets) listOf(MILESTONE_OFFSET) + e.offsets else e.offsets
    val lastSent = history.firstOrNull { it.channel != "skipped" }
    val kabu = kabuLine(e, date, days, lastSent)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTap(Ic.BACK, "Back", onBack)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.heightIn(min = TOUCH).clip(Round.pill).clickable(role = Role.Button) { navigate(Route.Edit(id = e.id)) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LineIcon(Ic.EDIT, c.ink, size = 18)
                Text("Edit", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ink)
            }
        }

        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(e.name, t.type(e.type), t.soft(e.type), size = 84.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        e.name, Modifier.semantics { heading() },
                        fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 34.sp, color = c.ink,
                    )
                    Text("${eventLabel(e)}, ${longDate(e.month, e.day, e.year)}", fontSize = 16.sp, lineHeight = 21.sp, color = c.muted)
                    lunarLabel(e)?.let { Text("Lunar: $it, next on ${shortDate(date).replace(' ', '\u00A0')}", fontSize = 14.sp, lineHeight = 19.sp, color = c.festival) }
                    milestone(e, date)?.let { m -> if (big) MilestoneTag(m.replaceFirstChar { it.uppercase() }) }
                }
            }

            FitRow(listOf("Wish", "Call", "Reminders"), ACTION_LABEL, side = 8.dp, gap = 8.dp) { i, modifier, stacked ->
                when (i) {
                    0 -> PostButton(
                        "Wish", { navigate(Route.Approve(e.id)) }, modifier,
                        look = Look.MAIN, height = 60.dp, icon = Ic.MAIL, stacked = !stacked, fontSize = 15,
                    )
                    1 -> PostButton(
                        "Call", {
                            e.phone?.let { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(it)}"))) }
                                ?: Toast.makeText(context, "No phone saved for ${e.name}.", Toast.LENGTH_SHORT).show()
                        }, modifier,
                        look = Look.SOFT, height = 60.dp, icon = Ic.PHONE, stacked = !stacked, fontSize = 15, enabled = e.phone != null,
                    )
                    else -> PostButton(
                        "Reminders", { showReminders = true }, modifier,
                        look = Look.SOFT, height = 60.dp, icon = Ic.BELL, stacked = !stacked, fontSize = 15,
                    )
                }
            }

            KabuSays(kabu.first, kabu.second)

            PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), gap = 4.dp) {
                Text("About $first", fontFamily = BodyFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = c.ink)
                NoteField(about, { about = it }, label = "About $first", placeholder = "Where you met, what they love, allergies…", minLines = 2)
            }

            PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), gap = 12.dp) {
                SectionTitle("Notes", size = 17)
                ChoiceRow(
                    listOf(NoteKind.IDEA to "Gift ideas", NoteKind.GIFT to "Given", NoteKind.NOTE to "Other"),
                    noteKind,
                ) { noteKind = it }
                val list = notes.filter { it.kind == noteKind }
                if (list.isEmpty()) Text(
                    when (noteKind) {
                        NoteKind.IDEA -> "No gift ideas yet."
                        NoteKind.GIFT -> "Nothing logged yet. Note what you gave, and next year you won’t repeat it."
                        NoteKind.NOTE -> "No other notes yet."
                    },
                    fontSize = 14.sp, color = c.muted,
                )
                list.forEachIndexed { i, n ->
                    if (i > 0) Divider()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (n.kind != NoteKind.NOTE) LineIcon(Ic.GIFT, c.festival, size = 20)
                        Text(n.text, Modifier.weight(1f), fontSize = 16.sp, lineHeight = 21.sp, color = c.ink)
                        if (n.kind == NoteKind.GIFT && n.year != null) Text(
                            "${n.year}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.muted,
                        )
                        IconTap(Ic.CLOSE, "Remove note", { Repo.deleteNote(n.id) }, color = c.muted, size = 16)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BoxField(
                        noteText, { noteText = it }, "New note", Modifier.weight(1f),
                        placeholder = when (noteKind) {
                            NoteKind.IDEA -> "Jot a gift idea"
                            NoteKind.GIFT -> "What you gave in ${today().year}"
                            NoteKind.NOTE -> "Anything to remember"
                        },
                        onCard = true,
                    )
                    PostButton("Add", {
                        if (noteText.isNotBlank()) {
                            Repo.addNote(e.id, noteKind, noteText.trim(), if (noteKind == NoteKind.GIFT) today().year else null)
                            noteText = ""
                        }
                    }, look = Look.SOFT, height = 52.dp, enabled = noteText.isNotBlank())
                }
            }

            PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 0.dp), gap = 0.dp) {
                InfoLine("Phone", e.phone ?: "Not saved", e.phone == null)
                Divider()
                InfoLine("Email", e.email ?: "Not saved", e.email == null)
                Divider()
                InfoLine(
                    "Reminders",
                    (listOf("On the day") + offsets.sortedDescending().map {
                        if (it == MILESTONE_OFFSET && big) "2 weeks (milestone)" else offsetLabel(it)
                    }).joinToString(", "),
                    false,
                )
                if (e.alert != null || e.remindAt != null) {
                    Divider()
                    InfoLine(
                        "How to remind",
                        listOfNotNull(e.alert?.label, e.remindAt?.let { clock(it / 60, it % 60) }).joinToString(", "),
                        false,
                    )
                }
            }

            if (history.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Wishes sent", size = 17)
                PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 0.dp), gap = 0.dp) {
                    history.forEachIndexed { i, h ->
                        if (i > 0) Divider()
                        val skipped = h.channel == "skipped"
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${h.year}", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 23.sp,
                                    color = if (skipped) c.muted else c.ink,
                                )
                                Text(
                                    if (skipped) "Not sent" else Channel.from(h.channel)?.label ?: h.channel,
                                    fontSize = 15.sp, lineHeight = 20.sp, color = c.muted,
                                )
                            }
                            RubberStamp(if (skipped) "Skipped" else "Sent", if (skipped) c.muted else c.ok)
                        }
                    }
                }
            }

            PostButton("Delete event", { confirmDelete = true }, Modifier.fillMaxWidth(), look = Look.DELETE)
            Spacer(Modifier.navigationBarsPadding().padding(bottom = 16.dp))
        }
    }

    val remindHour = e.remindAt?.div(60) ?: Prefs.reminderHour.get()
    val remindMinute = e.remindAt?.rem(60) ?: Prefs.reminderMinute.get()
    if (showReminders) AlertDialog(
        onDismissRequest = { showReminders = false },
        containerColor = c.paper,
        title = { Text("Reminders at ${clock(remindHour, remindMinute)}", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                (offsets.sortedDescending().map { o -> (if (o == MILESTONE_OFFSET && big) "2 weeks before, milestone" else "${offsetLabel(o)} before") to date.minusDays(o.toLong()) } +
                    ("On the day, review and send" to date)).forEach { (label, d) ->
                    val done = daysUntil(d) < 0
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), fontSize = 15.sp, color = if (done) c.muted else c.ink, textDecoration = if (done) TextDecoration.LineThrough else null)
                        Text(shortDate(d), fontSize = 13.sp, color = c.muted)
                    }
                }
                Text(remindHint(e.alert, Prefs.alertStyle.get()), fontSize = 13.sp, lineHeight = 18.sp, color = c.muted)
                LinkText("Change reminders", { showReminders = false; navigate(Route.Edit(id = e.id)) })
            }
        },
        confirmButton = { TextButton({ showReminders = false }) { Text("Done", fontWeight = FontWeight.Bold, color = c.ink) } },
    )

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        containerColor = c.paper,
        title = { Text("Delete event?", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, color = c.ink) },
        text = { Text("${e.name}’s reminders, notes and history will be removed.", color = c.muted) },
        confirmButton = {
            TextButton({
                confirmDelete = false
                val app = context.applicationContext
                Reminders.cancelEvent(app, e.id)
                Repo.deleteEvent(e.id)
                thread { Reminders.syncAll(app) }
                onBack()
            }) { Text("Delete", color = c.stamp, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel", color = c.muted) } },
    )
}

@Composable
private fun InfoLine(label: String, value: String, faint: Boolean) {
    val c = theme.c
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, fontSize = 16.sp, lineHeight = 21.sp, color = c.muted)
        Text(
            value, Modifier.weight(1f),
            fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp,
            color = if (faint) c.faint else c.ink, textAlign = TextAlign.End,
        )
    }
}
