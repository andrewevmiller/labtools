package com.example.cellaliquot.calc

/*
 * Turns an AliquotPlan into plain-language protocol steps (for the results
 * screen) and plain text (for Copy / Share into an ELN).
 */

data class DisplayOptions(
    /** Force every volume into this unit; null = automatic (≥ 1 mL → mL, else µL). */
    val forcedUnit: VolumeUnit? = null,
    /** Decimals for µL values, from the display-precision setting. */
    val ulDecimals: Int = 1,
    val diluentName: String = "medium"
) {
    fun vol(ml: Double) = formatVolume(ml, forcedUnit, ulDecimals)
    fun ul(ul: Double) = formatVolume(ul / 1000.0, forcedUnit ?: VolumeUnit.UL, ulDecimals)
}

/** A run of step text; [bold] marks the amounts the eye should land on. */
data class Part(val text: String, val bold: Boolean = false)

data class Step(val parts: List<Part>) {
    constructor(vararg parts: Part) : this(parts.toList())
    val text: String get() = parts.joinToString("") { it.text }
}

private fun t(s: String) = Part(s)
private fun b(s: String) = Part(s, bold = true)

/** Figures for the summary block. */
data class Summary(
    val cellsAvailable: Double,
    val cellsPerAliquot: Double,
    val effectiveStockConc: Double,
    /** effectiveCs / Ct: above 1 dilutes, below 1 concentrates. */
    val concRatio: Double,
    val finalConc: Double
)

fun summarize(input: AliquotInput): Summary {
    val effective = effectiveStockConc(input)
    return Summary(
        cellsAvailable = input.stockConc * input.stockVolMl * (input.viability ?: 1.0),
        cellsPerAliquot = input.targetConc * input.aliquotVolMl,
        effectiveStockConc = effective,
        concRatio = effective / input.targetConc,
        finalConc = input.targetConc
    )
}

fun caseLabel(plan: AliquotPlan): String = when (plan) {
    is AliquotPlan.Dilute -> "Dilute"
    is AliquotPlan.SplitOnly -> "Split only"
    is AliquotPlan.Concentrate -> "Concentrate"
    is AliquotPlan.Insufficient -> "Insufficient"
}

/** e.g. "24 aliquots of 1.00 mL". */
fun headline(plan: AliquotPlan, input: AliquotInput, opts: DisplayOptions = DisplayOptions()): String {
    val n = when (plan) {
        is AliquotPlan.Dilute -> plan.n
        is AliquotPlan.SplitOnly -> plan.n
        is AliquotPlan.Concentrate -> plan.n
        is AliquotPlan.Insufficient -> return "Only ${plan.maxN} of ${plan.requestedN} aliquots possible"
    }
    return "$n ${if (n == 1) "aliquot" else "aliquots"} of ${opts.vol(input.aliquotVolMl)}"
}

fun maxN(plan: AliquotPlan): Int = when (plan) {
    is AliquotPlan.Dilute -> plan.maxN
    is AliquotPlan.SplitOnly -> plan.maxN
    is AliquotPlan.Concentrate -> plan.maxN
    is AliquotPlan.Insufficient -> plan.maxN
}

/** The numbered protocol, in plain language. */
fun protocolSteps(plan: AliquotPlan, input: AliquotInput, opts: DisplayOptions = DisplayOptions()): List<Step> {
    val va = opts.vol(input.aliquotVolMl)
    return when (plan) {
        is AliquotPlan.Dilute -> listOf(
            Step(
                t("Combine "), b(opts.vol(plan.bulkStockMl)), t(" cell stock + "),
                b(opts.vol(plan.bulkDiluentMl)), t(" ${opts.diluentName} (${opts.vol(plan.bulkTotalMl)} total).")
            ),
            Step(t("Mix gently.")),
            Step(t("Dispense "), b("${plan.n} × $va"), t("."))
        )

        is AliquotPlan.SplitOnly -> listOf(
            Step(t("Mix the stock gently. It is already at the target concentration.")),
            Step(t("Dispense "), b("${plan.n} × $va"), t(" directly from the stock."))
        )

        is AliquotPlan.Concentrate -> listOf(
            Step(t("Spin down "), b(opts.vol(plan.spinStockMl)), t(" of stock.")),
            Step(t("Aspirate the supernatant.")),
            Step(t("Resuspend the pellet in "), b(opts.vol(plan.resuspendMl)), t(".")),
            Step(t("Dispense "), b("${plan.n} × $va"), t("."))
        )

        is AliquotPlan.Insufficient -> listOf(
            Step(
                t("Not enough cells for "), b("${plan.requestedN}"), t(" aliquots. The stock is short by "),
                b(formatCells(plan.shortfallCells)), t(" cells.")
            ),
            Step(t("Make at most "), b("${plan.maxN}"), t(", or start from more stock."))
        )
    }
}

/** Plain text for an ELN: inputs, steps, per-tube volumes, summary and warnings. */
fun protocolText(plan: AliquotPlan, input: AliquotInput, opts: DisplayOptions = DisplayOptions()): String {
    val s = summarize(input)
    val lines = mutableListOf<String>()
    lines += "Cell aliquot plan — ${caseLabel(plan)}"
    lines += headline(plan, input, opts) + " (max possible ${maxN(plan)})"
    lines += ""
    lines += "Inputs"
    lines += "  Stock: ${formatCells(input.stockConc)} cells/mL, ${opts.vol(input.stockVolMl)}"
    input.viability?.let { lines += "  Viability: ${formatPercent(it)} (effective ${formatCells(s.effectiveStockConc)} cells/mL)" }
    lines += "  Target: ${formatCells(input.targetConc)} cells/mL, ${opts.vol(input.aliquotVolMl)} per aliquot"
    lines += "  Overage: ${formatPercent(input.overage)}"
    if (plan is AliquotPlan.Concentrate) lines += "  Spin-down loss: ${formatPercent(input.spinLoss)}"
    lines += ""
    lines += "Protocol"
    protocolSteps(plan, input, opts).forEachIndexed { i, step -> lines += "  ${i + 1}. ${step.text}" }
    if (plan is AliquotPlan.Dilute) {
        lines += ""
        lines += "Per tube (alternative): ${opts.ul(plan.perTubeStockUl)} stock + ${opts.ul(plan.perTubeDiluentUl)} ${opts.diluentName}"
    }
    lines += ""
    lines += "Summary"
    lines += "  Cells available: ${formatCells(s.cellsAvailable)}"
    lines += "  Cells per aliquot: ${formatCells(s.cellsPerAliquot)}"
    if (plan is AliquotPlan.Dilute) lines += "  Dilution factor: ${formatFactor(plan.dilutionFactor)}"
    if (plan is AliquotPlan.Concentrate) lines += "  Concentration factor: ${formatFactor(1.0 / s.concRatio)}"
    lines += "  Final concentration: ${formatCells(s.finalConc)} cells/mL"
    if (plan.warnings.isNotEmpty()) {
        lines += ""
        lines += "Warnings"
        plan.warnings.forEach { lines += "  ! $it" }
    }
    return lines.joinToString("\n")
}
