package com.example.labtools.calc.cells

import com.example.cellaliquot.calc.spinLossWarning
import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.FieldError
import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.common.formatSci
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.calc.common.safeFloor
import kotlin.math.ln
import kotlin.math.pow

/*
 * Cells tab: seeding, split, passage planner, doubling time (module spec §1).
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies are
 * implemented by I-cells; tests (spec §1.5, C1–C10) by T-cells.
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

fun validateSeeding(input: SeedingInput): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!input.vessel.areaCm2.isPositiveFinite()) {
        errors += FieldError("vessel", "Vessel area must be greater than 0.")
    }
    if (input.nWells < 1) errors += FieldError("nWells", "Number of wells must be 1 or more.")
    // A nested value is reported on the top-level property (Q22a).
    if (!input.mode.amount().isPositiveFinite()) {
        errors += FieldError("mode", "Seeding amount must be greater than 0.")
    }
    if (!input.workingVolMl.isPositiveFinite()) {
        errors += FieldError("workingVolMl", "Working volume must be greater than 0.")
    }
    if (!input.stockConc.isPositiveFinite()) {
        errors += FieldError("stockConc", "Stock concentration must be greater than 0.")
    }
    input.viability?.let {
        if (!(it > 0.0 && it <= 1.0)) errors += FieldError("viability", "Viability must be above 0 % and at most 100 %.")
    }
    input.stockVolMl?.let {
        if (!it.isPositiveFinite()) errors += FieldError("stockVolMl", "Stock volume must be greater than 0.")
    }
    if (!(input.overage >= 0.0 && input.overage.isFinite())) {
        errors += FieldError("overage", "Overage must be 0 % or more.")
    }
    input.cellLine?.let { errors += validateCellLine(it) }
    if (!(input.spinLoss >= 0.0 && input.spinLoss < 1.0)) {
        errors += FieldError("spinLoss", "Spin loss must be from 0 % to below 100 %.")
    }
    if (!input.minPipetteUl.isPositiveFinite()) {
        errors += FieldError("minPipetteUl", "Minimum pipetting volume must be greater than 0.")
    }
    return errors
}

/**
 * Spec §1.1. Order of the checks (Q4): Insufficient first (when Vs is given,
 * totalCells > CsEff × Vs, no spin loss), then Direct (CsEff ≥ seedConc),
 * otherwise Concentrate.
 */
fun planSeeding(input: SeedingInput): SeedingPlan {
    val errors = validateSeeding(input)
    require(errors.isEmpty()) { "Invalid input: $errors" }

    val area = input.vessel.areaCm2
    val vw = input.workingVolMl
    val cellsPerWell = when (val mode = input.mode) {
        is SeedingMode.CellsPerWell -> mode.cells
        is SeedingMode.CellsPerCm2 -> mode.density * area
        is SeedingMode.CellsPerMl -> mode.conc * vw
    }
    val seedConc = cellsPerWell / vw
    val totalVol = input.nWells * vw * (1.0 + input.overage)
    val totalCells = seedConc * totalVol
    val csEff = input.stockConc * (input.viability ?: 1.0)

    val warnings = mutableListOf<String>()
    input.cellLine?.let { line ->
        val density = cellsPerWell / area
        belowMinSeedingWarning(density, line)?.let { warnings += it }
        if (density > line.confluentDensityPerCm2) {
            warnings += "Seeding density (${formatSci(density)} cells/cm²) is above the confluent density " +
                "of ${line.name} (${formatSci(line.confluentDensityPerCm2)} cells/cm²)."
        }
    }

    val vs = input.stockVolMl
    if (vs != null && totalCells > csEff * vs) {
        val availableCells = csEff * vs
        val maxWells = safeFloor(csEff * vs / (cellsPerWell * (1.0 + input.overage)))
        if (maxWells == 0) warnings += "Not enough cells for even one well."
        return SeedingPlan.Insufficient(
            cellsPerWell = cellsPerWell,
            seedConc = seedConc,
            totalCells = totalCells,
            availableCells = availableCells,
            maxWells = maxWells,
            warnings = warnings
        )
    }

    if (csEff >= seedConc) {
        val stockVol = totalCells / csEff
        val stockUl = stockVol * 1000.0
        if (stockUl < input.minPipetteUl) {
            warnings += "Stock volume (${fixed(stockUl, 1)} µL) is below the minimum pipetting volume " +
                "(${plainNumber(input.minPipetteUl)} µL). Dilute the cell suspension first."
        }
        return SeedingPlan.Direct(
            cellsPerWell = cellsPerWell,
            seedConc = seedConc,
            totalVolMl = totalVol,
            totalCells = totalCells,
            stockVolMl = stockVol,
            mediumVolMl = totalVol - stockVol,
            warnings = warnings
        )
    }

    // Concentrate (Q4). The aliquot calculator's planAliquots can't be called
    // as is: it treats CsEff within ±2 % of the target as "split only", caps
    // overage below 100 % and counts spin loss in its sufficiency check. Its
    // Concentrate formulas are applied directly instead, with its warning text.
    return SeedingPlan.Concentrate(
        cellsPerWell = cellsPerWell,
        seedConc = seedConc,
        totalVolMl = totalVol,
        totalCells = totalCells,
        spinStockMl = totalCells / csEff / (1.0 - input.spinLoss),
        resuspendMl = totalVol,
        warnings = warnings + spinLossWarning(input.spinLoss)
    )
}

/** One row of a density series: its own seeding amount and well count. */
data class SeriesRow(val mode: SeedingMode, val nWells: Int)

/** Plans each row separately with the rest of [base]. Results are in row order. */
fun planSeedingSeries(base: SeedingInput, rows: List<SeriesRow>): List<SeedingPlan> =
    rows.map { planSeeding(base.copy(mode = it.mode, nWells = it.nWells)) }

private fun SeedingMode.amount(): Double = when (this) {
    is SeedingMode.CellsPerWell -> cells
    is SeedingMode.CellsPerCm2 -> density
    is SeedingMode.CellsPerMl -> conc
}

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

fun validateSplitRatio(input: SplitRatioInput): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!input.resuspendedVolMl.isPositiveFinite()) {
        errors += FieldError("resuspendedVolMl", "Resuspended volume must be greater than 0.")
    }
    if (!input.sourceAreaCm2.isPositiveFinite()) {
        errors += FieldError("sourceAreaCm2", "Source vessel area must be greater than 0.")
    }
    if (!input.ratioN.isPositiveFinite()) errors += FieldError("ratioN", "Split ratio must be greater than 0.")
    if (!input.destAreaCm2.isPositiveFinite()) {
        errors += FieldError("destAreaCm2", "Destination vessel area must be greater than 0.")
    }
    if (!input.destWorkingVolMl.isPositiveFinite()) {
        errors += FieldError("destWorkingVolMl", "Destination working volume must be greater than 0.")
    }
    return errors
}

/** Spec §1.2 mode A. */
fun planSplitByRatio(input: SplitRatioInput): SplitPlan {
    val errors = validateSplitRatio(input)
    require(errors.isEmpty()) { "Invalid input: $errors" }
    val fraction = input.destAreaCm2 / (input.ratioN * input.sourceAreaCm2)
    val transferVol = input.resuspendedVolMl * fraction
    return SplitPlan(
        fraction = fraction,
        transferVolMl = transferVol,
        mediumVolMl = input.destWorkingVolMl - transferVol,
        maxVessels = safeFloor(input.resuspendedVolMl / transferVol),
        warnings = transferWarnings(transferVol, input.destWorkingVolMl)
    )
}

fun validateSplitCount(input: SplitCountInput): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!input.stockConc.isPositiveFinite()) {
        errors += FieldError("stockConc", "Stock concentration must be greater than 0.")
    }
    val targetValue = when (val t = input.target) {
        is SplitTarget.CellsPerVessel -> t.cells
        is SplitTarget.CellsPerCm2 -> t.density
    }
    // A nested value is reported on the top-level property (Q22a).
    if (!targetValue.isPositiveFinite()) errors += FieldError("target", "Target must be greater than 0.")
    if (!input.destAreaCm2.isPositiveFinite()) {
        errors += FieldError("destAreaCm2", "Destination vessel area must be greater than 0.")
    }
    if (!input.destWorkingVolMl.isPositiveFinite()) {
        errors += FieldError("destWorkingVolMl", "Destination working volume must be greater than 0.")
    }
    input.resuspendedVolMl?.let {
        if (!it.isPositiveFinite()) errors += FieldError("resuspendedVolMl", "Resuspended volume must be greater than 0.")
    }
    return errors
}

/** Spec §1.2 mode B. No viability input (Q13). */
fun planSplitByCount(input: SplitCountInput): SplitPlan {
    val errors = validateSplitCount(input)
    require(errors.isEmpty()) { "Invalid input: $errors" }
    val targetCells = when (val t = input.target) {
        is SplitTarget.CellsPerVessel -> t.cells
        is SplitTarget.CellsPerCm2 -> t.density * input.destAreaCm2
    }
    val transferVol = targetCells / input.stockConc
    return SplitPlan(
        fraction = null,
        transferVolMl = transferVol,
        mediumVolMl = input.destWorkingVolMl - transferVol,
        maxVessels = input.resuspendedVolMl?.let { safeFloor(it / transferVol) },
        warnings = transferWarnings(transferVol, input.destWorkingVolMl)
    )
}

private fun transferWarnings(transferVolMl: Double, destWorkingVolMl: Double): List<String> =
    if (transferVolMl > destWorkingVolMl) {
        listOf(
            "Transfer volume (${fixed(transferVolMl, 2)} mL) is larger than the destination working volume " +
                "(${fixed(destWorkingVolMl, 2)} mL)."
        )
    } else {
        emptyList()
    }

// ---------------------------------------------------------------------------
// 1.3 Passage planner
// ---------------------------------------------------------------------------

/**
 * Growth model: N(t) = N0 for t ≤ lag, N0 × 2^((t − lag) / Td) for t > lag.
 */
fun cellsAt(n0: Double, hours: Double, lagH: Double, doublingTimeH: Double): Double =
    if (hours <= lagH) n0 else n0 * 2.0.pow((hours - lagH) / doublingTimeH)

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

fun validatePassageForward(input: PassageForwardInput): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!input.n0.isPositiveFinite()) errors += FieldError("n0", "Starting cell number must be greater than 0.")
    if (!input.areaCm2.isPositiveFinite()) errors += FieldError("areaCm2", "Vessel area must be greater than 0.")
    errors += validateCellLine(input.cellLine)
    errors += validateHours(input.hours)
    return errors
}

/** Spec §1.3 forward mode. */
fun planPassageForward(input: PassageForwardInput): PassageForecast {
    val errors = validatePassageForward(input)
    require(errors.isEmpty()) { "Invalid input: $errors" }
    val line = input.cellLine
    val cells = cellsAt(input.n0, input.hours, line.lagH, line.doublingTimeH)
    val confluentCells = line.confluentDensityPerCm2 * input.areaCm2
    val confluence = cells / confluentCells

    val warnings = mutableListOf<String>()
    if (confluence > NEAR_CONFLUENCE_LIMIT) warnings += NEAR_CONFLUENCE_WARNING
    belowMinSeedingWarning(input.n0 / input.areaCm2, line)?.let { warnings += it }
    if (input.hours < line.lagH) warnings += beforeLagWarning(input.hours, line.lagH)
    return PassageForecast(cells, confluentCells, confluence, warnings)
}

fun validatePassageBackward(input: PassageBackwardInput): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!input.areaCm2.isPositiveFinite()) errors += FieldError("areaCm2", "Vessel area must be greater than 0.")
    errors += validateCellLine(input.cellLine)
    // No upper limit (Q22c).
    if (!input.targetConfluence.isPositiveFinite()) {
        errors += FieldError("targetConfluence", "Target confluence must be greater than 0 %.")
    }
    errors += validateHours(input.hours)
    // Zero is an error: the split ratio would be 0 (Q22b).
    input.currentCells?.let {
        if (!it.isPositiveFinite()) errors += FieldError("currentCells", "Current cell number must be greater than 0.")
    }
    return errors
}

/** Spec §1.3 backward mode. */
fun planPassageBackward(input: PassageBackwardInput): PassagePlan {
    val errors = validatePassageBackward(input)
    require(errors.isEmpty()) { "Invalid input: $errors" }
    val line = input.cellLine
    val targetCells = input.targetConfluence * line.confluentDensityPerCm2 * input.areaCm2
    // No growth before the lag ends, so t ≤ lag seeds the target itself (Q10).
    val n0 = if (input.hours <= line.lagH) {
        targetCells
    } else {
        targetCells / 2.0.pow((input.hours - line.lagH) / line.doublingTimeH)
    }

    val warnings = mutableListOf<String>()
    // The predicted confluence at the target time is the target itself.
    if (input.targetConfluence > NEAR_CONFLUENCE_LIMIT) warnings += NEAR_CONFLUENCE_WARNING
    belowMinSeedingWarning(n0 / input.areaCm2, line)?.let { warnings += it }
    if (input.hours < line.lagH) warnings += beforeLagWarning(input.hours, line.lagH)
    return PassagePlan(
        targetCells = targetCells,
        n0 = n0,
        splitRatio = input.currentCells?.let { it / n0 },
        warnings = warnings
    )
}

/** "Growth slows near confluence; prediction overestimates." (exact text, spec §1.3) */
const val NEAR_CONFLUENCE_WARNING = "Growth slows near confluence; prediction overestimates."

/** Predicted confluence above this fraction (90 %) triggers [NEAR_CONFLUENCE_WARNING]. */
private const val NEAR_CONFLUENCE_LIMIT = 0.9

private fun beforeLagWarning(hours: Double, lagH: Double): String =
    "Time (${plainNumber(hours)} h) is shorter than the lag after seeding (${plainNumber(lagH)} h): " +
        "no growth is predicted."

/** Hours from now: zero is valid (Q22b). */
private fun validateHours(hours: Double): List<FieldError> =
    if (hours >= 0.0 && hours.isFinite()) emptyList() else listOf(FieldError("hours", "Time must be 0 h or more."))

// ---------------------------------------------------------------------------
// 1.4 Doubling time
// ---------------------------------------------------------------------------

/**
 * Td = Δt × ln(2) / ln(N2 / N1), hours.
 * @throws IllegalArgumentException unless n1 > 0, n2 > n1 and deltaHours > 0
 *   (see [validateDoublingTime]).
 */
fun doublingTime(n1: Double, n2: Double, deltaHours: Double): Double {
    val errors = validateDoublingTime(n1, n2, deltaHours)
    require(errors.isEmpty()) { "Invalid input: $errors" }
    return deltaHours * ln(2.0) / ln(n2 / n1)
}

/** Field names: "n1", "n2", "deltaHours". */
fun validateDoublingTime(n1: Double, n2: Double, deltaHours: Double): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!n1.isPositiveFinite()) errors += FieldError("n1", "First cell count must be greater than 0.")
    // N2 ≤ N1 is an error on n2 (Q11).
    if (!n2.isPositiveFinite()) {
        errors += FieldError("n2", "Second cell count must be greater than 0.")
    } else if (n1.isPositiveFinite() && n2 <= n1) {
        errors += FieldError("n2", "Second cell count must be greater than the first.")
    }
    if (!deltaHours.isPositiveFinite()) errors += FieldError("deltaHours", "Time between counts must be greater than 0.")
    return errors
}

// ---------------------------------------------------------------------------
// Shared helpers
// ---------------------------------------------------------------------------

private fun Double.isPositiveFinite(): Boolean = this > 0.0 && this.isFinite()

/** Every error in a cell line is reported on "cellLine" (Q22a). */
private fun validateCellLine(line: CellLine): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!line.doublingTimeH.isPositiveFinite()) {
        errors += FieldError("cellLine", "Cell line doubling time must be greater than 0.")
    }
    if (!(line.lagH >= 0.0 && line.lagH.isFinite())) {
        errors += FieldError("cellLine", "Cell line lag must be 0 h or more.")
    }
    if (!line.confluentDensityPerCm2.isPositiveFinite()) {
        errors += FieldError("cellLine", "Cell line confluent density must be greater than 0.")
    }
    line.minSeedingDensityPerCm2?.let {
        if (!(it >= 0.0 && it.isFinite())) {
            errors += FieldError("cellLine", "Cell line minimum seeding density must be 0 or more.")
        }
    }
    return errors
}

/** A warning when [densityPerCm2] is below the line's minimum seeding density, if it has one. */
private fun belowMinSeedingWarning(densityPerCm2: Double, line: CellLine): String? {
    val min = line.minSeedingDensityPerCm2 ?: return null
    if (densityPerCm2 >= min) return null
    return "Seeding density (${formatSci(densityPerCm2)} cells/cm²) is below the minimum seeding density " +
        "of ${line.name} (${formatSci(min)} cells/cm²)."
}
