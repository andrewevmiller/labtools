package com.example.labtools.feature.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.formatDecimals
import com.example.labtools.calc.common.formatPercent
import com.example.labtools.calc.common.formatSci
import kotlin.math.abs

/*
 * Display text for the compounds screens. Every number is formatted by
 * :calc:common. The text is for people to read and is never parsed back.
 */

/** A plain amount to 1–4 decimals; scientific notation when it is very small or very large. */
internal fun fmtAmount(value: Double): String {
    val a = abs(value)
    return if (a != 0.0 && (a < 1e-3 || a >= 1e6)) formatSci(value) else formatDecimals(value, 1, 4)
}

/** A µL amount to 0.1 µL (the default display precision, spec §0.3). */
internal fun fmtUl(ul: Double): String {
    val a = abs(ul)
    return if (a != 0.0 && a < 0.1) "${formatSci(ul)} µL" else "${formatDecimals(ul, 1, 1)} µL"
}

/** A volume given in µL: µL below 1 mL, mL (3 decimals) from 1 mL up. */
internal fun fmtVolumeUl(ul: Double): String =
    if (abs(ul) >= 1000.0) "${formatDecimals(ul / 1000.0, 3, 3)} mL" else fmtUl(ul)

internal fun fmtMg(mg: Double): String = "${fmtAmount(mg)} mg"

internal fun fmtMgPerMl(mgPerMl: Double): String = "${fmtAmount(mgPerMl)} mg/mL"

internal fun fmtConc(conc: Conc): String = "${fmtAmount(conc.value)} ${conc.unit.label}"

/** A fraction as a percent with [decimals] places, e.g. 0.001 gives "0.10 %". */
internal fun fmtPercent(fraction: Double, decimals: Int = 1): String = formatPercent(fraction, decimals)
