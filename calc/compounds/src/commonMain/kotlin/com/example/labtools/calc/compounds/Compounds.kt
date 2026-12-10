package com.example.labtools.calc.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.FieldError
import com.example.labtools.calc.common.Intermediate

/*
 * Compounds tab: stock maker, working dilution (C1V1), vehicle and
 * solubility checks (module spec §2).
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies marked
 * TODO() are implemented by I-compounds; tests (spec §2.4, D1–D5) by T-compounds.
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

fun validateStock(input: StockInput): List<FieldError> = TODO()

fun planStock(input: StockInput): StockResult = TODO()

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

fun validateC1V1(input: C1V1Input): List<FieldError> = TODO()

fun planC1V1(input: C1V1Input): C1V1Result = TODO()
