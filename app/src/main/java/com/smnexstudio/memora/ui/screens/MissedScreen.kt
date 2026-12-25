package com.smnexstudio.memora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.logic.Templates
import com.smnexstudio.memora.logic.daysUntil
import com.smnexstudio.memora.logic.eventLabel
import com.smnexstudio.memora.logic.fillMessage
import com.smnexstudio.memora.ui.BodyFont
import com.smnexstudio.memora.ui.Cloud
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.FitRow
import com.smnexstudio.memora.ui.Handwriting
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.Stamp
import com.smnexstudio.memora.ui.clouds
import com.smnexstudio.memora.ui.rememberAgenda
import com.smnexstudio.memora.ui.rowTitle
import com.smnexstudio.memora.ui.theme

private val MISSED_WORDS = listOf("Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")
private val BUTTON_TEXT = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp)

/** Wishes that slipped past in the last two days, with a belated card still worth sending. */
@Composable
fun MissedScreen(onBack: () -> Unit, navigate: (Route) -> Unit) {
    val t = theme
    val c = t.c
    val missed = rememberAgenda().missed
    val bigText = LocalDensity.current.fontScale > 1.3f

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Missed the post", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (missed.isEmpty()) {
                MissedQuietHero()
                PostButton("Back to Home", onBack, Modifier.fillMaxWidth(), look = Look.SOFT)
            } else {
                MissedHero(missed.size, neutral = missed.any { it.first.type == EventType.OTHER }, bigText)
                missed.forEachIndexed { i, (e, d) ->
                    val late = -daysUntil(d)
                    val ago = if (late == 1) "yesterday" else "$late days ago"
                    PaperCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), gap = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Stamp("${d.dayOfMonth}", t.type(e.type), caption = MONTHS[d.monthValue - 1].take(3))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    rowTitle(e), fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                                    color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                Text("${eventLabel(e)}, $ago", fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
                            }
                        }
                        Handwriting(fillMessage(Templates.belated(e.type), e, d), size = 23)
                        FitRow(listOf("Send it late", "Skip this year"), BUTTON_TEXT, side = 20.dp, gap = 8.dp) { index, modifier, _ ->
                            if (index == 0) {
                                PostButton(
                                    "Send it late", { navigate(Route.Approve.late(e.id, d)) }, modifier,
                                    look = if (i == 0) Look.MAIN else Look.SOFT,
                                )
                            } else {
                                PostButton(
                                    "Skip this year", { Repo.markSent(e.id, d.year, "skipped", null) }, modifier,
                                    look = Look.GHOST,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The sky panel counting what slipped past, with Kabu standing on its bottom edge. */
@Composable
private fun MissedHero(count: Int, neutral: Boolean, bigText: Boolean) {
    val c = theme.c
    val panel = Modifier.fillMaxWidth().clip(Round.hero).background(c.sky)
        .clouds(c.cloud, Cloud(0.54f, 16.dp, 1f))
    if (bigText) Column(
        panel.padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Kabu(KabuPose.MISSED, 110.dp)
        MissedHeroText(count, neutral, Modifier.fillMaxWidth())
    } else Row(panel.padding(start = 18.dp, top = 16.dp, end = 8.dp), verticalAlignment = Alignment.Bottom) {
        MissedHeroText(count, neutral, Modifier.weight(1f).padding(bottom = 18.dp))
        Kabu(KabuPose.MISSED, 150.dp)
    }
}

/** The words of the missed hero, left-aligned in the sky panel. */
@Composable
private fun MissedHeroText(count: Int, neutral: Boolean, modifier: Modifier = Modifier) {
    val c = theme.c
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "${MISSED_WORDS.getOrNull(count) ?: count.toString()} slipped past me",
            fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 34.sp, color = c.ink,
        )
        Text("A late ${if (neutral) "message" else "wish"} still counts.", fontSize = 16.sp, lineHeight = 22.sp, color = c.ink)
    }
}

/** The quiet sky panel when every card went out. */
@Composable
private fun MissedQuietHero() {
    val c = theme.c
    Column(
        Modifier.fillMaxWidth().clip(Round.hero).background(c.sky)
            .clouds(c.cloud, Cloud(0.54f, 16.dp, 1f)).padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Kabu(KabuPose.QUIET, 190.dp)
        Text(
            "Nothing slipped past me", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
            fontSize = 28.sp, lineHeight = 34.sp, color = c.ink, textAlign = TextAlign.Center,
        )
        Text(
            "Every wish from the last two days went out.", fontSize = 16.sp, lineHeight = 22.sp,
            color = c.ink, textAlign = TextAlign.Center,
        )
    }
}
