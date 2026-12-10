package com.example.cellaliquot.calc

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * Parsing and display formatting. Display only: never feed a formatted value
 * back into the math.
 */

enum class VolumeUnit(val label: String, private val mlPerUnit: Double) {
    UL("µL", 0.001),
    ML("mL", 1.0);

    fun toMl(value: Double): Double = value * mlPerUnit
    fun fromMl(ml: Double): Double = ml / mlPerUnit
}

/**
 * Parses a number typed as mantissa × 10^exponent ("2.4" and "6" → 2.4e6).
 * A blank exponent means 10⁰. Accepts a comma as the decimal separator.
 * Returns null when either part is not a number.
 */
fun parseSci(mantissa: String, exponent: String): Double? {
    val m = parseDecimal(mantissa) ?: return null
    val e = if (exponent.isBlank()) 0 else exponent.trim().toIntOrNull() ?: return null
    if (e !in -30..30) return null
    return m * 10.0.pow(e)
}

/** Parses a plain decimal, accepting "," as the decimal separator. Null if blank or bad. */
fun parseDecimal(text: String): Double? {
    val t = text.trim().replace(',', '.')
    if (t.isEmpty()) return null
    return t.toDoubleOrNull()?.takeIf { it.isFinite() }
}

/** Splits a value into a (mantissa, exponent) pair for the two-box entry fields. */
fun toSci(value: Double): Pair<Double, Int> {
    if (value == 0.0 || !value.isFinite()) return value to 0
    var e = floor(log10(abs(value))).toInt()
    var m = value / 10.0.pow(e)
    if (abs(m) >= 9.995) { m /= 10; e += 1 }
    return m to e
}

private val SUPERSCRIPTS = mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹', '-' to '⁻'
)

fun superscript(n: Int): String = n.toString().map { SUPERSCRIPTS[it] ?: it }.joinToString("")

/** Cell numbers in scientific notation with 3 significant figures, e.g. "2.40 × 10⁶". */
fun formatCells(value: Double): String {
    if (value == 0.0) return "0"
    if (!value.isFinite()) return "—"
    val (m, e) = toSci(value)
    return "${fixed(m, 2)} × 10${superscript(e)}"
}

/** Number of decimals that matches a display precision such as 0.1 µL → 1. */
fun decimalsFor(precisionUl: Double): Int =
    if (precisionUl <= 0.0 || precisionUl >= 1.0) 0 else (-floor(log10(precisionUl) + 1e-9)).toInt().coerceIn(0, 4)

fun formatUl(ul: Double, decimals: Int = 1): String =
    "${fixed(ul, decimals)} µL"

fun formatMl(ml: Double): String = "${fixed(ml, 2)} mL"

/**
 * Volume for display: ≥ 1 mL in mL with 2 decimals, otherwise µL with
 * [ulDecimals] decimals — unless the user forced a unit.
 */
fun formatVolume(ml: Double, forced: VolumeUnit? = null, ulDecimals: Int = 1): String {
    val unit = forced ?: if (abs(ml) >= 1.0) VolumeUnit.ML else VolumeUnit.UL
    return when (unit) {
        VolumeUnit.ML -> formatMl(ml)
        VolumeUnit.UL -> formatUl(ml * 1000.0, ulDecimals)
    }
}

/** A fraction as a whole-number-or-one-decimal percent, e.g. 0.15 → "15%". */
fun formatPercent(fraction: Double): String {
    val pct = fraction * 100.0
    val rounded = (pct * 10).roundToInt() / 10.0
    return if (rounded == floor(rounded)) "${rounded.toInt()}%" else "${fixed(rounded, 1)}%"
}

/** A dilution factor for display, e.g. 2.4 → "2.4", 10 → "10". */
fun formatFactor(factor: Double): String {
    val r = (factor * 100).roundToInt() / 100.0
    return if (r == floor(r)) r.toInt().toString() else fixed(r, 2).trimEnd('0').trimEnd('.')
}

/**
 * Rewrites a typed volume when its unit toggle flips, so the physical volume
 * stays the same ("1" mL → "1000" µL). Text that is not a number is kept.
 */
fun convertVolumeText(text: String, from: VolumeUnit, to: VolumeUnit): String {
    if (from == to) return text
    val v = parseDecimal(text) ?: return text
    return plainNumber(to.fromMl(from.toMl(v)))
}

/** A number without exponent or trailing zeros, at most 6 decimals: 1000.0 → "1000", 0.25 → "0.25". */
fun plainNumber(x: Double): String {
    val s = fixed(x, 6)
    return if ('.' in s) s.trimEnd('0').trimEnd('.') else s
}

/**
 * [value] with exactly [decimals] decimals, rounding halves away from zero,
 * with "." as the separator on every platform (no locale, no JVM APIs, so it
 * runs the same on Android and iOS).
 */
fun fixed(value: Double, decimals: Int): String {
    if (!value.isFinite()) return value.toString()
    var factor = 1L
    repeat(decimals) { factor *= 10 }
    val scaled = floor(abs(value) * factor + 0.5).toLong()
    val whole = scaled / factor
    val frac = scaled % factor
    val body = if (decimals == 0) "$whole" else "$whole." + frac.toString().padStart(decimals, '0')
    return if (value < 0 && scaled != 0L) "-$body" else body
}
