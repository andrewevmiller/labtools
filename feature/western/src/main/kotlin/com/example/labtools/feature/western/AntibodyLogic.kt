package com.example.labtools.feature.western

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.convertConc
import com.example.labtools.calc.common.convertVolume
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.calc.western.AntibodyInput
import com.example.labtools.calc.western.AntibodyMode
import com.example.labtools.calc.western.AntibodyPlan
import com.example.labtools.calc.western.BlockingAgent
import com.example.labtools.calc.western.planAntibody
import com.example.labtools.calc.western.validateAntibody
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.QUANTITY_PARSE_ERROR
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.bold
import com.example.labtools.core.ui.plain
import com.example.labtools.data.AntibodyEntity
import com.example.labtools.data.AntibodyKind
import com.example.labtools.data.toAntibodyMode
import kotlin.math.floor

/** Which dilution entry the form uses (spec §3.3). */
internal enum class DilutionKind(val label: String) { RATIO("Ratio"), CONCENTRATION("Concentration") }

/** Everything the antibody screen edits. Numbers stay as the user typed them until evaluation. */
internal data class AntibodyForm(
    val kind: DilutionKind = DilutionKind.RATIO,
    /** N in 1:N. */
    val ratio: String = "1000",
    val stock: QuantityEntry<ConcUnit> = QuantityEntry("1", ConcUnit.MG_PER_ML),
    val target: QuantityEntry<ConcUnit> = QuantityEntry("1", ConcUnit.UG_PER_ML),
    val membranes: String = "1",
    val volume: QuantityEntry<VolumeUnit> = QuantityEntry("10", VolumeUnit.ML),
    /** Blank = no blocking agent. */
    val blockingPct: String = "",
    val blockingAgent: BlockingAgent = BlockingAgent.MILK,
)

/** Keys of the form fields that can carry an error. [FORM] is for errors with no field of their own. */
internal object AntibodyField {
    const val RATIO = "ratio"
    const val STOCK = "stock"
    const val TARGET = "target"
    const val MEMBRANES = "membranes"
    const val VOLUME = "volume"
    const val BLOCKING = "blockingPct"
    const val NAME = "saveName"
    const val FORM = "form"
}

/** The "raise the total volume" option: the antibody volume is the minimum pipette volume, in a bigger total. */
internal data class RaisedOption(
    val totalMl: Double,
    val antibodyUl: Double,
    val diluentMl: Double,
    val blockingG: Double?,
)

/** The result of evaluating a form. [errors] is non-empty exactly when [plan] is null. */
internal data class AntibodyEvaluation(
    val errors: Map<String, String> = emptyMap(),
    val input: AntibodyInput? = null,
    val plan: AntibodyPlan? = null,
    val raised: RaisedOption? = null,
)

/** Dilution mode from the form. Adds an error for each field that can't be read. */
internal fun parseDilution(form: AntibodyForm, errors: MutableMap<String, String>): AntibodyMode? =
    when (form.kind) {
        DilutionKind.RATIO -> {
            val n = parseDecimal(form.ratio)
            if (n == null) errors[AntibodyField.RATIO] = QUANTITY_PARSE_ERROR
            n?.let { AntibodyMode.Ratio(it) }
        }
        DilutionKind.CONCENTRATION -> {
            // Stock and target are both mass concentrations, so no molecular weight is needed.
            val stock = form.stock.value?.let { convertConc(Conc(it, form.stock.unit), ConcUnit.MG_PER_ML) }
            val target = form.target.value?.let { convertConc(Conc(it, form.target.unit), ConcUnit.UG_PER_ML) }
            if (stock == null) errors[AntibodyField.STOCK] = QUANTITY_PARSE_ERROR
            if (target == null) errors[AntibodyField.TARGET] = QUANTITY_PARSE_ERROR
            if (stock != null && target != null) AntibodyMode.Concentration(stock, target) else null
        }
    }

/** Blocking percent from the form: null when blank, and an error when it isn't a number. */
internal fun parseBlocking(text: String, errors: MutableMap<String, String>): Double? {
    if (text.isBlank()) return null
    val pct = parseDecimal(text)
    if (pct == null) errors[AntibodyField.BLOCKING] = QUANTITY_PARSE_ERROR
    return pct
}

private fun parseCount(text: String): Int? {
    val d = parseDecimal(text) ?: return null
    return if (d.isFinite() && d == floor(d) && d >= 1.0 && d <= 1_000_000.0) d.toInt() else null
}

private fun fieldKey(field: String): String = when (field) {
    "n" -> AntibodyField.RATIO
    "stockMgPerMl" -> AntibodyField.STOCK
    "targetUgPerMl" -> AntibodyField.TARGET
    "nMembranes" -> AntibodyField.MEMBRANES
    "volPerMembraneMl" -> AntibodyField.VOLUME
    "blockingPct" -> AntibodyField.BLOCKING
    else -> AntibodyField.FORM
}

/**
 * Reads the form, validates it with the calc layer and plans the dilution.
 * The minimum pipette volume comes from settings ([minPipetteUl]).
 */
internal fun evaluateAntibody(form: AntibodyForm, minPipetteUl: Double): AntibodyEvaluation {
    val errors = LinkedHashMap<String, String>()
    val mode = parseDilution(form, errors)
    val membranes = parseCount(form.membranes)
    if (membranes == null) errors[AntibodyField.MEMBRANES] = "Enter a whole number, 1 or more."
    val volumeMl = form.volume.value?.let { convertVolume(it, form.volume.unit, VolumeUnit.ML) }
    if (volumeMl == null) errors[AntibodyField.VOLUME] = QUANTITY_PARSE_ERROR
    val blocking = parseBlocking(form.blockingPct, errors)
    if (errors.isNotEmpty() || mode == null || membranes == null || volumeMl == null) {
        return AntibodyEvaluation(errors = errors)
    }
    val input = AntibodyInput(mode, membranes, volumeMl, blocking, form.blockingAgent, minPipetteUl)
    for (e in validateAntibody(input)) errors.putIfAbsent(fieldKey(e.field), e.message)
    if (errors.isNotEmpty()) return AntibodyEvaluation(errors = errors, input = input)
    val plan = planAntibody(input)
    val raised = plan.raisedTotalMl?.let { total ->
        RaisedOption(
            totalMl = total,
            antibodyUl = minPipetteUl,
            diluentMl = total - minPipetteUl / 1000.0,
            blockingG = blocking?.let { it / 100.0 * total },
        )
    }
    return AntibodyEvaluation(errors = emptyMap(), input = input, plan = plan, raised = raised)
}

/** Step 1 of every option: make the TBST (with the blocking agent, when there is one). */
private fun makeBufferStep(totalMl: Double, blockingG: Double?, agent: BlockingAgent, pct: Double?): ProtocolStep {
    val parts = mutableListOf(plain("Make "), bold(millilitres(totalMl)), plain(" of TBST"))
    if (blockingG != null && pct != null) {
        parts += listOf(
            plain(" with "), bold(percentText(pct)), plain(" ${agent.label}: weigh "),
            bold(grams(blockingG)), plain(" of ${agent.label}"),
        )
    }
    parts += plain(" and mix until dissolved.")
    return ProtocolStep(parts)
}

/** Protocol for the direct dilution (no pre-dilution needed). */
internal fun directProtocol(plan: AntibodyPlan, input: AntibodyInput): List<ProtocolStep> = listOf(
    makeBufferStep(plan.totalMl, plan.blockingAgentG, input.blockingAgent, input.blockingPct),
    ProtocolStep(
        plain("Add "), bold(microlitres(plan.antibodyUl)), plain(" of antibody to "),
        bold(millilitres(plan.diluentMl)), plain(" of buffer. Mix gently."),
    ),
)

/** Option A: pre-dilute the antibody, then add the transfer volume to the buffer. Empty when no pre-dilution is needed. */
internal fun preDiluteProtocol(plan: AntibodyPlan, input: AntibodyInput): List<ProtocolStep> {
    val inter = plan.intermediate ?: return emptyList()
    return listOf(
        makeBufferStep(plan.totalMl, plan.blockingAgentG, input.blockingAgent, input.blockingPct),
        ProtocolStep(
            plain("Pre-dilute: add "), bold(microlitres(inter.stockUl)), plain(" of antibody to "),
            bold(microlitres(inter.diluentUl)), plain(" of buffer (1:${inter.factor}). Mix."),
        ),
        ProtocolStep(
            plain("Add "), bold(microlitres(inter.transferUl)), plain(" of the pre-dilution to "),
            bold(millilitres(plan.finalDiluentMl ?: 0.0)), plain(" of buffer. The total is "),
            bold(millilitres(plan.totalMl)), plain(". Mix gently."),
        ),
    )
}

/** Option B: raise the total volume so the antibody volume reaches the minimum pipette volume. */
internal fun raisedProtocol(raised: RaisedOption, input: AntibodyInput): List<ProtocolStep> = listOf(
    makeBufferStep(raised.totalMl, raised.blockingG, input.blockingAgent, input.blockingPct),
    ProtocolStep(
        plain("Add "), bold(microlitres(raised.antibodyUl)), plain(" of antibody to "),
        bold(millilitres(raised.diluentMl)), plain(" of buffer. Mix gently."),
    ),
)

/** The saved dilution as one line: "1:1000", or "1 mg/mL → 0.5 µg/mL". */
internal fun describeDilution(entity: AntibodyEntity): String = when (val d = entity.dilution.toAntibodyMode()) {
    is AntibodyMode.Ratio -> "1:${plainNumber(d.n)}"
    is AntibodyMode.Concentration -> "${plainNumber(d.stockMgPerMl)} mg/mL → ${plainNumber(d.targetUgPerMl)} µg/mL"
}

/** One line per saved antibody: host, dilution, blocking, kind. */
internal fun describeAntibody(entity: AntibodyEntity): String = buildList {
    if (entity.host.isNotBlank()) add(entity.host)
    add(describeDilution(entity))
    val pct = entity.blockingPct
    if (pct != null) add("${entity.blockingAgent?.label ?: "milk"} ${percentText(pct)}")
    add(entity.kind.label())
}.joinToString(" · ")

/** Label for an antibody kind on the screen. */
internal fun AntibodyKind.label(): String = if (this == AntibodyKind.SECONDARY) "Secondary" else "Primary"
