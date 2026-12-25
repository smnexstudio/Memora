package com.smnexstudio.memora.ui

import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer

/** The smallest a tap target may be. */
val TOUCH = 48.dp

// ---- Surfaces ----

/** A soft white card on the ground. */
fun Modifier.paper(fill: Color) = clip(Round.card).background(fill)

/** A tinted panel with a thin edge in its own colour: notices, festivals, something to fix. */
fun Modifier.panel(fill: Color, edge: Color, width: Dp = 1.5.dp) = clip(Round.field).background(fill).border(width, edge, Round.field)

/** The box of one choice among tiles: red-edged when it's the chosen one. */
fun Modifier.choice(on: Boolean, c: Palette) = panel(if (on) c.stampSoft else c.paper, if (on) c.stamp else c.shadow)

/** A thin rounded outline. */
fun Modifier.outline(color: Color, width: Dp = 1.5.dp, radius: Dp = 14.dp) = border(width, color, RoundedCornerShape(radius))

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(18.dp),
    gap: Dp = 10.dp,
    fill: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    modifier.fillMaxWidth().paper(fill ?: theme.c.paper)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .padding(padding),
    verticalArrangement = Arrangement.spacedBy(gap),
    content = content,
)

// ---- Stamps & tags ----

/** A postage stamp's edge: a row of small half-round bites along every side. */
object StampShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tooth = with(density) { 6.dp.toPx() }
        val r = tooth * 0.3f
        val nx = max(2, (size.width / tooth).roundToInt())
        val ny = max(2, (size.height / tooth).roundToInt())
        val ux = size.width / nx
        val uy = size.height / ny
        fun bite(x: Float, y: Float) = Rect(x - r, y - r, x + r, y + r)
        val path = Path().apply {
            moveTo(0f, 0f)
            for (i in 0 until nx) arcTo(bite((i + 0.5f) * ux, 0f), 180f, -180f, false)
            lineTo(size.width, 0f)
            for (i in 0 until ny) arcTo(bite(size.width, (i + 0.5f) * uy), 270f, -180f, false)
            lineTo(size.width, size.height)
            for (i in nx - 1 downTo 0) arcTo(bite((i + 0.5f) * ux, size.height), 0f, -180f, false)
            lineTo(0f, size.height)
            for (i in ny - 1 downTo 0) arcTo(bite(0f, (i + 0.5f) * uy), 90f, -180f, false)
            close()
        }
        return Outline.Generic(path)
    }
}

/** A postage stamp with a day, an age or years married on it, and a word under it ("Oct", "today"). */
@Composable
fun Stamp(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    width: Dp = 50.dp,
    height: Dp = 56.dp,
    fontSize: Int = 21,
    caption: String? = null,
) {
    val fg = theme.c.onStamp
    Column(
        // Grows with the text size, so large text isn't cut.
        modifier.sizeIn(minWidth = width, minHeight = height).background(color, StampShape).padding(horizontal = 5.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = fontSize.sp, lineHeight = (fontSize * 1.1f).sp,
            color = fg, maxLines = 1, textAlign = TextAlign.Center,
        )
        if (caption != null) Text(caption, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
    }
}

/** A person's initials on a round, in their event type's colours. */
@Composable
fun Avatar(name: String, color: Color, soft: Color, modifier: Modifier = Modifier, size: Dp = 48.dp) =
    Box(modifier.size(size).clip(CircleShape).background(soft), contentAlignment = Alignment.Center) {
        // Sized by the round, not by the text size setting: the name is always beside it in full.
        val sp = with(LocalDensity.current) { (size * 0.38f).toSp() }
        Text(initials(name), fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = sp, lineHeight = sp, color = color, maxLines = 1)
    }

fun initials(name: String): String =
    name.trim().split(Regex("[\\s&]+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }

/** A small state label: "Sent", "Allowed", "Fix", "May shift by a day". */
@Composable
fun RubberStamp(text: String, color: Color, modifier: Modifier = Modifier, fontSize: Int = 13) =
    Text(
        text, modifier.clip(Round.pill).background(color.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 3.dp),
        fontSize = fontSize.sp, lineHeight = (fontSize * 1.35f).sp, fontWeight = FontWeight.Bold, color = color,
    )

/** "★ Milestone" for big birthdays and anniversaries. */
@Composable
fun MilestoneTag(label: String, modifier: Modifier = Modifier) {
    val c = theme.c
    Text(
        "★ $label", modifier.clip(Round.pill).background(c.festivalBg).padding(horizontal = 10.dp, vertical = 3.dp),
        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.festivalInk,
    )
}

/** An icon on a tinted, rounded square: the start of a settings row. */
@Composable
fun IconTile(icon: Ic, color: Color, soft: Color, modifier: Modifier = Modifier) =
    Box(modifier.size(40.dp).clip(Round.tile).background(soft), contentAlignment = Alignment.Center) { LineIcon(icon, color, size = 20) }

// ---- Buttons ----

/** [MAIN]: the one main action, cap red. [SOFT]: sky blue. [GHOST]: text only. [SEND]: green, for opening WhatsApp. [PAPER]: white, on a sky background. [DELETE]: true red in light and dark. */
enum class Look { MAIN, SOFT, GHOST, SEND, PAPER, DELETE }

@Composable
fun PostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    look: Look = Look.MAIN,
    height: Dp = 54.dp,
    enabled: Boolean = true,
    icon: Ic? = null,
    stacked: Boolean = false,
    fontSize: Int = 17,
) {
    val c = theme.c
    val (bg, fg) = when (look) {
        Look.MAIN -> c.stamp to c.onStamp
        Look.SOFT -> c.sky to c.ink
        Look.GHOST -> Color.Transparent to c.ink
        Look.SEND -> c.ok to c.onOk
        Look.PAPER -> c.paper to c.ink
        Look.DELETE -> Color(0xFFC62828) to Color.White
    }
    val alpha = if (enabled) 1f else 0.45f
    val content: @Composable () -> Unit = {
        if (icon != null) LineIcon(icon, fg.copy(alpha = alpha), size = 20)
        Text(
            text, fontSize = fontSize.sp, lineHeight = (fontSize * 1.25f).sp, fontWeight = FontWeight.Bold, color = fg.copy(alpha = alpha),
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
    val base = modifier
        .heightIn(min = maxOf(height, TOUCH))
        .clip(if (stacked) Round.card else RoundedCornerShape(27.dp))
        .background(if (enabled) bg else bg.copy(alpha = bg.alpha * 0.45f))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = if (stacked) 8.dp else 20.dp, vertical = 6.dp)
    if (stacked) Column(base, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) { content() }
    else Row(base, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) { content() }
}

/** Round white icon button. */
@Composable
fun CircleIconButton(icon: Ic, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = theme.c
    Box(
        modifier.size(TOUCH).clip(CircleShape).background(c.paper)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LineIcon(icon, c.ink, size = 21) }
}

/** Bare icon button. */
@Composable
fun IconTap(icon: Ic, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color? = null, size: Int = 22) {
    Box(
        modifier.size(TOUCH).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LineIcon(icon, color ?: theme.c.ink, size = size) }
}

/** A quiet text action beside a title or in a line of text: "Add", "Back up", "2 missed". */
@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color? = null) {
    Box(
        modifier.heightIn(min = TOUCH).clip(Round.tile).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(text, color = color ?: theme.c.stampDeep, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

/** On/off chip: filled with ink when selected, white otherwise. */
@Composable
fun ToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dot: Color? = null,
    enabled: Boolean = true,
    height: Dp = TOUCH,
) {
    val c = theme.c
    val fg = if (selected) c.onInk else if (enabled) c.ink else c.faint
    Row(
        modifier
            .heightIn(min = height)
            .clip(Round.pill)
            .background(if (selected) c.ink else c.paper)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (dot != null) Dot(if (selected) c.onInk else dot, 8)
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
    }
}

/**
 * A few choices sharing a row's width. When a label wouldn't fit on one line (large text, a
 * narrow phone) they stack instead, so no word is cut or split. [side] is the space an item
 * keeps free on each side of its label. An item gets its modifier and whether it's stacked.
 */
@Composable
fun FitRow(labels: List<String>, style: TextStyle, side: Dp, gap: Dp = 8.dp, item: @Composable (index: Int, modifier: Modifier, stacked: Boolean) -> Unit) {
    val measurer = rememberTextMeasurer()
    val widest = with(LocalDensity.current) { labels.maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }.toDp() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val each = (maxWidth - gap * (labels.size - 1)) / labels.size
        if (widest + side * 2 <= each) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            labels.indices.forEach { item(it, Modifier.weight(1f), false) }
        } else Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            labels.indices.forEach { item(it, Modifier.fillMaxWidth(), true) }
        }
    }
}

/** Pick one of a few, on a white card: the chosen one is filled with ink. */
@Composable
fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    val c = theme.c
    val style = TextStyle(fontFamily = BodyFont, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
    FitRow(options.map { it.second }, style, side = 8.dp) { i, modifier, _ ->
        val (value, label) = options[i]
        val on = value == selected
        Box(
            modifier.heightIn(min = TOUCH).clip(Round.pill).background(if (on) c.ink else c.paperAlt)
                .clickable(role = Role.RadioButton) { onPick(value) }.semantics { this.selected = on }.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = style, color = if (on) c.onInk else c.ink, maxLines = 1) }
    }
}

// ---- Headers & text ----

/** Header of a pushed screen: back (or close) arrow, title, optional action. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, close: Boolean = false, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 4.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconTap(if (close) Ic.CLOSE else Ic.BACK, if (close) "Close" else "Back", onBack)
        Text(
            title, Modifier.weight(1f).padding(start = if (onBack == null) 12.dp else 4.dp).semantics { heading() },
            fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp,
            color = theme.c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        action?.invoke()
    }
}

/** Big title of a main tab, with an optional line above or below. */
@Composable
fun TabTitle(title: String, modifier: Modifier = Modifier, above: String? = null, below: String? = null) {
    val c = theme.c
    Column(modifier) {
        above?.let { Text(it, fontSize = 15.sp, color = c.muted) }
        Text(title, Modifier.semantics { heading() }, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 36.sp, color = c.ink)
        below?.let { Text(it, fontSize = 15.sp, color = c.muted) }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, size: Int = 20) =
    Text(
        text, modifier.semantics { heading() }, fontFamily = DisplayFont, fontWeight = FontWeight.Bold,
        fontSize = size.sp, lineHeight = (size * 1.3f).sp, color = theme.c.ink,
    )

/** The words of a wish, as they look on the card. For anything Memora itself says, use plain text. */
@Composable
fun Handwriting(text: String, modifier: Modifier = Modifier, size: Int = 23, color: Color? = null, bold: Boolean = false, lineHeight: Int? = null) =
    Text(
        text, modifier, fontFamily = HandFont, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        fontSize = size.sp, lineHeight = (lineHeight ?: (size * 1.2f).roundToInt()).sp, color = color ?: theme.c.ink,
    )

/** A thin line between rows of a card. */
@Composable
fun Divider(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(theme.c.line))

@Composable
fun Dot(color: Color, size: Int = 6, square: Boolean = false) =
    Box(Modifier.size(size.dp).clip(if (square) RoundedCornerShape(1.dp) else CircleShape).background(color))

// ---- Inputs ----

@Composable
private fun FieldLabel(label: String) = Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = theme.c.ink)

/** A labelled box of text. The edge turns to ink while typing. */
@Composable
fun LabelField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val c = theme.c
    var focused by remember { mutableStateOf(false) }
    val style = TextStyle(fontFamily = BodyFont, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = c.ink)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true, textStyle = style, cursorBrush = SolidColor(c.stamp),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(Modifier.field(c, focused).heightIn(min = 54.dp).padding(horizontal = 18.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = style.copy(color = c.faint), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
    }
}

private fun Modifier.field(c: Palette, focused: Boolean) =
    fillMaxWidth().clip(Round.field).background(c.paper).border(BorderStroke(if (focused) 2.dp else 1.dp, if (focused) c.ink else c.faint), Round.field)

/** A tap target styled like [LabelField], for pickers. */
@Composable
fun LabelPicker(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, placeholder: Boolean = false) {
    val c = theme.c
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        Box(
            Modifier.field(c, false).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }
                .heightIn(min = 54.dp).padding(horizontal = 18.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) { Text(value, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (placeholder) c.faint else c.ink) }
    }
}

/** Free text over several lines, straight on its card. [handwritten] for a wish, plain for notes. */
@Composable
fun NoteField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    minLines: Int = 3,
    handwritten: Boolean = false,
) {
    val c = theme.c
    val style = if (handwritten) TextStyle(fontFamily = HandFont, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 30.sp, color = c.ink)
    else TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 23.sp, color = c.ink)
    BasicTextField(
        value = value, onValueChange = onChange, textStyle = style, cursorBrush = SolidColor(c.stamp), minLines = minLines,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = c.faint))
                inner()
            }
        },
    )
}

/** Pill-shaped single line, for search and quick notes. On a white card, set [onCard] so it stands out. */
@Composable
fun BoxField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leading: Ic? = null,
    onCard: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = theme.c
    Row(
        modifier.heightIn(min = 52.dp).clip(Round.pill).background(if (onCard) c.paperAlt else c.paper).padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leading != null) LineIcon(leading, c.muted, size = 20)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = c.ink), cursorBrush = SolidColor(c.stamp),
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(Modifier.heightIn(min = TOUCH), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, fontSize = 16.sp, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
        trailing?.invoke()
    }
}

@Composable
fun PaperSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?, enabled: Boolean = true) {
    val c = theme.c
    Switch(
        checked, onChange, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = c.ok, checkedThumbColor = c.onOk, checkedBorderColor = c.ok,
            uncheckedTrackColor = c.paperAlt, uncheckedBorderColor = c.faint, uncheckedThumbColor = c.faint,
        ),
    )
}

/** A row inside a card: an optional icon, title and hint on the left, anything on the right. */
@Composable
fun CardRow(
    title: String,
    hint: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = theme.c
    Row(
        modifier.fillMaxWidth().heightIn(min = 62.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = c.ink)
            hint?.let { Text(it, fontSize = 14.sp, lineHeight = 19.sp, color = c.muted) }
        }
        trailing?.invoke()
    }
}

/** A setting that's on or off. The whole row turns it, and reads as one switch. */
@Composable
fun SwitchRow(title: String, hint: String?, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) =
    CardRow(title, hint, Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)) { PaperSwitch(checked, null, enabled) }

@Composable
fun Chevron() = LineIcon(Ic.RIGHT, theme.c.muted, size = 18)

/** Fixed bar at the bottom of a form, e.g. "Save event". */
@Composable
fun BottomBar(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxWidth().background(theme.c.ground).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 16.dp)) { content() }
