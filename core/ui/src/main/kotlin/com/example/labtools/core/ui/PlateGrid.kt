package com.example.labtools.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------
// Plain state. No dependency on :calc:protein: a feature maps its own Well
// type to and from PlateWell.
// ---------------------------------------------------------------------------

/** A well's position, 0-based: row 0 = A, col 0 = column 1. [name] is "A1"…"H12". */
@Immutable
data class WellPosition(val row: Int, val col: Int) {
    val name: String get() = "${'A' + row}${col + 1}"
}

/**
 * One well: its [label] (a standard ID such as "S1", a sample name, or null),
 * whether it is [excluded] or [empty] (a blank well), and an optional [text]
 * shown under the label (an OD, a concentration, …).
 */
@Immutable
data class PlateWell(
    val label: String? = null,
    val excluded: Boolean = false,
    val empty: Boolean = false,
    val text: String? = null
)

/** A plate of [rows] × [cols] wells, row-major (A1, A2, … A12, B1, …). 8 × 12 by default. */
@Immutable
data class PlateMap(
    val rows: Int = 8,
    val cols: Int = 12,
    val wells: List<PlateWell> = List(rows * cols) { PlateWell() }
) {
    init {
        require(rows in 1..26 && cols >= 1) { "A plate needs 1–26 rows and at least 1 column." }
        require(wells.size == rows * cols) { "Expected ${rows * cols} wells, got ${wells.size}." }
    }

    operator fun get(p: WellPosition): PlateWell = wells[p.row * cols + p.col]
    operator fun get(row: Int, col: Int): PlateWell = wells[row * cols + col]

    /** Every position, row-major. */
    val positions: List<WellPosition> get() = List(rows * cols) { WellPosition(it / cols, it % cols) }

    /** A copy with the well at [p] replaced by [f] of it. */
    fun update(p: WellPosition, f: (PlateWell) -> PlateWell): PlateMap {
        val i = p.row * cols + p.col
        return copy(wells = wells.toMutableList().also { it[i] = f(it[i]) })
    }

    /** A copy with [event] applied: the default reducer for [PlateGrid] events. */
    fun apply(event: PlateEvent): PlateMap = update(event.well) { w ->
        when (event) {
            is PlateEvent.SetLabel -> w.copy(label = event.label?.trim()?.ifEmpty { null })
            is PlateEvent.ToggleExcluded -> w.copy(excluded = !w.excluded)
            is PlateEvent.ToggleEmpty -> w.copy(empty = !w.empty)
        }
    }
}

/** The three edit modes of a [PlateGrid]. */
enum class PlateMode(val label: String) { LABEL("Label"), EXCLUDE("Exclude"), EMPTY("Empty") }

/** What a tap on a well asks for. The grid never changes the plate itself; apply events with [PlateMap.apply]. */
sealed interface PlateEvent {
    val well: WellPosition

    /** Label mode: set the well's label to [label] (null or blank clears it). */
    data class SetLabel(override val well: WellPosition, val label: String?) : PlateEvent

    /** Exclude mode: flip the well's excluded flag. */
    data class ToggleExcluded(override val well: WellPosition) : PlateEvent

    /** Empty mode: flip the well's empty (blank) flag. */
    data class ToggleEmpty(override val well: WellPosition) : PlateEvent
}

/** How a well is coloured. Excluded is drawn on top of any of these (struck through). */
enum class WellKind(val legend: String) { STANDARD("Standard"), SAMPLE("Sample"), EMPTY("Empty"), UNUSED("Unused") }

/** Standard IDs S0–S10 (spec §3.0). */
val DEFAULT_STANDARD_IDS: Set<String> = (0..10).map { "S$it" }.toSet()

/** The well's kind. Labels match [standardIds] trimmed and ignoring case, as in spec §3.0. */
fun classifyWell(well: PlateWell, standardIds: Set<String> = DEFAULT_STANDARD_IDS): WellKind {
    val label = well.label?.trim().orEmpty()
    return when {
        well.empty -> WellKind.EMPTY
        label.isEmpty() -> WellKind.UNUSED
        standardIds.any { it.trim().equals(label, ignoreCase = true) } -> WellKind.STANDARD
        else -> WellKind.SAMPLE
    }
}

/** Semantics flag set on excluded wells, which are drawn struck through. */
val StruckThrough = SemanticsPropertyKey<Boolean>("StruckThrough")
var SemanticsPropertyReceiver.struckThrough by StruckThrough

/** Spoken description of a well, e.g. "B3, S1, standard, excluded, 0.512". */
fun wellDescription(p: WellPosition, well: PlateWell, kind: WellKind): String = buildList {
    add(p.name)
    well.label?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
    when (kind) {
        WellKind.STANDARD -> add("standard")
        WellKind.SAMPLE -> add("sample")
        WellKind.EMPTY -> add("empty")
        WellKind.UNUSED -> if (well.label.isNullOrBlank()) add("no label")
    }
    if (well.excluded) add("excluded")
    well.text?.takeIf { it.isNotBlank() }?.let { add(it) }
}.joinToString(", ")

// ---------------------------------------------------------------------------
// Composables
// ---------------------------------------------------------------------------

private val RowHeaderWidth = 24.dp

/**
 * A reusable plate (8 × 12 by default) with three edit modes, Label, Exclude
 * and Empty, and a colour legend (standard / sample / excluded / empty).
 * Spec §3.0 "Plate".
 *
 * State is plain and hoisted: the grid shows [plate] and reports each tap as
 * a [PlateEvent] through [onEvent]; apply it with [PlateMap.apply] (or your
 * own reducer). In Label mode a tap sets the well's label to [brushLabel]
 * (blank clears it); in Exclude and Empty modes a tap flips that flag.
 *
 * Wells are at least 48 dp square. When 12 of them don't fit the width (any
 * phone in portrait) the wells scroll sideways while the row letters stay put.
 *
 * Test tags: `plateGrid`, `plateMode_<Label|Exclude|Empty>`, `plateBrush`, `well_<A1…>`, `plateLegend`.
 */
@Composable
fun PlateGrid(
    plate: PlateMap,
    mode: PlateMode,
    onModeChange: (PlateMode) -> Unit,
    onEvent: (PlateEvent) -> Unit,
    modifier: Modifier = Modifier,
    brushLabel: String = "",
    onBrushLabelChange: (String) -> Unit = {},
    standardIds: Set<String> = DEFAULT_STANDARD_IDS,
    showControls: Boolean = true
) {
    val c = LocalSheet.current
    Column(modifier.testTag("plateGrid"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showControls) {
            Segmented(PlateMode.entries, mode, { it.label }, onModeChange, tagPrefix = "plateMode_", segmentMinWidth = 88.dp)
            if (mode == PlateMode.LABEL) {
                Column {
                    FieldLabel("Label to apply")
                    Spacer(Modifier.height(6.dp))
                    SheetField(
                        brushLabel, onBrushLabelChange,
                        description = "Label to apply to tapped wells",
                        modifier = Modifier.fillMaxWidth().testTag("plateBrush"),
                        keyboardType = KeyboardType.Text,
                        placeholder = "e.g. S1 or Ctrl (blank clears)"
                    )
                }
            } else {
                Text(
                    if (mode == PlateMode.EXCLUDE) "Tap a well to exclude it, or tap again to include it."
                    else "Tap a well to mark it empty (blank), or tap again to unmark it.",
                    style = SheetType.caption, color = c.inkMuted
                )
            }
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell: Dp = if (constraints.hasBoundedWidth) max(MinTouch, (maxWidth - RowHeaderWidth) / plate.cols) else MinTouch
            val headerHeight: Dp = with(LocalDensity.current) { SheetType.kicker.lineHeight.toDp() } + 8.dp
            Row {
                // Row letters, fixed while the wells scroll.
                Column(Modifier.width(RowHeaderWidth)) {
                    Spacer(Modifier.height(headerHeight))
                    for (r in 0 until plate.rows) {
                        Box(Modifier.width(RowHeaderWidth).height(cell), contentAlignment = Alignment.Center) {
                            Text("${'A' + r}", style = SheetType.kicker, color = c.inkMuted, modifier = Modifier.semantics { hideFromAccessibility() })
                        }
                    }
                }
                Column(Modifier.horizontalScroll(rememberScrollState())) {
                    Row(Modifier.height(headerHeight)) {
                        for (col in 0 until plate.cols) {
                            Box(Modifier.width(cell).height(headerHeight), contentAlignment = Alignment.Center) {
                                Text("${col + 1}", style = SheetType.kicker, color = c.inkMuted, modifier = Modifier.semantics { hideFromAccessibility() })
                            }
                        }
                    }
                    for (r in 0 until plate.rows) {
                        Row {
                            for (col in 0 until plate.cols) {
                                val p = WellPosition(r, col)
                                WellCell(p, plate[p], cell, standardIds) {
                                    onEvent(
                                        when (mode) {
                                            PlateMode.LABEL -> PlateEvent.SetLabel(p, brushLabel.trim().ifEmpty { null })
                                            PlateMode.EXCLUDE -> PlateEvent.ToggleExcluded(p)
                                            PlateMode.EMPTY -> PlateEvent.ToggleEmpty(p)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        PlateLegend()
    }
}

private data class WellStyle(val fill: Color, val textColor: Color, val dashed: Boolean)

@Composable
private fun wellStyle(kind: WellKind): WellStyle {
    val c = LocalSheet.current
    return when (kind) {
        WellKind.STANDARD -> WellStyle(c.ink, c.ground, dashed = false)
        WellKind.SAMPLE -> WellStyle(c.frameEmpty, c.ink, dashed = false)
        WellKind.EMPTY -> WellStyle(c.ground, c.inkMuted, dashed = true)
        WellKind.UNUSED -> WellStyle(c.ground, c.ink, dashed = false)
    }
}

/** Fill, dashed frame (empty) and red diagonal (excluded): the well's look without text. */
@Composable
private fun Modifier.wellLook(kind: WellKind, excluded: Boolean): Modifier {
    val c = LocalSheet.current
    val s = wellStyle(kind)
    return this
        .background(s.fill)
        .border(0.75.dp, c.hairline)
        .drawWithContent {
            drawContent()
            if (s.dashed) {
                val inset = 4.dp.toPx()
                drawRect(
                    c.inkMuted,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                )
            }
            if (excluded) {
                // Red only as a mark: one diagonal stroke across the well.
                drawLine(c.red, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = 2.dp.toPx())
            }
        }
}

private fun wellText(text: String, bold: Boolean, struck: Boolean): AnnotatedString = buildAnnotatedString {
    withStyle(
        SpanStyle(
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textDecoration = if (struck) TextDecoration.LineThrough else null
        )
    ) { append(text) }
}

@Composable
private fun WellCell(p: WellPosition, well: PlateWell, size: Dp, standardIds: Set<String>, onTap: () -> Unit) {
    val kind = classifyWell(well, standardIds)
    val s = wellStyle(kind)
    val textColor = if (well.excluded && kind != WellKind.STANDARD) LocalSheet.current.inkMuted else s.textColor
    Column(
        Modifier
            .size(size)
            .wellLook(kind, well.excluded)
            .clickable(role = Role.Button, onClick = onTap)
            .semantics(mergeDescendants = true) {
                contentDescription = wellDescription(p, well, kind)
                struckThrough = well.excluded
            }
            .padding(2.dp)
            .testTag("well_${p.name}"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val label = well.label?.trim().orEmpty()
        if (label.isNotEmpty()) {
            Text(
                wellText(label, bold = true, struck = well.excluded),
                style = SheetType.caption.copy(fontSize = 11.sp, lineHeight = 13.sp), color = textColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
        }
        val text = well.text?.takeIf { it.isNotBlank() }
        if (text != null) {
            Text(
                wellText(text, bold = false, struck = well.excluded),
                style = SheetType.caption.copy(fontSize = 10.sp, lineHeight = 12.sp), color = textColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
        }
    }
}

/** Colour legend: standard / sample / excluded / empty, each with a swatch drawn like the wells. */
@Composable
fun PlateLegend(modifier: Modifier = Modifier) {
    val c = LocalSheet.current
    val items = listOf(
        "Standard" to Modifier.wellLook(WellKind.STANDARD, excluded = false),
        "Sample" to Modifier.wellLook(WellKind.SAMPLE, excluded = false),
        "Excluded (struck through)" to Modifier.wellLook(WellKind.UNUSED, excluded = true),
        "Empty (blank)" to Modifier.wellLook(WellKind.EMPTY, excluded = false)
    )
    Column(modifier.testTag("plateLegend"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (name, look) ->
                    Row(Modifier.weight(1f).heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(22.dp).then(look))
                        Spacer(Modifier.width(8.dp))
                        Text(name, style = SheetType.caption, color = c.ink)
                    }
                }
            }
        }
    }
}

/** The spec §3.0 default template: S0–S5 in rows A–C × columns 1–6, plus a few samples, for previews and the gallery. */
internal fun samplePlate(): PlateMap {
    var plate = PlateMap()
    for (r in 0..2) for (col in 0..5) plate = plate.update(WellPosition(r, col)) { it.copy(label = "S$col") }
    for (col in 0..2) plate = plate.update(WellPosition(4, col)) { it.copy(label = "Ctrl", text = "0.41${col}") }
    for (col in 3..5) plate = plate.update(WellPosition(4, col)) { it.copy(label = "KO", text = "0.38${col}") }
    plate = plate.update(WellPosition(4, 4)) { it.copy(excluded = true) }
    plate = plate.update(WellPosition(7, 11)) { it.copy(empty = true, text = "0.052") }
    plate = plate.update(WellPosition(7, 10)) { it.copy(empty = true) }
    return plate
}

@Preview(name = "PlateGrid phone", widthDp = 360, heightDp = 760)
@Composable
private fun PlateGridPreview() {
    PreviewSheet {
        var plate by remember { mutableStateOf(samplePlate()) }
        var mode by remember { mutableStateOf(PlateMode.LABEL) }
        var brush by remember { mutableStateOf("S1") }
        PlateGrid(plate, mode, { mode = it }, { plate = plate.apply(it) }, brushLabel = brush, onBrushLabelChange = { brush = it })
    }
}

@Preview(name = "PlateGrid tablet dark", widthDp = 840, heightDp = 760)
@Composable
private fun PlateGridDarkPreview() {
    PreviewSheet(dark = true) {
        PlateGrid(samplePlate(), PlateMode.EXCLUDE, {}, {})
    }
}
