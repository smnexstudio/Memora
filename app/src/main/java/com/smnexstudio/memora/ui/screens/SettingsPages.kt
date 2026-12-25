package com.smnexstudio.memora.ui.screens

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.OFFSET_OPTIONS
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.reminders.AlertStyle
import com.smnexstudio.memora.ui.BodyFont
import com.smnexstudio.memora.ui.CardRow
import com.smnexstudio.memora.ui.Chevron
import com.smnexstudio.memora.ui.ChoiceRow
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.FitRow
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.IconTile
import com.smnexstudio.memora.ui.LabelField
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.NavSpacer
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.RubberStamp
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.SwitchRow
import com.smnexstudio.memora.ui.ToggleChip
import com.smnexstudio.memora.ui.TryReminderButton
import com.smnexstudio.memora.ui.clock
import com.smnexstudio.memora.ui.theme
import java.time.Instant
import java.time.ZoneId

/** "9:00 am, on the day and early" */
internal fun reminderTimeSummary(hour: Int, minute: Int): String =
    "${clock(hour, minute).lowercase()}, on the day and early"

/** "<calendars>, 12 on" or "<calendars>, none on" */
internal fun festivalSummary(calendars: String, count: Int): String =
    "$calendars, ${if (count == 0) "none on" else "$count on"}"

/** "Signed “SM”" or "Not signed yet" */
internal fun signatureSummary(signature: String): String =
    signature.trim().takeIf { it.isNotEmpty() }?.let { "Signed “$it”" } ?: "Not signed yet"

/** "On" or "Off" */
internal fun lockSummary(lock: Boolean): String = if (lock) "On" else "Off"

/** "No backup yet" or "Last backup 3 October" */
internal fun backupSummary(lastBackup: Long?): String {
    if (lastBackup == null) return "No backup yet"
    val d = Instant.ofEpochMilli(lastBackup).atZone(ZoneId.systemDefault()).toLocalDate()
    return "Last backup ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
}

/** "Same as the phone", "Light" or "Dark" */
internal fun themeSummary(mode: String): String = when (mode) {
    "light" -> "Light"
    "dark" -> "Dark"
    else -> "Same as the phone"
}

/** "All good" or "2 of 4 need fixing" */
internal fun checksSummary(failing: Int): String = when (failing) {
    0 -> "All good"
    1 -> "1 of 4 needs fixing"
    else -> "$failing of 4 need fixing"
}

/** "Version 2.1.0", "Version 2.1.0, up to date" or "Version 2.1.0, 2.2.0 is ready" */
internal fun aboutSummary(appVersion: String, updateVersion: String?, checked: Boolean): String = when {
    updateVersion != null -> "Version $appVersion, $updateVersion is ready"
    checked -> "Version $appVersion, up to date"
    else -> "Version $appVersion"
}

/** Section heading over its card. */
@Composable
internal fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(title)
        content()
    }
}

/** A settings list row: tinted icon, title, short summary and a chevron when tappable. */
@Composable
internal fun SettingsRow(
    icon: Ic,
    color: Color,
    soft: Color,
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val c = theme.c
    Row(
        modifier.fillMaxWidth().heightIn(min = 62.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(icon, color, soft)
        Column(Modifier.weight(1f)) {
            Text(
                title, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(summary, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onClick != null) Chevron()
    }
}

/** Reminders page: time, alert style, early offsets, digest and checks. */
@Composable
internal fun SettingsRemindersPage(
    hour: Int,
    minute: Int,
    onPickTime: () -> Unit,
    alertStyle: AlertStyle,
    onAlertStyle: (AlertStyle) -> Unit,
    fullScreenOk: Boolean,
    onAllowFullScreen: () -> Unit,
    offsets: List<Int>,
    onToggleOffset: (Int) -> Unit,
    digest: Boolean,
    onDigest: (Boolean) -> Unit,
    checksFailing: Int,
    onChecks: () -> Unit,
) {
    val c = theme.c
    PaperCard(padding = PaddingValues(horizontal = 16.dp), gap = 0.dp) {
        CardRow("Reminder time", "Unless you set one for a person", onClick = onPickTime) {
            Text(clock(hour, minute).lowercase(), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.stamp, maxLines = 1, softWrap = false)
        }
        Divider()
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("How to remind", Modifier.weight(1f), fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink)
                TryReminderButton(alertStyle)
            }
            ChoiceRow(AlertStyle.entries.map { it to it.label }, alertStyle, onAlertStyle)
            Text(
                alertStyle.hint + (if (alertStyle.rings) " Early reminders, festivals and the weekly digest stay as notifications." else "") + " You can change this for each person.",
                fontSize = 14.sp, lineHeight = 19.sp, color = c.muted,
            )
            if (alertStyle.rings && !fullScreenOk) LinkText("Allow alarms to fill the screen", onAllowFullScreen, color = c.stamp)
        }
        Divider()
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Early reminders for new events", fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OFFSET_OPTIONS.forEach { (days, label) ->
                    val on = days in offsets
                    ToggleChip(label, on, { onToggleOffset(days) }, enabled = on || offsets.size < 2)
                }
            }
            Text("Pick one or two. Milestone birthdays and anniversaries also get one 2 weeks before.", fontSize = 14.sp, lineHeight = 19.sp, color = c.muted)
        }
        Divider()
        SwitchRow("Weekly digest", "A Sunday note about the week ahead", digest, onDigest)
    }
    PaperCard(padding = PaddingValues(horizontal = 16.dp), gap = 0.dp) {
        SettingsRow(
            icon = if (checksFailing == 0) Ic.CHECK else Ic.ALERT,
            color = if (checksFailing == 0) c.ok else c.stamp,
            soft = if (checksFailing == 0) c.okSoft else c.stampSoft,
            title = "Reminder checks",
            summary = checksSummary(checksFailing),
            onClick = onChecks,
        )
    }
    NavSpacer()
}

/** Cards and wishes page: card signature and clearing saved cards. */
@Composable
internal fun SettingsCardsPage(signature: String, onSignature: (String) -> Unit, onDeleteCards: () -> Unit) {
    val c = theme.c
    PaperCard(padding = PaddingValues(16.dp), gap = 10.dp) {
        LabelField("Sign cards as", signature, onSignature, placeholder = "Your name or initials, e.g. SM")
        Text("Shown as “— ${signature.trim().ifBlank { "SM" }}” at the end of postcard wishes.", fontSize = 14.sp, lineHeight = 19.sp, color = c.muted)
        LinkText("Delete cards saved to the gallery", onDeleteCards)
    }
    NavSpacer()
}

/** App lock and privacy page: lock, hiding names and screenshots. */
@Composable
internal fun SettingsLockPage(
    lock: Boolean,
    onLockChange: (Boolean) -> Unit,
    hideNamesChecked: Boolean,
    onHideNames: (Boolean) -> Unit,
    hideScreenshotsChecked: Boolean,
    onHideScreenshots: (Boolean) -> Unit,
) {
    val c = theme.c
    PaperCard(padding = PaddingValues(horizontal = 16.dp), gap = 0.dp) {
        SwitchRow("App lock", "Opens with your fingerprint, face or phone PIN", lock, onLockChange)
        Divider()
        SwitchRow(
            "Hide names on the lock screen",
            if (lock) "Always, while app lock is on" else "Reminders say “You have a reminder” until you unlock",
            hideNamesChecked, onHideNames, enabled = !lock,
        )
        Divider()
        SwitchRow(
            "Hide from screenshots",
            if (lock) "Always, while app lock is on" else "Also keeps Memora’s screen out of Recents and screen recordings",
            hideScreenshotsChecked, onHideScreenshots, enabled = !lock,
        )
    }
    Text(
        "Everything stays on this phone. Memora only goes online to fetch festival dates and check for updates.",
        Modifier.padding(horizontal = 4.dp), fontSize = 15.sp, lineHeight = 22.sp, color = c.muted,
    )
    NavSpacer()
}

/** Backup and restore page: last backup, backup and restore actions, and erasing everything. */
@Composable
internal fun SettingsBackupPage(
    lastBackup: Long?,
    eventCount: Int,
    busy: Boolean,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onErase: () -> Unit,
) {
    val c = theme.c
    val backupText = lastBackup?.let {
        val d = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
        "Last backup ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]} ${d.year}, $eventCount event${if (eventCount == 1) "" else "s"} now"
    } ?: "No backup yet. $eventCount event${if (eventCount == 1) "" else "s"} on this phone."
    val backupLabel = if (busy) "Working…" else "Back up now"
    PaperCard(padding = PaddingValues(16.dp), gap = 12.dp) {
        Text(backupText, fontSize = 15.sp, lineHeight = 22.sp, color = c.muted)
        FitRow(
            labels = listOf(backupLabel, "Restore"),
            style = TextStyle(fontFamily = BodyFont, fontSize = 17.sp, fontWeight = FontWeight.Bold),
            side = 20.dp,
        ) { index, modifier, _ ->
            if (index == 0) PostButton(backupLabel, onBackup, modifier, enabled = !busy)
            else PostButton("Restore", onRestore, modifier, look = Look.SOFT)
        }
        Text("Save it to Drive or Downloads. Backups from Memora 1.x restore too.", fontSize = 14.sp, lineHeight = 19.sp, color = c.muted)
    }
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PostButton("Erase everything", onErase, Modifier.fillMaxWidth(), look = Look.GHOST)
        Text(
            "Deletes every person, note, wish and setting in Memora on this phone.",
            Modifier.fillMaxWidth(), fontSize = 14.sp, lineHeight = 19.sp, color = c.muted, textAlign = TextAlign.Center,
        )
    }
    NavSpacer()
}

/** Updates and about page: version, update status and checks, and where updates come from. */
@Composable
internal fun SettingsAboutPage(
    appVersion: String,
    justUpdated: String?,
    updateVersion: String?,
    updateStatus: String,
    updateChecked: Boolean,
    checking: Boolean,
    autoUpdate: Boolean,
    onAutoUpdate: (Boolean) -> Unit,
    onOpenUpdate: () -> Unit,
    onCheckUpdates: () -> Unit,
) {
    val c = theme.c
    val checkLabel = when {
        checking -> "Checking…"
        updateVersion != null -> "Check again"
        else -> "Check for updates"
    }
    val buttonStyle = TextStyle(fontFamily = BodyFont, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    PaperCard(padding = PaddingValues(horizontal = 16.dp), gap = 0.dp) {
        CardRow("Version", "Birthday & anniversary reminders") {
            Text(appVersion, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.stamp)
        }
        Divider()
        if (justUpdated != null) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LineIcon(Ic.CHECK, c.ok, size = 20)
                Text("Updated to $justUpdated. Everything came along.", Modifier.weight(1f), fontSize = 15.sp, color = c.ink)
                RubberStamp("Delivered", c.ok)
            }
            Divider()
        }
        Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Updates", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.ink)
                    Text(updateStatus, fontSize = 15.sp, color = c.muted)
                }
                when {
                    updateVersion != null -> RubberStamp("$updateVersion ready", c.festival)
                    updateChecked && !checking -> RubberStamp("Up to date", c.ok)
                }
            }
            if (updateVersion != null) {
                FitRow(listOf("See what’s new", checkLabel), buttonStyle, side = 20.dp) { index, modifier, _ ->
                    if (index == 0) PostButton("See what’s new", onOpenUpdate, modifier, height = 46.dp)
                    else PostButton(
                        checkLabel, onCheckUpdates, modifier, look = Look.SOFT, height = 46.dp,
                        enabled = !checking, icon = Ic.REFRESH,
                    )
                }
            } else PostButton(
                checkLabel, onCheckUpdates, Modifier.fillMaxWidth(), look = Look.SOFT,
                height = 46.dp, enabled = !checking, icon = Ic.REFRESH,
            )
        }
        Divider()
        SwitchRow("Check automatically", "Once a week, when you open Memora", autoUpdate, onAutoUpdate)
    }
    Text(
        "Memora asks GitHub if there’s a newer release. Nothing about you or your people is sent.",
        Modifier.padding(horizontal = 4.dp), fontSize = 15.sp, lineHeight = 22.sp, color = c.muted,
    )
    NavSpacer()
}
