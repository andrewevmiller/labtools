package com.example.labtools.calc.western

import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.FieldError
import com.example.labtools.calc.common.Intermediate

/*
 * Western tab utilities: gel recipe, antibody dilution, buffer scaler
 * (module spec §3.2–3.4). The BSA assay and loading calculator live in
 * :calc:protein.
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies marked
 * TODO() are implemented by I-western; tests (spec §3.5 W4–W10) by T-western.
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

fun validateGel(input: GelInput): List<FieldError> = TODO()

/** Scales [GelInput.template] linearly to the total volume. */
fun planGel(input: GelInput): GelRecipe = TODO()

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

fun validateAntibody(input: AntibodyInput): List<FieldError> = TODO()

fun planAntibody(input: AntibodyInput): AntibodyPlan = TODO()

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

fun validateRecipe(recipe: BufferRecipe, finalVolMl: Double, concentration: Double = 1.0): List<FieldError> = TODO()

/**
 * Scales [recipe] to [finalVolMl]. [concentration] makes an n× version of a
 * 1× recipe (every component × n); 1.0 = as written.
 * W9: 1 L of 25 mM Tris (121.14), 192 mM glycine (75.07), 0.1 % SDS →
 *     3.0285 g, 14.41344 g, 1.000 g.
 * W10: FromStock("10× TBS", 10) + PercentVV("Tween-20", 0.1) in 1000 mL →
 *     100 mL + 1.0 mL + 899 mL water.
 */
fun scaleRecipe(recipe: BufferRecipe, finalVolMl: Double, concentration: Double = 1.0): ScaledRecipe = TODO()
