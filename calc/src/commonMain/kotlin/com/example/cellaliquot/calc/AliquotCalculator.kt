package com.example.cellaliquot.calc

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/*
 * Cell aliquot calculator: the pure math.
 *
 * Units used everywhere in this file:
 *   - concentrations in cells/mL
 *   - volumes in mL (except fields whose name ends in "Ul", which are µL)
 *   - fractions (0.05 = 5 %) for overage, viability and spin loss
 *
 * Nothing here is rounded. Rounding happens only when values are formatted
 * for display (see Format.kt).
 */

/** Everything the calculator needs, already converted to cells/mL and mL. */
data class AliquotInput(
    val stockConc: Double,          // cells/mL
    val stockVolMl: Double,
    val targetConc: Double,         // cells/mL
    val aliquotVolMl: Double,
    val nRequested: Int? = null,    // null = make as many as possible
    val overage: Double = 0.05,     // fraction
    val viability: Double? = null,  // fraction, null = not applied
    val spinLoss: Double = 0.15,    // fraction
    val minPipetteUl: Double = 2.0
)

/** The calculator's answer: one subtype per case in the spec. */
sealed class AliquotPlan {
    abstract val warnings: List<String>

    /** Case A: stock is more concentrated than the target; dilute it. */
    data class Dilute(
        val n: Int, val maxN: Int, val dilutionFactor: Double,
        val bulkStockMl: Double, val bulkDiluentMl: Double, val bulkTotalMl: Double,
        val perTubeStockUl: Double, val perTubeDiluentUl: Double,
        override val warnings: List<String>
    ) : AliquotPlan()

    /** Case B: stock is already at the target (within ±2 %); just dispense. */
    data class SplitOnly(
        val n: Int, val maxN: Int,
        override val warnings: List<String>
    ) : AliquotPlan()

    /** Case C: stock is too dilute; spin down and resuspend in less volume. */
    data class Concentrate(
        val n: Int, val maxN: Int,
        val spinStockMl: Double, val resuspendMl: Double,
        override val warnings: List<String>
    ) : AliquotPlan()

    /** Case D: more aliquots were requested than the stock can supply. */
    data class Insufficient(
        val requestedN: Int, val maxN: Int, val shortfallCells: Double,
        override val warnings: List<String>
    ) : AliquotPlan()
}

/** A hard input error. Each subtype names the field at fault. */
sealed class ValidationError(val field: Field, val message: String) {
    enum class Field { STOCK_CONC, STOCK_VOL, TARGET_CONC, ALIQUOT_VOL, N, VIABILITY, OVERAGE, SPIN_LOSS, MIN_PIPETTE }

    object StockConc : ValidationError(Field.STOCK_CONC, "Stock concentration must be greater than 0.")
    object StockVol : ValidationError(Field.STOCK_VOL, "Stock volume must be greater than 0.")
    object TargetConc : ValidationError(Field.TARGET_CONC, "Target concentration must be greater than 0.")
    object AliquotVol : ValidationError(Field.ALIQUOT_VOL, "Aliquot volume must be greater than 0.")
    object NRequested : ValidationError(Field.N, "Number of aliquots must be 1 or more.")
    object Viability : ValidationError(Field.VIABILITY, "Viability must be above 0 % and at most 100 %.")
    object Overage : ValidationError(Field.OVERAGE, "Overage must be from 0 % to below 100 %.")
    object SpinLoss : ValidationError(Field.SPIN_LOSS, "Spin loss must be from 0 % to below 100 %.")
    object MinPipette : ValidationError(Field.MIN_PIPETTE, "Minimum pipetting volume must be greater than 0.")
    object AliquotExceedsStock :
        ValidationError(Field.ALIQUOT_VOL, "Aliquot volume is larger than the whole stock volume.")

    override fun toString(): String = this::class.simpleName ?: "ValidationError"
}

/** Relative tolerance inside which stock and target count as the same concentration. */
const val SAME_CONC_TOLERANCE = 0.02

/**
 * Guards floor() against binary floating-point error, e.g. 23.999999999999996
 * that should be 24. Far smaller than any real aliquot fraction.
 */
private const val FLOOR_EPSILON = 1e-9

private fun safeFloor(x: Double): Int = floor(x + FLOOR_EPSILON).toInt()

private fun Double.isPositiveFinite() = this > 0.0 && this.isFinite()

/** Which concentration case applies (A, B or C), before checking N. */
enum class ConcCase { DILUTE, SPLIT, CONCENTRATE }

fun effectiveStockConc(input: AliquotInput): Double = input.stockConc * (input.viability ?: 1.0)

fun concCase(input: AliquotInput): ConcCase {
    val effectiveCs = effectiveStockConc(input)
    val relDiff = (effectiveCs - input.targetConc) / input.targetConc
    return when {
        abs(relDiff) <= SAME_CONC_TOLERANCE -> ConcCase.SPLIT
        effectiveCs > input.targetConc -> ConcCase.DILUTE
        else -> ConcCase.CONCENTRATE
    }
}

/** Returns every hard error in [input]; an empty list means it can be planned. */
fun validate(input: AliquotInput): List<ValidationError> {
    val errors = mutableListOf<ValidationError>()
    if (!input.stockConc.isPositiveFinite()) errors += ValidationError.StockConc
    if (!input.stockVolMl.isPositiveFinite()) errors += ValidationError.StockVol
    if (!input.targetConc.isPositiveFinite()) errors += ValidationError.TargetConc
    if (!input.aliquotVolMl.isPositiveFinite()) errors += ValidationError.AliquotVol
    input.nRequested?.let { if (it <= 0) errors += ValidationError.NRequested }
    input.viability?.let { if (!(it > 0.0 && it <= 1.0)) errors += ValidationError.Viability }
    if (!(input.overage >= 0.0 && input.overage < 1.0)) errors += ValidationError.Overage
    if (!(input.spinLoss >= 0.0 && input.spinLoss < 1.0)) errors += ValidationError.SpinLoss
    if (!input.minPipetteUl.isPositiveFinite()) errors += ValidationError.MinPipette

    // Only meaningful once the numbers themselves are valid.
    if (errors.isEmpty() && concCase(input) == ConcCase.SPLIT && input.aliquotVolMl > input.stockVolMl) {
        errors += ValidationError.AliquotExceedsStock
    }
    return errors
}

/**
 * Works out how to make the aliquots.
 *
 * @throws IllegalArgumentException if [validate] reports any error; call it first.
 */
fun planAliquots(input: AliquotInput): AliquotPlan {
    val errors = validate(input)
    require(errors.isEmpty()) { "Invalid input: $errors" }

    val ct = input.targetConc
    val va = input.aliquotVolMl
    val overageFactor = 1.0 + input.overage
    val cellsPerAliquot = ct * va
    val effectiveCs = effectiveStockConc(input)
    val availableCells = input.stockConc * input.stockVolMl * (input.viability ?: 1.0)

    return when (concCase(input)) {
        ConcCase.DILUTE -> {
            val maxN = safeFloor(availableCells / (cellsPerAliquot * overageFactor))
            val n = input.nRequested ?: maxN
            if (n > maxN) return insufficient(n, maxN, cellsPerAliquot, overageFactor, availableCells)

            // Bulk mix: the primary instruction.
            val vFinal = n * va * overageFactor
            val bulkStock = vFinal * ct / effectiveCs
            val bulkDiluent = vFinal - bulkStock
            // Per tube: the secondary instruction.
            val perTubeStockMl = va * ct / effectiveCs
            val perTubeDiluentMl = va - perTubeStockMl

            val warnings = mutableListOf<String>()
            if (maxN == 0) warnings += NOT_ENOUGH_FOR_ONE
            val perTubeStockUl = perTubeStockMl * 1000.0
            if (perTubeStockUl < input.minPipetteUl) warnings += PER_TUBE_TOO_SMALL
            val bulkStockUl = bulkStock * 1000.0
            if (n > 0 && bulkStockUl < input.minPipetteUl) {
                warnings += intermediateDilutionWarning(bulkStockUl, input.minPipetteUl, effectiveCs / ct)
            }

            AliquotPlan.Dilute(
                n = n, maxN = maxN, dilutionFactor = effectiveCs / ct,
                bulkStockMl = bulkStock, bulkDiluentMl = bulkDiluent, bulkTotalMl = vFinal,
                perTubeStockUl = perTubeStockUl, perTubeDiluentUl = perTubeDiluentMl * 1000.0,
                warnings = warnings
            )
        }

        ConcCase.SPLIT -> {
            val maxN = safeFloor(input.stockVolMl / (va * overageFactor))
            val n = input.nRequested ?: maxN
            if (n > maxN) return insufficient(n, maxN, cellsPerAliquot, overageFactor, availableCells)
            val warnings = if (maxN == 0) listOf(NOT_ENOUGH_FOR_ONE) else emptyList()
            AliquotPlan.SplitOnly(n = n, maxN = maxN, warnings = warnings)
        }

        ConcCase.CONCENTRATE -> {
            val keep = 1.0 - input.spinLoss
            val recoverableCells = availableCells * keep
            val maxN = safeFloor(recoverableCells / (cellsPerAliquot * overageFactor))
            val n = input.nRequested ?: maxN
            if (n > maxN) return insufficient(n, maxN, cellsPerAliquot, overageFactor, recoverableCells)

            val cellsNeeded = n * cellsPerAliquot * overageFactor
            val volToSpin = cellsNeeded / effectiveCs / keep
            val resuspendVol = cellsNeeded / ct

            val warnings = mutableListOf(spinLossWarning(input.spinLoss))
            if (maxN == 0) warnings += NOT_ENOUGH_FOR_ONE
            AliquotPlan.Concentrate(
                n = n, maxN = maxN, spinStockMl = volToSpin, resuspendMl = resuspendVol,
                warnings = warnings
            )
        }
    }
}

/** Case D. [usableCells] is availableCells (A/B) or recoverableCells (C). */
private fun insufficient(
    n: Int, maxN: Int, cellsPerAliquot: Double, overageFactor: Double, usableCells: Double
): AliquotPlan.Insufficient {
    val shortfall = n * cellsPerAliquot * overageFactor - usableCells
    val warnings = if (maxN == 0) listOf(NOT_ENOUGH_FOR_ONE) else emptyList()
    return AliquotPlan.Insufficient(requestedN = n, maxN = maxN, shortfallCells = shortfall, warnings = warnings)
}

const val NOT_ENOUGH_FOR_ONE = "Not enough cells for even one aliquot."
const val PER_TUBE_TOO_SMALL =
    "Per-tube volume too small to pipette accurately. Use the bulk mix or make an intermediate dilution."

fun spinLossWarning(spinLoss: Double): String =
    "Assumes ${formatPercent(spinLoss)} cell loss during centrifugation. Recount after resuspension."

/**
 * Suggests a 1:10, 1:100, … intermediate dilution that lifts the stock volume
 * to at least the minimum pipetting volume, while keeping the intermediate
 * more concentrated than the target.
 */
internal fun intermediateDilutionWarning(bulkStockUl: Double, minPipetteUl: Double, dilutionFactor: Double): String {
    val needed = minPipetteUl / bulkStockUl
    var factor = 10.0.pow(max(1.0, ceil(log10(needed))))
    // An intermediate at or below the target concentration would be useless.
    while (factor >= dilutionFactor && factor > 10.0) factor /= 10.0
    val f = factor.toLong()
    return "Bulk stock volume (${formatUl(bulkStockUl)}) is below the minimum pipetting volume. " +
        "Make a 1:$f intermediate dilution of the stock first, then use ${formatUl(bulkStockUl * f)} of it " +
        "(and ${formatUl(bulkStockUl * f - bulkStockUl)} less diluent)."
}
