package com.smnexstudio.memora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.data.Prefs
import com.smnexstudio.memora.ui.BottomBar
import com.smnexstudio.memora.ui.Cloud
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.LabelField
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.clouds
import com.smnexstudio.memora.ui.statusStrip
import com.smnexstudio.memora.ui.theme

/** Whether the first-launch page should ask for a card signature. */
internal fun asksForSignature(asked: Boolean, signature: String, hasEvents: Boolean): Boolean =
    !asked && signature.isBlank() && !hasEvents

/** First-launch page asking how to sign cards, shown before Home on a fresh install. */
@Composable
fun FirstRunScreen(onDone: () -> Unit) {
    val c = theme.c
    var name by rememberSaveable { mutableStateOf("") }
    val typed = name.trim()
    DisposableEffect(c) {
        statusStrip = c.sky
        onDispose { statusStrip = null }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 300.dp).background(c.sky)
                    .clouds(c.cloud, Cloud(0.05f, 36.dp, 1.1f), Cloud(0.58f, 150.dp, 1.35f))
                    .statusBarsPadding(),
                contentAlignment = Alignment.BottomCenter,
            ) { Kabu(KabuPose.HELLO, 220.dp) }
            Column(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "Hi, I’m Kabu", Modifier.fillMaxWidth().semantics { heading() }, fontFamily = DisplayFont,
                    fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 40.sp, color = c.ink, textAlign = TextAlign.Center,
                )
                Text(
                    "How should I sign your cards?", Modifier.fillMaxWidth(), fontSize = 17.sp, lineHeight = 24.sp, color = c.muted, textAlign = TextAlign.Center,
                )
                LabelField(
                    "Sign cards as", name, { name = it.take(40) }, Modifier.fillMaxWidth(),
                    placeholder = "Your name or initials, e.g. SM",
                )
                Text(
                    "Shown as “— ${typed.ifBlank { "SM" }}” at the end of postcard wishes. You can change it in Settings.",
                    Modifier.fillMaxWidth(), fontSize = 14.sp, lineHeight = 19.sp, color = c.muted, textAlign = TextAlign.Center,
                )
            }
        }
        BottomBar {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PostButton("Continue", {
                    Prefs.signature.set(typed)
                    Prefs.signatureAsked.set(true)
                    onDone()
                }, Modifier.fillMaxWidth(), enabled = typed.isNotEmpty())
                PostButton("Skip for now", {
                    Prefs.signatureAsked.set(true)
                    onDone()
                }, Modifier.fillMaxWidth(), look = Look.GHOST)
            }
        }
    }
}
