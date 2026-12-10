package com.example.labtools.calc.western

import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.FieldError
import com.example.labtools.calc.common.Intermediate
import com.example.labtools.calc.common.suggestIntermediate

/*
 * Western tab utilities: gel recipe, antibody dilution, buffer scaler
 * (module spec §3.2–3.4). The BSA assay and loading calculator live in
 * :calc:protein.
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies are
 * implemented by I-western; tests (spec §3.5 W4–W10) by T-western.
 *
 * Units: volumes mL unless the name ends in Ul; mass g; percents are given as
 * percents here (5.0 = 5 %), because recipes are written that way. MW g/mol,
 * molar concentrations mM.
 *
 * Validation: each validateX() returns every hard error; each planning
 * function throws IllegalArgumentException if validateX() would return any.
 */

// ---------------------------------------------------------------------------
// 3.2 Gel recipe (hand-cast SDS-PAGE). Templates are editable defaults.
// ---------------------------------------------------------------------------

/** A fixed-volume component of a gel template, per [GelTemplate.baseVolMl]. */
data class GelComponent(
    val name: String,
    val mlPerBase: Double,
    /** APS and TEMED: listed last, "add immediately before pouring". */
    val addLast: Boolean = false
)

/**
 * A gel template. Acrylamide = X / [acrylamideStockPct] × baseVol;
 * water = baseVol − acrylamide − every fixed component.
 */
data class GelTemplate(
    val name: String,
    val baseVolMl: Double,
    val acrylamideName: String = "30% acrylamide/bis",
    val acrylamideStockPct: Double = 30.0,
    val components: List<GelComponent>
)

/** Spec §3.2 resolving gel, per 10 mL. */
val DEFAULT_RESOLVING: GelTemplate = GelTemplate(
    name = "Resolving gel",
    baseVolMl = 10.0,
    components = listOf(
        GelComponent("1.5 M Tris pH 8.8", 2.5),
        GelComponent("10% SDS", 0.1),
        GelComponent("10% APS", 0.1, addLast = true),
        GelComponent("TEMED", 0.004, addLast = true)
    )
)

/** Spec §3.2 stacking gel, per 5 mL. */
val DEFAULT_STACKING: GelTemplate = GelTemplate(
    name = "Stacking gel",
    baseVolMl = 5.0,
    components = listOf(
        GelComponent("1.0 M Tris pH 6.8", 0.63),
        GelComponent("10% SDS", 0.05),
        GelComponent("10% APS", 0.05, addLast = true),
        GelComponent("TEMED", 0.005, addLast = true)
    )
)

data class GelInput(
    /** Gel %, e.g. 12.0. */
    val percent: Double,
    val nGels: Int = 1,
    val volPerGelMl: Double,
    val overage: Double = 0.0,
    val template: GelTemplate = DEFAULT_RESOLVING
)

data class GelAmount(val name: String, val ml: Double, val addLast: Boolean)

data class GelRecipe(
    /** nGels × volPerGel × (1 + overage). */
    val totalMl: Double,
    /**
     * Acrylamide first, then the fixed components that are not addLast, then
     * water, then the addLast ones (APS, TEMED) in template order.
     */
    val amounts: List<GelAmount>,
    val waterMl: Double,
    /** E.g. the components exceed the total volume (water < 0). */
    val warnings: List<String>
)

fun validateGel(input: GelInput): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!isPositive(input.percent)) errors += FieldError("percent", "Gel % must be greater than 0.")
    if (input.nGels < 1) errors += FieldError("nGels", "Number of gels must be at least 1.")
    if (!isPositive(input.volPerGelMl)) errors += FieldError("volPerGelMl", "Volume per gel must be greater than 0.")
    if (!isNonNegative(input.overage)) errors += FieldError("overage", "Overage can't be negative.")
    // The template is editable, so check it too (Q18: nested property names).
    val t = input.template
    if (!isPositive(t.baseVolMl)) errors += FieldError("baseVolMl", "Template volume must be greater than 0.")
    if (!isPositive(t.acrylamideStockPct)) {
        errors += FieldError("acrylamideStockPct", "Acrylamide stock % must be greater than 0.")
    }
    if (t.components.any { !isNonNegative(it.mlPerBase) }) {
        errors += FieldError("mlPerBase", "Component volumes can't be negative.")
    }
    return errors
}

/** Scales [GelInput.template] linearly to the total volume. */
fun planGel(input: GelInput): GelRecipe {
    requireValid(validateGel(input))
    val t = input.template
    val totalMl = input.nGels * input.volPerGelMl * (1.0 + input.overage)
    val scale = totalMl / t.baseVolMl
    val acrylamideMl = input.percent / t.acrylamideStockPct * totalMl
    val fixed = t.components.map { GelAmount(it.name, it.mlPerBase * scale, it.addLast) }
    val waterMl = totalMl - acrylamideMl - fixed.sumOf { it.ml }

    val amounts = buildList {
        add(GelAmount(t.acrylamideName, acrylamideMl, addLast = false))
        addAll(fixed.filter { !it.addLast })
        add(GelAmount(GEL_WATER, waterMl, addLast = false))
        addAll(fixed.filter { it.addLast })
    }
    val warnings = buildList {
        if (waterMl < 0.0) add("The components exceed the total volume (water < 0). Check the gel % and the template.")
    }
    return GelRecipe(totalMl = totalMl, amounts = amounts, waterMl = waterMl, warnings = warnings)
}

private const val GEL_WATER = "Water"

// ---------------------------------------------------------------------------
// 3.3 Antibody dilution
// ---------------------------------------------------------------------------

sealed class AntibodyMode {
    /** 1:N in the total volume: antibody = V / N. */
    data class Ratio(val n: Double) : AntibodyMode()
    /** Stock mg/mL → target µg/mL. */
    data class Concentration(val stockMgPerMl: Double, val targetUgPerMl: Double) : AntibodyMode()
}

enum class BlockingAgent(val label: String) { MILK("milk"), BSA("BSA") }

data class AntibodyInput(
    val mode: AntibodyMode,
    val nMembranes: Int = 1,
    val volPerMembraneMl: Double,
    /** TBST + X % milk or BSA; null = no blocking agent. Percent (5.0 = 5 %). */
    val blockingPct: Double? = null,
    val blockingAgent: BlockingAgent = BlockingAgent.MILK,
    val minPipetteUl: Double = Defaults.MIN_PIPETTE_UL
)

data class AntibodyPlan(
    /** nMembranes × volPerMembrane. */
    val totalMl: Double,
    val antibodyUl: Double,
    /** total − antibody. */
    val diluentMl: Double,
    /** X / 100 × V(mL) g; null without a blocking agent. */
    val blockingAgentG: Double?,
    /** Pre-dilution when antibodyUl < minPipette (from suggestIntermediate). */
    val intermediate: Intermediate?,
    /** With an intermediate: diluent to add to its transferUl to reach the total. */
    val finalDiluentMl: Double?,
    /**
     * The other option when antibodyUl < minPipette: the smallest total
     * volume (mL) at which the antibody volume equals minPipette. Null otherwise.
     * W6: 10.0 mL (2 µL antibody).
     */
    val raisedTotalMl: Double?,
    val warnings: List<String>
)

fun validateAntibody(input: AntibodyInput): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    when (val mode = input.mode) {
        is AntibodyMode.Ratio ->
            // n = 1 is neat antibody; n < 1 would need more antibody than the total (Q19).
            if (!(mode.n.isFinite() && mode.n >= 1.0)) {
                errors += FieldError("n", "The dilution 1:N needs N of at least 1.")
            }
        is AntibodyMode.Concentration -> {
            val stockOk = isPositive(mode.stockMgPerMl)
            if (!stockOk) errors += FieldError("stockMgPerMl", "Stock concentration must be greater than 0.")
            if (!isPositive(mode.targetUgPerMl)) {
                errors += FieldError("targetUgPerMl", "Target concentration must be greater than 0.")
            } else if (stockOk && mode.targetUgPerMl > mode.stockMgPerMl * 1000.0) {
                // Q19: the target can't exceed the stock (mg/mL × 1000 = µg/mL).
                errors += FieldError("targetUgPerMl", "Target concentration can't be higher than the stock.")
            }
        }
    }
    if (input.nMembranes < 1) errors += FieldError("nMembranes", "Number of membranes must be at least 1.")
    if (!isPositive(input.volPerMembraneMl)) {
        errors += FieldError("volPerMembraneMl", "Volume per membrane must be greater than 0.")
    }
    val blocking = input.blockingPct
    if (blocking != null && !isPositive(blocking)) {
        errors += FieldError("blockingPct", "Blocking agent % must be greater than 0.")
    }
    if (!isPositive(input.minPipetteUl)) {
        errors += FieldError("minPipetteUl", "Minimum pipette volume must be greater than 0.")
    }
    return errors
}

fun planAntibody(input: AntibodyInput): AntibodyPlan {
    requireValid(validateAntibody(input))
    val totalMl = input.nMembranes * input.volPerMembraneMl
    val antibodyUl = when (val mode = input.mode) {
        is AntibodyMode.Ratio -> totalMl * 1000.0 / mode.n
        // Stock mg/mL = µg/µL, so antibody µL = target µg/mL × V mL / stock µg/µL.
        is AntibodyMode.Concentration -> mode.targetUgPerMl * totalMl / mode.stockMgPerMl
    }
    val diluentMl = totalMl - antibodyUl / 1000.0
    val blockingAgentG = input.blockingPct?.let { it / 100.0 * totalMl }

    val intermediate = suggestIntermediate(antibodyUl, input.minPipetteUl)
    val finalDiluentMl = intermediate?.let { totalMl - it.transferUl / 1000.0 }
    // The antibody volume is proportional to the total: scale the total until
    // the antibody volume reaches minPipette.
    val raisedTotalMl = if (intermediate != null) totalMl * input.minPipetteUl / antibodyUl else null

    val warnings = buildList {
        if (intermediate != null) {
            add("Antibody volume is below the minimum pipette volume: pre-dilute it or raise the total volume.")
            if (intermediate.transferUl < input.minPipetteUl) {
                add("Even a 1:${intermediate.factor} pre-dilution leaves the transfer below the minimum pipette volume.")
            }
            if (finalDiluentMl != null && finalDiluentMl < 0.0) {
                add("The pre-diluted transfer is larger than the total volume.")
            }
        }
    }
    return AntibodyPlan(
        totalMl = totalMl,
        antibodyUl = antibodyUl,
        diluentMl = diluentMl,
        blockingAgentG = blockingAgentG,
        intermediate = intermediate,
        finalDiluentMl = finalDiluentMl,
        raisedTotalMl = raisedTotalMl,
        warnings = warnings
    )
}

// ---------------------------------------------------------------------------
// 3.4 Buffer / recipe scaler
// ---------------------------------------------------------------------------

/** One recipe component, at its 1× (final) concentration. */
sealed class BufferComponent {
    abstract val name: String

    /** Molar: grams = mM / 1000 × MW × V(L). */
    data class Molar(override val name: String, val mM: Double, val mwGPerMol: Double) : BufferComponent()
    /** % w/v: grams = pct / 100 × V(mL). */
    data class PercentWV(override val name: String, val pct: Double) : BufferComponent()
    /** % v/v: mL = pct / 100 × V(mL). Counts toward the liquid volume. */
    data class PercentVV(override val name: String, val pct: Double) : BufferComponent()
    /** From an X× stock: mL = V × finalX / stockX. Counts toward the liquid volume. */
    data class FromStock(override val name: String, val stockX: Double, val finalX: Double = 1.0) : BufferComponent()
}

data class BufferRecipe(val name: String, val components: List<BufferComponent>)

/** A scaled component: grams for solids, mL for liquids. */
data class ScaledComponent(val name: String, val grams: Double?, val ml: Double?)

data class ScaledRecipe(
    val finalVolMl: Double,
    /** In recipe order. */
    val components: List<ScaledComponent>,
    /** finalVol − every liquid (PercentVV, FromStock) volume; solids are ignored. */
    val waterMl: Double,
    val warnings: List<String>
)

fun validateRecipe(recipe: BufferRecipe, finalVolMl: Double, concentration: Double = 1.0): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    if (!isPositive(finalVolMl)) errors += FieldError("finalVolMl", "Final volume must be greater than 0.")
    if (!isPositive(concentration)) errors += FieldError("concentration", "Concentration (n×) must be greater than 0.")
    if (recipe.components.isEmpty()) errors += FieldError("components", "Add at least one component.") // Q18
    // Q18: an error inside a component is reported on that property's own name.
    for (c in recipe.components) {
        when (c) {
            is BufferComponent.Molar -> {
                if (!isPositive(c.mM)) errors += FieldError("mM", "${c.name}: concentration must be greater than 0.")
                if (!isPositive(c.mwGPerMol)) errors += FieldError("mwGPerMol", "${c.name}: MW must be greater than 0.")
            }
            is BufferComponent.PercentWV ->
                if (!isPositive(c.pct)) errors += FieldError("pct", "${c.name}: % must be greater than 0.")
            is BufferComponent.PercentVV ->
                if (!isPositive(c.pct)) errors += FieldError("pct", "${c.name}: % must be greater than 0.")
            is BufferComponent.FromStock -> {
                if (!isPositive(c.stockX)) errors += FieldError("stockX", "${c.name}: stock × must be greater than 0.")
                if (!isPositive(c.finalX)) errors += FieldError("finalX", "${c.name}: final × must be greater than 0.")
            }
        }
    }
    return errors
}

/**
 * Scales [recipe] to [finalVolMl]. [concentration] makes an n× version of a
 * 1× recipe (every component × n); 1.0 = as written.
 * W9: 1 L of 25 mM Tris (121.14), 192 mM glycine (75.07), 0.1 % SDS →
 *     3.0285 g, 14.41344 g, 1.000 g.
 * W10: FromStock("10× TBS", 10) + PercentVV("Tween-20", 0.1) in 1000 mL →
 *     100 mL + 1.0 mL + 899 mL water.
 */
fun scaleRecipe(recipe: BufferRecipe, finalVolMl: Double, concentration: Double = 1.0): ScaledRecipe {
    requireValid(validateRecipe(recipe, finalVolMl, concentration))
    val n = concentration
    val scaled = recipe.components.map { c ->
        when (c) {
            is BufferComponent.Molar ->
                ScaledComponent(c.name, grams = c.mM * n / 1000.0 * c.mwGPerMol * (finalVolMl / 1000.0), ml = null)
            is BufferComponent.PercentWV -> ScaledComponent(c.name, grams = c.pct * n / 100.0 * finalVolMl, ml = null)
            is BufferComponent.PercentVV -> ScaledComponent(c.name, grams = null, ml = c.pct * n / 100.0 * finalVolMl)
            is BufferComponent.FromStock ->
                ScaledComponent(c.name, grams = null, ml = finalVolMl * c.finalX * n / c.stockX)
        }
    }
    val waterMl = finalVolMl - scaled.sumOf { it.ml ?: 0.0 }
    val warnings = buildList {
        if (waterMl < 0.0) add("The liquid components exceed the final volume (water < 0).")
    }
    return ScaledRecipe(finalVolMl = finalVolMl, components = scaled, waterMl = waterMl, warnings = warnings)
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/** > 0 and finite (NaN fails). */
private fun isPositive(x: Double): Boolean = x.isFinite() && x > 0.0

/** ≥ 0 and finite (NaN fails). */
private fun isNonNegative(x: Double): Boolean = x.isFinite() && x >= 0.0

private fun requireValid(errors: List<FieldError>) {
    require(errors.isEmpty()) { errors.joinToString("; ") { "${it.field}: ${it.message}" } }
}
