package com.example.labtools.calc.protein

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/*
 * Plate helpers and OD paste parsing (spec §3.0 "OD entry", docs/QUESTIONS.md Q5).
 * The workbook reads each pasted cell with
 *   IFERROR(IF(ISNUMBER(x), x, IF(TRIM(x)="", "", VALUE(TRIM(x)))), "")
 * ('Plate Map'!B18:M25), so a blank or non-numeric cell is no reading.
 */
class PlateTest {

    private fun assertShape(grid: List<List<Double?>>) {
        assertEquals(8, grid.size, "8 rows")
        grid.forEachIndexed { i, row -> assertEquals(12, row.size, "row $i has 12 cells") }
    }

    private fun nulls(n: Int): List<Double?> = List(n) { null }

    /** A full 8 × 12 block of distinct values: row r, col c → "${r+1}.${c+10}". */
    private fun fullBlock(sep: String): Pair<String, List<List<Double?>>> {
        val cells = (0 until 8).map { r -> (0 until 12).map { c -> "${r + 1}.${c + 10}" } }
        val text = cells.joinToString("\n") { it.joinToString(sep) }
        return text to cells.map { row -> row.map { it.toDouble() } }
    }

    // parsePlateBlock ------------------------------------------------------

    @Test
    fun parse_tabSeparatedBlock() {
        val (text, expected) = fullBlock("\t")
        assertEquals(expected, parsePlateBlock(text))
    }

    @Test
    fun parse_commaSeparatedBlock() {
        val (text, expected) = fullBlock(",")
        assertEquals(expected, parsePlateBlock(text))
    }

    @Test
    fun parse_spaceSeparatedBlock() {
        val (text, expected) = fullBlock(" ")
        assertEquals(expected, parsePlateBlock(text))
    }

    @Test
    fun parse_runsOfSpacesAreOneSeparator() {
        val (text, expected) = fullBlock("   ")
        assertEquals(expected, parsePlateBlock(text))
    }

    @Test
    fun parse_windowsLineEndings() {
        val (text, expected) = fullBlock("\t")
        assertEquals(expected, parsePlateBlock(text.replace("\n", "\r\n") + "\r\n"))
    }

    @Test
    fun parse_cellsAreTrimmed() {
        val grid = parsePlateBlock(" 0.5 \t  0.25\t0.125  ")
        assertShape(grid)
        assertEquals(listOf<Double?>(0.5, 0.25, 0.125) + nulls(9), grid[0])
    }

    @Test
    fun parse_blankAndGarbageCellsAreNull() {
        val grid = parsePlateBlock("\t0.2\t\tabc\tOD\t-\t1e-3\t0.4")
        assertShape(grid)
        assertEquals(listOf(null, 0.2, null, null, null, null, 0.001, 0.4) + nulls(4), grid[0])
    }

    @Test
    fun parse_blankCellsInCommaText() {
        val grid = parsePlateBlock("0.1,,0.3")
        assertEquals(listOf(0.1, null, 0.3) + nulls(9), grid[0])
    }

    @Test
    fun parse_nanAndInfinityAreNotReadings() {
        // Excel VALUE("NaN") / VALUE("Infinity") is #VALUE!, so the workbook shows no reading.
        val grid = parsePlateBlock("NaN\tInfinity\t-Infinity\t0.7")
        assertEquals(listOf(null, null, null, 0.7) + nulls(8), grid[0])
    }

    @Test
    fun parse_shortInputIsPaddedTo8x12() {
        val grid = parsePlateBlock("0.1\t0.2\n0.3")
        assertShape(grid)
        assertEquals(listOf<Double?>(0.1, 0.2) + nulls(10), grid[0])
        assertEquals(listOf<Double?>(0.3) + nulls(11), grid[1])
        for (r in 2 until 8) assertEquals(nulls(12), grid[r], "row $r")
    }

    @Test
    fun parse_emptyTextIsAllNull() {
        val grid = parsePlateBlock("")
        assertShape(grid)
        assertTrue(grid.all { row -> row.all { it == null } })
    }

    @Test
    fun parse_extraRowsAndColumnsAreDropped() {
        val row = (1..13).joinToString("\t") { "$it" }
        val text = List(9) { row }.joinToString("\n")
        val grid = parsePlateBlock(text)
        assertShape(grid)
        assertEquals((1..12).map { it.toDouble() }, grid[0])
        assertEquals((1..12).map { it.toDouble() }, grid[7])
    }

    @Test
    fun parse_Q5_tabWinsOverSpaces() {
        // Q5: tab if the text contains any tab. Then "0.3 0.4" is one (unparseable) cell.
        val grid = parsePlateBlock("0.1 \t 0.2\n0.3 0.4")
        assertEquals(listOf<Double?>(0.1, 0.2) + nulls(10), grid[0])
        assertEquals(nulls(12), grid[1])
    }

    @Test
    fun parse_Q5_commaWinsOverSpaces() {
        val grid = parsePlateBlock("0.1, 0.2 ,0.3")
        assertEquals(listOf<Double?>(0.1, 0.2, 0.3) + nulls(9), grid[0])
    }

    // Plate ----------------------------------------------------------------

    @Test
    fun defaultTemplate_standardsInRowsAtoC() {
        val p = Plate.defaultTemplate()
        assertEquals(96, p.wells.size)
        for (w in p.wells) {
            val expectedLabel = if (w.row in listOf('A', 'B', 'C') && w.col in 1..6) "S${w.col - 1}" else null
            assertEquals(expectedLabel, w.label, "label of ${w.name}")
            assertFalse(w.excluded, "${w.name} excluded")
            assertFalse(w.empty, "${w.name} empty")
            assertNull(w.od, "${w.name} od")
        }
        assertEquals("S0", p["A1"].label)
        assertEquals("S5", p["C6"].label)
    }

    @Test
    fun blank_has96UnlabelledWellsInOrder() {
        val p = Plate.blank()
        assertEquals(PLATE_ROWS.flatMap { r -> PLATE_COLS.map { c -> "$r$c" } }, p.wells.map { it.name })
        assertTrue(p.wells.all { it.label == null && it.od == null && !it.excluded && !it.empty })
    }

    @Test
    fun get_isCaseInsensitive() {
        val p = Golden.scenarioAPlate()
        assertEquals(p["E1"], p["e1"])
        assertEquals("Ctrl", p["e1"].label)
        assertEquals(0.512, p["E1"].od)
        assertEquals('H', p["H12"].row)
        assertEquals(12, p["H12"].col)
    }

    @Test
    fun update_replacesOneWell() {
        val p = Plate.blank().update("B3") { it.copy(label = "X", od = 0.5) }
        assertEquals("X", p["B3"].label)
        assertEquals(0.5, p["B3"].od)
        assertEquals(1, p.wells.count { it.label != null })
        assertEquals(96, p.wells.size)
    }

    @Test
    fun withOds_setsOdsAndKeepsLabelsAndFlags() {
        val base = Golden.scenarioAPlate()
        val grid = List(8) { r -> List(12) { c -> if (r == 0 && c == 0) 9.0 else null } }
        val p = base.withOds(grid)
        assertEquals(9.0, p["A1"].od)
        assertNull(p["E1"].od)
        assertEquals("S0", p["A1"].label)
        assertTrue(p["A6"].excluded)
        assertTrue(p["A7"].empty)
        assertEquals(base.wells.map { it.label }, p.wells.map { it.label })
    }

    @Test
    fun parseThenWithOds_roundTripsScenarioA() {
        val base = Golden.scenarioAPlate()
        val text = PLATE_ROWS.joinToString("\n") { r ->
            PLATE_COLS.joinToString("\t") { c -> base["$r$c"].od?.toString() ?: "" }
        }
        val p = PlateBuilder().build().withOds(parsePlateBlock(text))
        assertEquals(base.wells.map { it.od }, p.wells.map { it.od })
    }
}
