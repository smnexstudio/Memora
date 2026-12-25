package com.smnexstudio.memora.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smnexstudio.memora.R
import com.smnexstudio.memora.data.EventType

// One look, in light and dark, taken from Kabu the pigeon: sky behind, white cards, the red of
// the cap for main actions, and the violet, green and gold of the neck and beak for event types.

/** Baloo 2: titles, names and numerals. It has no italic, so italic asks get the upright face, never a slanted fake. */
@OptIn(ExperimentalTextApi::class)
val DisplayFont = FontFamily(
    listOf(FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).flatMap { w ->
        listOf(FontStyle.Normal, FontStyle.Italic).map { s ->
            Font(R.font.baloo2_variable, w, s, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
        }
    },
)

/** Mukta: everything else. Like Baloo 2, it covers Latin and Devanagari. */
val BodyFont = FontFamily(
    Font(R.font.mukta_medium, FontWeight.Normal),
    Font(R.font.mukta_medium, FontWeight.Medium),
    Font(R.font.mukta_semibold, FontWeight.SemiBold),
    Font(R.font.mukta_bold, FontWeight.Bold),
)

/** Caveat: the wish itself, as it's written on a card. Nothing else in the app is handwritten. */
val HandFont = FontFamily(
    Font(R.font.caveat_medium, FontWeight.Medium),
    Font(R.font.caveat_bold, FontWeight.Bold),
)

/** Great Vibes: the script on the letter card designs. */
val ScriptFont = FontFamily(Font(R.font.great_vibes, FontWeight.Normal))

data class Palette(
    val ground: Color,      // behind everything
    val paper: Color,       // cards
    val paperAlt: Color,    // sheets, sunken areas
    val ink: Color,         // text, selected chips
    val onInk: Color,
    val muted: Color,       // second lines
    val faint: Color,       // placeholders, other months' days, outlines of controls
    val line: Color,        // dividers
    val shadow: Color,      // the edge of a pictured card or envelope
    val sky: Color,         // Kabu's panels, secondary buttons
    val cloud: Color,       // clouds on the sky
    val route: Color,       // Kabu's dotted flight path
    val stamp: Color,       // cap red: main actions
    val onStamp: Color,     // on the red, and on every event colour
    val stampSoft: Color,
    val stampDeep: Color,   // red text
    val festival: Color,
    val festivalBg: Color,
    val festivalInk: Color,
    val ok: Color,
    val onOk: Color,
    val okSoft: Color,
)

val LIGHT = Palette(
    ground = Color(0xFFF4F8FC), paper = Color(0xFFFFFFFF), paperAlt = Color(0xFFEAF1F9),
    ink = Color(0xFF16263F), onInk = Color(0xFFFFFFFF), muted = Color(0xFF4A5B76), faint = Color(0xFF5C6C85),
    line = Color(0xFFD9E4EF), shadow = Color(0xFFC9D7E6),
    sky = Color(0xFFCDDFF1), cloud = Color(0xFFE4EEF8), route = Color(0xFF7F9DBF),
    stamp = Color(0xFFB93A2B), onStamp = Color(0xFFFFFFFF), stampSoft = Color(0xFFFBE3DE), stampDeep = Color(0xFF8A271C),
    festival = Color(0xFF8A5600), festivalBg = Color(0xFFFCEBC8), festivalInk = Color(0xFF4A3300),
    ok = Color(0xFF1F7058), onOk = Color(0xFFFFFFFF), okSoft = Color(0xFFD8EFE7),
)

val DARK = Palette(
    ground = Color(0xFF101A2B), paper = Color(0xFF1A2740), paperAlt = Color(0xFF152136),
    ink = Color(0xFFEEF3FA), onInk = Color(0xFF101A2B), muted = Color(0xFFAEBDD3), faint = Color(0xFF8E9FB8),
    line = Color(0xFF2C3D5A), shadow = Color(0xFF0A111E),
    sky = Color(0xFF22395A), cloud = Color(0xFF2B466C), route = Color(0xFF5F7FA6),
    stamp = Color(0xFFF08A78), onStamp = Color(0xFF2A0F0A), stampSoft = Color(0xFF42262A), stampDeep = Color(0xFFFFB9AC),
    festival = Color(0xFFF0BC62), festivalBg = Color(0xFF3A3120), festivalInk = Color(0xFFF7DDA8),
    ok = Color(0xFF74CDB1), onOk = Color(0xFF06231A), okSoft = Color(0xFF1C3B3B),
)

/** An event type's colour, and the pale tint of it that sits behind initials and icons. */
data class TypeColor(val solid: Color, val soft: Color)

val LIGHT_TYPES = mapOf(
    EventType.BIRTHDAY to TypeColor(LIGHT.stamp, LIGHT.stampSoft),
    EventType.ANNIVERSARY to TypeColor(Color(0xFF6B4FA3), Color(0xFFE9E2F6)),
    EventType.OTHER to TypeColor(LIGHT.ok, LIGHT.okSoft),
)
val DARK_TYPES = mapOf(
    EventType.BIRTHDAY to TypeColor(DARK.stamp, DARK.stampSoft),
    EventType.ANNIVERSARY to TypeColor(Color(0xFFBBA5EE), Color(0xFF2F294B)),
    EventType.OTHER to TypeColor(DARK.ok, DARK.okSoft),
)

/** Corner shapes, soft all over. */
object Round {
    val tile = RoundedCornerShape(14.dp)
    val field = RoundedCornerShape(20.dp)
    val card = RoundedCornerShape(24.dp)
    val hero = RoundedCornerShape(32.dp)
    val sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val pill = CircleShape
}

data class MemoraTheme(val dark: Boolean, val c: Palette, val types: Map<EventType, TypeColor>) {
    /** Stamp and dot colour for an event type. */
    fun type(t: EventType) = types.getValue(t).solid

    /** The pale tint of an event type's colour. */
    fun soft(t: EventType) = types.getValue(t).soft
}

val LocalMemora = staticCompositionLocalOf { MemoraTheme(false, LIGHT, LIGHT_TYPES) }

/** Shorthand for the current theme inside composables. */
val theme: MemoraTheme @Composable get() = LocalMemora.current

private fun typography(): Typography {
    val base = Typography()
    fun TextStyle.body() = copy(fontFamily = BodyFont, letterSpacing = 0.sp)
    fun TextStyle.title() = copy(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
    return Typography(
        displayLarge = base.displayLarge.title(), displayMedium = base.displayMedium.title(), displaySmall = base.displaySmall.title(),
        headlineLarge = base.headlineLarge.title(), headlineMedium = base.headlineMedium.title(), headlineSmall = base.headlineSmall.title(),
        titleLarge = base.titleLarge.title(), titleMedium = base.titleMedium.body(), titleSmall = base.titleSmall.body(),
        bodyLarge = base.bodyLarge.body(), bodyMedium = base.bodyMedium.body(), bodySmall = base.bodySmall.body(),
        labelLarge = base.labelLarge.body(), labelMedium = base.labelMedium.body(), labelSmall = base.labelSmall.body(),
    )
}

private val SHAPES = Shapes(
    extraSmall = RoundedCornerShape(12.dp), small = Round.tile, medium = Round.field, large = Round.card, extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MemoraTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DARK else LIGHT
    // For Material's own controls: dialogs, checkboxes, sheets, progress.
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = c.stamp, onPrimary = c.onStamp, secondary = c.ink, onSecondary = c.onInk, background = c.ground, onBackground = c.ink,
        surface = c.paper, onSurface = c.ink, onSurfaceVariant = c.muted, surfaceContainerHigh = c.paper, surfaceContainerLow = c.paperAlt,
        outline = c.faint, outlineVariant = c.line, error = c.stamp, onError = c.onStamp,
    )
    CompositionLocalProvider(LocalMemora provides MemoraTheme(dark, c, if (dark) DARK_TYPES else LIGHT_TYPES)) {
        MaterialTheme(colorScheme = scheme, typography = typography(), shapes = SHAPES, content = content)
    }
}

/** Colour behind the clock and icons while a screen draws right up to the top, or null for the ground. */
var statusStrip: Color? by mutableStateOf(null)
