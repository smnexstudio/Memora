package com.smnexstudio.memora.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.smnexstudio.memora.logic.MONTHS
import com.smnexstudio.memora.platform.Release
import com.smnexstudio.memora.platform.UpdateState
import com.smnexstudio.memora.platform.Updates
import com.smnexstudio.memora.ui.BodyFont
import com.smnexstudio.memora.ui.BottomBar
import com.smnexstudio.memora.ui.Cloud
import com.smnexstudio.memora.ui.Divider
import com.smnexstudio.memora.ui.DisplayFont
import com.smnexstudio.memora.ui.FitRow
import com.smnexstudio.memora.ui.Ic
import com.smnexstudio.memora.ui.Kabu
import com.smnexstudio.memora.ui.KabuPose
import com.smnexstudio.memora.ui.LineIcon
import com.smnexstudio.memora.ui.LinkText
import com.smnexstudio.memora.ui.Look
import com.smnexstudio.memora.ui.PaperCard
import com.smnexstudio.memora.ui.PostButton
import com.smnexstudio.memora.ui.Round
import com.smnexstudio.memora.ui.ScreenHeader
import com.smnexstudio.memora.ui.SectionTitle
import com.smnexstudio.memora.ui.clouds
import com.smnexstudio.memora.ui.outline
import com.smnexstudio.memora.ui.panel
import com.smnexstudio.memora.ui.theme
import java.time.LocalDate

private val GHOST_LABEL = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 19.sp)

/** What's new in a release, then its download, check and install. */
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val c = theme.c
    val context = LocalContext.current
    val state by Updates.state.collectAsState()
    val installed = remember { Updates.installedVersion(context) }
    val offered = remember { Updates.available(context) ?: Updates.latest()?.takeIf { Updates.isNewer(it.version, installed) } }
    val release: Release? = when (val s = state) {
        is UpdateState.Downloading -> s.release
        is UpdateState.Verifying -> s.release
        is UpdateState.Ready -> s.release
        is UpdateState.Installing -> s.release
        is UpdateState.Failed -> s.release
        UpdateState.Idle -> offered
    }

    DisposableEffect(Unit) {
        Updates.watching = true
        Updates.clearNotification(context)
        onDispose { Updates.watching = false }
    }

    Column(Modifier.fillMaxSize().background(c.ground)) {
        ScreenHeader(
            when (state) {
                is UpdateState.Downloading, is UpdateState.Verifying -> "Getting ${release?.version.orEmpty()}"
                is UpdateState.Ready, is UpdateState.Installing -> "Ready to install"
                else -> "A new Memora"
            },
            onBack,
        )
        if (release == null) {
            Latest(installed)
            return@Column
        }
        when (val s = state) {
            is UpdateState.Downloading, is UpdateState.Verifying -> Downloading(release, s)
            is UpdateState.Ready, is UpdateState.Installing -> Install(release, s)
            else -> WhatsNew(release, installed, s as? UpdateState.Failed, onBack)
        }
    }
}

/** Already up to date: Kabu asleep on his sky panel, with the version number. */
@Composable
private fun ColumnScope.Latest(installed: String) {
    val c = theme.c
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
    ) {
        SkyPanel(Cloud(0.06f, 18.dp, 0.85f), Cloud(0.68f, 82.dp, 1f)) {
            Kabu(KabuPose.QUIET, 170.dp)
            Text(
                "You have the latest version", fontFamily = DisplayFont, fontWeight = FontWeight.Bold,
                fontSize = 20.sp, lineHeight = 26.sp, color = c.ink, textAlign = TextAlign.Center,
            )
            Text(installed, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = c.muted)
        }
    }
}

/** A sky panel with rounded corners and a few clouds behind the content. */
@Composable
private fun SkyPanel(
    vararg clouds: Cloud,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = theme.c
    Column(
        modifier.fillMaxWidth().clip(Round.hero).background(c.sky).clouds(c.cloud, *clouds).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun ColumnScope.WhatsNew(release: Release, installed: String, failed: UpdateState.Failed?, onBack: () -> Unit) {
    val c = theme.c
    val context = LocalContext.current
    val largeText = LocalDensity.current.fontScale > 1.3f
    val panel = Modifier.fillMaxWidth().clip(Round.hero).background(c.festivalBg)

    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (largeText) Column(
            panel.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Kabu(KabuPose.READY, 110.dp)
            HeroText(release, installed, Modifier.fillMaxWidth())
        } else Row(panel.padding(start = 18.dp, top = 16.dp, end = 8.dp), verticalAlignment = Alignment.Bottom) {
            HeroText(release, installed, Modifier.weight(1f).padding(bottom = 18.dp))
            Kabu(KabuPose.READY, 150.dp)
        }

        if (failed != null) {
            val title = if (failed.notGenuine) failed.message else "The download stopped"
            val body = if (failed.notGenuine) {
                "It was deleted and nothing was installed. Try again on another network, or download Memora from the GitHub page."
            } else failed.message
            Column(
                Modifier.fillMaxWidth().panel(c.stampSoft, c.stamp).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(title, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.stampDeep)
                Text(body, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
            }
        }

        PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), gap = 12.dp) {
            SectionTitle("What’s new")
            release.notes.forEach { note ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.padding(top = 8.dp).size(5.dp).clip(CircleShape).background(c.stamp))
                    Text(note, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 21.sp, color = c.ink)
                }
            }
            LinkText("Full notes on GitHub", { openPage(context, release.pageUrl) })
        }

        Row(
            Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LineIcon(Ic.LOCK, c.ok, size = 18)
            Text(
                "Your people and settings stay as they are. Memora checks the download is genuine first.",
                Modifier.weight(1f), fontSize = 14.sp, lineHeight = 19.sp, color = c.muted,
            )
        }
    }
    BottomBar {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PostButton(
                if (failed != null) "Try again" else "Download and install",
                { Updates.reset(); Updates.download(context, release) },
                Modifier.fillMaxWidth(), look = Look.MAIN, height = 54.dp, fontSize = 16,
                icon = if (failed != null) Ic.REFRESH else null,
            )
            FitRow(listOf("Later", "Skip this version"), GHOST_LABEL, side = 20.dp, gap = 8.dp) { i, modifier, _ ->
                if (i == 0) {
                    PostButton("Later", onBack, modifier, look = Look.GHOST, height = 48.dp, fontSize = 15)
                } else {
                    PostButton(
                        "Skip this version", { Updates.skip(release); Updates.reset(); onBack() },
                        modifier, look = Look.GHOST, height = 48.dp, fontSize = 15,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroText(release: Release, installed: String, modifier: Modifier = Modifier) {
    val c = theme.c
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Special delivery", fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.festivalInk)
        Text(
            "Memora ${release.version}", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
            fontSize = 28.sp, lineHeight = 32.sp, color = c.festivalInk,
        )
        Text(
            updateLine(installed, releasedOn(release), megabytes(release.apkSize)),
            fontSize = 15.sp, lineHeight = 20.sp, color = c.festivalInk,
        )
    }
}

/** The one-line version summary in a release's hero panel. */
internal fun updateLine(installed: String, released: String?, size: String): String =
    "You have $installed." + (if (released != null) " Released $released," else "") + " $size."

@Composable
private fun ColumnScope.Downloading(release: Release, state: UpdateState) {
    val c = theme.c
    val read = (state as? UpdateState.Downloading)?.read ?: release.apkSize
    val fraction = if (release.apkSize > 0) (read.toFloat() / release.apkSize).coerceIn(0f, 1f) else 0f
    val checking = state is UpdateState.Verifying
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkyPanel(Cloud(0.06f, 18.dp, 0.85f), Cloud(0.70f, 86.dp, 1f)) {
            Kabu(KabuPose.SENT, 170.dp)
            Text(
                "${(fraction * 100).toInt()}%", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold,
                fontSize = 44.sp, lineHeight = 46.sp, color = c.ink,
            )
            Text(
                "${megabytes(read, unit = false)} of ${megabytes(release.apkSize)}",
                fontSize = 15.sp, lineHeight = 20.sp, color = c.muted,
            )
            Box(
                Modifier.fillMaxWidth().height(12.dp).clip(Round.pill).background(c.route.copy(alpha = 0.3f))
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(Round.pill).background(c.stamp))
            }
            Text(
                if (checking) "Here. Checking it’s genuine…" else "On its way from GitHub.",
                fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.ink, textAlign = TextAlign.Center,
            )
        }

        PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), gap = 0.dp) {
            Step(if (checking) StepMark.DONE else StepMark.NOW, "Download", release.apkName)
            Divider()
            Step(if (checking) StepMark.NOW else StepMark.LATER, "Check it’s genuine", "Matches the release fingerprint and is signed like the Memora you have")
            Divider()
            Step(StepMark.LATER, "Install", "Android asks you to confirm")
        }
    }
    BottomBar {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "You can leave this screen. A notification shows when it’s ready.",
                Modifier.fillMaxWidth(), fontSize = 14.sp, lineHeight = 19.sp, color = c.muted, textAlign = TextAlign.Center,
            )
            if (!checking) PostButton("Cancel download", { Updates.cancel() }, Modifier.fillMaxWidth(), look = Look.SOFT, height = 50.dp)
        }
    }
}

private enum class StepMark { DONE, NOW, LATER }

@Composable
private fun Step(mark: StepMark, title: String, hint: String) {
    val c = theme.c
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (mark) {
            StepMark.DONE -> Box(Modifier.size(30.dp).clip(CircleShape).background(c.ok), contentAlignment = Alignment.Center) {
                LineIcon(Ic.CHECK, c.onOk, size = 16)
            }
            StepMark.NOW -> Box(Modifier.size(30.dp).clip(CircleShape).background(c.ink), contentAlignment = Alignment.Center) {
                LineIcon(Ic.RIGHT, c.onInk, size = 16)
            }
            StepMark.LATER -> Box(Modifier.size(30.dp).outline(c.faint, 2.dp, radius = 15.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ink)
            Text(hint, fontSize = 15.sp, lineHeight = 20.sp, color = c.muted)
        }
        if (mark == StepMark.NOW) Text("Now", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.stamp)
    }
}

@Composable
private fun ColumnScope.Install(release: Release, state: UpdateState) {
    val c = theme.c
    val context = LocalContext.current
    var resumed by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { resumed++ } }
    val allowed = remember(resumed) { Updates.canInstall(context) }
    val installing = state is UpdateState.Installing
    // Show Android's prompt by itself once; after a Cancel there, it waits for the button.
    var autoStarted by remember { mutableStateOf(false) }
    LaunchedEffect(allowed, state is UpdateState.Ready) {
        if (allowed && state is UpdateState.Ready && !autoStarted) {
            autoStarted = true
            Updates.install(context)
        }
    }

    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkyPanel(Cloud(0.06f, 18.dp, 0.85f), Cloud(0.68f, 82.dp, 1f)) {
            Kabu(KabuPose.READY, 150.dp)
        }

        PaperCard(padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), gap = 0.dp) {
            Step(StepMark.DONE, "Download", release.apkName)
            Divider()
            Step(StepMark.DONE, "Check it’s genuine", "Fingerprint and signature match")
            Divider()
            Step(
                if (allowed) StepMark.NOW else StepMark.LATER, "Install",
                if (installing) "Waiting for Android…" else "Android asks you to confirm",
            )
        }

        if (!allowed) Column(
            Modifier.fillMaxWidth().panel(c.festivalBg, c.festival).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("First time only", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.festivalInk)
            Text("Allow Memora to install updates", fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.festivalInk)
            Text(
                "Android needs your OK once. Turn on “Allow from this source”, then come back.",
                fontSize = 15.sp, lineHeight = 20.sp, color = c.festivalInk,
            )
            PostButton("Open Android settings", { context.startActivity(Updates.permissionIntent(context)) }, Modifier.fillMaxWidth(), height = 48.dp)
        } else Text(
            if (installing) "Android is asking you to confirm. Tap Update."
            else "All set. Memora restarts on ${release.version} after the install.",
            Modifier.padding(horizontal = 4.dp), fontSize = 15.sp, lineHeight = 21.sp, color = c.muted,
        )
    }
    BottomBar {
        PostButton(
            if (installing) "Installing…" else "Install now", { Updates.install(context) },
            Modifier.fillMaxWidth(), look = Look.MAIN, height = 54.dp, fontSize = 16, enabled = allowed && !installing,
        )
    }
}

private fun openPage(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

internal fun megabytes(bytes: Long, unit: Boolean = true): String =
    "%.1f".format(java.util.Locale.ROOT, bytes / (1024.0 * 1024.0)) + if (unit) " MB" else ""

internal fun releasedOn(release: Release): String? =
    runCatching { LocalDate.parse(release.publishedAt) }.getOrNull()?.let { d ->
        "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}" + if (d.year != LocalDate.now().year) " ${d.year}" else ""
    }
