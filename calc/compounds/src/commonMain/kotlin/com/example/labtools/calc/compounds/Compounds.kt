package com.example.labtools.calc.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.FieldError
import com.example.labtools.calc.common.Intermediate
import com.example.labtools.calc.common.convertConc
import com.example.labtools.calc.common.formatPercent
import com.example.labtools.calc.common.formatSci
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.calc.common.safeFloor
import com.example.labtools.calc.common.suggestIntermediate
import kotlin.math.abs

/*
 * Compounds tab: stock maker, working dilution (C1V1), vehicle and
 * solubility checks (module spec §2).
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies are
 * implemented by I-compounds; tests (spec §2.4, D1–D5) by T-compounds.
 *
 * Units: MW in g/mol (batch MW from the CoA, salt/hydrate included), mass in
 * mg, stock concentration in mM, volumes in mL or µL as the name says.
 * Purity and vehicle are fractions (purity 1.0 = 100 %, vehicle 0.001 = 0.1 %).
 *
 * Validation: each validateX() returns every hard error; each planning
 * function throws IllegalArgumentException if validateX() would return any.
 */

// ---------------------------------------------------------------------------
// 2.1 Stock maker
// ---------------------------------------------------------------------------

/**
 * Exactly one of [massMg], [volumeMl], [concMm] must be null: that is the one
 * solved for.
 *   effectiveMass_mg = mass_mg × purity
 *   V_mL    = effectiveMass_mg / (MW × C_mM) × 1000
 *   mass_mg = C_mM × V_mL × MW / 1000 / purity
 *   C_mM    = effectiveMass_mg / (MW × V_mL) × 1000
 *   mg_per_mL = C_mM × MW / 1000
 */
data class StockInput(
    val mwGPerMol: Double,
    val purity: Double = 1.0,
    val massMg: Double? = null,
    val volumeMl: Double? = null,
    val concMm: Double? = null,
    /** Compound's max solubility in the solvent, mM; null = not checked. */
    val maxSolubilityMm: Double? = null,
    /** "Split stock into single-use aliquots of X µL"; null = no split. */
    val aliquotVolUl: Double? = null
)

data class StockResult(
    val massMg: Double,
    val volumeMl: Double,
    val concMm: Double,
    val mgPerMl: Double,
    /** safeFloor(volume µL / aliquotVolUl); null when no aliquot size given. */
    val nAliquots: Int?,
    val warnings: List<String>
)

fun validateStock(input: StockInput): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!input.mwGPerMol.isPositive()) {
        errors += FieldError("mwGPerMol", "MW must be a number greater than 0.")
    }
    if (!(input.purity.isFinite() && input.purity > 0.0 && input.purity <= 1.0)) {
        errors += FieldError("purity", "Purity must be a fraction greater than 0 and at most 1 (100 %).")
    }
    val unknowns = listOf(input.massMg, input.volumeMl, input.concMm).count { it == null }
    if (unknowns != 1) {
        // Q20: on the first candidate field, in declaration order.
        errors += FieldError("massMg", "Leave exactly one of mass, volume and concentration empty to solve for it.")
    }
    input.massMg?.let { if (!it.isPositive()) errors += FieldError("massMg", "Mass must be a number greater than 0.") }
    input.volumeMl?.let { if (!it.isPositive()) errors += FieldError("volumeMl", "Volume must be a number greater than 0.") }
    input.concMm?.let { if (!it.isPositive()) errors += FieldError("concMm", "Concentration must be a number greater than 0.") }
    input.maxSolubilityMm?.let {
        if (!it.isPositive()) errors += FieldError("maxSolubilityMm", "Max solubility must be a number greater than 0.")
    }
    input.aliquotVolUl?.let {
        if (!it.isPositive()) errors += FieldError("aliquotVolUl", "Aliquot volume must be a number greater than 0.")
    }
    return errors
}

fun planStock(input: StockInput): StockResult {
    requireValid(validateStock(input))
    val mw = input.mwGPerMol
    val purity = input.purity
    val massMg: Double
    val volumeMl: Double
    val concMm: Double
    when {
        input.volumeMl == null -> {
            massMg = input.massMg!!
            concMm = input.concMm!!
            volumeMl = massMg * purity / (mw * concMm) * 1000.0
        }
        input.massMg == null -> {
            volumeMl = input.volumeMl
            concMm = input.concMm!!
            massMg = concMm * volumeMl * mw / 1000.0 / purity
        }
        else -> {
            massMg = input.massMg
            volumeMl = input.volumeMl
            concMm = massMg * purity / (mw * volumeMl) * 1000.0
        }
    }
    val nAliquots = input.aliquotVolUl?.let { safeFloor(volumeMl * 1000.0 / it) }
    val warnings = mutableListOf<String>()
    val maxSol = input.maxSolubilityMm
    if (maxSol != null && exceeds(concMm, maxSol)) {
        warnings += "Stock concentration ${num(concMm)} mM is above the compound's max solubility " +
            "in the solvent (${num(maxSol)} mM)."
    }
    return StockResult(
        massMg = massMg,
        volumeMl = volumeMl,
        concMm = concMm,
        mgPerMl = concMm * mw / 1000.0,
        nAliquots = nAliquots,
        warnings = warnings
    )
}

// ---------------------------------------------------------------------------
// 2.2 Working dilution (C1V1) with 2.3 vehicle checks
// ---------------------------------------------------------------------------

/** What the intermediate dilution is made in (spec §0.4). */
enum class IntermediateDiluent {
    /** The stock's own solvent (e.g. DMSO): all of the intermediate counts as vehicle. */
    SOLVENT,
    /** Medium/buffer: only the stock's share of the intermediate counts as vehicle. */
    AQUEOUS
}

/**
 * Exactly one of [c1], [v1Ul], [c2], [v2Ul] must be null: that one is solved.
 * C1 and C2 may be in different units (molar or mass); converting between
 * molar and mass needs [mwGPerMol].
 */
data class C1V1Input(
    val c1: Conc? = null,
    val v1Ul: Double? = null,
    val c2: Conc? = null,
    val v2Ul: Double? = null,
    val mwGPerMol: Double? = null,
    val minPipetteUl: Double = Defaults.MIN_PIPETTE_UL,
    /** Max final vehicle fraction (0.001 = 0.1 %). */
    val maxVehicle: Double = Defaults.MAX_VEHICLE,
    /**
     * True if the stock is dissolved in a vehicle (e.g. DMSO) that counts
     * toward the final vehicle %. False for an aqueous stock (vehicle 0).
     */
    val stockInVehicle: Boolean = true,
    val intermediateDiluent: IntermediateDiluent = IntermediateDiluent.SOLVENT,
    val intermediateStockUl: Double = 10.0,
    /** Compound's max aqueous concentration, in the same terms as any Conc; null = not checked. */
    val maxAqueousConc: Conc? = null
)

data class C1V1Result(
    /**
     * All four filled in. A given C keeps its input unit; a solved C1 is
     * expressed in C2's unit and a solved C2 in C1's unit.
     */
    val c1: Conc,
    val v1Ul: Double,
    val c2: Conc,
    val v2Ul: Double,
    /** V2 − V1. */
    val diluentUl: Double,
    /** Non-null when V1 < minPipette (from suggestIntermediate). */
    val intermediate: Intermediate?,
    /** Concentration of the intermediate, in C1's unit; null without one. */
    val intermediateConc: Conc?,
    /** What actually goes into V2: V1, or the intermediate's transferUl. */
    val finalTransferUl: Double,
    /** V2 − finalTransferUl. */
    val finalDiluentUl: Double,
    /**
     * Final vehicle fraction in V2: solvent volume ÷ V2, counting solvent
     * carried by the intermediate if it was made in SOLVENT.
     * D4: 0.001 with SOLVENT, 0.0001 with AQUEOUS.
     */
    val vehicleFraction: Double,
    val warnings: List<String>
)

fun validateC1V1(input: C1V1Input): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    val unknowns = listOf(input.c1, input.v1Ul, input.c2, input.v2Ul).count { it == null }
    if (unknowns != 1) {
        // Q20: on the first candidate field, in declaration order.
        errors += FieldError("c1", "Leave exactly one of C1, V1, C2 and V2 empty to solve for it.")
    }
    val c1Ok = input.c1?.let { it.value.isPositive() } ?: false
    val c2Ok = input.c2?.let { it.value.isPositive() } ?: false
    input.c1?.let { if (!c1Ok) errors += FieldError("c1", "C1 must be a number greater than 0.") }
    input.v1Ul?.let { if (!it.isPositive()) errors += FieldError("v1Ul", "V1 must be a number greater than 0.") }
    input.c2?.let { if (!c2Ok) errors += FieldError("c2", "C2 must be a number greater than 0.") }
    input.v2Ul?.let { if (!it.isPositive()) errors += FieldError("v2Ul", "V2 must be a number greater than 0.") }

    val mw = input.mwGPerMol
    val mwOk = mw != null && mw.isPositive()
    if (mw != null && !mwOk) {
        errors += FieldError("mwGPerMol", "MW must be a number greater than 0.")
    }
    val c1 = input.c1
    val c2 = input.c2
    if (c1 != null && c2 != null && c1.unit.kind != c2.unit.kind && mw == null) {
        errors += FieldError("mwGPerMol", "Converting between molar and mass concentrations needs the MW.")
    }
    // Q21: dilution can't concentrate, so C2 must not exceed C1.
    if (c1 != null && c2 != null && c1Ok && c2Ok && (c1.unit.kind == c2.unit.kind || mwOk)) {
        val c2InC1 = convertConc(c2, c1.unit, mw)
        if (c2InC1 != null && exceeds(c2InC1, c1.value)) {
            errors += FieldError("c2", "C2 can't be higher than C1: a dilution can't concentrate the stock.")
        }
    }
    // Same rule when C1 or C2 is the unknown: V1 > V2 would mean C2 > C1 (docs/QUESTIONS.md Q24).
    val v1 = input.v1Ul
    val v2 = input.v2Ul
    if (v1 != null && v2 != null && v1.isPositive() && v2.isPositive() && exceeds(v1, v2)) {
        errors += FieldError("v1Ul", "V1 can't be more than V2: a dilution can't concentrate the stock.")
    }

    if (!input.minPipetteUl.isPositive()) {
        errors += FieldError("minPipetteUl", "Min pipette volume must be a number greater than 0.")
    }
    if (!(input.maxVehicle.isFinite() && input.maxVehicle >= 0.0 && input.maxVehicle <= 1.0)) {
        errors += FieldError("maxVehicle", "Max vehicle must be a fraction from 0 to 1 (100 %).")
    }
    if (!input.intermediateStockUl.isPositive()) {
        errors += FieldError("intermediateStockUl", "Intermediate stock volume must be a number greater than 0.")
    }
    input.maxAqueousConc?.let {
        if (!it.value.isPositive()) {
            errors += FieldError("maxAqueousConc", "Max aqueous concentration must be a number greater than 0.")
        }
    }
    return errors
}

fun planC1V1(input: C1V1Input): C1V1Result {
    requireValid(validateC1V1(input))
    val mw = input.mwGPerMol
    val c1: Conc
    val v1Ul: Double
    val c2: Conc
    val v2Ul: Double
    when {
        input.c1 == null -> {
            c2 = input.c2!!
            v1Ul = input.v1Ul!!
            v2Ul = input.v2Ul!!
            c1 = Conc(c2.value * v2Ul / v1Ul, c2.unit)
        }
        input.c2 == null -> {
            c1 = input.c1
            v1Ul = input.v1Ul!!
            v2Ul = input.v2Ul!!
            c2 = Conc(c1.value * v1Ul / v2Ul, c1.unit)
        }
        input.v1Ul == null -> {
            c1 = input.c1
            c2 = input.c2
            v2Ul = input.v2Ul!!
            v1Ul = c2InUnitOf(c2, c1, mw) * v2Ul / c1.value
        }
        else -> {
            c1 = input.c1
            c2 = input.c2
            v1Ul = input.v1Ul
            v2Ul = c1.value * v1Ul / c2InUnitOf(c2, c1, mw)
        }
    }

    val intermediate = suggestIntermediate(v1Ul, input.minPipetteUl, input.intermediateStockUl)
    val intermediateConc = intermediate?.let { Conc(c1.value / it.factor, c1.unit) }
    val finalTransferUl = intermediate?.transferUl ?: v1Ul
    val finalDiluentUl = v2Ul - finalTransferUl

    // Spec §2.2 / D4: solvent volume in V2 ÷ V2.
    val solventUl = when {
        !input.stockInVehicle -> 0.0
        intermediate == null -> v1Ul
        input.intermediateDiluent == IntermediateDiluent.SOLVENT -> intermediate.transferUl
        else -> intermediate.transferUl / intermediate.factor
    }
    val vehicleFraction = solventUl / v2Ul

    val warnings = mutableListOf<String>()
    if (intermediate != null && intermediate.transferUl < input.minPipetteUl) {
        // Q1: even a 1:1000 intermediate leaves the transfer below the min pipette volume.
        warnings += "Even after a 1:${intermediate.factor} intermediate dilution, the transfer volume " +
            "(${num(intermediate.transferUl)} µL) is below the min pipette volume " +
            "(${num(input.minPipetteUl)} µL). Make a further dilution or a larger final volume."
    }
    if (exceeds(finalTransferUl, v2Ul)) {
        warnings += "The intermediate transfer (${num(finalTransferUl)} µL) is more than the final volume " +
            "(${num(v2Ul)} µL). Use a larger final volume or a less concentrated stock."
    }
    if (exceeds(vehicleFraction, input.maxVehicle)) {
        val suggestion = if (intermediate != null && input.intermediateDiluent == IntermediateDiluent.SOLVENT) {
            "Use a more concentrated stock, or make the intermediate in aqueous diluent."
        } else {
            "Use a more concentrated stock."
        }
        warnings += "Final vehicle ${formatPercent(vehicleFraction, 2)} is above the max " +
            "${formatPercent(input.maxVehicle, 2)}. $suggestion"
    }
    val maxAq = input.maxAqueousConc
    if (maxAq != null) {
        // Q12: skipped when the kinds differ and there's no MW (convertConc returns null).
        val c2InMaxUnit = convertConc(c2, maxAq.unit, mw)
        if (c2InMaxUnit != null && exceeds(c2InMaxUnit, maxAq.value)) {
            warnings += "Final concentration ${num(c2.value)} ${c2.unit.label} is above the compound's max " +
                "aqueous concentration (${num(maxAq.value)} ${maxAq.unit.label}): it may precipitate."
        }
    }

    return C1V1Result(
        c1 = c1,
        v1Ul = v1Ul,
        c2 = c2,
        v2Ul = v2Ul,
        diluentUl = v2Ul - v1Ul,
        intermediate = intermediate,
        intermediateConc = intermediateConc,
        finalTransferUl = finalTransferUl,
        finalDiluentUl = finalDiluentUl,
        vehicleFraction = vehicleFraction,
        warnings = warnings
    )
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

private fun Double.isPositive(): Boolean = isFinite() && this > 0.0

private fun requireValid(errors: List<FieldError>) {
    require(errors.isEmpty()) { errors.joinToString(" ") { "${it.field}: ${it.message}" } }
}

/**
 * [value] > [limit], ignoring binary noise (relative 1e-9), so a value that is
 * exactly at the limit in decimal (e.g. 0.1 % vehicle at a 0.1 % max) passes.
 */
private fun exceeds(value: Double, limit: Double): Boolean = value > limit + 1e-9 * abs(limit)

/** [c2] in [c1]'s unit. Validation has already made sure the conversion is possible. */
private fun c2InUnitOf(c2: Conc, c1: Conc, mw: Double?): Double =
    requireNotNull(convertConc(c2, c1.unit, mw)) { "mwGPerMol: Converting between molar and mass concentrations needs the MW." }

/** A number for a warning: plain decimals, or scientific notation when too small to show that way. */
private fun num(value: Double): String =
    if (value == 0.0 || abs(value) >= 1e-3) plainNumber(value) else formatSci(value)
