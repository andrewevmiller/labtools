package com.example.labtools.calc.common

/*
 * Shared helpers for every LabTools calculation module (module spec §0.2–0.4).
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies marked
 * TODO() are implemented by I-common; tests are written by T-common.
 *
 * Rules that apply to every calc module:
 *   - Doubles at full precision internally. Nothing is rounded except when a
 *     value is turned into display text (fixed(), formatDecimals(), ...).
 *   - Fractions, not percents: 0.10 means 10 %.
 *   - A field name ending in Ul is µL, Ml is mL, Ug is µg, Mm is mM, and so on.
 */

// ---------------------------------------------------------------------------
// Validation
// ---------------------------------------------------------------------------

/**
 * A hard input error. [field] is the name of the input property at fault,
 * spelled exactly as in the input data class (for example "nWells"), so the
 * UI can show the message under that field. Messages are plain sentences.
 */
data class FieldError(val field: String, val message: String)

// ---------------------------------------------------------------------------
// Global defaults (spec §0.3). The app stores user overrides in DataStore.
// ---------------------------------------------------------------------------

object Defaults {
    const val MIN_PIPETTE_UL = 2.0
    const val DISPLAY_PRECISION_UL = 0.1
    const val OVERAGE = 0.10
    /** Maximum vehicle (DMSO) in the well, as a fraction: 0.001 = 0.1 %. */
    const val MAX_VEHICLE = 0.001
    const val SPIN_LOSS = 0.15
}

// ---------------------------------------------------------------------------
// Units (spec §0.2, QuantityField). Each unit carries its factor to a base unit.
// ---------------------------------------------------------------------------

/** Volume units. Base unit: litre. */
enum class VolumeUnit(val label: String, val litres: Double) {
    NL("nL", 1e-9),
    UL("µL", 1e-6),
    ML("mL", 1e-3),
    L("L", 1.0);
}

/** Mass units. Base unit: gram. */
enum class MassUnit(val label: String, val grams: Double) {
    UG("µg", 1e-6),
    MG("mg", 1e-3),
    G("g", 1.0);
}

/** Whether a concentration unit is molar or mass-per-volume. */
enum class ConcKind { MOLAR, MASS }

/**
 * Concentration units, molar and mass-per-volume together.
 * [factor] converts to the base of its [kind]: mol/L (M) for MOLAR, g/L for MASS
 * (1 mg/mL = 1 g/L).
 */
enum class ConcUnit(val label: String, val kind: ConcKind, val factor: Double) {
    PM("pM", ConcKind.MOLAR, 1e-12),
    NM("nM", ConcKind.MOLAR, 1e-9),
    UM("µM", ConcKind.MOLAR, 1e-6),
    MM("mM", ConcKind.MOLAR, 1e-3),
    M("M", ConcKind.MOLAR, 1.0),
    NG_PER_ML("ng/mL", ConcKind.MASS, 1e-6),
    UG_PER_ML("µg/mL", ConcKind.MASS, 1e-3),
    MG_PER_ML("mg/mL", ConcKind.MASS, 1.0);
}

/** A concentration with its unit, as typed by the user. */
data class Conc(val value: Double, val unit: ConcUnit)

/** Converts [value] between volume units. */
fun convertVolume(value: Double, from: VolumeUnit, to: VolumeUnit): Double = TODO()

/** Converts [value] between mass units. */
fun convertMass(value: Double, from: MassUnit, to: MassUnit): Double = TODO()

/**
 * Converts [conc] to [to]. Molar ↔ mass needs [mwGPerMol] (g/mol); returns null
 * when the conversion crosses kinds and [mwGPerMol] is null or not > 0.
 */
fun convertConc(conc: Conc, to: ConcUnit, mwGPerMol: Double? = null): Double? = TODO()

// ---------------------------------------------------------------------------
// Parsing
// ---------------------------------------------------------------------------

/**
 * Parses a decimal typed by the user. Trims whitespace and accepts a comma as
 * the decimal separator ("1,5" = 1.5). Accepts "1e-3" style exponents.
 * Returns null for blank, unparseable, NaN or infinite input.
 */
fun parseDecimal(text: String): Double? = TODO()

/**
 * Parses SciNumberField input: mantissa × 10^exponent. A blank exponent means 0.
 * Returns null if either part is unparseable, the exponent is outside ±30, or
 * the result is not finite.
 */
fun parseSci(mantissa: String, exponent: String): Double? = TODO()

// ---------------------------------------------------------------------------
// Rounding and display formatting (display only: never feed the text back in)
// ---------------------------------------------------------------------------

/**
 * floor() with a 1e-9 guard, so binary error such as 23.999999999999996 still
 * counts as 24. Used for every "how many fit" count (aliquots, wells, vessels).
 */
fun safeFloor(x: Double): Int = TODO()

/**
 * Fixed decimals, rounding halves away from zero (Excel ROUND behaviour).
 * Never returns "-0" or "-0.00": a value that rounds to zero prints unsigned.
 * Example: fixed(2.0785, 3) = "2.079", fixed(-0.0004, 3) = "0.000".
 */
fun fixed(value: Double, decimals: Int): String = TODO()

/**
 * Excel-style "0.0#" formatting: at least [minDecimals], at most [maxDecimals],
 * trailing zeros beyond [minDecimals] removed. Halves round away from zero.
 * Examples with (1, 2): 16.220427 → "16.22", 13.0 → "13.0", 4.503295 → "4.5".
 */
fun formatDecimals(value: Double, minDecimals: Int, maxDecimals: Int): String = TODO()

/**
 * A number with no fixed decimals: up to 6 decimals, trailing zeros and a
 * trailing point removed. Examples: 20.0 → "20", 0.5 → "0.5", 1e-7 → "0".
 */
fun plainNumber(value: Double): String = TODO()

/**
 * Scientific notation for display: [sigDigits] significant digits in the
 * mantissa and a superscript exponent, e.g. formatSci(50000.0) = "5.00 × 10⁴",
 * formatSci(1.061e6, 4) = "1.061 × 10⁶". Zero prints as "0".
 */
fun formatSci(value: Double, sigDigits: Int = 3): String = TODO()

/** A fraction shown as a percent: formatPercent(0.001, 2) = "0.10 %". */
fun formatPercent(fraction: Double, decimals: Int = 1): String = TODO()

// ---------------------------------------------------------------------------
// Intermediate dilution (spec §0.4), used by C1V1 and antibody dilution
// ---------------------------------------------------------------------------

/**
 * An intermediate (pre-)dilution: mix [stockUl] of stock with [diluentUl] of
 * diluent (a 1:[factor] dilution), then transfer [transferUl] of it in place
 * of the original V1.
 */
data class Intermediate(
    val factor: Int,
    val stockUl: Double,
    val diluentUl: Double,
    val transferUl: Double
) {
    /** Volume of intermediate made. */
    val madeUl: Double get() = stockUl + diluentUl
}

/**
 * Spec §0.4.
 * - Returns null if [v1Ul] ≥ [minPipetteUl] (no intermediate needed).
 * - Otherwise F = the smallest of {10, 100, 1000} with v1 × F ≥ minPipette.
 *   If even 1000 is not enough, F = 1000 (the caller still warns, because
 *   transferUl < minPipette). See docs/QUESTIONS.md Q1.
 * - stockUl = [intermediateStockUl], diluentUl = stockUl × (F − 1),
 *   transferUl = v1 × F.
 * - If madeUl < 1.2 × transferUl, stockUl is raised to 1.2 × v1 (so that
 *   madeUl = 1.2 × transferUl) and diluentUl = stockUl × (F − 1).
 *   See docs/QUESTIONS.md Q2.
 *
 * Which diluent the intermediate uses (solvent or aqueous), and the vehicle %
 * that follows from it, is the caller's business (compounds C1V1).
 */
fun suggestIntermediate(
    v1Ul: Double,
    minPipetteUl: Double,
    intermediateStockUl: Double = 10.0
): Intermediate? = TODO()
