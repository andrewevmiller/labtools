package com.example.labtools.calc.protein

import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.plainNumber
import kotlin.math.sqrt

/*
 * BSA protein assay: standard curve, sample concentrations, plate checks
 * (module spec §3.0). A port of BSA_Standard_Curve_Calculator_v4.4.xlsx:
 * match it EXACTLY. Never "improve" its formulas.
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies are
 * implemented by I-protein; golden tests (spec §3.5 B1–B13) by
 * T-protein. Tolerance 1e-6 relative; status and flag strings exact.
 *
 * Units: BSA volumes µL, mass µg per well, concentrations µg/µL of the
 * original lysate unless the name says otherwise.
 */

// ---------------------------------------------------------------------------
// Plate
// ---------------------------------------------------------------------------

val PLATE_ROWS: List<Char> = listOf('A', 'B', 'C', 'D', 'E', 'F', 'G', 'H')
val PLATE_COLS: IntRange = 1..12

/** One well. [row] is 'A'–'H', [col] is 1–12. */
data class Well(
    val row: Char,
    val col: Int,
    /** A standard ID ("S0"–"S10") or a sample name; null = unlabelled. */
    val label: String? = null,
    val od: Double? = null,
    val excluded: Boolean = false,
    /** A blank (reagent-only) well: its OD feeds the blank. */
    val empty: Boolean = false
) {
    /** "A1" … "H12". */
    val name: String get() = "$row$col"
}

/** Exactly 96 wells, in A1, A2, …, A12, B1, …, H12 order. */
data class Plate(val wells: List<Well>) {
    init {
        require(wells.size == 96) { "A plate has 96 wells, got ${wells.size}" }
    }

    /** The well named [name] ("A1" … "H12", case-insensitive). */
    operator fun get(name: String): Well = wells[indexOf(name)]

    /** A copy with [name]'s well replaced by [transform] of it. */
    fun update(name: String, transform: (Well) -> Well): Plate {
        val i = indexOf(name)
        return Plate(wells.mapIndexed { j, w -> if (j == i) transform(w) else w })
    }

    /**
     * A copy with every well's OD set from [grid] (8 rows × 12 columns,
     * row A first; null = no reading). Labels and flags are kept.
     */
    fun withOds(grid: List<List<Double?>>): Plate = Plate(
        wells.map { w ->
            val r = PLATE_ROWS.indexOf(w.row)
            w.copy(od = grid.getOrNull(r)?.getOrNull(w.col - 1))
        }
    )

    /** Index of [name] in [wells], found by row and column (not by list position). */
    private fun indexOf(name: String): Int {
        val t = name.trim().uppercase()
        val row = t.firstOrNull()
        val col = t.drop(1).toIntOrNull()
        val i = wells.indexOfFirst { it.row == row && it.col == col }
        require(i >= 0) { "No well named \"$name\" (expected A1 … H12)" }
        return i
    }

    companion object {
        /** 96 unlabelled wells with no OD. */
        fun blank(): Plate = Plate(PLATE_ROWS.flatMap { r -> PLATE_COLS.map { c -> Well(r, c) } })

        /**
         * Spec §3.0 default template: S0–S5 in rows A–C × columns 1–6
         * (S0 in column 1 … S5 in column 6), all included; nothing else
         * labelled, nothing Excluded or Empty, no ODs.
         */
        fun defaultTemplate(): Plate = Plate(
            PLATE_ROWS.flatMap { r ->
                PLATE_COLS.map { c ->
                    val label = if (r in "ABC" && c in 1..6) "S${c - 1}" else null
                    Well(r, c, label = label)
                }
            }
        )
    }
}

/**
 * Parses a pasted 8 × 12 block (also used for CSV import). Well A1 first.
 * Cells are separated by tabs, commas or whitespace; each cell is trimmed;
 * a numeric string becomes a number; a blank or unparseable cell is null.
 * Always returns 8 rows of 12 (missing cells are null, extra ones dropped).
 * See docs/QUESTIONS.md Q5 for separator detection.
 */
fun parsePlateBlock(text: String): List<List<Double?>> {
    // Q5: tab if the text contains any tab; otherwise comma if it contains any
    // comma; otherwise runs of whitespace.
    val split: (String) -> List<String> = when {
        '\t' in text -> { line -> line.split('\t') }
        ',' in text -> { line -> line.split(',') }
        else -> { line -> line.trim().split(WHITESPACE) }
    }
    val lines = text.split("\r\n", "\n", "\r")
    return List(PLATE_ROWS.size) { r ->
        val cells = lines.getOrNull(r)?.let(split).orEmpty()
        // Like 'Plate Map'!B18: TRIM, then VALUE; blank or unparseable = no reading.
        List(PLATE_COLS.last) { c -> cells.getOrNull(c)?.let { parseDecimal(it) } }
    }
}

private val WHITESPACE = Regex("""\s+""")

// ---------------------------------------------------------------------------
// Inputs
// ---------------------------------------------------------------------------

/** A standard S0–S10. A null [bsaVolUl] means the standard is not used. */
data class Standard(val id: String, val bsaVolUl: Double?, val waterVolUl: Double?)

/** Standard IDs, in order. */
val STANDARD_IDS: List<String> = (0..10).map { "S$it" }

/**
 * Workbook defaults: S0–S5 = 0, 1, 2, 4, 8, 12 µL BSA with 20, 19, 18, 16,
 * 12, 8 µL water; S6–S10 empty (both volumes null).
 */
val DEFAULT_STANDARDS: List<Standard> = listOf(
    Standard("S0", 0.0, 20.0),
    Standard("S1", 1.0, 19.0),
    Standard("S2", 2.0, 18.0),
    Standard("S3", 4.0, 16.0),
    Standard("S4", 8.0, 12.0),
    Standard("S5", 12.0, 8.0),
    Standard("S6", null, null),
    Standard("S7", null, null),
    Standard("S8", null, null),
    Standard("S9", null, null),
    Standard("S10", null, null)
)

/** A sample (up to 24). [gel] null = skip per-gel equalising. */
data class Sample(val name: String, val gel: Int? = null)

const val MAX_SAMPLES = 24

/** Assay settings with the workbook's defaults. */
data class AssaySettings(
    val experimentName: String = "Plate 1 – BSA protein assay",
    /** Reagent volume per standard well, mL (display only: in-well concentration). */
    val reagentVolPerWellMl: Double = 0.2,
    /** BSA source concentration Csrc, µg/µL. Required: null triggers a CHECK status. */
    val bsaSourceConcUgPerUl: Double? = 1.0,
    /** Volume loaded per sample well Vload, µL. */
    val loadVolUl: Double = 4.0,
    val flagBelowUgPerUl: Double = 1.0,
    val flagAboveUgPerUl: Double = 3.0,
    /** Initial sample volume Vinit, µL. */
    val initialSampleVolUl: Double = 4.0,
    /** Water added to sample Vsw, µL (blank = 0). */
    val waterAddedUl: Double = 0.0
)

data class AssayInput(
    val plate: Plate,
    val standards: List<Standard> = DEFAULT_STANDARDS,
    val samples: List<Sample>,
    val settings: AssaySettings = AssaySettings()
)

// ---------------------------------------------------------------------------
// Results
// ---------------------------------------------------------------------------

data class StandardResult(
    val id: String,
    val bsaVolUl: Double?,
    val waterVolUl: Double?,
    /** Csrc × bsaVol; null if bsaVol or Csrc is not set. */
    val massUg: Double?,
    /** Usable wells labelled with this ID. */
    val n: Int,
    /** Mean OD − blankOD; null if n = 0. */
    val meanOd: Double?,
    /** massUg and meanOd both defined. */
    val used: Boolean,
    /** Display only: bsaVol + water, µL. */
    val totalAddedUl: Double?,
    /** Display only: totalAdded/1000 + reagentVol, mL. */
    val wellVolMl: Double?,
    /** Display only: mass / wellVol, µg/mL. */
    val concInWellUgPerMl: Double?
)

/** Least-squares fit over used standards (x = µg/well, y = blank-subtracted OD). */
data class CurveFit(
    val nUsed: Int,
    /** Excel SLOPE; null if nUsed < 2 or undefined. */
    val slope: Double?,
    /** Excel INTERCEPT; null if slope is null. */
    val intercept: Double?,
    /** Excel CORREL; null if undefined. */
    val r: Double?,
    val r2: Double?,
    /** nUsed ≥ 2 && slope finite && slope > 0. */
    val ok: Boolean
)

data class SampleResult(
    val name: String,
    val gel: Int?,
    /** Usable wells labelled with this sample. */
    val n: Int,
    /** Mean OD − blankOD; null if n = 0. */
    val meanOd: Double?,
    /** (meanOd − intercept) / slope; null if n = 0 or no curve. */
    val ugPerWell: Double?,
    /** ugPerWell / Vload × DF; null if ugPerWell is null. */
    val ugPerUl: Double?,
    /** "No OD readings", "No curve", "Below {min}", "Above {max}" or "OK" (exact). */
    val flag: String,
    /** Wells labelled with this sample that are Excluded. */
    val excludedCount: Int
)

/** One cell of the per-well concentration grid (first match wins, spec §3.0). */
sealed class WellResult {
    /** The text the grid shows. */
    abstract val text: String

    /** No label: shown blank. */
    object Unlabelled : WellResult() { override val text: String get() = "" }
    object Empty : WellResult() { override val text: String get() = "Empty" }
    object Excluded : WellResult() { override val text: String get() = "Excluded" }
    /** The label is a standard ID; the grid shows the ID. */
    data class StandardId(val id: String) : WellResult() { override val text: String get() = id }
    object NoOd : WellResult() { override val text: String get() = "No OD" }
    object NoCurve : WellResult() { override val text: String get() = "No curve" }
    /**
     * (od − blankOD − intercept) / slope / Vload × DF, µg/µL. Computed for any
     * label that is not a standard ID, even one missing from the sample list.
     * [text] is for display only.
     */
    data class Value(val ugPerUl: Double) : WellResult() {
        /** The workbook's number format for this grid (Results!B7:M14, "0.000"; Q9). */
        override val text: String get() = fixed(ugPerUl, 3)
    }
}

data class AssayChecks(
    /** Wells (of 96) with a numeric OD. */
    val readings: Int,
    val standardsUsed: Int,
    /** Labelled, not excluded, not empty, no OD. */
    val labelledNoOd: Int,
    /** Labelled, not empty, not a standard ID, not in the sample list. */
    val unknownLabels: Int
)

/** Plate status: the first condition that applies, in this order (spec §3.0). */
sealed class AssayStatus {
    /** The exact banner text. */
    abstract val text: String

    object NoReadings : AssayStatus() {
        override val text: String get() = "CHECK: no plate readings – paste the 8 × 12 block"
    }
    object NoSourceConc : AssayStatus() {
        override val text: String get() = "CHECK: enter the BSA source concentration"
    }
    object NoCurve : AssayStatus() {
        override val text: String get() = "CHECK: need at least 2 standards with a BSA volume and OD readings"
    }
    data class LabelledNoOd(val n: Int) : AssayStatus() {
        override val text: String get() = "CHECK: $n labelled well(s) have no OD reading"
    }
    data class UnknownLabels(val n: Int) : AssayStatus() {
        override val text: String get() = "CHECK: $n sample well(s) are not in the sample list"
    }
    /** Text: "READY – R = {R:0.0000}, R² = {R²:0.0000}". */
    data class Ready(val r: Double, val r2: Double) : AssayStatus() {
        override val text: String get() = "READY – R = ${fixed(r, 4)}, R² = ${fixed(r2, 4)}"
    }
}

data class AssayResult(
    val standards: List<StandardResult>,
    /** Mean OD of Empty, not excluded wells with an OD; 0 if there are none. */
    val blankOd: Double,
    /** Number of wells that went into blankOd. */
    val nEmpty: Int,
    val fit: CurveFit,
    /** (Vinit + Vsw) / Vinit if Vinit > 0, else 1. */
    val dilutionFactor: Double,
    /** In sample-list order. */
    val samples: List<SampleResult>,
    /** Per-well grid keyed by well name ("A1" … "H12"), all 96 present. */
    val wells: Map<String, WellResult>,
    val checks: AssayChecks,
    val status: AssayStatus
)

/** Runs the whole assay calculation. Never throws for incomplete data: problems show in [AssayResult.status]. */
fun analyzeAssay(input: AssayInput): AssayResult {
    val wells = input.plate.wells
    val s = input.settings
    val csrc = s.bsaSourceConcUgPerUl?.takeIf { it.isFinite() }

    // Matching key for a label or name: trimmed, case-insensitive (Q28).
    // A blank label counts as no label ('Plate Map'!B6 = "").
    fun key(text: String?): String? = text?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    fun Well.key(): String? = key(label)
    fun Well.reading(): Double? = od?.takeIf { it.isFinite() } // ISNUMBER
    fun Well.usable(): Boolean = !excluded && !empty && reading() != null

    /** AVERAGEIFS over usable wells labelled [k]: (count, mean OD) in A1 … H12 order. */
    fun usableMean(k: String?): Pair<Int, Double?> {
        if (k == null) return 0 to null
        var n = 0
        var sum = 0.0
        for (w in wells) {
            if (w.usable() && w.key() == k) {
                n++
                sum += w.reading()!!
            }
        }
        return n to if (n > 0) sum / n else null
    }

    // Blank ('Standard Curve'!B14, B15).
    var nEmpty = 0
    var blankSum = 0.0
    for (w in wells) {
        val od = w.reading()
        if (w.empty && !w.excluded && od != null) {
            nEmpty++
            blankSum += od
        }
    }
    val blankOd = if (nEmpty > 0) blankSum / nEmpty else 0.0

    // Standards (Setup!D36:G46, 'Standard Curve'!B26:G36).
    val standards = input.standards.map { st ->
        val bsa = st.bsaVolUl?.takeIf { it.isFinite() }
        val mass = if (bsa != null && csrc != null) csrc * bsa else null
        val (n, mean) = usableMean(key(st.id))
        val meanOd = mean?.let { it - blankOd }
        val totalAdded = bsa?.let { it + (st.waterVolUl?.takeIf { w -> w.isFinite() } ?: 0.0) }
        val wellVol = totalAdded?.let { it / 1000 + s.reagentVolPerWellMl }
        val conc = if (mass != null && wellVol != null && wellVol > 0) mass / wellVol else null
        StandardResult(
            id = st.id,
            bsaVolUl = st.bsaVolUl,
            waterVolUl = st.waterVolUl,
            massUg = mass,
            n = n,
            meanOd = meanOd,
            used = mass != null && meanOd != null,
            totalAddedUl = totalAdded,
            wellVolMl = wellVol,
            concInWellUgPerMl = conc
        )
    }
    val used = standards.filter { it.used }
    val fit = fitCurve(used.map { it.massUg!! }, used.map { it.meanOd!! })

    // Sample_DF (Setup!B52).
    val vinit = s.initialSampleVolUl
    val df = if (vinit > 0) (vinit + s.waterAddedUl) / vinit else 1.0

    // Samples (Results!A20:G43).
    val samples = input.samples.map { sample ->
        val k = key(sample.name)
        val (n, mean) = usableMean(k)
        val meanOd = mean?.let { it - blankOd }
        val ugPerWell = if (meanOd != null && fit.ok) (meanOd - fit.intercept!!) / fit.slope!! else null
        // Not a number (e.g. Vload = 0, #DIV/0! in Excel) → null, and the flag says "No curve" (Results!F20).
        val ugPerUl = ugPerWell?.let { it / s.loadVolUl * df }?.takeIf { it.isFinite() }
        val flag = when {
            n == 0 -> "No OD readings"
            ugPerUl == null -> "No curve"
            ugPerUl < s.flagBelowUgPerUl -> "Below ${plainNumber(s.flagBelowUgPerUl)}"
            ugPerUl > s.flagAboveUgPerUl -> "Above ${plainNumber(s.flagAboveUgPerUl)}"
            else -> "OK"
        }
        SampleResult(
            name = sample.name,
            gel = sample.gel,
            n = n,
            meanOd = meanOd,
            ugPerWell = ugPerWell,
            ugPerUl = ugPerUl,
            flag = flag,
            excludedCount = if (k == null) 0 else wells.count { it.excluded && it.key() == k }
        )
    }

    // Per-well grid (Results!B7:M14): first match wins.
    val standardKeys = input.standards.associateBy({ key(it.id) }, { it.id })
    val sampleKeys = input.samples.mapNotNull { key(it.name) }.toSet()
    val grid = LinkedHashMap<String, WellResult>()
    for (w in wells) {
        val k = w.key()
        val od = w.reading()
        grid[w.name] = when {
            k == null -> WellResult.Unlabelled
            w.empty -> WellResult.Empty
            w.excluded -> WellResult.Excluded
            k in standardKeys -> WellResult.StandardId(standardKeys.getValue(k))
            od == null -> WellResult.NoOd
            !fit.ok -> WellResult.NoCurve
            else -> WellResult.Value((od - blankOd - fit.intercept!!) / fit.slope!! / s.loadVolUl * df)
        }
    }

    // Checks (Setup!B26:B29).
    val checks = AssayChecks(
        readings = wells.count { it.reading() != null },
        standardsUsed = used.size,
        labelledNoOd = wells.count { it.key() != null && !it.excluded && !it.empty && it.reading() == null },
        unknownLabels = wells.count {
            val k = it.key()
            k != null && !it.empty && k !in standardKeys && k !in sampleKeys
        }
    )

    // Status (Setup!B30), first that applies.
    val status = when {
        checks.readings == 0 -> AssayStatus.NoReadings
        csrc == null -> AssayStatus.NoSourceConc
        !fit.ok -> AssayStatus.NoCurve
        checks.labelledNoOd > 0 -> AssayStatus.LabelledNoOd(checks.labelledNoOd)
        checks.unknownLabels > 0 -> AssayStatus.UnknownLabels(checks.unknownLabels)
        else -> AssayStatus.Ready(fit.r ?: Double.NaN, fit.r2 ?: Double.NaN)
    }

    return AssayResult(
        standards = standards,
        blankOd = blankOd,
        nEmpty = nEmpty,
        fit = fit,
        dilutionFactor = df,
        samples = samples,
        wells = grid,
        checks = checks,
        status = status
    )
}

/**
 * Excel SLOPE, INTERCEPT and CORREL over the used standards, blank when fewer
 * than 2 ('Standard Curve'!B7:B13). A #DIV/0! in Excel (all x equal, or all y
 * equal for CORREL) is null here, as the workbook's IFERROR makes it blank.
 */
private fun fitCurve(x: List<Double>, y: List<Double>): CurveFit {
    val n = x.size
    if (n < 2) return CurveFit(n, null, null, null, null, false)
    val xBar = x.sum() / n
    val yBar = y.sum() / n
    var sxx = 0.0
    var syy = 0.0
    var sxy = 0.0
    for (i in 0 until n) {
        val dx = x[i] - xBar
        val dy = y[i] - yBar
        sxx += dx * dx
        syy += dy * dy
        sxy += dx * dy
    }
    val slope = if (sxx != 0.0) (sxy / sxx).takeIf { it.isFinite() } else null
    val intercept = slope?.let { yBar - it * xBar }?.takeIf { it.isFinite() }
    val r = if (sxx != 0.0 && syy != 0.0) (sxy / sqrt(sxx * syy)).takeIf { it.isFinite() } else null
    val ok = slope != null && intercept != null && slope > 0
    return CurveFit(
        nUsed = n,
        slope = slope,
        intercept = intercept,
        r = r,
        r2 = r?.let { it * it },
        ok = ok
    )
}

/**
 * "Send to Loading" (spec §3.0 screen 5, §4.1): one SampleConcentration per
 * sample with a numeric ugPerUl, in sample-list order. Samples without a
 * concentration are left out (docs/QUESTIONS.md Q7).
 */
fun AssayResult.toSampleConcentrations(): List<SampleConcentration> =
    samples.mapNotNull { s -> s.ugPerUl?.let { SampleConcentration(s.name, it, s.gel) } }
