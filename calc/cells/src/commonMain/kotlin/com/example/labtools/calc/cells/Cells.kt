package com.example.labtools.calc.cells

import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.FieldError

/*
 * Cells tab: seeding, split, passage planner, doubling time (module spec §1).
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies marked
 * TODO() are implemented by I-cells; tests (spec §1.5, C1–C10) by T-cells.
 *
 * Units: cell concentrations in cells/mL, volumes in mL unless the name ends
 * in Ul, areas in cm², times in hours, densities in cells/cm².
 * Fractions, not percents (overage 0.10 = 10 %, confluence 0.8 = 80 %).
 *
 * Validation: each validateX() returns every hard error (an empty list means
 * the input can be planned); each planning function throws
 * IllegalArgumentException if validateX() would return any error.
 */

// ---------------------------------------------------------------------------
// Library types (spec §0.5). The data layer stores these; calc only reads them.
// ---------------------------------------------------------------------------

/** A culture vessel. Areas and volumes are editable defaults. */
data class Vessel(val name: String, val areaCm2: Double, val workingVolMl: Double)

/**
 * The spec §0.5 vessel table, used to seed the library. Users must check
 * these against their vendor's sheets.
 */
val DEFAULT_VESSELS: List<Vessel> = listOf(
    Vessel("96-well", 0.32, 0.1),
    Vessel("48-well", 0.95, 0.3),
    Vessel("24-well", 1.9, 0.5),
    Vessel("12-well", 3.8, 1.0),
    Vessel("6-well", 9.5, 2.0),
    Vessel("60 mm dish", 21.0, 4.0),
    Vessel("100 mm dish", 55.0, 10.0),
    Vessel("T25", 25.0, 5.0),
    Vessel("T75", 75.0, 15.0),
    Vessel("T175", 175.0, 30.0)
)

/** The parts of a cell-line profile the calculators use. */
data class CellLine(
    val name: String,
    val doublingTimeH: Double,
    val lagH: Double = 0.0,
    val confluentDensityPerCm2: Double,
    val minSeedingDensityPerCm2: Double? = null
)

// ---------------------------------------------------------------------------
// 1.1 Seeding
// ---------------------------------------------------------------------------

/** How the seeding amount is given (pick one). */
sealed class SeedingMode {
    data class CellsPerWell(val cells: Double) : SeedingMode()
    data class CellsPerCm2(val density: Double) : SeedingMode()
    /** cells/mL in the working volume. */
    data class CellsPerMl(val conc: Double) : SeedingMode()
}

data class SeedingInput(
    val vessel: Vessel,
    val nWells: Int,
    val mode: SeedingMode,
    /** Working volume per well/vessel, mL. The UI defaults it from [vessel]. */
    val workingVolMl: Double,
    /** Cell stock concentration Cs, cells/mL. */
    val stockConc: Double,
    /** Fraction, or null = not applied. CsEff = Cs × viability. */
    val viability: Double? = null,
    /** Stock volume available Vs, mL; null = not checked. */
    val stockVolMl: Double? = null,
    val overage: Double = Defaults.OVERAGE,
    /** Enables the min-seeding / confluence density warnings. */
    val cellLine: CellLine? = null,
    /** Used only by the Concentrate path. */
    val spinLoss: Double = Defaults.SPIN_LOSS,
    val minPipetteUl: Double = Defaults.MIN_PIPETTE_UL
)

/** The seeding answer. Every subtype carries the per-well numbers. */
sealed class SeedingPlan {
    abstract val cellsPerWell: Double
    /** seedConc = cellsPerWell / Vw, cells/mL. */
    abstract val seedConc: Double
    abstract val warnings: List<String>

    /** CsEff ≥ seedConc: mix stockVolMl of suspension with mediumVolMl of medium. */
    data class Direct(
        override val cellsPerWell: Double,
        override val seedConc: Double,
        val totalVolMl: Double,
        val totalCells: Double,
        val stockVolMl: Double,
        val mediumVolMl: Double,
        override val warnings: List<String>
    ) : SeedingPlan()

    /**
     * CsEff < seedConc: spin [spinStockMl] of suspension down and resuspend in
     * [resuspendMl] (= totalVol), reusing the aliquot calculator's Concentrate
     * logic (spin loss applied).
     */
    data class Concentrate(
        override val cellsPerWell: Double,
        override val seedConc: Double,
        val totalVolMl: Double,
        val totalCells: Double,
        val spinStockMl: Double,
        val resuspendMl: Double,
        override val warnings: List<String>
    ) : SeedingPlan()

    /** Vs given and totalCells > CsEff × Vs. */
    data class Insufficient(
        override val cellsPerWell: Double,
        override val seedConc: Double,
        val totalCells: Double,
        val availableCells: Double,
        /** floor(CsEff × Vs / (cellsPerWell × (1 + overage))). */
        val maxWells: Int,
        override val warnings: List<String>
    ) : SeedingPlan()
}

fun validateSeeding(input: SeedingInput): List<FieldError> = TODO()

fun planSeeding(input: SeedingInput): SeedingPlan = TODO()

/** One row of a density series: its own seeding amount and well count. */
data class SeriesRow(val mode: SeedingMode, val nWells: Int)

/** Plans each row separately with the rest of [base]. Results are in row order. */
fun planSeedingSeries(base: SeedingInput, rows: List<SeriesRow>): List<SeedingPlan> = TODO()

// ---------------------------------------------------------------------------
// 1.2 Split
// ---------------------------------------------------------------------------

/** Mode A: split ratio, area-based. */
data class SplitRatioInput(
    /** Volume of resuspended cells Vr, mL. */
    val resuspendedVolMl: Double,
    val sourceAreaCm2: Double,
    /** N in a 1:N split. */
    val ratioN: Double,
    val destAreaCm2: Double,
    val destWorkingVolMl: Double
)

/** Mode B target: cells per vessel or cells/cm². */
sealed class SplitTarget {
    data class CellsPerVessel(val cells: Double) : SplitTarget()
    data class CellsPerCm2(val density: Double) : SplitTarget()
}

/** Mode B: count-based. */
data class SplitCountInput(
    /** Cs, cells/mL. */
    val stockConc: Double,
    val target: SplitTarget,
    val destAreaCm2: Double,
    val destWorkingVolMl: Double,
    /** Vr, mL; null = the max-vessels check is skipped. */
    val resuspendedVolMl: Double? = null
)

data class SplitPlan(
    /** Mode A only: Anew / (N × Aold). Null in mode B. */
    val fraction: Double?,
    val transferVolMl: Double,
    val mediumVolMl: Double,
    /** floor(Vr / transferVol); null when Vr is unknown. */
    val maxVessels: Int?,
    /** Includes a warning when transferVol > Vnew. */
    val warnings: List<String>
)

fun validateSplitRatio(input: SplitRatioInput): List<FieldError> = TODO()

fun planSplitByRatio(input: SplitRatioInput): SplitPlan = TODO()

fun validateSplitCount(input: SplitCountInput): List<FieldError> = TODO()

fun planSplitByCount(input: SplitCountInput): SplitPlan = TODO()

// ---------------------------------------------------------------------------
// 1.3 Passage planner
// ---------------------------------------------------------------------------

/**
 * Growth model: N(t) = N0 for t ≤ lag, N0 × 2^((t − lag) / Td) for t > lag.
 */
fun cellsAt(n0: Double, hours: Double, lagH: Double, doublingTimeH: Double): Double = TODO()

/** Forward mode: "What will I have?" The UI converts a date/time to hours. */
data class PassageForwardInput(
    val n0: Double,
    val areaCm2: Double,
    val cellLine: CellLine,
    val hours: Double
)

data class PassageForecast(
    val cells: Double,
    /** confluentDensity × area. */
    val confluentCells: Double,
    /** cells / confluentCells, as a fraction (0.533 = 53.3 %). */
    val confluence: Double,
    val warnings: List<String>
)

/** Backward mode: "Ready at a given time". */
data class PassageBackwardInput(
    val areaCm2: Double,
    val cellLine: CellLine,
    /** Target confluence as a fraction (0.8 = 80 %). */
    val targetConfluence: Double,
    val hours: Double,
    /** Current total cell count; enables the equivalent split ratio. */
    val currentCells: Double? = null
)

data class PassagePlan(
    val targetCells: Double,
    /** Cells to seed now. */
    val n0: Double,
    /** currentCells / N0 (shown as "≈1:X"); null without currentCells. */
    val splitRatio: Double?,
    val warnings: List<String>
)

fun validatePassageForward(input: PassageForwardInput): List<FieldError> = TODO()

fun planPassageForward(input: PassageForwardInput): PassageForecast = TODO()

fun validatePassageBackward(input: PassageBackwardInput): List<FieldError> = TODO()

fun planPassageBackward(input: PassageBackwardInput): PassagePlan = TODO()

/** "Growth slows near confluence; prediction overestimates." (exact text, spec §1.3) */
const val NEAR_CONFLUENCE_WARNING = "Growth slows near confluence; prediction overestimates."

// ---------------------------------------------------------------------------
// 1.4 Doubling time
// ---------------------------------------------------------------------------

/**
 * Td = Δt × ln(2) / ln(N2 / N1), hours.
 * @throws IllegalArgumentException unless n1 > 0, n2 > n1 and deltaHours > 0
 *   (see [validateDoublingTime]).
 */
fun doublingTime(n1: Double, n2: Double, deltaHours: Double): Double = TODO()

/** Field names: "n1", "n2", "deltaHours". */
fun validateDoublingTime(n1: Double, n2: Double, deltaHours: Double): List<FieldError> = TODO()
