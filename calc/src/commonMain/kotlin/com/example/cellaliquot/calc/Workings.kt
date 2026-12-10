package com.example.cellaliquot.calc

import kotlin.math.abs
import kotlin.math.floor

/*
 * "Show the math": the calculator's working, one quantity at a time, for the
 * results screen. Display only. Every answer shown is read from the
 * AliquotPlan, or worked out with the same formula planAliquots() uses, and
 * nothing here feeds back into the math.
 */

/** One quantity: what it is, the formula in words, the numbers put in, and the answer. */
data class WorkingStep(
    val title: String,
    val formula: String,
    val substitution: String,
    val result: String,
    val note: String? = null
)

/** Shown under the working, because the sums use unrounded values. */
const val WORKINGS_ROUNDING_NOTE =
    "Each answer is worked out from unrounded values, so its last digit can differ " +
        "from redoing the sum with the rounded figures shown."

private fun conc(cellsPerMl: Double) = "${formatCells(cellsPerMl)} cells/mL"
private fun cells(n: Double) = "${formatCells(n)} cells"
private fun aliquots(n: Int) = "$n ${if (n == 1) "aliquot" else "aliquots"}"

/** A quotient before rounding down, cut (not rounded) to 2 decimals so 22.999 never reads 23.00. */
private fun beforeFloor(q: Double): String = fixed(floor(q * 100 + 1e-7) / 100, 2)

/** A signed percent, e.g. +0.4% or -1.5%. */
private fun signedPercent(fraction: Double): String =
    if (fraction > 0) "+${formatPercent(fraction)}" else formatPercent(fraction)

/** The step-by-step working behind [plan], in the order a person would do it by hand. */
fun workingSteps(plan: AliquotPlan, input: AliquotInput, opts: DisplayOptions = DisplayOptions()): List<WorkingStep> {
    val steps = mutableListOf<WorkingStep>()

    val ct = input.targetConc
    val va = input.aliquotVolMl
    val overageFactor = 1.0 + input.overage
    val hasOverage = input.overage > 0.0
    val cellsPerAliquot = ct * va
    val effCs = effectiveStockConc(input)
    val stockName = if (input.viability != null) "live-cell stock concentration" else "stock concentration"
    val available = input.stockConc * input.stockVolMl * (input.viability ?: 1.0)
    val keep = 1.0 - input.spinLoss
    val recoverable = available * keep
    val case = concCase(input)
    val diluent = opts.diluentName.replaceFirstChar { it.uppercase() }
    val overageTerm = if (hasOverage) " × (1 + overage)" else ""
    val overageNum = if (hasOverage) " × ${plainNumber(overageFactor)}" else ""

    fun viabilityStep() = input.viability?.let { v ->
        WorkingStep(
            title = "Live-cell stock concentration",
            formula = "stock concentration × viability",
            substitution = "${conc(input.stockConc)} × ${formatPercent(v)}",
            result = conc(effCs),
            note = "Only live cells count, so the rest of the working uses this concentration."
        )
    }

    fun availableStep() = WorkingStep(
        title = "Cells in the stock",
        formula = "$stockName × stock volume",
        substitution = "${conc(effCs)} × ${opts.vol(input.stockVolMl)}",
        result = cells(available)
    )

    fun recoverableStep() = WorkingStep(
        title = "Cells left after the spin",
        formula = "cells in the stock × (1 − spin loss)",
        substitution = "${cells(available)} × (1 − ${formatPercent(input.spinLoss)})",
        result = cells(recoverable),
        note = "Assumes ${formatPercent(input.spinLoss)} of the cells are lost in the pellet."
    )

    fun perAliquotStep() = WorkingStep(
        title = "Cells per aliquot",
        formula = "target concentration × aliquot volume",
        substitution = "${conc(ct)} × ${opts.vol(va)}",
        result = cells(cellsPerAliquot)
    )

    /** Mirrors the maxN formula planAliquots() uses for this concentration case. */
    fun maxStep(maxN: Int): WorkingStep {
        val roundDown = "Rounded down, because part of an aliquot can't be made." +
            if (hasOverage) " The extra ${formatPercent(input.overage)} covers pipetting losses." else ""
        return when (case) {
            ConcCase.SPLIT -> {
                val q = input.stockVolMl / (va * overageFactor)
                WorkingStep(
                    title = "Most aliquots possible",
                    formula = if (hasOverage) "stock volume ÷ (aliquot volume × (1 + overage))" else "stock volume ÷ aliquot volume",
                    substitution = if (hasOverage) "${opts.vol(input.stockVolMl)} ÷ (${opts.vol(va)}$overageNum) = ${beforeFloor(q)}"
                    else "${opts.vol(input.stockVolMl)} ÷ ${opts.vol(va)} = ${beforeFloor(q)}",
                    result = aliquots(maxN),
                    note = roundDown
                )
            }
            else -> {
                val usable = if (case == ConcCase.CONCENTRATE) recoverable else available
                val usableName = if (case == ConcCase.CONCENTRATE) "cells left after the spin" else "cells in the stock"
                val q = usable / (cellsPerAliquot * overageFactor)
                WorkingStep(
                    title = "Most aliquots possible",
                    formula = if (hasOverage) "$usableName ÷ (cells per aliquot × (1 + overage))" else "$usableName ÷ cells per aliquot",
                    substitution = if (hasOverage) "${formatCells(usable)} ÷ (${formatCells(cellsPerAliquot)}$overageNum) = ${beforeFloor(q)}"
                    else "${formatCells(usable)} ÷ ${formatCells(cellsPerAliquot)} = ${beforeFloor(q)}",
                    result = aliquots(maxN),
                    note = roundDown
                )
            }
        }
    }

    fun requestedStep(n: Int, maxN: Int) = input.nRequested?.let {
        WorkingStep(
            title = "Aliquots to make",
            formula = "the number you asked for, which must not exceed the maximum",
            substitution = "$n ≤ $maxN",
            result = aliquots(n)
        )
    }

    viabilityStep()?.let { steps += it }

    when (plan) {
        is AliquotPlan.Dilute -> {
            steps += availableStep()
            steps += perAliquotStep()
            steps += maxStep(plan.maxN)
            requestedStep(plan.n, plan.maxN)?.let { steps += it }
            steps += WorkingStep(
                title = "Dilution factor",
                formula = "$stockName ÷ target concentration",
                substitution = "${conc(effCs)} ÷ ${conc(ct)}",
                result = "${formatFactor(plan.dilutionFactor)}×",
                note = "1 part stock in every ${formatFactor(plan.dilutionFactor)} parts of the final mix."
            )
            if (plan.n > 0) {
                steps += WorkingStep(
                    title = "Total volume to mix",
                    formula = "aliquots × aliquot volume$overageTerm",
                    substitution = "${plan.n} × ${opts.vol(va)}$overageNum",
                    result = opts.vol(plan.bulkTotalMl)
                )
                steps += WorkingStep(
                    title = "Stock to add (C₁V₁ = C₂V₂)",
                    formula = "V₁ = target concentration × total volume ÷ $stockName",
                    substitution = "${conc(ct)} × ${opts.vol(plan.bulkTotalMl)} ÷ ${conc(effCs)}",
                    result = opts.vol(plan.bulkStockMl)
                )
                steps += WorkingStep(
                    title = "$diluent to add",
                    formula = "total volume − stock volume",
                    substitution = "${opts.vol(plan.bulkTotalMl)} − ${opts.vol(plan.bulkStockMl)}",
                    result = opts.vol(plan.bulkDiluentMl)
                )
                steps += WorkingStep(
                    title = "Per tube, mixed one at a time",
                    formula = "stock = aliquot volume ÷ dilution factor; ${opts.diluentName} = aliquot volume − stock",
                    substitution = "${opts.vol(va)} ÷ ${formatFactor(plan.dilutionFactor)}",
                    result = "${opts.ul(plan.perTubeStockUl)} stock + ${opts.ul(plan.perTubeDiluentUl)} ${opts.diluentName}"
                )
                val finalConc = plan.bulkStockMl * effCs / plan.bulkTotalMl
                steps += WorkingStep(
                    title = "Check",
                    formula = "stock volume × $stockName ÷ total volume",
                    substitution = "${opts.vol(plan.bulkStockMl)} × ${conc(effCs)} ÷ ${opts.vol(plan.bulkTotalMl)}",
                    result = conc(finalConc),
                    note = if (abs(finalConc - ct) <= ct * 1e-9) "Matches the target concentration." else null
                )
            }
        }

        is AliquotPlan.SplitOnly -> {
            steps += WorkingStep(
                title = "Stock versus target",
                formula = "($stockName − target concentration) ÷ target concentration",
                substitution = "(${conc(effCs)} − ${conc(ct)}) ÷ ${conc(ct)}",
                result = signedPercent((effCs - ct) / ct),
                note = "Within ±${formatPercent(SAME_CONC_TOLERANCE)}, so the stock is used as it is, without dilution."
            )
            steps += maxStep(plan.maxN)
            requestedStep(plan.n, plan.maxN)?.let { steps += it }
            if (plan.n > 0) {
                steps += WorkingStep(
                    title = "Stock dispensed",
                    formula = "aliquots × aliquot volume",
                    substitution = "${plan.n} × ${opts.vol(va)}",
                    result = opts.vol(plan.n * va)
                )
            }
        }

        is AliquotPlan.Concentrate -> {
            steps += availableStep()
            steps += recoverableStep()
            steps += perAliquotStep()
            steps += maxStep(plan.maxN)
            requestedStep(plan.n, plan.maxN)?.let { steps += it }
            if (plan.n > 0) {
                val needed = plan.n * cellsPerAliquot * overageFactor
                steps += WorkingStep(
                    title = "Cells needed",
                    formula = "aliquots × cells per aliquot$overageTerm",
                    substitution = "${plan.n} × ${formatCells(cellsPerAliquot)}$overageNum",
                    result = cells(needed)
                )
                steps += WorkingStep(
                    title = "Stock to spin down",
                    formula = "cells needed ÷ $stockName ÷ (1 − spin loss)",
                    substitution = "${formatCells(needed)} ÷ ${conc(effCs)} ÷ ${plainNumber(keep)}",
                    result = opts.vol(plan.spinStockMl),
                    note = "Spins extra stock to make up for the cells lost in the spin."
                )
                steps += WorkingStep(
                    title = "Volume to resuspend in",
                    formula = "cells needed ÷ target concentration",
                    substitution = "${formatCells(needed)} ÷ ${conc(ct)}",
                    result = opts.vol(plan.resuspendMl)
                )
            }
        }

        is AliquotPlan.Insufficient -> {
            val usable = if (case == ConcCase.CONCENTRATE) recoverable else available
            steps += availableStep()
            if (case == ConcCase.CONCENTRATE) steps += recoverableStep()
            steps += perAliquotStep()
            steps += maxStep(plan.maxN)
            val needed = plan.requestedN * cellsPerAliquot * overageFactor
            steps += WorkingStep(
                title = "Cells needed for ${aliquots(plan.requestedN)}",
                formula = "aliquots × cells per aliquot$overageTerm",
                substitution = "${plan.requestedN} × ${formatCells(cellsPerAliquot)}$overageNum",
                result = cells(needed)
            )
            steps += WorkingStep(
                title = "Shortfall",
                formula = "cells needed − " + if (case == ConcCase.CONCENTRATE) "cells left after the spin" else "cells in the stock",
                substitution = "${formatCells(needed)} − ${formatCells(usable)}",
                result = cells(plan.shortfallCells)
            )
        }
    }
    return steps
}
