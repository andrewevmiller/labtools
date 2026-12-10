package com.example.labtools.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One table cell. A [highlighted] cell (e.g. an out-of-range value) is bold, on frame-empty, with a red mark. */
@Immutable
data class TableCell(val text: String, val highlighted: Boolean = false)

/** Shorthand: plain cells from strings. */
fun cells(vararg text: String): List<TableCell> = text.map { TableCell(it) }

/**
 * A simple results table: a header row, then [rows] of [TableCell]s.
 * Column widths fit their widest cell (between [minColumnWidth] and
 * [maxColumnWidth]; longer text wraps); spare width goes to the columns
 * evenly. Wider tables scroll sideways.
 *
 * Highlighted cells are bold with a red marker square and frame-empty fill,
 * and say [highlightDescription] to screen readers.
 *
 * Rows shorter than [header] are padded with blank cells.
 *
 * Test tags: `resultTable`, `resultHeader_<c>`, `resultCell_<r>_<c>` (0-based).
 */
@Composable
fun ResultTable(
    header: List<String>,
    rows: List<List<TableCell>>,
    modifier: Modifier = Modifier,
    highlightDescription: String = "Out of range",
    minColumnWidth: Dp = 56.dp,
    maxColumnWidth: Dp = 200.dp
) {
    val c = LocalSheet.current
    val nCols = maxOf(header.size, rows.maxOfOrNull { it.size } ?: 0)
    if (nCols == 0) return
    BoxWithConstraints(modifier.testTag("resultTable")) {
        val available = if (constraints.hasBoundedWidth) maxWidth else 0.dp
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            TableLayout(nCols = nCols, nRows = rows.size + 1, minTotalWidth = available, minColumnWidth = minColumnWidth, maxColumnWidth = maxColumnWidth) {
                for (col in 0 until nCols) {
                    Box(
                        Modifier
                            .drawBehind {
                                val w = 2.dp.toPx()
                                drawRect(c.ink, topLeft = Offset(0f, size.height - w), size = size.copy(height = w))
                            }
                            .semantics(mergeDescendants = true) { heading() }
                            .testTag("resultHeader_$col")
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Text(header.getOrElse(col) { "" }.kickerCase(), style = SheetType.kicker.copy(letterSpacing = 1.sp), color = c.inkMuted)
                    }
                }
                rows.forEachIndexed { r, row ->
                    for (col in 0 until nCols) {
                        val cell = row.getOrElse(col) { TableCell("") }
                        Box(
                            Modifier
                                .background(if (cell.highlighted) c.frameEmpty else c.ground)
                                .drawBehind {
                                    val w = 0.75.dp.toPx()
                                    drawRect(c.hairline, topLeft = Offset(0f, size.height - w), size = size.copy(height = w))
                                }
                                .semantics(mergeDescendants = true) { if (cell.highlighted) stateDescription = highlightDescription }
                                .testTag("resultCell_${r}_$col")
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (cell.highlighted) {
                                    Box(Modifier.size(7.dp).background(c.red))
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    cell.text,
                                    style = SheetType.caption.copy(fontSize = 15.sp, lineHeight = 19.sp,
                                        fontWeight = if (cell.highlighted) FontWeight.Bold else FontWeight.Normal),
                                    color = c.ink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lays out [nRows] × [nCols] children (row-major) as a grid: each column as
 * wide as its widest child (clamped), each row as tall as its tallest child.
 */
@Composable
private fun TableLayout(
    nCols: Int,
    nRows: Int,
    minTotalWidth: Dp,
    minColumnWidth: Dp,
    maxColumnWidth: Dp,
    content: @Composable () -> Unit
) {
    Layout(content) { measurables, _ ->
        val minW = minColumnWidth.roundToPx()
        val maxW = maxColumnWidth.roundToPx()
        val widths = IntArray(nCols) { col ->
            (0 until nRows).maxOf { r -> measurables[r * nCols + col].maxIntrinsicWidth(Constraints.Infinity) }.coerceIn(minW, maxW)
        }
        val spare = minTotalWidth.roundToPx() - widths.sum()
        if (spare > 0) for (i in widths.indices) widths[i] += spare / nCols + if (i < spare % nCols) 1 else 0
        // Row height = the tallest cell at its column width; every cell is then
        // measured at exactly that size, so backgrounds and rules line up.
        val heights = IntArray(nRows) { r ->
            (0 until nCols).maxOf { col -> measurables[r * nCols + col].maxIntrinsicHeight(widths[col]) }
        }
        val filled = measurables.mapIndexed { i, m ->
            val w = widths[i % nCols]
            val h = heights[i / nCols]
            m.measure(Constraints.fixed(w, h))
        }
        layout(widths.sum(), heights.sum()) {
            var y = 0
            for (r in 0 until nRows) {
                var x = 0
                for (col in 0 until nCols) {
                    filled[r * nCols + col].place(x, y)
                    x += widths[col]
                }
                y += heights[r]
            }
        }
    }
}

@Composable
private fun SampleTable() {
    ResultTable(
        header = listOf("Sample", "Wells", "Mean OD", "µg/µL", "Flag"),
        rows = listOf(
            cells("Ctrl", "3", "0.412", "1.84", "OK"),
            listOf(TableCell("KO"), TableCell("2"), TableCell("0.781"), TableCell("3.62", highlighted = true), TableCell("Above 3", highlighted = true)),
            listOf(TableCell("Rescue"), TableCell("3"), TableCell("0.133"), TableCell("0.41", highlighted = true), TableCell("Below 1", highlighted = true))
        )
    )
}

@Preview(name = "ResultTable", widthDp = 360)
@Composable
private fun ResultTablePreview() {
    PreviewSheet { SampleTable() }
}

@Preview(name = "ResultTable dark", widthDp = 360)
@Composable
private fun ResultTableDarkPreview() {
    PreviewSheet(dark = true) { SampleTable() }
}
