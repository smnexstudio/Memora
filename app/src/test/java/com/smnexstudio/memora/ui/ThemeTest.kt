package com.smnexstudio.memora.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.smnexstudio.memora.data.EventType
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every pair of colours that text is set in must stay readable, in light and dark. */
class ThemeTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun check(look: String, c: Palette, types: Map<EventType, TypeColor>) {
        val low = mutableListOf<String>()
        fun text(name: String, fg: Color, bg: Color, atLeast: Float = 4.5f) {
            val r = contrast(fg, bg)
            if (r < atLeast) low += "$look: $name is %.2f, needs $atLeast".format(r)
        }
        for ((on, bg) in listOf("ground" to c.ground, "paper" to c.paper, "paperAlt" to c.paperAlt)) {
            text("ink on $on", c.ink, bg)
            text("muted on $on", c.muted, bg)
            text("faint on $on", c.faint, bg)
            text("stampDeep on $on", c.stampDeep, bg)
        }
        text("ink on sky", c.ink, c.sky)
        text("onInk on ink", c.onInk, c.ink)
        text("onStamp on stamp", c.onStamp, c.stamp)
        text("onStamp on festival", c.onStamp, c.festival)
        text("onOk on ok", c.onOk, c.ok)
        text("festivalInk on festivalBg", c.festivalInk, c.festivalBg)
        text("stamp on paper", c.stamp, c.paper)
        text("ok on paper", c.ok, c.paper)
        text("nav icon on its pill", c.stamp, c.stampSoft, atLeast = 3f)
        for ((type, k) in types) {
            text("onStamp on $type", c.onStamp, k.solid)
            text("$type initials on their tint", k.solid, k.soft)
        }
        for ((name, k) in listOf("stamp" to c.stamp, "ok" to c.ok, "muted" to c.muted, "festival" to c.festival)) {
            text("$name label on its tint", k, k.copy(alpha = 0.14f).compositeOver(c.paper))
        }
        assertTrue(low.joinToString("\n"), low.isEmpty())
    }

    @Test fun lightIsReadable() = check("light", LIGHT, LIGHT_TYPES)
    @Test fun darkIsReadable() = check("dark", DARK, DARK_TYPES)
}
