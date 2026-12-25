package com.smnexstudio.memora.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.EventType
import com.smnexstudio.memora.data.MemoraEvent
import com.smnexstudio.memora.data.Repo
import com.smnexstudio.memora.ui.Cloud
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.calmFor
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.Route
import com.smnexstudio.memora.ui.clouds
import com.smnexstudio.memora.ui.statusStrip
import com.smnexstudio.memora.ui.theme
import com.smnexstudio.memora.widget.NextEventsWidget

/** "Ananya’s birthday is marked as sent for 2026. The wish is kept in Ananya’s history." */
internal fun sentLine(e: MemoraEvent, year: Int): String {
    val who = displayName(e.name)
    val what = if (e.type == EventType.OTHER) e.title?.ifBlank { null } ?: "event" else e.type.label.lowercase()
    return "$who’s $what is marked as sent for $year. The ${e.type.sends} is kept in $who’s history."
}

/**
 * Kabu flies off with the wish. The other app has it now and Memora can't see whether it was
 * really sent, so this is also the place to say it wasn't.
 */
@Composable
fun SentScreen(sent: Route.Sent, onHome: () -> Unit, onBack: () -> Unit) {
    val c = theme.c
    val context = LocalContext.current
    val e = remember(sent.id) { Repo.getEvent(sent.id) }
    if (e == null) {
        LaunchedEffect(Unit) { onHome() }
        return
    }
    DisposableEffect(c) {
        statusStrip = c.sky
        onDispose { statusStrip = null }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.sky)
            .clouds(c.cloud, Cloud(-0.08f, 96.dp, 1.4f), Cloud(0.66f, 52.dp, 1.3f), Cloud(0.68f, 610.dp, 1.2f), Cloud(-0.06f, 560.dp, 1.1f)),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).statusBarsPadding().navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Kabu(KabuPose.SENT.calmFor(e.type), 300.dp, Modifier.padding(top = 32.dp).drawBehind {
                    // The way Kabu came: a dotted line from the left edge.
                    val path = Path().apply {
                        moveTo(-size.width * 0.3f, size.height * 0.98f)
                        cubicTo(size.width * 0.1f, size.height * 0.95f, size.width * 0.12f, size.height * 0.72f, size.width * 0.04f, size.height * 0.5f)
                    }
                    drawPath(path, c.route, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 11.dp.toPx()))))
                })
                Text(
                    if (e.type == EventType.OTHER) "It’s on its way" else "Off it goes", Modifier.padding(top = 8.dp).semantics { heading() }, fontFamily = DisplayFont,
                    fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 40.sp, color = c.ink, textAlign = TextAlign.Center,
                )
                Text(sentLine(e, sent.year), fontSize = 17.sp, lineHeight = 25.sp, color = c.ink, textAlign = TextAlign.Center)
            }
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PostButton("Back to Home", onHome, Modifier.fillMaxWidth())
                PostButton("I didn’t send it", {
                    if (Repo.undoSent(sent.mark)) {
                        NextEventsWidget.updateAll(context)
                        Toast.makeText(context, "Marked as not sent", Toast.LENGTH_SHORT).show()
                    }
                    onBack()
                }, Modifier.fillMaxWidth(), look = Look.GHOST)
            }
        }
    }
}
