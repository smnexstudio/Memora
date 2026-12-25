package com.smnexstudio.memora.ui.screens

import com.smnexstudio.memora.data.Prefs
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.smnexstudio.memora.ui.ScriptFont
import com.smnexstudio.memora.logic.shortDate
import com.smnexstudio.memora.logic.milestone
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.Channel
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.CardContent
import com.smnexstudio.memora.logic.CardDesign
import com.smnexstudio.memora.logic.CardShape
import com.smnexstudio.memora.logic.Cards
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.Templates
import com.smnexstudio.memora.logic.Tone
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.eventLabel
import com.smnexstudio.memora.logic.fillMessage
import com.smnexstudio.memora.logic.nextDate
import com.smnexstudio.memora.logic.occurrenceDatedIn
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.logic.yearsOn
import com.smnexstudio.memora.platform.Send
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.ui.BottomBar
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.calmFor
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.Cloud
import com.smnexstudio.memora.ui.clouds
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.NoteField
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.ReadyWishesSheet
import com.smnexstudio.memora.ui.RubberStamp
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.ToggleChip
import com.smnexstudio.memora.ui.LabelField
import com.smnexstudio.memora.ui.BodyFont
import com.smnexstudio.memora.ui.paper
import com.smnexstudio.memora.ui.theme
import com.smnexstudio.memora.widget.NextEventsWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import com.smnexstudio.memora.ui.outline
import com.smnexstudio.memora.ui.FitRow
import com.smnexstudio.memora.ui.choice
import com.smnexstudio.memora.ui.Round

private fun firstName(e: MemoraEvent) = e.name.trim().split(Regex("\\s+|&")).firstOrNull()?.ifBlank { null } ?: e.name

/** Review and send: first how (WhatsApp, email, SMS), then as a postcard picture or plain text. */
@Composable
fun ApproveScreen(id: Long, initialChannel: String?, year: Int?, belated: Boolean, onBack: () -> Unit, onSent: (Route.Sent) -> Unit) {
    val context = LocalContext.current
    val e = remember(id) { Repo.getEvent(id) }
    if (e == null) {
        LaunchedEffect(Unit) {
            Toast.makeText(context, "This event no longer exists.", Toast.LENGTH_SHORT).show()
            onBack()
        }
        return
    }
    val date = if (year != null) occurrenceDatedIn(e, year) else nextDate(e)
    // A channel from the notification button or the person's saved choice skips the question.
    var channel by rememberSaveable { mutableStateOf(Channel.from(initialChannel)?.id ?: e.sendVia) }

    val ch = Channel.from(channel)
    if (ch == null) ChooseHow(e, date, onPick = { channel = it.id }, onClose = onBack)
    else Composer(e, ch, date, belated, onChange = { channel = null }, onBack = onBack, onSent = onSent)
}

// ---- 1 · How should it reach them? ----

/** Who it's for, then the ways to send it, one row each. */
@Composable
private fun ChooseHow(e: MemoraEvent, date: LocalDate, onPick: (Channel) -> Unit, onClose: () -> Unit) {
    val c = theme.c
    val who = displayName(e.name)
    val lastUsed = remember(e.id) { Repo.listHistory(e.id).firstOrNull { it.channel != "skipped" }?.let { h -> Channel.from(h.channel)?.let { it to h.year } } }
    var always by rememberSaveable { mutableStateOf(e.sendVia != null) }
    var picked by rememberSaveable {
        mutableStateOf(
            (Channel.from(e.sendVia) ?: lastUsed?.first ?: if (e.phone == null && e.email != null) Channel.EMAIL else Channel.WHATSAPP).id,
        )
    }
    val choice = Channel.from(picked) ?: Channel.WHATSAPP
    val n = daysUntil(date)
    val whenText = when {
        n == 0 -> "today"
        n == 1 -> "tomorrow"
        n < 0 -> if (n == -1) "yesterday" else "${-n} days ago"
        else -> "on ${shortDate(date)}"
    }
    val detail = "${eventLabel(e)} $whenText" + (milestone(e, date)?.let { ", $it" } ?: "")

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Post it to $who", onClose, close = true)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().clip(Round.hero).background(c.sky).clouds(c.cloud, Cloud(-0.06f, 22.dp, 1.1f), Cloud(0.76f, 28.dp, 1.1f)).padding(top = 16.dp),
                contentAlignment = Alignment.BottomCenter,
            ) { Kabu(KabuPose.READY.calmFor(e.type), if (LocalDensity.current.fontScale > 1.3f) 130.dp else 180.dp) }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    e.name, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 33.sp,
                    color = c.ink, textAlign = TextAlign.Center,
                )
                Text(detail, fontSize = 16.sp, lineHeight = 21.sp, color = c.muted, textAlign = TextAlign.Center)
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Way(Channel.WHATSAPP, Ic.CHAT, "Postcard or text", c.ok, c.onOk, choice, lastUsed) { picked = it.id }
                Way(Channel.EMAIL, Ic.MAIL, "Postcard or text", c.stamp, c.onStamp, choice, lastUsed) { picked = it.id }
                Way(Channel.SMS, Ic.SMS, "Text only", c.ink, c.onInk, choice, lastUsed) { picked = it.id }
            }
            Text(
                when (choice) {
                    Channel.WHATSAPP -> e.phone?.let { "Goes to $it on WhatsApp." } ?: "No number saved. You’ll pick the chat in WhatsApp."
                    Channel.EMAIL -> e.email?.let { "Goes to $it by email." } ?: "No email saved. You’ll type the address next."
                    Channel.SMS -> e.phone?.let { "Goes to $it by SMS." } ?: "No number saved. You’ll type it next."
                },
                fontSize = 15.sp, lineHeight = 20.sp, color = c.muted,
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(always, role = Role.Checkbox) { always = it },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(always, null, colors = CheckboxDefaults.colors(checkedColor = c.ok, checkmarkColor = c.onOk))
                Text("Always use this for $who", fontSize = 16.sp, lineHeight = 21.sp, color = c.ink)
            }
        }
        BottomBar {
            PostButton("Continue", {
                Repo.setSendVia(e.id, if (always) choice.id else null)
                onPick(choice)
            }, Modifier.fillMaxWidth())
        }
    }
}

/** One way to send, as a row, with a note on the one used last time. */
@Composable
private fun Way(ch: Channel, icon: Ic, sub: String, bg: Color, fg: Color, choice: Channel, lastUsed: Pair<Channel, Int>?, onPick: (Channel) -> Unit) {
    val c = theme.c
    val on = ch == choice
    val used = lastUsed?.takeIf { it.first == ch }?.second?.let { y -> when (today().year - y) { 0 -> "This year"; 1 -> "Last year"; else -> "$y" } }
    val largeText = LocalDensity.current.fontScale > 1.3f
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).choice(on, c).selectable(on, role = Role.RadioButton) { onPick(ch) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { LineIcon(icon, fg, size = 22) }
        Column(Modifier.weight(1f)) {
            Text(ch.label, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink)
            Text(sub, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
            if (largeText && used != null) RubberStamp(used, c.ok, Modifier.padding(top = 4.dp))
        }
        if (!largeText && used != null) RubberStamp(used, c.ok)
    }
}

// ---- 2 · Write it and send ----

@Composable
private fun Composer(e: MemoraEvent, channel: Channel, date: LocalDate, belated: Boolean, onChange: () -> Unit, onBack: () -> Unit, onSent: (Route.Sent) -> Unit) {
    val t = theme
    val c = t.c
    val context = LocalContext.current
    val first = firstName(e)
    val signature = remember { Prefs.signature.get() }
    val canPostcard = channel != Channel.SMS
    var postcard by rememberSaveable { mutableStateOf(canPostcard && Prefs.sendMode(channel).get() == "postcard") }

    val mine = fillMessage(if (belated) Templates.belated(e.type) else e.message, e, date)
    var tone by rememberSaveable { mutableStateOf<String?>(null) }
    var pick by rememberSaveable { mutableIntStateOf(0) }
    var message by rememberSaveable { mutableStateOf(mine) }
    var showWishes by remember { mutableStateOf(false) }

    // Each kind of event offers its own designs and remembers the last one used.
    val designs = remember(e.type) { CardDesign.forType(e.type) }
    var design by rememberSaveable {
        mutableStateOf(
            (CardDesign.entries.firstOrNull { it.id == Prefs.cardDesign(e.type).get() }?.takeIf { it in designs } ?: designs.first()).id,
        )
    }
    var shape by rememberSaveable { mutableStateOf(if (channel == Channel.EMAIL) CardShape.POSTCARD.id else CardShape.from(Prefs.cardShape.get()).id) }
    var caption by rememberSaveable { mutableStateOf(captionFor(e, first, belated)) }
    // The greeting on the card, editable: "Happy Birthday" and "dear Ananya".
    val defaultHeadline = headlineFor(e, belated)
    val defaultToLine = if (e.type == EventType.ANNIVERSARY) e.name else "dear $first"
    var headline by rememberSaveable { mutableStateOf(defaultHeadline) }
    var toLine by rememberSaveable { mutableStateOf(defaultToLine) }
    var saveCopy by rememberSaveable { mutableStateOf(Prefs.saveCards.get()) }
    var showAge by rememberSaveable { mutableStateOf(true) }
    var shortPublic by rememberSaveable { mutableStateOf(true) }
    var emailTo by rememberSaveable { mutableStateOf(e.email ?: "") }
    var subject by rememberSaveable {
        mutableStateOf(
            when {
                e.type == EventType.OTHER -> "A card for you, $first"
                belated -> "Belated ${eventLabel(e).lowercase()} wishes, $first"
                else -> "A ${eventLabel(e).lowercase()} card for you, $first"
            },
        )
    }
    var phoneTo by rememberSaveable { mutableStateOf(e.phone ?: "") }
    val cardShape = CardShape.from(shape)
    val isStatus = channel == Channel.WHATSAPP && postcard && cardShape == CardShape.STATUS

    fun choose(t2: Tone?) {
        if (t2 == null) {
            tone = null; message = mine; return
        }
        val list = Templates.templatesFor(e.type, t2, e.year != null)
        // Tapping the same tone again shows its next wish.
        pick = if (tone == t2.id) (pick + 1) % list.size else 0
        tone = t2.id
        message = fillMessage(list[pick], e, date)
    }

    val content = CardContent(
        headline = headline.trim(),
        toLine = toLine.trim(),
        number = yearsOn(e, date)?.toString()?.takeIf { showAge || !isStatus },
        message = if (isStatus && shortPublic) publicLine(e, first) else message,
        signature = signature.ifBlank { null }?.takeIf { !isStatus },
        name = e.name,
        address = if (channel == Channel.EMAIL) emailTo.ifBlank { null } else phoneTo.ifBlank { null },
        postmark = today().let { "${it.dayOfMonth} ${MONTHS[it.monthValue - 1].take(3).uppercase()}\n${it.year}" },
        stampColor = stampArgb(e),
    )

    // The picture, redrawn shortly after anything on it changes.
    var card by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(postcard, design, shape, content) {
        if (!postcard) return@LaunchedEffect
        delay(250)
        card = withContext(Dispatchers.Default) { Cards.render(context, CardDesign.from(design), CardShape.from(shape), content) }
    }

    fun done(msg: String) {
        val mark = Repo.markSent(e.id, date.year, channel.id, msg)
        NextEventsWidget.updateAll(context)
        Prefs.sendMode(channel).set(if (postcard) "postcard" else "text")
        if (postcard) {
            Prefs.cardDesign(e.type).set(design)
            if (channel == Channel.WHATSAPP) Prefs.cardShape.set(shape)
            Prefs.saveCards.set(saveCopy)
        }
        onSent(Route.Sent.of(mark, date.year))
    }

    fun send() {
        val text = message.trim()
        if (text.isEmpty() && !isStatus) return Toast.makeText(context, "The message can’t be empty.", Toast.LENGTH_SHORT).show()
        try {
            if (postcard) {
                val bmp = card ?: return Toast.makeText(context, "The card is still being drawn.", Toast.LENGTH_SHORT).show()
                if (saveCopy) Send.saveToGallery(context, bmp, "memora-${first.lowercase()}-${today()}")
                val uri = Send.cardUri(context, bmp)
                when (channel) {
                    Channel.WHATSAPP -> Send.whatsAppImage(context, phoneTo.takeIf { !isStatus && it.isNotBlank() }, uri, if (isStatus) "" else caption.trim())
                    Channel.EMAIL -> {
                        if (emailTo.isBlank()) return Toast.makeText(context, "Add an email address.", Toast.LENGTH_SHORT).show()
                        Send.emailImage(context, emailTo.trim(), subject.trim(), text + (signature.ifBlank { null }?.let { "\n\n$it" } ?: ""), uri)
                    }
                    Channel.SMS -> Unit
                }
            } else when (channel) {
                Channel.WHATSAPP -> {
                    if (phoneTo.isBlank()) return Toast.makeText(context, "Add a phone number to send on WhatsApp.", Toast.LENGTH_SHORT).show()
                    Send.whatsApp(context, phoneTo, text)
                }
                Channel.SMS -> Send.sms(context, phoneTo, text)
                Channel.EMAIL -> {
                    if (emailTo.isBlank()) return Toast.makeText(context, "Add an email address.", Toast.LENGTH_SHORT).show()
                    Send.email(context, emailTo.trim(), subject.trim(), text)
                }
            }
            done(if (isStatus) "Status: ${content.message}" else text)
        } catch (err: Exception) {
            Toast.makeText(context, err.message ?: "Couldn’t open the app", Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(if (isStatus) "Status picture" else if (postcard) "A card for ${displayName(e.name)}" else "A wish for ${displayName(e.name)}", onBack)

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (channel) { Channel.WHATSAPP -> "Sending on WhatsApp"; Channel.EMAIL -> "Sending by email"; Channel.SMS -> "Sending by SMS" },
                    Modifier.weight(1f), fontSize = 15.sp, lineHeight = 20.sp, color = c.muted,
                )
                LinkText("Change", { Repo.setSendVia(e.id, null); onChange() })
            }
            if (canPostcard) Segmented(postcard) { postcard = it }

            if (postcard) {
                // The picture itself
                Box(
                    // Narrow the tall shapes first, then size the box to the picture, so there's no empty band.
                    Modifier.fillMaxWidth()
                        .let { if (cardShape != CardShape.SQUARE && CardDesign.from(design).letter || cardShape == CardShape.STATUS) it.padding(horizontal = 40.dp) else it }
                        .aspectRatio(Cards.size(CardDesign.from(design), cardShape).let { (w, h) -> w.toFloat() / h })
                        .clip(Round.field).background(c.paper),
                    contentAlignment = Alignment.Center,
                ) {
                    card?.let { Image(it.asImageBitmap(), "Card preview", Modifier.fillMaxSize()) } ?: CircularProgressIndicator(color = c.stamp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle("Design")
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        designs.forEach { d -> DesignSwatch(d, design == d.id, yearsOn(e, date)) { design = d.id } }
                    }
                }
                if (channel == Channel.WHATSAPP) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle("Picture shape")
                    FitRow(CardShape.entries.map { it.label }, SHAPE_LABEL, side = 6.dp) { i, modifier, stacked ->
                        val s = CardShape.entries[i]
                        ShapeTile(s, shape == s.id, stacked, modifier) { shape = s.id }
                    }
                }
            } else TextPreview(channel, if (channel == Channel.EMAIL) emailTo else phoneTo, subject, message)

            // Message
            if (!isStatus || !shortPublic) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(
                        if (!postcard) "Message" else if (CardDesign.from(design).letter) "Message on the card" else "Message on the back",
                        Modifier.weight(1f),
                    )
                    LinkText("More wishes", { showWishes = true })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleChip("Mine", tone == null, { choose(null) })
                    Tone.entries.forEach { t2 -> ToggleChip(t2.label, tone == t2.id, { choose(t2) }) }
                }
                if (postcard) PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    NoteField(message, { message = it }, label = "Message", handwritten = true, minLines = 3)
                } else TextArea(message, { message = it }, "Message")
                if (postcard && signature.isBlank()) Text("Add your name in Settings to sign your cards.", fontSize = 14.sp, lineHeight = 19.sp, color = c.muted)
            }

            if (isStatus) PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 2.dp), gap = 0.dp) {
                com.smnexstudio.memora.ui.SwitchRow(
                    if (e.type == EventType.BIRTHDAY) "Show the age" else "Show the years", "Everyone who sees your Status will see it", showAge, { showAge = it },
                )
                com.smnexstudio.memora.ui.SwitchRow("Shorter public message", "Your private wish stays in the chat card", shortPublic, { shortPublic = it })
            }

            // The greeting on the card
            if (postcard) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Greeting", Modifier.weight(1f))
                    if (headline != defaultHeadline || toLine != defaultToLine) LinkText("Reset", { headline = defaultHeadline; toLine = defaultToLine })
                }
                PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), gap = 12.dp) {
                    LabelField("Heading", headline, { headline = it.take(40) }, placeholder = defaultHeadline)
                    LabelField("Under it", toLine, { toLine = it.take(40) }, placeholder = defaultToLine)
                }
            }

            // Who it goes to
            PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), gap = 12.dp) {
                when (channel) {
                    Channel.EMAIL -> {
                        SectionTitle("Email details")
                        LabelField("To", emailTo, { emailTo = it }, placeholder = "name@example.com", keyboardType = KeyboardType.Email)
                        LabelField("Subject", subject, { subject = it })
                        if (postcard) Text("The card goes as a picture attached to the email, with your wish typed below it.", fontSize = 14.sp, lineHeight = 19.sp, color = c.muted)
                    }
                    Channel.WHATSAPP -> {
                        if (!isStatus) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                LabelField("To", phoneTo, { phoneTo = it }, Modifier.weight(1f), placeholder = "Pick the chat in WhatsApp", keyboardType = KeyboardType.Phone)
                                val installed = remember { Send.whatsAppPackage(context) != null }
                                Text(
                                    if (installed) "WhatsApp ready" else "WhatsApp not installed", Modifier.padding(start = 8.dp, bottom = 12.dp),
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (installed) c.ok else c.stamp,
                                )
                            }
                            if (postcard) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Caption under the picture", fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = c.ink)
                                TextArea(caption, { caption = it }, "Caption", minLines = 2)
                            }
                        } else Text("WhatsApp will ask where to share it. Pick My status at the top.", fontSize = 14.sp, color = c.muted)
                        if (postcard) Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Checkbox) { saveCopy = !saveCopy },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(saveCopy, null, colors = CheckboxDefaults.colors(checkedColor = c.ok, checkmarkColor = c.onOk))
                            Column {
                                Text("Save the picture to my gallery", fontSize = 14.sp, color = c.ink)
                                Text("Apps with photo access can see pictures in your gallery.", fontSize = 14.sp, lineHeight = 19.sp, color = c.muted)
                            }
                        }
                    }
                    Channel.SMS -> LabelField("To", phoneTo, { phoneTo = it }, placeholder = "+91 98450 12345", keyboardType = KeyboardType.Phone)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Kabu(KabuPose.PERCH, 64.dp)
                Text(
                    when {
                        isStatus -> "WhatsApp opens with the picture. Choose My status, then post."
                        channel == Channel.WHATSAPP && postcard -> if (phoneTo.isBlank()) "WhatsApp opens with the card. Pick the chat, then tap send." else "WhatsApp opens the chat with the card ready. You tap send."
                        channel == Channel.WHATSAPP -> "The chat opens with the message typed in. You tap send."
                        channel == Channel.EMAIL -> "Your email app opens with everything filled in. You tap send."
                        else -> "Messages opens with the text typed in. You tap send."
                    },
                    Modifier.weight(1f), fontSize = 15.sp, lineHeight = 20.sp, color = c.muted,
                )
            }

            if (daysUntil(date) == 0 && !belated) LinkText("Remind me in ${Reminders.SNOOZE_HOURS} hours instead", {
                Reminders.snooze(context.applicationContext, e.id)
                Toast.makeText(context, "We’ll remind you again in ${Reminders.SNOOZE_HOURS} hours", Toast.LENGTH_SHORT).show()
                onBack()
            })
            LinkText(if (belated) "Don’t send, it’s fine" else "Skip this year", {
                Repo.markSent(e.id, date.year, "skipped", null)
                NextEventsWidget.updateAll(context)
                onBack()
            })
        }

        BottomBar {
            PostButton(
                when {
                    isStatus -> "Open WhatsApp Status"
                    channel == Channel.WHATSAPP -> "Open WhatsApp"
                    channel == Channel.EMAIL -> "Open email"
                    else -> "Open Messages"
                },
                ::send, Modifier.fillMaxWidth(), look = if (channel == Channel.WHATSAPP) Look.SEND else Look.MAIN,
                icon = when (channel) { Channel.WHATSAPP -> Ic.CHAT; Channel.EMAIL -> Ic.MAIL; Channel.SMS -> Ic.SMS },
            )
        }
    }

    if (showWishes) ReadyWishesSheet(
        e.type, e.year != null, onPick = { message = fillMessage(it, e, date); tone = null },
        onDismiss = { showWishes = false }, preview = { fillMessage(it, e, date) },
    )
}

private fun stampArgb(e: MemoraEvent) = when (e.type) {
    EventType.BIRTHDAY -> 0xFFB23A2E.toInt()
    EventType.ANNIVERSARY -> 0xFF5B4E9A.toInt()
    EventType.OTHER -> 0xFF2E7060.toInt()
}

private fun headlineFor(e: MemoraEvent, belated: Boolean) = when (e.type) {
    EventType.BIRTHDAY -> if (belated) "Belated Birthday" else "Happy Birthday"
    EventType.ANNIVERSARY -> if (belated) "Belated Anniversary" else "Happy Anniversary"
    EventType.OTHER -> e.title?.ifBlank { null } ?: "Thinking of You"
}

private fun captionFor(e: MemoraEvent, first: String, belated: Boolean) = when (e.type) {
    EventType.BIRTHDAY -> if (belated) "Happy belated birthday $first! Made you a little card" else "Happy birthday $first! Made you a little card"
    EventType.ANNIVERSARY -> "Happy anniversary! Made you a little card"
    EventType.OTHER -> "A card for you, $first"
}

/** What strangers on your Status see instead of the private wish. */
private fun publicLine(e: MemoraEvent, first: String) = when (e.type) {
    EventType.BIRTHDAY -> "Wishing you the happiest year, $first!"
    EventType.ANNIVERSARY -> "Here’s to many more happy years together!"
    EventType.OTHER -> "Thinking of you today, $first."
}

// ---- Pieces ----

/** Postcard or plain text, as one switch. */
@Composable
private fun Segmented(postcard: Boolean, onChange: (Boolean) -> Unit) {
    val c = theme.c
    val sides = listOf("Postcard" to true, "Text only" to false)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.sky).padding(4.dp)) {
        FitRow(sides.map { it.first }, SEGMENT, side = 8.dp, gap = 4.dp) { i, modifier, _ ->
            val (label, card) = sides[i]
            val on = postcard == card
            Box(
                modifier.heightIn(min = 48.dp).clip(Round.pill).background(if (on) c.paper else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onChange(card) }.semantics { selected = on },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = SEGMENT, color = c.ink) }
        }
    }
}

private val SEGMENT = TextStyle(fontFamily = BodyFont, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
private val SHAPE_LABEL = TextStyle(fontFamily = BodyFont, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)

@Composable
private fun ShapeTile(s: CardShape, on: Boolean, stacked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = theme.c
    val color = if (on) c.stampDeep else c.ink
    val (w, h) = when (s) { CardShape.SQUARE -> 24 to 24; CardShape.POSTCARD -> 32 to 21; CardShape.STATUS -> 16 to 28 }
    val tile = modifier.heightIn(min = if (stacked) 56.dp else 76.dp).choice(on, c)
        .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }
    val shape: @Composable () -> Unit = {
        // The same width for every shape, so stacked labels line up.
        Box(Modifier.size(32.dp, 28.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(w.dp, h.dp).border(2.dp, color, RoundedCornerShape(4.dp))) }
        Text(s.label, style = SHAPE_LABEL, color = color)
    }
    if (stacked) Row(tile.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { shape() }
    else Column(tile, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) { shape() }
}

/** A small sample of a card design. */
@Composable
private fun DesignSwatch(d: CardDesign, on: Boolean, number: Int?, onClick: () -> Unit) {
    val c = theme.c
    Box(
        Modifier.size(64.dp)
            .then(if (on) Modifier.drawBehind {
                val o = 4.dp.toPx()
                drawRoundRect(c.stamp, Offset(-o, -o), androidx.compose.ui.geometry.Size(size.width + 2 * o, size.height + 2 * o), androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx()))
            } else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on; contentDescription = d.label },
    ) {
        // The pattern stays inside its box; only the selection outline sits outside it.
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))) { Swatch(d, number) }
    }
}

@Composable
private fun BoxScope.Swatch(d: CardDesign, number: Int?) {
    val navy = Color(0xFF23395B)
    val red = Color(0xFFB23A2E)
    when (d) {
        CardDesign.MARIGOLD -> Box(Modifier.fillMaxSize().background(Color(0xFFF2A93B)).drawBehind {
            listOf(Offset(4f, 4f) to 28f, Offset(size.width - 4f, size.height - 4f) to 24f).forEach { (o, r) ->
                drawCircle(Color(0xFFF6C453), r * density / 2, o)
                drawCircle(Color(0xFFE07A1F), r * density / 3.2f, o)
            }
        })
        CardDesign.AIRMAIL -> Box(Modifier.fillMaxSize().background(Color(0xFFFFFDF8)).drawBehind {
            var x = -size.height
            var i = 0
            while (x < size.width) {
                drawLine(if (i % 2 == 0) red else navy, Offset(x, size.height), Offset(x + size.height, 0f), 5.dp.toPx())
                x += 9.dp.toPx(); i++
            }
            drawRect(Color(0xFFFFFDF8), Offset(6.dp.toPx(), 6.dp.toPx()), androidx.compose.ui.geometry.Size(size.width - 12.dp.toPx(), size.height - 12.dp.toPx()))
        })
        CardDesign.RANGOLI -> Box(Modifier.fillMaxSize().background(Color(0xFF7A1E2C)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(20.dp).rotate(45f).border(2.dp, Color(0xFFE8B23A)), contentAlignment = Alignment.Center) { Box(Modifier.size(7.dp).background(Color(0xFFE8B23A))) }
        }
        CardDesign.BIG_NUMBER -> Box(Modifier.fillMaxSize().background(navy), contentAlignment = Alignment.Center) {
            Text(number?.toString() ?: "M", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, color = Color(0xFFFFFDF8))
        }
        CardDesign.CONFETTI -> Box(Modifier.fillMaxSize().background(Color(0xFFFFFDF8)).drawBehind {
            val colors = listOf(red, navy, Color(0xFFF2A93B), Color(0xFF2E7060), Color(0xFF5B4E9A))
            val rnd = java.util.Random(3)
            repeat(16) { i ->
                drawCircle(colors[i % colors.size], 2.5.dp.toPx(), Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height))
            }
        })
        // Letter designs: their ground, a touch of their ornament and the script greeting.
        CardDesign.LOVE_LETTER -> LetterSwatch(Color(0xFFC99A98), Color(0xFF2E2828), Color(0xFFB3263A)) {
            drawRect(Color(0xFFFBF7F0), Offset(size.width * 0.12f, size.height * 0.08f), androidx.compose.ui.geometry.Size(size.width * 0.7f, size.height * 0.84f))
        }
        CardDesign.BLUSH -> LetterSwatch(Color(0xFFFCF6F2), Color(0xFF3F2A26), Color(0xFFEBA7AE)) {
            drawLine(Color(0xFFF0BFC3), Offset(size.width * 0.15f, size.height * 0.88f), Offset(size.width * 0.85f, size.height * 0.88f), 3.dp.toPx())
        }
        CardDesign.RIBBONS -> LetterSwatch(Color(0xFFFDFEFF), Color(0xFF1E2A46), Color(0xFF8EAEE6)) {
            drawRect(Color(0xFF8EAEE6), Offset(4.dp.toPx(), 4.dp.toPx()), androidx.compose.ui.geometry.Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        }
        CardDesign.PARTY -> LetterSwatch(Color(0xFFF7F2EA), Color(0xFF2B2B2B), Color(0xFFE88AA6)) {
            val flags = listOf(Color(0xFFFBE08A), Color(0xFFF6B8CB), Color(0xFFA9D2F2), Color(0xFFCDB8F0), Color(0xFFBFE2B3))
            val w = size.width / flags.size
            flags.forEachIndexed { i, col ->
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(i * w + 2, 0f); lineTo((i + 1) * w - 2, 0f); lineTo(i * w + w / 2, 10.dp.toPx()); close() }, col)
            }
        }
        CardDesign.GOLDEN -> LetterSwatch(Color(0xFFFBF6EC), Color(0xFF3A2E22), Color(0xFFC29B4A)) {
            listOf(-1f, 1f).forEach { d -> drawCircle(Color(0xFFC29B4A), 7.dp.toPx(), Offset(size.width / 2 + d * 4.dp.toPx(), 11.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())) }
        }
        CardDesign.PLAIN -> QuietSwatch(Color(0xFFFBFAF7), Color(0xFF2F2F2F), Color(0xFFB5B0A6))
        CardDesign.CLASSIC -> QuietSwatch(Color(0xFF1F2C44), Color(0xFFF4EBD8), Color(0xFFCFAE68))
        CardDesign.MEMORY -> QuietSwatch(Color(0xFFF2F0EB), Color(0xFF3B4048), Color(0xFFC9C5BC))
        CardDesign.WILDFLOWER -> LetterSwatch(Color(0xFFFBF3EF), Color(0xFF6E5444), Color(0xFFCF8A88)) {
            listOf(0.12f, 0.2f, 0.8f, 0.88f).forEach { x -> drawCircle(Color(0xFFCF8A88), 3.dp.toPx(), Offset(size.width * x, size.height * 0.78f)) }
        }
    }
}

/** A letter design's sample: its ground, an ornament, and "Aa" in its script. */
@Composable
private fun LetterSwatch(ground: Color, ink: Color, accent: Color, ornament: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(ground).drawBehind(ornament), contentAlignment = Alignment.Center) {
        Text("Aa", fontFamily = ScriptFont, fontSize = 26.sp, color = ink)
        Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(7.dp).clip(CircleShape).background(accent))
    }
}

/** A quiet design's sample: a thin frame and "Aa" in serif. */
@Composable
private fun QuietSwatch(ground: Color, ink: Color, rule: Color) {
    Box(
        Modifier.fillMaxSize().background(ground).drawBehind {
            val o = 5.dp.toPx()
            drawRect(rule, Offset(o, o), androidx.compose.ui.geometry.Size(size.width - 2 * o, size.height - 2 * o), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) { Text("Aa", fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = ink) }
}

/** How the plain text will look once it arrives. */
@Composable
private fun TextPreview(channel: Channel, to: String, subject: String, message: String) {
    val c = theme.c
    if (channel == Channel.EMAIL) Column(
        Modifier.fillMaxWidth().paper(Color.White).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("To  ${to.ifBlank { "…" }}", fontSize = 13.sp, color = Color(0xFF5F6368), fontFamily = FontFamily.SansSerif)
            Text(subject, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F1F1F), fontFamily = FontFamily.SansSerif)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E5E5)))
        Text(message, fontSize = 15.sp, lineHeight = 22.sp, color = Color(0xFF1F1F1F), fontFamily = FontFamily.SansSerif)
        Text("Plain text only. No card picture is attached.", fontSize = 12.sp, color = Color(0xFF5F6368))
    } else Column(
        Modifier.fillMaxWidth().paper(if (channel == Channel.WHATSAPP) Color(0xFFEEF0EC) else Color(0xFFF1F3F4)).padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "Preview", Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(8.dp)).background(Color.White).padding(horizontal = 10.dp, vertical = 3.dp),
            fontSize = 12.sp, color = Color(0xFF56605A),
        )
        Column(
            Modifier.align(Alignment.End).widthIn(max = 290.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
                .background(if (channel == Channel.WHATSAPP) Color(0xFFD7EFD9) else Color(0xFFD3E3FD)).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
        ) {
            Text(message.ifBlank { "…" }, fontSize = 15.sp, lineHeight = 21.sp, color = Color(0xFF1F2321), fontFamily = FontFamily.SansSerif)
            Text("now", Modifier.align(Alignment.End), fontSize = 11.sp, color = Color(0xFF56605A))
        }
    }
}

/** Plain outlined multi-line text box. */
@Composable
private fun TextArea(value: String, onChange: (String) -> Unit, label: String, minLines: Int = 4) {
    val c = theme.c
    BasicTextField(
        value, onChange, minLines = minLines,
        textStyle = TextStyle(fontFamily = BodyFont, fontSize = 15.sp, lineHeight = 22.sp, color = c.ink), cursorBrush = SolidColor(c.stamp),
        modifier = Modifier.fillMaxWidth().clip(Round.field).background(c.paper).border(1.dp, c.faint, Round.field)
            .padding(horizontal = 18.dp, vertical = 12.dp).semantics { contentDescription = label },
    )
}
