package com.example.labtools.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * LabTools theme: the "Contact Sheet" design system, copied from the aliquot
 * app (app/src/main/kotlin/com/example/cellaliquot/ui/ContactSheet.kt) so that
 * every feature module can use it without depending on :app.
 *
 * Grey ground, ink text, red only as a mark, oxblood only on index chips.
 * Square corners, hairline frames, no shadows or gradients.
 *
 * Differences from the app's copy, all for accessibility: fields, segments and
 * buttons use a minimum height (heightIn) instead of a fixed one, so text grows
 * with the system font size instead of being clipped.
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

/** The current sheet colours. Read with `LocalSheet.current`. */
val LocalSheet = staticCompositionLocalOf { DarkSheet }

/**
 * Headings and section labels: TeX Gyre Schola, a free (GUST Font License)
 * version of Century Schoolbook, bundled in res/font. See docs/THIRD_PARTY_NOTICES.md.
 */
val HeadingFamily: FontFamily = FontFamily(
    Font(R.font.texgyreschola_regular, FontWeight.Normal),
    Font(R.font.texgyreschola_bold, FontWeight.Bold),
)
val BodyFamily: FontFamily = FontFamily.SansSerif

/** Type scale. All sizes are in sp, so they follow the system font size. */
object SheetType {
    val kicker = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, lineHeight = 16.sp)
    /** Section labels (KickerRow, card titles): the kicker, set in the heading face. */
    val section = TextStyle(fontFamily = HeadingFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 2.sp, lineHeight = 17.sp)
    val index = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, lineHeight = 13.sp)
    val caption = TextStyle(fontFamily = BodyFamily, fontSize = 14.sp, lineHeight = 17.sp)
    val body = TextStyle(fontFamily = BodyFamily, fontSize = 17.sp, lineHeight = 23.sp)
    val field = TextStyle(fontFamily = BodyFamily, fontSize = 20.sp)
    val heading = TextStyle(fontFamily = HeadingFamily, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 32.sp)
    val figure = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp)
    val label = TextStyle(fontFamily = HeadingFamily, fontWeight = FontWeight.Bold, fontSize = 104.sp, letterSpacing = (-1).sp)
}

/** Width of every frame line. */
val Hairline: Dp = 1.5.dp

/** Horizontal screen padding and the gap between sections. */
val ScreenPadding: Dp = 20.dp
val SectionGap: Dp = 16.dp

/** The minimum touch target for anything clickable. */
val MinTouch: Dp = 48.dp

/** Square corners everywhere, so Material dialogs and menus match the sheet. */
private val Square = RoundedCornerShape(0.dp)
private val SheetShapes = Shapes(
    extraSmall = Square, small = Square, medium = Square, large = Square, extraLarge = Square
)

/** Material text roles mapped onto the sheet type scale. */
private val SheetTypography = Typography(
    displaySmall = SheetType.heading,
    headlineSmall = SheetType.heading.copy(fontSize = 24.sp, lineHeight = 28.sp),
    titleLarge = SheetType.figure,
    titleMedium = SheetType.body.copy(fontWeight = FontWeight.Bold),
    bodyLarge = SheetType.body,
    bodyMedium = SheetType.caption.copy(fontSize = 15.sp, lineHeight = 20.sp),
    bodySmall = SheetType.caption,
    labelLarge = SheetType.kicker,
    labelMedium = SheetType.kicker,
    labelSmall = SheetType.index
)

/**
 * The LabTools theme. Provides [LocalSheet] and a Material 3 theme whose
 * colours, type and (square) shapes are mapped onto the sheet, so Material
 * dialogs, menus and the snackbar match.
 */
@Composable
fun LabToolsTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkSheet else LightSheet
    val scheme = if (dark) darkColorScheme(
        primary = c.ink, onPrimary = c.ground, background = c.ground, onBackground = c.ink,
        surface = c.ground, onSurface = c.ink, surfaceContainer = c.ground, surfaceContainerHigh = c.ground,
        onSurfaceVariant = c.inkMuted, inverseSurface = c.ink, inverseOnSurface = c.ground,
        outline = c.hairline, error = c.red
    ) else lightColorScheme(
        primary = c.ink, onPrimary = c.ground, background = c.ground, onBackground = c.ink,
        surface = c.ground, onSurface = c.ink, surfaceContainer = c.ground, surfaceContainerHigh = c.ground,
        onSurfaceVariant = c.inkMuted, inverseSurface = c.ink, inverseOnSurface = c.ground,
        outline = c.hairline, error = c.red
    )
    CompositionLocalProvider(LocalSheet provides c) {
        MaterialTheme(colorScheme = scheme, typography = SheetTypography, shapes = SheetShapes, content = content)
    }
}

// ---------------------------------------------------------------------------
// Primitives (same look as the app's Contact Sheet components)
// ---------------------------------------------------------------------------

/** The red marker square, a kicker in capitals, an optional trailing action, and a 2 dp ink rule. */
@Composable
fun KickerRow(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    val c = LocalSheet.current
    Row(modifier.fillMaxWidth().heightIn(min = MinTouch), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.5.dp).background(c.red))
        Spacer(Modifier.width(14.dp))
        Text(
            text.kickerCase(), style = SheetType.section, color = c.inkMuted,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        trailing()
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(c.ink))
}

/** Field or section label in kicker style. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.kickerCase(), style = SheetType.kicker, color = LocalSheet.current.inkMuted, modifier = modifier)
}

/** Oxblood numbered tab: 01, 02, … */
@Composable
fun IndexChip(number: Int, modifier: Modifier = Modifier) {
    val c = LocalSheet.current
    Box(
        modifier.widthIn(min = 36.dp).heightIn(min = 22.dp).background(c.oxblood).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(number.toString().padStart(2, '0'), style = SheetType.index, color = c.onOxblood)
    }
}

/** Square, hairline-outlined text field. [description] is its accessibility label. */
@Composable
fun SheetField(
    value: String,
    onValueChange: (String) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    isError: Boolean = false,
    errorText: String? = null,
    placeholder: String = "",
    minHeight: Dp = MinTouch,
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
            .heightIn(min = minHeight)
            .border(if (isError) 3.dp else Hairline, if (isError) c.ink else c.hairline)
            .semantics {
                contentDescription = description
                if (isError && errorText != null) error(errorText)
            },
        decorationBox = { inner ->
            Box(
                Modifier.heightIn(min = minHeight).padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, style = textStyle, color = c.inkMuted)
                }
                inner()
            }
        }
    )
}

/** Error line under a field: red marker square plus ink text (red never carries words). Nothing when [text] is null. */
@Composable
fun FieldErrorText(text: String?, tag: String, modifier: Modifier = Modifier) {
    if (text == null) return
    val c = LocalSheet.current
    Row(modifier.padding(top = 6.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(c.red))
        Spacer(Modifier.width(8.dp))
        Text(text, style = SheetType.caption, color = c.ink)
    }
}

/** Two or more square segments; the chosen one is filled with ink. Each segment's test tag is `tagPrefix + label`. */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    segmentMinWidth: Dp = 56.dp,
    minHeight: Dp = MinTouch
) {
    val c = LocalSheet.current
    Row(modifier.heightIn(min = minHeight).border(Hairline, c.hairline)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier
                    .widthIn(min = segmentMinWidth)
                    .heightIn(min = minHeight)
                    .background(if (on) c.ink else c.ground)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(o) })
                    .padding(horizontal = 10.dp)
                    .testTag("$tagPrefix${label(o)}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label(o), style = SheetType.body.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                    color = if (on) c.ground else c.ink
                )
            }
        }
    }
}

/** Ink-filled primary action. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSheet.current
    Box(
        modifier.heightIn(min = 52.dp).background(c.ink).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text.kickerCase(), style = SheetType.kicker.copy(fontSize = 15.sp), color = c.ground)
    }
}

/** Hairline-outlined secondary action. */
@Composable
fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSheet.current
    Box(
        modifier.heightIn(min = 52.dp).border(Hairline, c.hairline).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text.kickerCase(), style = SheetType.kicker, color = c.ink)
    }
}

/** A plain text action, e.g. "Edit inputs". */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = MinTouch).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = SheetType.caption.copy(fontSize = 15.sp), color = LocalSheet.current.ink)
    }
}

/** Theme, sheet ground and screen padding, for @Preview functions. */
@Composable
internal fun PreviewSheet(dark: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    LabToolsTheme(dark = dark) {
        Column(Modifier.background(LocalSheet.current.ground).padding(ScreenPadding), content = content)
    }
}

/**
 * Upper-cases [this] for kicker labels, but keeps the micro sign: plain
 * uppercase() turns "µg/µL" into "ΜG/ΜL" (Greek capital Mu), which reads as "MG/ML".
 */
fun String.kickerCase(): String = buildString {
    for (ch in this@kickerCase) {
        if (ch == 'µ' || ch == 'μ') append(ch) else append(ch.uppercase())
    }
}
