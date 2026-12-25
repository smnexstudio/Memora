package com.smnexstudio.memora.ui.screens

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.data.Setting
import com.smnexstudio.memora.ui.SwitchRow
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.TOUCH
import com.smnexstudio.memora.ui.ToggleChip
import com.smnexstudio.memora.ui.theme
import com.smnexstudio.memora.widget.LockedWidget
import com.smnexstudio.memora.widget.NextEventsWidget
import com.smnexstudio.memora.widget.WidgetPrefs

/** The widget draws its own colours, fixed like the widget on the home screen. */
private val WidgetPaper = Color(0xFFFFFFFF)
private val WidgetInk = Color(0xFF23395B)
private val WidgetMuted = Color(0xFF4A5B78)

/** Settings entry line for the widget. */
fun widgetSummary(lockOn: Boolean): String = when {
    !lockOn -> "Shows names and what’s coming up"
    WidgetPrefs.locked() == LockedWidget.FULL -> "Names show even while app lock is on"
    else -> "Details hidden while app lock is on"
}

@Composable
fun WidgetSettingsScreen(onBack: () -> Unit) {
    val c = theme.c
    val context = LocalContext.current
    val largeText = LocalDensity.current.fontScale > 1.3f
    val mode = Prefs.widgetLocked.current
    val ages = Prefs.widgetAges.current
    val festivals = Prefs.widgetFestivals.current
    val rows = Prefs.widgetRows.current

    fun <T> changed(setting: Setting<T>, value: T) {
        setting.set(value)
        NextEventsWidget.updateAll(context)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Widget", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // What each state looks like
            if (largeText) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Preview("App lock on", locked = true, modifier = Modifier.fillMaxWidth()) { LockedPreview(mode) }
                Preview("App lock off", locked = false, modifier = Modifier.fillMaxWidth()) { SampleNames() }
            } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Preview("App lock on", locked = true, modifier = Modifier.weight(1f).fillMaxHeight()) { LockedPreview(mode) }
                Preview("App lock off", locked = false, modifier = Modifier.weight(1f).fillMaxHeight()) { SampleNames() }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("While Memora is locked, show", Modifier.padding(horizontal = 4.dp))
                PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 0.dp), gap = 0.dp) {
                    Column(Modifier.semantics { selectableGroup() }) {
                        WidgetChoice(
                            "How many, and the next date", "“2 today” or “Next, Mon 12 Oct”",
                            mode == LockedWidget.COUNT,
                        ) { changed(Prefs.widgetLocked, LockedWidget.COUNT) }
                        Divider()
                        WidgetChoice("Nothing", "Just the Memora name", mode == LockedWidget.NOTHING) {
                            changed(Prefs.widgetLocked, LockedWidget.NOTHING)
                        }
                        Divider()
                        WidgetChoice(
                            "Names and events", "Same as with the lock off", mode == LockedWidget.FULL,
                            warning = "Anyone holding your phone can read them",
                        ) { changed(Prefs.widgetLocked, LockedWidget.FULL) }
                    }
                }
            }

            PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), gap = 0.dp) {
                SwitchRow("Show ages", "Only when names are shown", ages, { changed(Prefs.widgetAges, it) })
                Divider()
                SwitchRow("Include festivals", "The ones you switched on", festivals, { changed(Prefs.widgetFestivals, it) })
                Divider()
                Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("How many to list", fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink)
                            Text("On the large widget, when there’s room", fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
                        }
                        Text("next $rows", fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = c.stamp)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n ->
                            ToggleChip(
                                "$n", rows == n, { changed(Prefs.widgetRows, n) },
                                Modifier.sizeIn(minWidth = TOUCH, minHeight = TOUCH),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The contents of the lock-screen widget preview for the chosen mode. */
@Composable
private fun LockedPreview(mode: LockedWidget) {
    when (mode) {
        LockedWidget.NOTHING -> Text("Memora", fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp, color = WidgetInk)
        LockedWidget.FULL -> SampleNames()
        LockedWidget.COUNT -> Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("2 today", fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp, color = WidgetInk)
            Text("Names are hidden", fontSize = 13.sp, lineHeight = 18.sp, color = WidgetMuted)
        }
    }
}

/** A tiny home screen with the widget on it. */
@Composable
private fun Preview(label: String, locked: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = theme.c
    val largeText = LocalDensity.current.fontScale > 1.3f
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            // Weight only when side by side: in the scrolling column it would shrink to nothing.
            Modifier.fillMaxWidth().then(if (largeText) Modifier else Modifier.weight(1f)).heightIn(min = 108.dp).clip(Round.card).background(c.sky).padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(WidgetPaper)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) { content() }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (locked) LineIcon(Ic.LOCK, c.ink, size = 14)
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
        }
    }
}

@Composable
private fun SampleNames() {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Ananya, 27", fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp, color = WidgetInk)
        Text("Rohan’s Farewell", fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp, color = WidgetInk)
        Text("Raghav & Meera, 3d", fontSize = 13.sp, lineHeight = 18.sp, color = WidgetMuted)
    }
}

/** One of the lock-screen widget choices, with a radio ring. */
@Composable
private fun WidgetChoice(
    title: String,
    hint: String,
    on: Boolean,
    warning: String? = null,
    onClick: () -> Unit,
) {
    val c = theme.c
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp)
            .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (on) c.stamp else c.muted, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(c.stamp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink)
            Text(hint, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
            warning?.let {
                Text(it, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = c.stampDeep)
            }
        }
    }
}
