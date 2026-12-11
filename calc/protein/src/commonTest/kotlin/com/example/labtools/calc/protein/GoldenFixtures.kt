package com.example.labtools.calc.protein

import kotlin.math.abs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/*
 * Shared fixtures for the protein golden tests (module spec §3.5).
 * Inputs and expected values are also in the JSON files in docs/reference/golden, with
 * the workbook cell each value traces to.
 *
 * Plates are built here directly from Well(...) so the assay tests don't
 * depend on Plate.update / Plate.withOds (those have their own tests).
 */

/** Spec §3.5 tolerance for golden values: 1e-6 relative. */
const val GOLDEN_REL_TOL = 1e-6

/** Absolute floor used only when the expected value is exactly 0. */
const val ZERO_ABS_TOL = 1e-9

fun assertGolden(expected: Double, actual: Double?, what: String) {
    assertNotNull(actual, "$what: expected $expected, got null")
    val tol = if (expected == 0.0) ZERO_ABS_TOL else GOLDEN_REL_TOL * abs(expected)
    if (!(abs(actual - expected) <= tol)) {
        fail("$what: expected $expected ±$tol (1e-6 rel), got $actual")
    }
}

/** For rows where the spec shows fewer digits (W1–W3): compare at the shown precision. */
fun assertNear(expected: Double, actual: Double?, absTol: Double, what: String) {
    assertNotNull(actual, "$what: expected $expected, got null")
    assertTrue(abs(actual - expected) <= absTol, "$what: expected $expected ±$absTol, got $actual")
}

/** Mutable 96-well builder (A1 … H12 order). */
class PlateBuilder {
    private val wells: LinkedHashMap<String, Well> = LinkedHashMap<String, Well>().also { m ->
        for (r in PLATE_ROWS) for (c in PLATE_COLS) m["$r$c"] = Well(r, c)
    }

    fun set(name: String, label: String? = null, od: Double? = null, excluded: Boolean = false, empty: Boolean = false) {
        val w = wells.getValue(name)
        wells[name] = w.copy(label = label, od = od, excluded = excluded, empty = empty)
    }

    fun modify(name: String, f: (Well) -> Well) {
        wells[name] = f(wells.getValue(name))
    }

    fun clearAllOds() {
        for (k in wells.keys.toList()) wells[k] = wells.getValue(k).copy(od = null)
    }

    fun build(): Plate = Plate(wells.values.toList())
}

object Golden {
    /** Standard ODs, triplicate in rows A, B, C; column = index + 1 (S0 in col 1 … S5 in col 6). */
    val STANDARD_ODS: List<Pair<String, List<Double>>> = listOf(
        "S0" to listOf(0.112, 0.118, 0.115),
        "S1" to listOf(0.221, 0.214, 0.226),
        "S2" to listOf(0.327, 0.333, 0.320),
        "S3" to listOf(0.548, 0.541, 0.556),
        "S4" to listOf(0.962, 0.975, 0.951),
        "S5" to listOf(1.301, 1.322, 1.288) // all three marked Excluded
    )

    /** Blank wells A7, B7, C7: marked Empty, unlabelled. */
    val BLANK_ODS: List<Double> = listOf(0.098, 0.101, 0.095)

    /** Sample ODs in rows E, F, G; column = index + 1. Dilute G4 (0.410) is Excluded. */
    val SAMPLE_ODS: List<Pair<String, List<Double>>> = listOf(
        "Ctrl" to listOf(0.512, 0.498, 0.505),
        "OTX-1" to listOf(0.640, 0.655, 0.633),
        "OTX-5" to listOf(0.382, 0.371, 0.390),
        "Dilute" to listOf(0.231, 0.240, 0.410)
    )

    val SAMPLES: List<Sample> = listOf(
        Sample("Ctrl", gel = 1),
        Sample("OTX-1", gel = 1),
        Sample("OTX-5", gel = 2),
        Sample("Dilute", gel = 2)
    )

    /** Workbook defaults, except water added to sample = 4 µL (DF = 2). */
    val SETTINGS: AssaySettings = AssaySettings(waterAddedUl = 4.0)

    /** The scenario A plate as a builder, so variants (B11–B13) can change it. */
    fun scenarioAPlateBuilder(): PlateBuilder {
        val b = PlateBuilder()
        val rowsABC = listOf('A', 'B', 'C')
        STANDARD_ODS.forEachIndexed { i, (id, ods) ->
            val col = i + 1
            rowsABC.forEachIndexed { r, row ->
                b.set("$row$col", label = id, od = ods[r], excluded = id == "S5")
            }
        }
        rowsABC.forEachIndexed { r, row -> b.set("${row}7", od = BLANK_ODS[r], empty = true) }
        val rowsEFG = listOf('E', 'F', 'G')
        SAMPLE_ODS.forEachIndexed { i, (name, ods) ->
            val col = i + 1
            rowsEFG.forEachIndexed { r, row ->
                b.set("$row$col", label = name, od = ods[r], excluded = row == 'G' && col == 4)
            }
        }
        return b
    }

    fun scenarioAPlate(): Plate = scenarioAPlateBuilder().build()

    fun scenarioAInput(plate: Plate = scenarioAPlate()): AssayInput =
        AssayInput(plate = plate, standards = DEFAULT_STANDARDS, samples = SAMPLES, settings = SETTINGS)

    /*
     * Full-precision sample concentrations (µg/µL) for the loading scenarios:
     * §3.0 formulas applied to the golden plate (Results!E20:E23 in the workbook).
     * They agree with spec B6–B9 (1.8313461, 2.4792909, 1.2477251, 0.5629118).
     * Feeding the 7-digit spec values instead would change loading outputs by
     * < 1e-7 relative.
     */
    const val CTRL_CONC = 1.8313460935048635
    const val OTX1_CONC = 2.479290869155946
    const val OTX5_CONC = 1.2477251333542516
    const val DILUTE_CONC = 0.5629118293065577

    val LOADING_SAMPLES: List<SampleConcentration> = listOf(
        SampleConcentration("Ctrl", CTRL_CONC, 1),
        SampleConcentration("OTX-1", OTX1_CONC, 1),
        SampleConcentration("OTX-5", OTX5_CONC, 2),
        SampleConcentration("Dilute", DILUTE_CONC, 2)
    )

    const val ADJUST_OFF_MESSAGE_20 =
        "Adjust is off: each sample is at 20 µg, or the most its lane holds (flagged below). The load volumes equalise each gel."
}
