package com.smnexstudio.memora.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.R
import com.smnexstudio.memora.data.EventType

/** Kabu's poses. The art comes from branding/kabu/generate_kabu.mjs. */
enum class KabuPose(@DrawableRes val res: Int) {
    /** Waving: first launch, a friendly note. */
    HELLO(R.drawable.kabu_hello),
    /** A letter in the beak: a wish to send today. */
    READY(R.drawable.kabu_ready),
    /** Ringing a bell: a date coming up, reminders. */
    SOON(R.drawable.kabu_soon),
    PARTY(R.drawable.kabu_party),
    /** A marigold garland. */
    FESTIVAL(R.drawable.kabu_festival),
    /** The garland and a lit lamp. */
    DIWALI(R.drawable.kabu_diwali),
    /** Flying off with the letter. */
    SENT(R.drawable.kabu_sent),
    MISSED(R.drawable.kabu_missed),
    /** Asleep: nothing due. */
    QUIET(R.drawable.kabu_quiet),
    /** Standing by, for small sizes. */
    PERCH(R.drawable.kabu_perch),
}

/**
 * An "other" event may be a funeral or a remembrance, so there Kabu just stands by:
 * no party hat, no letter with a heart, no smile. One such event in a group is enough.
 */
fun KabuPose.calmFor(types: Collection<EventType>) = if (EventType.OTHER in types) KabuPose.PERCH else this

fun KabuPose.calmFor(type: EventType) = calmFor(listOf(type))

/** Kabu the carrier pigeon. Decorative unless [label] is given. The width follows the art's 8:9 shape. */
@Composable
fun Kabu(pose: KabuPose, height: Dp, modifier: Modifier = Modifier, label: String? = null) =
    Image(painterResource(pose.res), label, modifier.size(height * 8 / 9, height))

/** Kabu with a speech bubble. The words must make sense on their own: Kabu isn't read out. */
@Composable
fun KabuSays(text: AnnotatedString, pose: KabuPose, modifier: Modifier = Modifier, height: Dp = 96.dp) {
    val c = theme.c
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Kabu(pose, height, Modifier.offset(x = (-4).dp))
        Box(
            Modifier.weight(1f).drawBehind {
                val tail = Path().apply {
                    moveTo(1f, size.height / 2 - 9.dp.toPx())
                    lineTo(-10.dp.toPx(), size.height / 2)
                    lineTo(1f, size.height / 2 + 9.dp.toPx())
                    close()
                }
                drawPath(tail, c.paper)
            }.background(c.paper, Round.field).padding(horizontal = 16.dp, vertical = 12.dp),
        ) { Text(text, fontSize = 16.sp, lineHeight = 22.sp, color = c.ink) }
    }
}

@Composable
fun KabuSays(text: String, pose: KabuPose, modifier: Modifier = Modifier, height: Dp = 96.dp) =
    KabuSays(AnnotatedString(text), pose, modifier, height)

/** A cloud: where its left edge sits as a share of the width, how far down, and its size. */
data class Cloud(val x: Float, val y: Dp, val scale: Float = 1f)

private val CLOUD by lazy { PathParser().parsePathString("M20 46a17 17 0 0 1 2-34 26 26 0 0 1 48-2 20 20 0 0 1 28 14 11 11 0 0 1 2 22z").toPath() }

/** Clouds behind the content, for Kabu's sky panels. Clip first, so they stop at the panel's edge. */
fun Modifier.clouds(color: Color, vararg clouds: Cloud) = drawBehind {
    clouds.forEach { k ->
        translate(size.width * k.x, k.y.toPx()) {
            scale(k.scale * density, pivot = Offset.Zero) { drawPath(CLOUD, color) }
        }
    }
}
