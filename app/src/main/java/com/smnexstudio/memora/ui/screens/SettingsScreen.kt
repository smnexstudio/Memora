package com.smnexstudio.memora.ui.screens

import android.widget.Toast
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smnexstudio.memora.MainActivity
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.BackupCrypto
import com.smnexstudio.memora.data.Diagnostics
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.GoogleHolidays
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.availableFestivals
import com.smnexstudio.memora.logic.calendarsLabel
import com.smnexstudio.memora.platform.CheckResult
import com.smnexstudio.memora.platform.Send
import com.smnexstudio.memora.platform.Updates
import com.smnexstudio.memora.reminders.Reminders
import com.smnexstudio.memora.ui.Chevron
import com.smnexstudio.memora.ui.ChoiceRow
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.KabuSays
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.NavSpacer
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.Stamp
import com.smnexstudio.memora.ui.TabTitle
import com.smnexstudio.memora.ui.TimeSheet
import com.smnexstudio.memora.ui.clock
import com.smnexstudio.memora.ui.festivalVersion
import com.smnexstudio.memora.ui.panel
import com.smnexstudio.memora.ui.theme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(activity: MainActivity, themeMode: String, navigate: (Route) -> Unit) {
    val c = theme.c
    val context = LocalContext.current
    val app = context.applicationContext
    val settings by Repo.settings.collectAsState()
    val offsets = Prefs.defaultOffsets.from(settings)
    val hour = Prefs.reminderHour.from(settings)
    val minute = Prefs.reminderMinute.from(settings)
    val digest = Prefs.weeklyDigest.from(settings)
    val alertStyle = Prefs.alertStyle.from(settings)
    // Re-read when coming back from Android's settings page for full-screen alarms.
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState().value
    val fullScreenOk = remember(resumed) { Reminders.canShowFullScreen(context) }
    val festivalIds = Prefs.festivals.from(settings)
    val festivalCount = remember(festivalIds, festivalVersion()) { availableFestivals().count { it.id in festivalIds } }
    val calendars = calendarsLabel(Prefs.calendars.from(settings))
    val lock = Prefs.appLock.from(settings)
    val lastBackup = Prefs.lastBackupAt.from(settings)
    val eventCount = Repo.events.collectAsState().value.size
    var confirmRestore by remember { mutableStateOf(false) }
    var confirmErase by remember { mutableStateOf(false) }
    var signature by remember { mutableStateOf(Prefs.signature.get()) }
    var pickTime by remember { mutableStateOf(false) }
    val (checks, _) = rememberChecks()
    val appVersion = remember { Updates.installedVersion(context) }
    val update = remember(settings) { Updates.available(context) }
    val updateChecked = Prefs.updateCheckedAt.from(settings)
    val justUpdated = remember(settings) { Updates.justInstalled(context) }
    val autoUpdate = Prefs.updateAuto.from(settings)
    var checking by remember { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    val listScroll = rememberScrollState()

    val scope = rememberCoroutineScope()
    var askBackupPassword by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") } // held until the file is chosen
    var lockedBackup by remember { mutableStateOf<String?>(null) } // a protected file waiting for its password
    var busy by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val password = backupPassword
        backupPassword = ""
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val json = Repo.exportJson()
                    val out = if (password.isNotEmpty()) BackupCrypto.encrypt(json, password) else json
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(out.toByteArray(Charsets.UTF_8)) }
                }
                Prefs.lastBackupAt.set(System.currentTimeMillis())
                Toast.makeText(context, if (password.isNotEmpty()) "Backup saved with a password" else "Backup saved", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }

    /** Empties Memora: alarms, database, card pictures, diagnostics and notifications; settings go back to their defaults. */
    fun eraseEverything() {
        busy = true
        scope.launch {
            withContext(Dispatchers.IO) {
                Repo.listEvents().forEach { Reminders.cancelEvent(app, it.id) }
                Repo.eraseAll()
                Reminders.syncAll(app)
                Send.clearAllCards(app)
                Diagnostics.clear(app)
            }
            NotificationManagerCompat.from(app).cancelAll()
            activity.lockChanged()
            activity.setTheme(Prefs.themeMode.get())
            signature = ""
            busy = false
            Toast.makeText(context, "Everything in Memora has been erased.", Toast.LENGTH_LONG).show()
        }
    }

    fun restore(text: String) {
        val n = Repo.importJson(text)
        activity.setTheme(Prefs.themeMode.get())
        thread { GoogleHolidays.ensure(force = true); Reminders.syncAll(app) }
        Toast.makeText(context, "$n event${if (n == 1) "" else "s"} restored and reminders set up again.", Toast.LENGTH_LONG).show()
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            // Backups are small; refuse anything big enough to run the phone out of memory.
            val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readAtMost(MAX_BACKUP_BYTES + 1) }
            require(bytes.size <= MAX_BACKUP_BYTES) { "This file is too big to be a Memora backup." }
            val text = bytes.toString(Charsets.UTF_8)
            if (BackupCrypto.isEncrypted(text)) lockedBackup = text else restore(text)
        } catch (e: Exception) {
            Toast.makeText(context, e.message ?: "Couldn’t restore", Toast.LENGTH_LONG).show()
        }
    }

    if (pickTime) TimeSheet("Reminder time", "For on-the-day and early reminders", hour, minute, { pickTime = false }) { h, m ->
        pickTime = false
        Prefs.reminderHour.set(h); Prefs.reminderMinute.set(m)
        thread { Reminders.syncAll(app) }
    }

    if (askBackupPassword) PasswordDialog(
        title = "Protect the backup?",
        text = "The backup has every name, number and note. With a password, nobody who finds the file can read it. You’ll need the password to restore.",
        confirm = "Back up",
        confirmTwice = true,
        allowEmpty = true,
        // Without a password is a separate, deliberate choice, not what an empty field quietly does.
        minLength = MIN_BACKUP_PASSWORD,
        onDismiss = { askBackupPassword = false },
    ) { pw ->
        askBackupPassword = false
        backupPassword = pw
        exportLauncher.launch("memora-backup-${LocalDate.now()}.json")
    }

    lockedBackup?.let { text ->
        PasswordDialog(
            title = "Backup password",
            text = "This backup is protected. Enter the password it was saved with.",
            confirm = "Restore",
            onDismiss = { lockedBackup = null },
        ) { pw ->
            busy = true
            scope.launch {
                try {
                    val plain = withContext(Dispatchers.Default) { BackupCrypto.decrypt(text, pw) }
                    lockedBackup = null
                    restore(plain)
                } catch (e: Exception) {
                    Toast.makeText(context, e.message ?: "Couldn’t restore", Toast.LENGTH_LONG).show()
                }
                busy = false
            }
        }
    }

    if (confirmErase) AlertDialog(
        onDismissRequest = { confirmErase = false },
        containerColor = c.paper,
        title = { Text("Erase everything?", color = c.ink) },
        text = {
            Text(
                "Every person, note, card history and setting in Memora on this phone will be deleted. " +
                    "This can’t be undone. Back up first if you might want them again.",
                color = c.muted,
            )
        },
        confirmButton = {
            TextButton({ confirmErase = false; eraseEverything() }) { Text("Erase", fontWeight = FontWeight.Bold, color = c.stamp) }
        },
        dismissButton = { TextButton({ confirmErase = false }) { Text("Cancel", color = c.muted) } },
    )

    if (confirmRestore) AlertDialog(
        onDismissRequest = { confirmRestore = false },
        containerColor = c.paper,
        title = { Text("Restore from backup?", color = c.ink) },
        text = { Text("Everything in Memora on this phone will be replaced with the backup.", color = c.muted) },
        confirmButton = {
            TextButton({ confirmRestore = false; restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                Text("Choose file", fontWeight = FontWeight.Bold, color = c.ink)
            }
        },
        dismissButton = { TextButton({ confirmRestore = false }) { Text("Cancel", color = c.muted) } },
    )

    BackHandler(enabled = page != null) { page = null }

    val current = page
    if (current == null) {
        val violet = theme.type(EventType.ANNIVERSARY)
        val violetSoft = theme.soft(EventType.ANNIVERSARY)
        Column(Modifier.fillMaxSize().verticalScroll(listScroll)) {
            TabTitle("Settings", Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp))
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                KabuSays("Your people stay on this phone. I never share them.", KabuPose.HELLO, height = 92.dp)
                update?.let { u ->
                    Row(
                        Modifier.fillMaxWidth().panel(c.festivalBg, c.festival).clickable(role = Role.Button) { navigate(Route.Update) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Stamp(u.version.substringBeforeLast('.'), c.festival, width = 40.dp, height = 48.dp, fontSize = 13)
                        Column(Modifier.weight(1f)) {
                            Text("Memora ${u.version} is ready", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.festivalInk)
                            Text("See what’s new. ${megabytes(u.apkSize)}", fontSize = 15.sp, color = c.festivalInk)
                        }
                        Chevron()
                    }
                }
                if (checks.failing > 0) Row(
                    Modifier.fillMaxWidth().panel(c.paper, c.stamp).clickable(role = Role.Button) { navigate(Route.Checks) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(c.stamp), contentAlignment = Alignment.Center) {
                        LineIcon(Ic.ALERT, c.onStamp, size = 20)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Reminders may arrive late", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.stampDeep)
                        Text(
                            if (checks.failing == 1) "One of four checks needs fixing" else "${checks.failing} of four checks need fixing",
                            fontSize = 15.sp, color = c.muted,
                        )
                    }
                    Chevron()
                }
                SettingsSection("Deliveries") {
                    PaperCard(padding = PaddingValues(horizontal = 16.dp), gap = 0.dp) {
                        SettingsRow(Ic.BELL, c.stampDeep, c.stampSoft, "Reminders", reminderTimeSummary(hour, minute)) {
                            page = SettingsPage.REMINDERS
                        }
                        Divider()
                        SettingsRow(Ic.STAR, c.festival, c.festivalBg, "Festivals", festivalSummary(calendars, festivalCount)) {
                            navigate(Route.Festivals)
                        }
                        Divider()
                        SettingsRow(Ic.MAIL, violet, violetSoft, "Cards and wishes", signatureSummary(signature)) {
                            page = SettingsPage.CARDS
                        }
                    }
                }
                SettingsSection("Safe keeping") {
                    PaperCard(padding = PaddingValues(horizontal = 16.dp), gap = 0.dp) {
                        SettingsRow(Ic.LOCK, c.ok, c.okSoft, "App lock and privacy", lockSummary(lock)) {
                            page = SettingsPage.LOCK
                        }
                        Divider()
                        SettingsRow(Ic.SAVE, c.ok, c.okSoft, "Backup and restore", backupSummary(lastBackup)) {
                            page = SettingsPage.BACKUP
                        }
                        Divider()
                        SettingsRow(
                            Ic.PEOPLE, c.ok, c.okSoft, "Import from contacts",
                            "Birthdays and anniversaries saved on your phone",
                        ) { navigate(Route.Import) }
                    }
                }
                SettingsSection("Look") {
                    PaperCard(padding = PaddingValues(horizontal = 16.dp), gap = 0.dp) {
                        SettingsRow(Ic.MOON, violet, violetSoft, "Theme", themeSummary(themeMode))
                        Column(Modifier.padding(bottom = 12.dp)) {
                            ChoiceRow(
                                listOf("system" to "System", "light" to "Light", "dark" to "Dark"),
                                themeMode,
                                { activity.setTheme(it) },
                            )
                        }
                        Divider()
                        SettingsRow(Ic.HOUSE, c.festival, c.festivalBg, "Widget", widgetSummary(lock)) {
                            navigate(Route.Widget)
                        }
                    }
                }
                SettingsSection("Memora") {
                    PaperCard(padding = PaddingValues(horizontal = 16.dp), gap = 0.dp) {
                        SettingsRow(
                            Ic.REFRESH, c.ink, c.paperAlt, "Updates and about",
                            aboutSummary(appVersion, update?.version, updateChecked != null),
                        ) { page = SettingsPage.ABOUT }
                    }
                }
            }
            NavSpacer()
        }
    } else {
        val title = when (current) {
            SettingsPage.REMINDERS -> "Reminders"
            SettingsPage.CARDS -> "Cards and wishes"
            SettingsPage.LOCK -> "App lock and privacy"
            SettingsPage.BACKUP -> "Backup and restore"
            SettingsPage.ABOUT -> "Updates and about"
        }
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(title, onBack = { page = null })
            key(current) {
                val pageScroll = rememberScrollState()
                Column(
                    Modifier.fillMaxSize().verticalScroll(pageScroll).padding(start = 20.dp, end = 20.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (current) {
                        SettingsPage.REMINDERS -> SettingsRemindersPage(
                            hour = hour,
                            minute = minute,
                            onPickTime = { pickTime = true },
                            alertStyle = alertStyle,
                            onAlertStyle = { Prefs.alertStyle.set(it) },
                            fullScreenOk = fullScreenOk,
                            onAllowFullScreen = { Reminders.openFullScreenSettings(context) },
                            offsets = offsets,
                            onToggleOffset = { days ->
                                val on = days in offsets
                                val next = when {
                                    on && offsets.size > 1 -> offsets - days
                                    !on && offsets.size < 2 -> (offsets + days).sortedDescending()
                                    else -> offsets
                                }
                                Prefs.defaultOffsets.set(next)
                            },
                            digest = digest,
                            onDigest = {
                                Prefs.weeklyDigest.set(it)
                                thread { Reminders.syncAll(app) }
                            },
                            checksFailing = checks.failing,
                            onChecks = { navigate(Route.Checks) },
                        )
                        SettingsPage.CARDS -> SettingsCardsPage(
                            signature = signature,
                            onSignature = { signature = it.take(40); Prefs.signature.set(signature.trim()) },
                            onDeleteCards = {
                                scope.launch {
                                    val n = withContext(Dispatchers.IO) { Send.deleteSavedCards(app) }
                                    Toast.makeText(
                                        context,
                                        if (n == 0) "No saved cards to delete" else "Deleted $n saved card${if (n == 1) "" else "s"}",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                        SettingsPage.LOCK -> SettingsLockPage(
                            lock = lock,
                            onLockChange = activity::changeLock,
                            hideNamesChecked = lock || Prefs.hideOnLockScreen.from(settings),
                            onHideNames = { Prefs.hideOnLockScreen.set(it) },
                            hideScreenshotsChecked = lock || Prefs.blockScreenshots.from(settings),
                            onHideScreenshots = { Prefs.blockScreenshots.set(it); activity.applyPrivacy() },
                        )
                        SettingsPage.BACKUP -> SettingsBackupPage(
                            lastBackup = lastBackup,
                            eventCount = eventCount,
                            busy = busy,
                            onBackup = { askBackupPassword = true },
                            onRestore = { confirmRestore = true },
                            onErase = { confirmErase = true },
                        )
                        SettingsPage.ABOUT -> SettingsAboutPage(
                            appVersion = appVersion,
                            justUpdated = justUpdated,
                            updateVersion = update?.version,
                            updateStatus = when {
                                checking -> "Asking GitHub…"
                                updateChecked == null -> "Not checked yet"
                                else -> "Last checked ${checkedLabel(updateChecked)}"
                            },
                            updateChecked = updateChecked != null,
                            checking = checking,
                            autoUpdate = autoUpdate,
                            onAutoUpdate = { Updates.setAutoCheck(it) },
                            onOpenUpdate = { navigate(Route.Update) },
                            onCheckUpdates = {
                                checking = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { Updates.check(app) }
                                    checking = false
                                    when (result) {
                                        CheckResult.FAILED -> Toast.makeText(
                                            context, "Couldn’t reach GitHub. Check the connection and try again.", Toast.LENGTH_LONG,
                                        ).show()
                                        CheckResult.LATEST -> Toast.makeText(context, "You have the latest version", Toast.LENGTH_SHORT).show()
                                        CheckResult.NEWER -> if (Updates.available(app) != null) navigate(Route.Update)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** "today, 9:41 AM", "yesterday" or "3 October". */
private fun checkedLabel(at: Long): String {
    val t = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    val d = t.toLocalDate()
    val today = LocalDate.now()
    return when (d) {
        today -> "today, ${clock(t.hour, t.minute)}"
        today.minusDays(1) -> "yesterday"
        else -> "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}" + if (d.year != today.year) " ${d.year}" else ""
    }
}

private const val MAX_BACKUP_BYTES = 5 * 1024 * 1024
private const val MIN_BACKUP_PASSWORD = 8

/** Reads at most [limit] bytes. */
private fun java.io.InputStream.readAtMost(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(16 * 1024)
    while (out.size() < limit) {
        val n = read(buf, 0, minOf(buf.size, limit - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

@Composable
private fun PasswordDialog(
    title: String,
    text: String,
    confirm: String,
    onDismiss: () -> Unit,
    confirmTwice: Boolean = false,
    allowEmpty: Boolean = false,
    minLength: Int = 1,
    onConfirm: (String) -> Unit,
) {
    val c = theme.c
    var pw by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val mismatch = confirmTwice && pw.isNotEmpty() && again != pw
    val tooShort = pw.isNotEmpty() && pw.length < minLength
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        containerColor = c.paper,
        title = { Text(title, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text, fontSize = 14.sp, color = c.muted)
                PasswordField("Password", pw) { pw = it }
                if (confirmTwice && pw.isNotEmpty()) PasswordField("Type it again", again) { again = it }
                if (tooShort) Text("Use at least $minLength characters.", fontSize = 13.sp, color = c.stamp)
                if (mismatch && again.isNotEmpty()) Text("The passwords don’t match.", fontSize = 13.sp, color = c.stamp)
                if (allowEmpty) Text(
                    "Anyone who gets a backup without a password, on a shared drive or cloud folder say, can read all of it.",
                    fontSize = 13.sp, color = c.muted,
                )
            }
        },
        confirmButton = {
            TextButton({ onConfirm(pw) }, enabled = pw.isNotEmpty() && !tooShort && !(confirmTwice && again != pw)) {
                Text(confirm, fontWeight = FontWeight.Bold, color = c.ink)
            }
        },
        dismissButton = {
            Row {
                if (allowEmpty) TextButton({ onConfirm("") }) { Text("No password", color = c.muted) }
                TextButton(onDismiss) { Text("Cancel", color = c.muted) }
            }
        },
    )
}

@Composable
private fun PasswordField(label: String, value: String, onChange: (String) -> Unit) {
    val c = theme.c
    BasicTextField(
        value, onChange, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        textStyle = TextStyle(fontSize = 16.sp, color = c.ink),
        cursorBrush = SolidColor(c.stamp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .border(1.5.dp, c.faint, Round.field).padding(horizontal = 16.dp, vertical = 13.dp)
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(label, fontSize = 16.sp, color = c.faint)
                inner()
            }
        },
    )
}

private enum class SettingsPage { REMINDERS, CARDS, LOCK, BACKUP, ABOUT }
