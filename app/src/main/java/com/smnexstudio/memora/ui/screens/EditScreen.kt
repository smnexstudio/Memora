package com.smnexstudio.memora.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.OFFSET_OPTIONS
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.Lunar
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.Templates
import com.smnexstudio.memora.logic.fillMessage
import com.smnexstudio.memora.logic.hasPlaceholders
import com.smnexstudio.memora.logic.nextDate
import com.smnexstudio.memora.logic.nextOccurrence
import com.smnexstudio.memora.logic.shortDate
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.reminders.AlertStyle
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.ui.BottomBar
import com.smnexstudio.memora.ui.BodyFont
import com.smnexstudio.memora.ui.ContactSuggestions
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.FitRow
import com.smnexstudio.memora.ui.HandFont
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.KabuSays
import com.smnexstudio.memora.ui.KeepInView
import com.smnexstudio.memora.ui.LabelField
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.ReadyWishesSheet
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.SwitchRow
import com.smnexstudio.memora.ui.TOUCH
import com.smnexstudio.memora.ui.ToggleChip
import com.smnexstudio.memora.ui.TryReminderButton
import com.smnexstudio.memora.ui.TimeSheet
import com.smnexstudio.memora.ui.choice
import com.smnexstudio.memora.ui.clock
import com.smnexstudio.memora.ui.panel
import com.smnexstudio.memora.ui.theme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.concurrent.thread

private val PLACEHOLDER_CHIPS = listOf("{name}", "{first}", "{age}", "{ordinal}")

/** What the choice under "How to remind" means; [usual] is the one in Settings. */
internal fun remindHint(alert: AlertStyle?, usual: AlertStyle): String {
    val style = alert ?: usual
    return style.hint + if (style.rings) " Early reminders stay as notifications." else ""
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(editingId: Long?, initialDate: LocalDate?, onBack: () -> Unit, navigate: (Route) -> Unit) {
    val t = theme
    val c = t.c
    val context = LocalContext.current
    val existing = remember(editingId) { editingId?.let { Repo.getEvent(it) } }
    val largeText = LocalDensity.current.fontScale > 1.3f

    var type by rememberSaveable { mutableStateOf(existing?.type ?: EventType.BIRTHDAY) }
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var title by rememberSaveable { mutableStateOf(existing?.title ?: "") }
    var month by rememberSaveable { mutableStateOf(existing?.month ?: initialDate?.monthValue) }
    var day by rememberSaveable { mutableStateOf(existing?.day ?: initialDate?.dayOfMonth) }
    var yearText by rememberSaveable { mutableStateOf(existing?.year?.toString() ?: "") }
    var noYear by rememberSaveable { mutableStateOf(existing != null && existing.year == null) }
    var phone by rememberSaveable { mutableStateOf(existing?.phone ?: "") }
    var email by rememberSaveable { mutableStateOf(existing?.email ?: "") }
    var messageEdited by rememberSaveable { mutableStateOf(existing != null) }
    var message by remember { mutableStateOf(TextFieldValue(existing?.message ?: "")) }
    var offsets by rememberSaveable { mutableStateOf(existing?.offsets ?: Prefs.defaultOffsets.get()) }
    var alert by rememberSaveable { mutableStateOf(existing?.alert) }
    var remindAt by rememberSaveable { mutableStateOf(existing?.remindAt) }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState().value
    val fullScreenOk = remember(resumed) { Reminders.canShowFullScreen(context) }
    var pickTime by remember { mutableStateOf(false) }
    var lunar by rememberSaveable { mutableStateOf(existing?.lunar ?: false) }
    var showPicker by remember { mutableStateOf(false) }
    var showWishes by remember { mutableStateOf(false) }
    var contactsVersion by remember { mutableIntStateOf(0) }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { contactsVersion++ }

    val remindHour = remindAt?.div(60) ?: Prefs.reminderHour.get()
    val remindMinute = remindAt?.rem(60) ?: Prefs.reminderMinute.get()
    val year = yearText.trim().toIntOrNull()?.takeIf { it in 1801..today().year + 1 }
    val hasYear = !noYear && year != null
    // The suggested message follows the type until the user writes their own.
    val shown = if (messageEdited) message else TextFieldValue(Templates.default(type, hasYear))
    val nextOn = if (month != null && day != null) nextOccurrence(month!!, day!!) else today() // close enough for a preview
    val preview = { text: String -> fillMessage(text, name.trim().ifEmpty { "Ravi" }, if (noYear) null else year, nextOn) }
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun save() {
        when {
            name.isBlank() -> return toast("Enter who this event is for.")
            type == EventType.OTHER && title.isBlank() -> return toast("Add an event name, e.g. Housewarming.")
            month == null || day == null -> return toast("Choose the date of the event.")
            !noYear && yearText.isNotBlank() && year == null -> return toast("Check the year, or switch on “I don’t know the year”.")
            shown.text.isBlank() -> return toast("Write the wishes you want to send.")
        }
        val e = MemoraEvent(
            id = editingId ?: 0, type = type, name = name.trim(),
            title = if (type == EventType.OTHER) title.trim() else null,
            month = month!!, day = day!!, year = if (noYear) null else year,
            phone = phone.trim().ifEmpty { null }, email = email.trim().ifEmpty { null },
            message = shown.text.trim(), offsets = offsets, notes = existing?.notes,
            contactId = existing?.contactId, lastSentYear = existing?.lastSentYear,
            lunar = lunar && hasYear, sendVia = existing?.sendVia,
            alert = alert, remindAt = remindAt,
        )
        val id = Repo.saveEvent(e, editingId)
        val app = context.applicationContext
        thread { Reminders.syncAll(app) }
        onBack()
        if (editingId == null) navigate(Route.Event(id))
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(if (editingId != null) "Edit event" else "New event", onBack, close = true) {
            if (editingId == null && !largeText) PostButton("From contacts", { navigate(Route.Import) }, look = Look.SOFT, height = 48.dp, fontSize = 15)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (editingId == null && largeText) PostButton(
                "From contacts", { navigate(Route.Import) }, Modifier.fillMaxWidth(),
                look = Look.SOFT, height = 48.dp, fontSize = 15,
            )
            if (editingId == null) KabuSays("Who should I remember?", KabuPose.SOON, height = 92.dp)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("What are we remembering?", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = c.ink)
                val kinds = listOf(
                    Triple(EventType.BIRTHDAY, "Birthday", Ic.GIFT),
                    Triple(EventType.ANNIVERSARY, "Anniversary", Ic.RINGS),
                    Triple(EventType.OTHER, "Other", Ic.STAR),
                )
                val style = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp)
                FitRow(kinds.map { it.second }, style, side = 6.dp) { i, modifier, stacked ->
                    val (et, label, icon) = kinds[i]
                    val on = type == et
                    val tile = modifier.heightIn(min = if (stacked) 56.dp else 76.dp).choice(on, c)
                        .clickable(role = Role.RadioButton) { type = et }.semantics { selected = on }
                    val content: @Composable () -> Unit = {
                        LineIcon(icon, if (on) c.stampDeep else c.ink, size = 20)
                        Text(label, style = style, color = if (on) c.stampDeep else c.ink)
                    }
                    if (stacked) Row(tile.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { content() }
                    else Column(tile, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) { content() }
                }
                if (type == EventType.OTHER) Text("Other asks for an event name too, like Housewarming.", fontSize = 13.sp, color = c.muted)
            }

            KeepInView {
                LabelField(
                    if (type == EventType.ANNIVERSARY) "Names" else "Name", name, { name = it },
                    placeholder = if (type == EventType.ANNIVERSARY) "Priya & Arjun" else "Ravi Kumar",
                )
                ContactSuggestions(
                    name = name, phone = phone, accessVersion = contactsVersion,
                    onRequestAccess = { contactsPermission.launch(Manifest.permission.READ_CONTACTS) },
                    onPick = { m, number ->
                        number?.let { phone = it.value }
                        if (m.email != null && email.isBlank()) email = m.email.value
                    },
                )
            }
            if (type == EventType.OTHER) LabelField("Event name", title, { title = it }, placeholder = "Housewarming, Remembrance…")

            PaperCard(padding = PaddingValues(horizontal = 18.dp, vertical = 4.dp), gap = 0.dp) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button) { showPicker = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val hasDate = month != null && day != null
                    Text("Date", Modifier.weight(1f), fontSize = 16.sp, color = c.muted)
                    Text(
                        if (hasDate) "$day ${MONTHS[month!! - 1]}" else "Choose",
                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        color = if (hasDate) c.ink else c.stampDeep,
                    )
                }
                Divider()
                if (!noYear) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 54.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Year", Modifier.weight(1f), fontSize = 16.sp, color = c.muted)
                        BasicTextField(
                            value = yearText,
                            onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = c.ink, textAlign = TextAlign.End),
                            cursorBrush = SolidColor(c.stamp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.widthIn(min = 72.dp, max = 140.dp).semantics { contentDescription = "Year" },
                            decorationBox = { inner ->
                                Box(Modifier.heightIn(min = TOUCH), contentAlignment = Alignment.CenterEnd) {
                                    if (yearText.isEmpty()) Text("1990", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.faint)
                                    inner()
                                }
                            },
                        )
                    }
                    Divider()
                }
                SwitchRow("I don’t know the year", null, noYear, { noYear = it })
                Divider()
                SwitchRow(
                    "Follow the Hindu lunar date",
                    if (hasYear) "Repeats on the same tithi each year" else "Needs the year",
                    lunar && hasYear, { lunar = it }, enabled = hasYear,
                )
                if (lunar && hasYear && month != null && day != null) {
                    val original = runCatching { LocalDate.of(year!!, month!!, day!!) }.getOrNull()
                    if (original != null) {
                        val probe = MemoraEvent(0, type, name, null, month!!, day!!, year, null, null, "", emptyList(), null, null, null, lunar = true)
                        Text(
                            "${Lunar.describe(Lunar.dayOf(original))}, next on ${shortDate(nextDate(probe))}",
                            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp).panel(c.festivalBg, c.festival)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            fontSize = 15.sp, lineHeight = 20.sp, color = c.festivalInk,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remind me early, up to two", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = c.ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OFFSET_OPTIONS.forEach { (days, label) ->
                        val on = days in offsets
                        ToggleChip(label, on, {
                            offsets = when {
                                on && offsets.size > 1 -> offsets - days
                                !on && offsets.size < 2 -> (offsets + days).sortedDescending()
                                else -> offsets
                            }
                        }, enabled = on || offsets.size < 2, height = 48.dp)
                    }
                }
                Text("You’ll always get a reminder on the day too.", fontSize = 13.sp, color = c.muted)
            }

            PaperCard(padding = PaddingValues(horizontal = 18.dp, vertical = 4.dp), gap = 0.dp) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button) { pickTime = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Reminder time", Modifier.weight(1f), fontSize = 16.sp, color = c.muted)
                    Text(clock(remindHour, remindMinute), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
                }
                if (remindAt != null) LinkText("Use the usual time, ${clock(Prefs.reminderHour.get(), Prefs.reminderMinute.get())}", { remindAt = null })
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("How to remind", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
                    TryReminderButton(alert ?: Prefs.alertStyle.get(), type)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf<AlertStyle?>(null) + AlertStyle.entries).forEach { style ->
                        ToggleChip(style?.label ?: "As in Settings", alert == style, { alert = style }, height = 48.dp)
                    }
                }
                Text(remindHint(alert, Prefs.alertStyle.get()), fontSize = 13.sp, lineHeight = 18.sp, color = c.muted)
                if ((alert ?: Prefs.alertStyle.get()).rings && !fullScreenOk) LinkText("Allow alarms to fill the screen", { Reminders.openFullScreenSettings(context) })
            }

            PaperCard(gap = 12.dp) {
                SectionTitle("Their wish", size = 17)
                BasicTextField(
                    value = shown,
                    onValueChange = { message = it; messageEdited = true },
                    textStyle = TextStyle(fontFamily = HandFont, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 30.sp, color = c.ink),
                    cursorBrush = SolidColor(c.stamp), minLines = 3,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Your message" },
                )
                if (hasPlaceholders(shown.text)) Text("Preview: ${preview(shown.text)}", fontSize = 13.sp, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PLACEHOLDER_CHIPS.forEach { token ->
                        Box(
                            Modifier.heightIn(min = TOUCH).clip(Round.pill).background(c.paperAlt).clickable(role = Role.Button) {
                                val v = shown
                                val s = v.selection.start.coerceIn(0, v.text.length)
                                val e = v.selection.end.coerceIn(s, v.text.length)
                                val text = v.text.substring(0, s) + token + v.text.substring(e)
                                message = TextFieldValue(text, TextRange(s + token.length)); messageEdited = true
                            }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(token, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.ink) }
                    }
                    LinkText("Ready wishes", { showWishes = true })
                }
            }

            KeepInView {
                LabelField("Phone, optional", phone, { phone = it }, placeholder = "+91 98450 12345", keyboardType = KeyboardType.Phone)
                ContactSuggestions(
                    name = name, phone = phone, accessVersion = contactsVersion, byPhone = true,
                    onRequestAccess = { contactsPermission.launch(Manifest.permission.READ_CONTACTS) },
                    onPick = { m, number ->
                        number?.let { phone = it.value }
                        if (name.isBlank()) name = m.name
                        if (m.email != null && email.isBlank()) email = m.email.value
                    },
                )
            }
            LabelField("Email, optional", email, { email = it }, placeholder = "name@example.com", keyboardType = KeyboardType.Email)
        }
        BottomBar { PostButton("Save event", ::save, Modifier.fillMaxWidth(), look = Look.MAIN, height = 52.dp, fontSize = 16) }
    }

    if (pickTime) TimeSheet("Reminder time", "For this event only", remindHour, remindMinute, { pickTime = false }) { h, m ->
        pickTime = false
        remindAt = h * 60 + m
    }

    if (showWishes) ReadyWishesSheet(
        type, hasYear, onPick = { message = TextFieldValue(it, TextRange(it.length)); messageEdited = true },
        onDismiss = { showWishes = false }, preview = preview,
    )

    if (showPicker) {
        val initial = (if (month != null && day != null) LocalDate.of(year ?: 2000, month!!, day!!) else today())
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val limitToPast = type != EventType.OTHER
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initial,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    !limitToPast || Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() <= today()
            },
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        month = d.monthValue; day = d.dayOfMonth
                        if (!noYear) yearText = d.year.toString()
                    }
                    showPicker = false
                }) { Text("OK", fontWeight = FontWeight.Bold, color = c.ink) }
            },
            dismissButton = { TextButton({ showPicker = false }) { Text("Cancel", color = c.muted) } },
        ) { DatePicker(state) }
    }
}
