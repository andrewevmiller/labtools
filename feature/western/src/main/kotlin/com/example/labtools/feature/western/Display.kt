package com.example.labtools.feature.western

import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.common.formatDecimals
import kotlin.math.abs

// Display text only. These strings come from :calc:common formatting and are
// never parsed back into a calculation.

/** Antibody volumes: one decimal (10.0 µL). */
internal fun microlitres(ul: Double): String = "${fixed(ul, 1)} µL"

/** Antibody buffer volumes: three decimals (9.990 mL). */
internal fun millilitres(ml: Double): String = "${fixed(ml, 3)} mL"

/** Masses: three decimals (3.029 g). */
internal fun grams(g: Double): String = "${fixed(g, 3)} g"

/** Recipe volumes: up to three decimals below 100 mL (1.0 mL, 0.25 mL), whole mL from 100 mL (899 mL). */
internal fun recipeMillilitres(ml: Double): String =
    (if (abs(ml) >= 100.0) fixed(ml, 0) else formatDecimals(ml, 1, 3)) + " mL"

/** A percent as typed: "5 %", "0.1 %". */
internal fun percentText(pct: Double): String = formatDecimals(pct, 0, 3) + " %"
