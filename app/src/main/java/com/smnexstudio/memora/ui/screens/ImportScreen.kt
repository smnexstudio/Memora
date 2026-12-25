package com.smnexstudio.memora.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.selection.toggleable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.Templates
import com.smnexstudio.memora.platform.ContactDate
import com.smnexstudio.memora.platform.ContactsRepo
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.ui.BottomBar
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.KabuSays
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.RubberStamp
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.theme
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val COUNT_WORDS = listOf("no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")

private fun count(n: Int) = COUNT_WORDS.getOrNull(n) ?: n.toString()

private fun countCap(n: Int) = count(n).replaceFirstChar { it.uppercase() }

/** What Kabu says above the contact dates, for every case of found and already-here counts. */
internal fun importLine(found: Int, alreadyHere: Int): String {
    if (found == 0) return "No birthdays or anniversaries are saved in your contacts."
    val dates = "date${if (found == 1) "" else "s"}"
    return when {
        alreadyHere == 0 -> "I found ${count(found)} $dates on your phone."
        alreadyHere == found -> if (found == 1) "The one date on your phone is already here."
            else "All ${count(found)} $dates on your phone are already here."
        else -> "I found ${count(found)} $dates on your phone. ${countCap(alreadyHere)} ${if (alreadyHere == 1) "is" else "are"} already here."
    }
}

internal fun importLine(items: List<ContactDate>, filed: Set<String>): String =
    importLine(items.size, items.count { it.key in filed })

private fun contactDetail(x: ContactDate) =
    "${x.type.label}, ${x.day} ${MONTHS[x.month - 1].take(3)}${x.year?.let { " $it" } ?: ", year unknown"}${if (x.phone == null) ", no phone" else ""}"

/** Brings birthdays and anniversaries saved in the phone's contacts into Memora. */
@Composable
fun ImportScreen(onBack: () -> Unit) {
    val t = theme
    val c = t.c
    val context = LocalContext.current
    val bigText = LocalDensity.current.fontScale > 1.3f
    var asked by remember { mutableIntStateOf(0) }
    var denied by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<ContactDate>?>(null) }
    var filed by remember { mutableStateOf(setOf<String>()) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> denied = !ok; asked++ }

    // Back from Android's settings with access now allowed: read the contacts without leaving the page.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (denied && ContactsRepo.hasAccess(context)) {
                denied = false
                asked++
            }
        }
    }

    LaunchedEffect(asked) {
        if (!ContactsRepo.hasAccess(context)) {
            if (asked == 0) permission.launch(Manifest.permission.READ_CONTACTS)
            return@LaunchedEffect
        }
        val done = Repo.importedContactIds()
        val found = withContext(Dispatchers.IO) { ContactsRepo.dates(context) }
        filed = found.map { it.key }.filter { it in done }.toSet()
        items = found.sortedBy { it.key in done }
        picked = found.map { it.key }.filter { it !in done }.toSet()
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("From contacts", onBack)
        when {
            denied -> Column(
                Modifier.fillMaxSize().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Kabu(KabuPose.MISSED, 170.dp)
                Text(
                    "Contacts access is off", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp, lineHeight = 28.sp, color = c.ink, textAlign = TextAlign.Center,
                )
                Text(
                    "Allow Memora to read contacts to bring in saved birthdays. Nothing leaves your phone.",
                    fontSize = 15.sp, lineHeight = 22.sp, color = c.muted, textAlign = TextAlign.Center,
                )
                PostButton("Open settings", {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                })
            }
            items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.stamp) }
            else -> {
                val list = items!!
                val fresh = list.filter { it.key !in filed }
                val done = list.filter { it.key in filed }
                val allOn = fresh.isNotEmpty() && picked.size == fresh.size
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).then(if (fresh.isEmpty()) Modifier.navigationBarsPadding() else Modifier).padding(bottom = 16.dp)) {
                    KabuSays(
                        importLine(list.size, done.size), KabuPose.SOON,
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp), height = 92.dp,
                    )
                    if (fresh.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionTitle("${picked.size} of ${fresh.size} picked", Modifier.weight(1f))
                            LinkText(if (allOn) "Pick none" else "Pick all", {
                                picked = if (allOn) emptySet() else fresh.map { it.key }.toSet()
                            })
                        }
                        PaperCard(Modifier.padding(horizontal = 20.dp), padding = PaddingValues(horizontal = 16.dp, vertical = 0.dp), gap = 0.dp) {
                            fresh.forEachIndexed { i, x ->
                                if (i > 0) Divider()
                                val on = x.key in picked
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 68.dp).toggleable(on, role = Role.Checkbox) {
                                        picked = if (it) picked + x.key else picked - x.key
                                    }.padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Checkbox(on, null, colors = CheckboxDefaults.colors(checkedColor = c.ok, checkmarkColor = c.onOk))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            x.name, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                                            color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            contactDetail(x), fontSize = 15.sp, lineHeight = 20.sp, color = c.muted,
                                            maxLines = 3, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (done.isNotEmpty()) {
                        SectionTitle("Already in Memora", Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp))
                        PaperCard(Modifier.padding(horizontal = 20.dp), padding = PaddingValues(horizontal = 16.dp, vertical = 0.dp), gap = 0.dp) {
                            done.forEachIndexed { i, x ->
                                if (i > 0) Divider()
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(vertical = 10.dp),
                                    verticalAlignment = if (bigText) Alignment.Top else Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            x.name, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                                            color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            contactDetail(x), fontSize = 15.sp, lineHeight = 20.sp, color = c.muted,
                                            maxLines = 3, overflow = TextOverflow.Ellipsis,
                                        )
                                        if (bigText) RubberStamp("Already here", c.muted, Modifier.padding(top = 4.dp))
                                    }
                                    if (!bigText) RubberStamp("Already here", c.muted)
                                }
                            }
                        }
                    }
                }
                if (fresh.isNotEmpty()) BottomBar {
                    PostButton(
                        if (picked.isEmpty()) "Pick at least one" else "Bring in ${picked.size} ${if (picked.size == 1) "person" else "people"}", {
                            val offsets = Prefs.defaultOffsets.get()
                            Repo.saveEvents(
                                list.filter { it.key in picked }.map { x ->
                                    MemoraEvent(
                                        id = 0, type = x.type, name = x.name, title = null, month = x.month, day = x.day, year = x.year,
                                        phone = x.phone, email = x.email, message = Templates.default(x.type, x.year != null),
                                        offsets = offsets, notes = null, contactId = x.key, lastSentYear = null,
                                    )
                                },
                            )
                            val app = context.applicationContext
                            thread { Reminders.syncAll(app) }
                            onBack()
                        }, Modifier.fillMaxWidth(), look = Look.MAIN, height = 52.dp, fontSize = 16, enabled = picked.isNotEmpty(),
                    )
                }
            }
        }
    }
}
