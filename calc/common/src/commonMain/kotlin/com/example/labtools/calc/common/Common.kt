package com.example.labtools.calc.common

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/*
 * Shared helpers for every LabTools calculation module (module spec §0.2–0.4).
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies are
 * implemented by I-common; tests are written by T-common.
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
fun convertVolume(value: Double, from: VolumeUnit, to: VolumeUnit): Double =
    if (from == to) value else value * from.litres / to.litres

/** Converts [value] between mass units. */
fun convertMass(value: Double, from: MassUnit, to: MassUnit): Double =
    if (from == to) value else value * from.grams / to.grams

/**
 * Converts [conc] to [to]. Molar ↔ mass needs [mwGPerMol] (g/mol); returns null
 * when the conversion crosses kinds and [mwGPerMol] is null or not > 0.
 */
fun convertConc(conc: Conc, to: ConcUnit, mwGPerMol: Double? = null): Double? {
    val from = conc.unit
    if (from == to) return conc.value
    val base = conc.value * from.factor // mol/L or g/L
    if (from.kind == to.kind) return base / to.factor
    // Crossing kinds. A non-finite MW (NaN, ∞) is treated like a missing one.
    val mw = mwGPerMol?.takeIf { it > 0.0 && it.isFinite() } ?: return null
    val converted = if (from.kind == ConcKind.MOLAR) base * mw else base / mw
    return converted / to.factor
}

// ---------------------------------------------------------------------------
// Parsing
// ---------------------------------------------------------------------------

/**
 * Parses a decimal typed by the user. Trims whitespace and accepts a comma as
 * the decimal separator ("1,5" = 1.5). Accepts "1e-3" style exponents.
 * Returns null for blank, unparseable, NaN or infinite input.
 */
fun parseDecimal(text: String): Double? {
    val t = text.trim().replace(',', '.')
    // Our own grammar, so every platform accepts the same forms: no "1.5f",
    // "2d", hex, "NaN" or "Infinity" (docs/QUESTIONS.md Q17). A thousands
    // separator ("1,234.5") turns into a second point and is rejected.
    if (!DECIMAL.matches(t)) return null
    return t.toDoubleOrNull()?.takeIf { it.isFinite() }
}

private val DECIMAL = Regex("""[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?""")
private val INTEGER = Regex("""[+-]?\d+""")

/**
 * Parses SciNumberField input: mantissa × 10^exponent. A blank exponent means 0.
 * Returns null if either part is unparseable, the exponent is outside ±30, or
 * the result is not finite.
 */
fun parseSci(mantissa: String, exponent: String): Double? {
    val m = parseDecimal(mantissa) ?: return null
    val e = exponent.trim()
    val exp = when {
        e.isEmpty() -> 0
        // An integer with an optional sign (Q17); toIntOrNull is null on overflow.
        INTEGER.matches(e) -> e.toIntOrNull() ?: return null
        else -> return null
    }
    if (exp !in -30..30) return null
    // Divide for negative exponents: 10^k is exact for k ≤ 22, 10^-k is not.
    val result = if (exp >= 0) m * 10.0.pow(exp) else m / 10.0.pow(-exp)
    return result.takeIf { it.isFinite() }
}

// ---------------------------------------------------------------------------
// Rounding and display formatting (display only: never feed the text back in)
// ---------------------------------------------------------------------------

/**
 * floor() with a 1e-9 guard, so binary error such as 23.999999999999996 still
 * counts as 24. Used for every "how many fit" count (aliquots, wells, vessels).
 */
fun safeFloor(x: Double): Int = floor(x + 1e-9).toInt() // absolute guard, Q16

/*
 * How the formatters round. A double is first read as 15 significant digits
 * (what Excel works with and shows), and halves are then rounded away from
 * zero on those decimal digits. So 2.0785 → "2.079" and 1.005 → "1.01", like
 * Excel's ROUND, even though neither value is exact in binary. Plain
 * floor(x × 10^d + 0.5) would print 1.005 as "1.00".
 */

private const val SIG = 15
private val POW10 = LongArray(19).also { p -> p[0] = 1L; for (i in 1 until p.size) p[i] = p[i - 1] * 10 }

/** round(a × 10^p), half up; two steps when 10^p alone would overflow. */
private fun scaleRound(a: Double, p: Int): Double {
    val x = when {
        p > 300 -> a * 1e300 * 10.0.pow(p - 300)
        p >= 0 -> a * 10.0.pow(p)
        else -> a / 10.0.pow(-p)
    }
    return floor(x + 0.5)
}

/**
 * [a] (finite, > 0) as m × 10^(e − 14) with m a 15-digit integer, so the
 * leading digit of m has the place value 10^e.
 */
private fun decompose(a: Double): Pair<Long, Int> {
    var e = floor(log10(a)).toInt()
    var m = scaleRound(a, SIG - 1 - e)
    // log10 can be off by one next to a power of ten, and rounding can carry.
    repeat(2) {
        if (m >= 1e15) { e += 1; m = scaleRound(a, SIG - 1 - e) }
        else if (m < 1e14) { e -= 1; m = scaleRound(a, SIG - 1 - e) }
    }
    return m.toLong() to e
}

/** [m] with its last [k] digits rounded off, halves up. [m] < 10^15. */
private fun dropDigits(m: Long, k: Int): Long {
    if (k <= 0) return m
    if (k >= POW10.size) return 0L
    val p = POW10[k]
    val q = m / p
    return if (2 * (m % p) >= p) q + 1 else q
}

private val SUPERSCRIPT = mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹', '-' to '⁻'
)

private fun superscript(n: Int): String = n.toString().map { SUPERSCRIPT[it] ?: it }.joinToString("")

/**
 * Fixed decimals, rounding halves away from zero (Excel ROUND behaviour).
 * Never returns "-0" or "-0.00": a value that rounds to zero prints unsigned.
 * Example: fixed(2.0785, 3) = "2.079", fixed(-0.0004, 3) = "0.000".
 */
fun fixed(value: Double, decimals: Int): String {
    if (!value.isFinite()) return value.toString()
    val d = decimals.coerceAtLeast(0)
    val a = abs(value)
    // All the digits of round(a × 10^d), with no decimal point yet.
    val digits = if (a == 0.0) "0" else {
        val (m, e) = decompose(a)
        val shift = e - (SIG - 1) + d
        if (shift >= 0) m.toString() + "0".repeat(shift) else dropDigits(m, -shift).toString()
    }
    val padded = digits.padStart(d + 1, '0')
    val body = if (d == 0) padded else padded.dropLast(d) + "." + padded.takeLast(d)
    return if (value < 0 && digits != "0") "-$body" else body
}

/**
 * Excel-style "0.0#" formatting: at least [minDecimals], at most [maxDecimals],
 * trailing zeros beyond [minDecimals] removed. Halves round away from zero.
 * Examples with (1, 2): 16.220427 → "16.22", 13.0 → "13.0", 4.503295 → "4.5".
 */
fun formatDecimals(value: Double, minDecimals: Int, maxDecimals: Int): String {
    val min = minDecimals.coerceAtLeast(0)
    val max = maxDecimals.coerceAtLeast(min)
    val s = fixed(value, max)
    val point = s.indexOf('.')
    if (point < 0) return s
    var end = s.length
    while (end > point + 1 + min && s[end - 1] == '0') end--
    if (end == point + 1) end = point // minDecimals = 0 and nothing left: no trailing point (Q15)
    return s.substring(0, end)
}

/**
 * A number with no fixed decimals: up to 6 decimals, trailing zeros and a
 * trailing point removed. Examples: 20.0 → "20", 0.5 → "0.5", 1e-7 → "0".
 */
fun plainNumber(value: Double): String = formatDecimals(value, 0, 6)

/**
 * Scientific notation for display: [sigDigits] significant digits in the
 * mantissa and a superscript exponent, e.g. formatSci(50000.0) = "5.00 × 10⁴",
 * formatSci(1.061e6, 4) = "1.061 × 10⁶". Zero prints as "0".
 */
fun formatSci(value: Double, sigDigits: Int = 3): String {
    if (value == 0.0) return "0"
    if (!value.isFinite()) return value.toString()
    val sig = sigDigits.coerceIn(1, SIG)
    val (m, e0) = decompose(abs(value))
    var e = e0
    var q = dropDigits(m, SIG - sig)
    if (q == POW10[sig]) { q = POW10[sig - 1]; e += 1 } // 9.996 → 10.0 → 1.00 × 10¹
    val s = q.toString()
    val mantissa = if (sig == 1) s else s[0] + "." + s.substring(1)
    val sign = if (value < 0) "-" else ""
    return "$sign$mantissa × 10${superscript(e)}"
}

/** A fraction shown as a percent: formatPercent(0.001, 2) = "0.10 %". */
fun formatPercent(fraction: Double, decimals: Int = 1): String = "${fixed(fraction * 100.0, decimals)} %"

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
): Intermediate? {
    require(v1Ul.isFinite() && v1Ul > 0.0) { "V1 must be a number greater than 0." } // Q16
    if (v1Ul >= minPipetteUl) return null
    // Smallest F that brings the transfer up to minPipette; 1000 if none does (Q1).
    val factor = INTERMEDIATE_FACTORS.firstOrNull { v1Ul * it >= minPipetteUl } ?: INTERMEDIATE_FACTORS.last()
    val transferUl = v1Ul * factor
    // Make at least 1.2 × the transfer (Q2).
    val stockUl = if (intermediateStockUl * factor < 1.2 * transferUl) 1.2 * v1Ul else intermediateStockUl
    return Intermediate(
        factor = factor,
        stockUl = stockUl,
        diluentUl = stockUl * (factor - 1),
        transferUl = transferUl
    )
}

private val INTERMEDIATE_FACTORS = listOf(10, 100, 1000)
