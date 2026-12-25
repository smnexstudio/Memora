package com.smnexstudio.memora.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.smnexstudio.memora.data.Diagnostics
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.shortDate
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.IconTile
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.KabuSays
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.RubberStamp
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.clock
import com.smnexstudio.memora.ui.panel
import com.smnexstudio.memora.ui.theme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The four things that keep reminders on time. */
data class Checks(val notifications: Boolean, val exactAlarms: Boolean, val battery: Boolean, val staysAwake: Boolean) {
    val failing get() = listOf(notifications, exactAlarms, battery, staysAwake).count { !it }
}

fun reminderChecks(context: Context) = Checks(
    notifications = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
    exactAlarms = Reminders.canScheduleExact(context),
    battery = context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true,
    // Off means Android never pauses Memora, however long it goes unopened.
    staysAwake = context.packageManager.isAutoRevokeWhitelisted,
)

/** Re-reads [reminderChecks] each time the screen comes back, as they change in system settings. */
@Composable
fun rememberChecks(): Pair<Checks, () -> Unit> {
    val context = LocalContext.current
    var resumed by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { resumed++ } }
    val checks = remember(resumed) { reminderChecks(context) }
    return checks to { resumed++ }
}

/** What Kabu says about how many reminders Android is holding back. */
internal fun checkSummary(failing: Int): String = when (failing) {
    0 -> "All good. I’ll be on time."
    1 -> "One thing could hold me up. Fix it and I’ll be on time."
    2 -> "Two things could hold me up. Fix them and I’ll be on time."
    3 -> "Three things could hold me up. Fix them and I’ll be on time."
    else -> "Four things could hold me up. Fix them and I’ll be on time."
}

@Composable
fun ReminderChecksScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val (checks, recheck) = rememberChecks()
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { recheck() }
    val appSettings = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }
    val summary = checkSummary(checks.failing)
    val boldEnd = summary.indexOf('.').coerceAtLeast(0)
    val spoken = buildAnnotatedString {
        append(summary)
        if (boldEnd > 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), 0, boldEnd)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Reminder checks", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            KabuSays(spoken, if (checks.failing == 0) KabuPose.SOON else KabuPose.MISSED, Modifier.fillMaxWidth(), height = 92.dp)
            PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 0.dp), gap = 0.dp) {
                CheckRow(
                    Ic.BELL, "Notifications",
                    if (checks.notifications) "Memora can show reminders" else "Turned off, so reminders can’t appear",
                    checks.notifications, "Allow notifications",
                ) {
                    // Once refused, Android won't ask again; the app's settings page is the way back.
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                        appSettings()
                    } else {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                Divider()
                CheckRow(
                    Ic.CALENDAR, "Exact alarms",
                    if (checks.exactAlarms) "Reminders come at the time you set" else "Reminders may come late",
                    checks.exactAlarms, "Allow exact alarms",
                ) { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }
                Divider()
                CheckRow(
                    Ic.SETTINGS, "Battery",
                    if (checks.battery) "Android won’t hold reminders back" else "Android may delay reminders to save power",
                    checks.battery, "Open battery settings", appSettings,
                )
                Divider()
                CheckRow(
                    Ic.MOON, "Long breaks",
                    if (checks.staysAwake) "Reminders keep coming even if you don’t open Memora for months"
                    else "Android stops reminders if you don’t open Memora for a few months. Turn off “Pause app activity if unused”",
                    checks.staysAwake, "Open app settings",
                ) { context.startActivity(IntentCompat.createManageUnusedAppRestrictionsIntent(context, context.packageName)) }
            }
            ReminderLog()
        }
    }
}

/** One of the checks, with its fix button underneath when it isn't fine. */
@Composable
private fun CheckRow(icon: Ic, title: String, hint: String, ok: Boolean, fix: String, onFix: () -> Unit) {
    val c = theme.c
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(icon, if (ok) c.ok else c.stampDeep, if (ok) c.okSoft else c.stampSoft)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink)
                Text(hint, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
            }
            if (ok) RubberStamp("Good", c.ok)
        }
        if (!ok) PostButton(fix, onFix, Modifier.fillMaxWidth())
    }
}

/** When the next reminder is due, when reminders last went out, and anything Android refused. */
@Composable
private fun ReminderLog() {
    val c = theme.c
    val context = LocalContext.current
    val events by Repo.events.collectAsState()
    val next = remember(events) { Reminders.plan(events, Reminders.handledUntil()).firstOrNull() }
    val log = remember(events) { Diagnostics.read(context) }
    val sent = remember(log) { Diagnostics.last(context, "reminders sent") }
    val refused = remember(log) { Diagnostics.last(context, "alarm refused")?.take(16) }
    val nextText = next?.let { "${shortDate(it.at.toLocalDate())}, ${clock(it.at.hour, it.at.minute)}" } ?: "None planned"
    val sentText = sent?.let { sentTime(it) } ?: "None yet"

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("What happened lately")
            if (refused != null) Column(
                Modifier.fillMaxWidth().panel(c.paper, c.stamp).padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    "On $refused Android refused to set a reminder. Open Memora once to set them again; if this keeps happening, share the log below.",
                    fontSize = 14.sp, lineHeight = 19.sp, color = c.stamp,
                )
            }
            PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 0.dp), gap = 0.dp) {
                LogRow("Next reminder", nextText)
                Divider()
                LogRow("Last sent", sentText)
            }
        }
        if (log.isNotEmpty()) LinkText("Share the reminder log", {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Memora diagnostics")
                .putExtra(Intent.EXTRA_TEXT, log)
            context.startActivity(Intent.createChooser(send, "Share diagnostics"))
        })
        if (log.isNotEmpty()) Text(
            "It lists only what Memora did, never names or dates. It stays on this phone unless you share it.",
            fontSize = 14.sp, lineHeight = 19.sp, color = c.muted,
        )
        Text(
            "Reminders are set again by themselves after a restart or a change in time zone.",
            fontSize = 14.sp, lineHeight = 19.sp, color = c.muted,
        )
    }
}

/** A label and its value, side by side or stacked at large text sizes. */
@Composable
private fun LogRow(label: String, value: String) {
    val c = theme.c
    val largeText = LocalDensity.current.fontScale > 1.3f
    if (largeText) Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
        Text(value, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
    } else Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
        Text(
            value, Modifier.weight(1f), fontSize = 17.sp, lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold, color = c.ink, textAlign = TextAlign.End,
        )
    }
}

/** The time of the latest "reminders sent" log line, in the same style as the next reminder. */
private fun sentTime(line: String): String {
    val at = runCatching {
        LocalDateTime.parse(line.take(19), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
    }.getOrNull() ?: return line.take(16)
    return "${shortDate(at.toLocalDate())}, ${clock(at.hour, at.minute)}"
}
