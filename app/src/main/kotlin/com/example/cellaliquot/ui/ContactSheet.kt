package com.example.cellaliquot.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cellaliquot.calc.Part
import kotlin.math.exp
import kotlin.random.Random

/*
 * Contact Sheet design system, translated to Compose.
 * Grey ground, ink text, red only as a mark, oxblood only on index chips,
 * contour placemats only inside frames. Square corners, hairline frames,
 * no shadows or gradients.
 */

@Immutable
data class SheetColors(
    val ground: Color,
    val ink: Color,
    val inkMuted: Color,
    val hairline: Color,
    val frameEmpty: Color,
    val oxblood: Color = Color(0xFF5E1222),
    val onOxblood: Color = Color(0xFFEDEDED),
    val red: Color = Color(0xFFC0291C),
    val contour: Color,
    val contourIndex: Color
)

val DarkSheet = SheetColors(
    ground = Color(0xFF161616), ink = Color(0xFFEDEDED), inkMuted = Color(0xFFADADAD),
    hairline = Color(0xFFADADAD), frameEmpty = Color(0xFF2E1519),
    contour = Color(0xFF5E1222), contourIndex = Color(0xFF7F2438)
)

val LightSheet = SheetColors(
    ground = Color(0xFFEDEDED), ink = Color(0xFF161616), inkMuted = Color(0xFF5C5C5C),
    hairline = Color(0xFF161616), frameEmpty = Color(0xFFE0E0E0),
    contour = Color(0xFFC9C9C9), contourIndex = Color(0xFFAFAFAF)
)

val LocalSheet = staticCompositionLocalOf { DarkSheet }

/** TeX Gyre Schola (a free Century Schoolbook), bundled in :core:ui. */
val HeadingFamily: FontFamily = com.example.labtools.core.ui.HeadingFamily
val BodyFamily: FontFamily = FontFamily.SansSerif

object SheetType {
    val kicker = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, lineHeight = 16.sp)
    val section = TextStyle(fontFamily = HeadingFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 2.sp, lineHeight = 17.sp)
    val index = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, lineHeight = 13.sp)
    val caption = TextStyle(fontFamily = BodyFamily, fontSize = 14.sp, lineHeight = 17.sp)
    val body = TextStyle(fontFamily = BodyFamily, fontSize = 17.sp, lineHeight = 23.sp)
    val field = TextStyle(fontFamily = BodyFamily, fontSize = 20.sp)
    val heading = TextStyle(fontFamily = HeadingFamily, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 32.sp)
    val figure = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp)
    val label = TextStyle(fontFamily = HeadingFamily, fontWeight = FontWeight.Bold, fontSize = 104.sp, letterSpacing = (-1).sp)
}

val Hairline: Dp = 1.5.dp

@Composable
fun ContactSheetTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkSheet else LightSheet
    // Material roles are mapped onto the sheet colors so dialogs and the
    // snackbar match; everything else uses LocalSheet directly.
    val scheme = if (dark) darkColorScheme(
        primary = c.ink, onPrimary = c.ground, background = c.ground, onBackground = c.ink,
        surface = c.ground, onSurface = c.ink, surfaceContainerHigh = c.ground, onSurfaceVariant = c.inkMuted,
        inverseSurface = c.ink, inverseOnSurface = c.ground, outline = c.hairline
    ) else lightColorScheme(
        primary = c.ink, onPrimary = c.ground, background = c.ground, onBackground = c.ink,
        surface = c.ground, onSurface = c.ink, surfaceContainerHigh = c.ground, onSurfaceVariant = c.inkMuted,
        inverseSurface = c.ink, inverseOnSurface = c.ground, outline = c.hairline
    )
    CompositionLocalProvider(LocalSheet provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** The red marker square, a kicker in capitals, and optional trailing action. */
@Composable
fun KickerRow(text: String, trailing: @Composable () -> Unit = {}) {
    val c = LocalSheet.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.5.dp).background(c.red))
        Spacer(Modifier.width(14.dp))
        Text(text.uppercase(), style = SheetType.section, color = c.inkMuted, modifier = Modifier.weight(1f))
        trailing()
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(c.ink))
}

/** Section label in kicker style. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = SheetType.kicker, color = LocalSheet.current.inkMuted, modifier = modifier)
}

/** Oxblood numbered tab, 01–04. */
@Composable
fun IndexChip(number: Int) {
    val c = LocalSheet.current
    Box(Modifier.size(width = 36.dp, height = 22.dp).background(c.oxblood), contentAlignment = Alignment.Center) {
        Text("%02d".format(number), style = SheetType.index, color = c.onOxblood)
    }
}

/** Text that bolds the amounts in a protocol step. */
fun Iterable<Part>.toAnnotated(): AnnotatedString = buildAnnotatedString {
    for (p in this@toAnnotated) {
        if (p.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p.text) } else append(p.text)
    }
}

/** Square, hairline-outlined text field. */
@Composable
fun SheetField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    description: String,
    isError: Boolean = false,
    errorText: String? = null,
    placeholder: String = "",
    height: Dp = 48.dp,
    textStyle: TextStyle = SheetType.field
) {
    val c = LocalSheet.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle.copy(color = c.ink),
        cursorBrush = SolidColor(c.ink),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier
            .height(height)
            .border(if (isError) 3.dp else Hairline, if (isError) c.ink else c.hairline)
            .semantics {
                contentDescription = description
                if (isError && errorText != null) error(errorText)
            },
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, style = textStyle, color = c.inkMuted)
                }
                inner()
            }
        }
    )
}

/** Error line under a field: red marker square plus ink text (red never carries words). */
@Composable
fun FieldError(text: String?, tag: String) {
    if (text == null) return
    val c = LocalSheet.current
    Row(Modifier.padding(top = 6.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(c.red))
        Spacer(Modifier.width(8.dp))
        Text(text, style = SheetType.caption, color = c.ink)
    }
}

/** Two or more square segments; the chosen one is filled with ink. */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    tagPrefix: String,
    segmentWidth: Dp = 56.dp,
    height: Dp = 48.dp
) {
    val c = LocalSheet.current
    Row(Modifier.height(height).border(Hairline, c.hairline)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier
                    .width(segmentWidth)
                    .height(height)
                    .background(if (on) c.ink else c.ground)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(o) })
                    .testTag("$tagPrefix${label(o)}"),
                contentAlignment = Alignment.Center
            ) {
                Text(label(o), style = SheetType.body.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp), color = if (on) c.ground else c.ink)
            }
        }
    }
}

/** Ink-filled primary action. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSheet.current
    Box(
        modifier.height(52.dp).background(c.ink).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text.uppercase(), style = SheetType.kicker.copy(fontSize = 15.sp), color = c.ground)
    }
}

/** Hairline-outlined secondary action. */
@Composable
fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSheet.current
    Box(
        modifier.height(52.dp).border(Hairline, c.hairline).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text.uppercase(), style = SheetType.kicker, color = c.ink)
    }
}

/** A plain text action, e.g. "Edit inputs". */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = SheetType.caption.copy(fontSize = 15.sp), color = LocalSheet.current.ink)
    }
}

/**
 * Contour placemat: thin contour lines on frame-empty, every fifth line
 * heavier, inside a hairline frame. Decorative only.
 */
@Composable
fun Placemat(modifier: Modifier = Modifier, seed: Int = 7, lines: Int = 28) {
    val c = LocalSheet.current
    val hills = remember(seed) {
        val r = Random(seed)
        List(5) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.35f + r.nextFloat() * 0.35f, r.nextFloat() * 2 - 1) }
    }
    Box(modifier.background(c.frameEmpty).border(Hairline, c.hairline).clipToBounds().semantics { invisibleToUser() }) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // Height field: y plus a few gaussian hills. Each contour is the
            // line where the field equals a constant, found per x by bisection.
            fun g(x: Float, y: Float): Float {
                var s = 0f
                for (hl in hills) {
                    val hx = hl[0] * w; val hy = hl[1] * h; val rad = hl[2] * h
                    val dx = (x - hx) / (rad * 2.2f); val dy = (y - hy) / rad
                    s += hl[3] * exp(-(dx * dx + dy * dy))
                }
                return s
            }
            val amp = h * 0.28f
            val pad = h * 0.4f
            val steps = 40
            val thin = Stroke(width = 0.8.dp.toPx())
            val thick = Stroke(width = 1.4.dp.toPx())
            for (k in 0 until lines) {
                val target = -pad + (h + 2 * pad) * k / (lines - 1)
                val path = Path()
                for (i in 0..steps) {
                    val x = w * i / steps
                    var lo = -h; var hi = 2 * h
                    repeat(24) {
                        val m = (lo + hi) / 2
                        if (m + amp * g(x, m) < target) lo = m else hi = m
                    }
                    if (i == 0) path.moveTo(x, lo) else path.lineTo(x, lo)
                }
                val index = k % 5 == 0
                drawPath(path, if (index) c.contourIndex else c.contour, style = if (index) thick else thin)
            }
        }
    }
}

/**
 * The large serif label in capitals that sits on the bottom edge and bleeds
 * off it. Shrinks to fit the width so it never wraps.
 *
 * The band sits above the system navigation bar, so the gesture handle never
 * covers the word, and only the foot of the letters runs past the edge: a
 * small underhang that keeps the bleed without hurting legibility.
 */
@Composable
fun BleedLabel(text: String, modifier: Modifier = Modifier, bandHeight: Dp = 96.dp) {
    val c = LocalSheet.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().navigationBarsPadding().height(bandHeight).clipToBounds()) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val upper = text.uppercase()
        val size: TextUnit = remember(upper, maxWidthPx) {
            var s = SheetType.label.fontSize.value
            while (s > 24f && measurer.measure(upper, SheetType.label.copy(fontSize = s.sp)).size.width > maxWidthPx) s -= 2f
            s.sp
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(c.ink).align(Alignment.TopStart))
        Text(
            upper,
            style = SheetType.label.copy(fontSize = size, lineHeight = size * 0.85f),
            color = c.ink,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .wrapContentHeight(unbounded = true, align = Alignment.Top)
                .offset(y = with(density) { (size.toPx() * BleedUnderhang).toDp() })
                .semantics { heading() }
                .testTag("bleedLabel")
        )
    }
}

/** How far the bleed label drops below its band, as a fraction of its font size. */
private const val BleedUnderhang = 0.08f

/** A kicker-labelled block of muted caption + value pairs, two per row. */
@Composable
fun SummaryGrid(items: List<Pair<String, String>>) {
    val c = LocalSheet.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(Hairline).background(c.hairline))
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (k, v) ->
                    Column(Modifier.weight(1f)) {
                        Text(k, style = SheetType.caption.copy(fontSize = 12.sp), color = c.inkMuted)
                        Text(v, style = SheetType.body, color = c.ink)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Radio row with a square indicator. */
@Composable
fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit, tag: String) {
    val c = LocalSheet.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(18.dp).border(Hairline, c.ink), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(8.dp).background(c.ink))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = SheetType.body, color = c.ink)
    }
}

/** Highlighted warnings: frame-empty plate, hairline frame, red marker before the kicker. */
@Composable
fun WarningCard(warnings: List<String>) {
    if (warnings.isEmpty()) return
    val c = LocalSheet.current
    Column(
        Modifier.fillMaxWidth().background(c.frameEmpty).border(Hairline, c.hairline).padding(14.dp).testTag("warnings"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.5.dp).background(c.red))
            Spacer(Modifier.width(12.dp))
            Text("CHECK", style = SheetType.kicker, color = c.ink)
        }
        warnings.forEach { Text(it, style = SheetType.caption.copy(fontSize = 15.sp, lineHeight = 20.sp), color = c.ink) }
    }
}

/** Top-of-section offset helper used by the screens. */
val ScreenPadding = 20.dp
val SectionGap = 16.dp
