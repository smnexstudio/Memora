package com.smnexstudio.memora.reminders

import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.eventLabel
import com.smnexstudio.memora.logic.today
import com.smnexstudio.memora.ui.Cloud
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.MemoraTheme
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.Stamp
import com.smnexstudio.memora.ui.clock
import com.smnexstudio.memora.ui.clouds
import com.smnexstudio.memora.ui.theme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.time.LocalTime

/**
 * The full-screen alarm, shown over the lock screen when reminders ring. The sound comes from the
 * alarm notification ([ringAlarm]); stopping here cancels it. With app lock on it shows no names.
 */
class AlarmActivity : ComponentActivity() {
    companion object {
        private var showing: WeakReference<AlarmActivity>? = null

        /** Everything ringing now. A second reminder can join before this screen has opened for the first. */
        private var latest: Ringing? = null

        /** Closes the alarm screen if it's up, e.g. after Stop was tapped on the notification. */
        fun closeShowing() {
            latest = null
            showing?.get()?.finish()
        }

        /** A reminder joined the ringing alarm: show everything that rings now, not only what rang first. */
        fun showAlso(ids: LongArray, offsets: IntArray) {
            latest = Ringing(ids, offsets)
            showing?.get()?.let { if (!it.isFinishing) it.ringing = latest }
        }
    }

    /** The events ringing and how many days ahead each one is. */
    private class Ringing(val ids: LongArray, val offsets: IntArray) {
        val due = ids.zip(offsets.toTypedArray()).mapNotNull { (id, o) -> ringingEvent(id)?.let { it to o } }
    }

    private var ringing by mutableStateOf<Ringing?>(null)
    /** Names are hidden: over the lock screen unless the user allows them there, and always with app lock on. */
    private var locked by mutableStateOf(true)

    private fun hidesNames(): Boolean = Prefs.appLock.get() ||
        (Prefs.hideOnLockScreen.get() && getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked != false)

    /** The phone may lock while this rings. Hide the names now, so they aren't there when the screen comes back on. */
    override fun onStop() {
        super.onStop()
        locked = Reminders.privateOnLockScreen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        showing = WeakReference(this)
        Repo.init(this)

        val first = latest ?: Ringing(
            intent.getLongArrayExtra(Reminders.EXTRA_EVENT_IDS) ?: LongArray(0),
            intent.getIntArrayExtra(Reminders.EXTRA_OFFSETS) ?: IntArray(0),
        )
        if (first.due.isEmpty()) {
            stopAlarm(this, first.ids, first.offsets, snooze = false)
            return
        }
        ringing = first
        locked = hidesNames()
        // Android can lock the phone a few seconds after the screen goes off, under an alarm already on
        // show and without telling it, so keep looking.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    locked = hidesNames()
                    delay(300)
                }
            }
        }
        if (Prefs.appLock.get() || Prefs.blockScreenshots.get()) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val mode = Prefs.themeMode.get()
        val nightNow = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val dark = mode == "dark" || (mode == "system" && nightNow)
        val time = LocalTime.now().let { clock(it.hour, it.minute) }
        // Bar icons follow Memora's theme, not the phone's.
        val bars = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)

        setContent {
            MemoraTheme(dark) {
                val now = ringing ?: first
                fun stop(snooze: Boolean) = stopAlarm(this, now.ids, now.offsets, snooze)
                AlarmScreen(
                    now.due, locked, time,
                    onOpen = { route -> stop(snooze = false); openAppIntent(this, route, ALARM_NOTIFICATION_ID + 3).send() },
                    onSnooze = { stop(snooze = true) },
                    onStop = { stop(snooze = false) },
                )
            }
        }
    }

    override fun onDestroy() {
        if (showing?.get() === this) showing = null
        super.onDestroy()
    }
}

/** What rang: Kabu, the time, who it's for (never when [locked]) and what to do about it. */
@Composable
private fun AlarmScreen(due: List<Pair<MemoraEvent, Int>>, locked: Boolean, time: String, onOpen: (String) -> Unit, onSnooze: () -> Unit, onStop: () -> Unit) {
    val t = theme
    val c = t.c
    val largeText = LocalDensity.current.fontScale > 1.3f
    val single = due.singleOrNull()
    val sample = single != null && isSample(single.first.id)
    val several = !locked && single == null
    val dueToday = due.any { it.second == 0 }
    // One person due today: straight to their card. Otherwise open the app.
    val open = when {
        locked || single == null -> "home"
        single.second == 0 && single.first.lastSentYear != today().year -> "approve/${single.first.id}"
        else -> "event/${single.first.id}"
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.sky).clouds(c.cloud, Cloud(-0.09f, 150.dp, 1.3f), Cloud(0.71f, 92.dp, 1.3f), Cloud(0.66f, 330.dp, 1f)),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).systemBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    time, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = if (largeText) 40.sp else 60.sp,
                    lineHeight = if (largeText) 46.sp else 64.sp, color = c.ink, textAlign = TextAlign.Center,
                )
                // Hidden names keep one pose, so Kabu gives nothing away.
                Kabu(if (locked) KabuPose.SOON else alarmPose(due), if (several || largeText) 170.dp else 250.dp)
                Text(
                    if (locked) "You have a reminder" else single?.let { alarmTitle(it.first, it.second) } ?: "${due.size} reminders",
                    Modifier.semantics { heading() }, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 36.sp,
                    color = c.ink, textAlign = TextAlign.Center,
                )
                val line = when {
                    sample -> "Just a try. It stops by itself."
                    locked -> "Unlock to see who it’s for."
                    single == null -> null
                    single.second == 0 -> "The card is ready."
                    else -> "The card will be ready on the day."
                }
                if (line != null) Text(line, fontSize = 17.sp, lineHeight = 24.sp, color = c.ink, textAlign = TextAlign.Center)
                if (several) PaperCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), gap = 0.dp) {
                    due.forEachIndexed { i, (e, offset) ->
                        val on = today().plusDays(offset.toLong())
                        if (i > 0) HorizontalDivider(color = c.line)
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Stamp("${on.dayOfMonth}", t.type(e.type), caption = MONTHS[on.monthValue - 1].take(3))
                            Column(Modifier.weight(1f)) {
                                Text(e.name, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${eventLabel(e)}, ${alarmWhen(offset)}",
                                    fontSize = 15.sp, lineHeight = 20.sp, color = c.muted,
                                )
                            }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val write = open.startsWith("approve")
                if (sample) PostButton("Stop", onStop, Modifier.fillMaxWidth())
                else PostButton(
                    when {
                        open == "home" -> "Open Memora"
                        write -> "Write the ${single!!.first.type.sends}"
                        else -> "See details"
                    },
                    { onOpen(open) }, Modifier.fillMaxWidth(), icon = if (write) Ic.MAIL else null,
                )
                if (dueToday && !sample) PostButton("Remind me in ${Reminders.SNOOZE_HOURS} hours", onSnooze, Modifier.fillMaxWidth(), look = Look.PAPER)
                if (!sample) PostButton("Stop", onStop, Modifier.fillMaxWidth(), look = Look.GHOST)
            }
        }
    }
}
