package com.example.labtools.feature.western

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.convertConc
import com.example.labtools.calc.common.convertVolume
import com.example.labtools.calc.common.formatDecimals
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.western.BufferComponent
import com.example.labtools.calc.western.BufferRecipe
import com.example.labtools.calc.western.ScaledRecipe
import com.example.labtools.calc.western.scaleRecipe
import com.example.labtools.calc.western.validateRecipe
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.bold
import com.example.labtools.core.ui.plain

/** The four component kinds of spec §3.4. */
internal enum class ComponentKind(val label: String) {
    MOLAR("molar"),
    PERCENT_WV("% w/v"),
    PERCENT_VV("% v/v"),
    STOCK("X stock"),
}

/**
 * One component row in the editor. Only the fields of its [kind] are read.
 * [key] identifies the row while it is edited.
 */
internal data class ComponentDraft(
    val key: Long,
    val kind: ComponentKind = ComponentKind.MOLAR,
    val name: String = "",
    /** Molar concentration at 1×, in the chosen unit. */
    val molar: QuantityEntry<ConcUnit> = QuantityEntry("", ConcUnit.MM),
    val mw: String = "",
    val pct: String = "",
    val stockX: String = "",
    val finalX: String = "1",
)

/** The recipe being edited and the scale it is shown at. */
internal data class BufferEvaluation(
    /** Null when a component can't be read. */
    val recipe: BufferRecipe?,
    /** Recipe errors (the component fields and an empty recipe). Blocks saving and scaling. */
    val recipeErrors: List<String>,
    /** Final volume and n× errors. Blocks scaling only. */
    val scaleErrors: List<String>,
    val scaled: ScaledRecipe?,
    val finalVolMl: Double?,
    val concentration: Double?,
)

/** Reads one draft into a calc component. Adds an error text when it can't. */
internal fun ComponentDraft.toComponent(errors: MutableList<String>): BufferComponent? {
    val label = name.trim().ifEmpty { "A component" }
    if (name.isBlank()) errors += "Name every component."
    return when (kind) {
        ComponentKind.MOLAR -> {
            val mM = molar.value?.let { convertConc(Conc(it, molar.unit), ConcUnit.MM) }
            val mwValue = parseDecimal(mw)
            if (mM == null || mwValue == null) {
                errors += "$label: enter the concentration and the molecular weight."
                null
            } else {
                BufferComponent.Molar(name.trim(), mM, mwValue)
            }
        }
        ComponentKind.PERCENT_WV, ComponentKind.PERCENT_VV -> {
            val pctValue = parseDecimal(pct)
            if (pctValue == null) {
                errors += "$label: enter the percent."
                null
            } else if (kind == ComponentKind.PERCENT_WV) {
                BufferComponent.PercentWV(name.trim(), pctValue)
            } else {
                BufferComponent.PercentVV(name.trim(), pctValue)
            }
        }
        ComponentKind.STOCK -> {
            val stock = parseDecimal(stockX)
            val final = parseDecimal(finalX)
            if (stock == null || final == null) {
                errors += "$label: enter the stock and final concentration (×)."
                null
            } else {
                BufferComponent.FromStock(name.trim(), stock, final)
            }
        }
    }
}

/** Editor draft from a calc component, for loading a saved recipe. */
internal fun BufferComponent.toDraft(key: Long): ComponentDraft = when (this) {
    is BufferComponent.Molar -> ComponentDraft(
        key, ComponentKind.MOLAR, name, molar = QuantityEntry(mM.toString(), ConcUnit.MM), mw = mwGPerMol.toString(),
    )
    is BufferComponent.PercentWV -> ComponentDraft(key, ComponentKind.PERCENT_WV, name, pct = pct.toString())
    is BufferComponent.PercentVV -> ComponentDraft(key, ComponentKind.PERCENT_VV, name, pct = pct.toString())
    is BufferComponent.FromStock -> ComponentDraft(
        key, ComponentKind.STOCK, name, stockX = stockX.toString(), finalX = finalX.toString(),
    )
}

/**
 * Reads the editor and scales the recipe (spec §3.4). The recipe is checked
 * at 1× first, then scaled to the final volume and n× factor.
 */
internal fun evaluateBuffer(
    drafts: List<ComponentDraft>,
    name: String,
    finalVol: QuantityEntry<VolumeUnit>,
    concText: String,
): BufferEvaluation {
    val parseErrors = mutableListOf<String>()
    val comps = drafts.map { it.toComponent(parseErrors) }
    val recipe = if (comps.any { it == null }) null else BufferRecipe(name.trim(), comps.filterNotNull())
    val recipeErrors = parseErrors + (recipe?.let { r -> validateRecipe(r, 1.0, 1.0).map { it.message } } ?: emptyList())

    val finalMl = finalVol.value?.let { convertVolume(it, finalVol.unit, VolumeUnit.ML) }
    val n = parseDecimal(concText)
    val scaleErrors = mutableListOf<String>()
    if (finalMl == null) scaleErrors += "Enter the final volume."
    if (n == null) scaleErrors += "Enter the concentration factor (n×)."

    var scaled: ScaledRecipe? = null
    if (recipe != null && recipeErrors.isEmpty() && finalMl != null && n != null) {
        validateRecipe(recipe, finalMl, n).forEach { scaleErrors += it.message }
        if (scaleErrors.isEmpty()) scaled = scaleRecipe(recipe, finalMl, n)
    }
    return BufferEvaluation(
        recipe = recipe,
        recipeErrors = recipeErrors,
        scaleErrors = scaleErrors,
        scaled = scaled,
        finalVolMl = finalMl,
        concentration = n,
    )
}

/**
 * Protocol for a scaled recipe: weigh the solids, measure the liquids, dissolve,
 * then bring to the final volume with water.
 */
internal fun bufferProtocol(scaled: ScaledRecipe, concentration: Double): List<ProtocolStep> = buildList {
    for (c in scaled.components) {
        val g = c.grams
        if (g != null) add(ProtocolStep(plain("Weigh "), bold(grams(g)), plain(" of ${c.name}.")))
    }
    for (c in scaled.components) {
        val ml = c.ml
        if (ml != null) add(ProtocolStep(plain("Measure "), bold(recipeMillilitres(ml)), plain(" of ${c.name}.")))
    }
    add(ProtocolStep(plain("Dissolve the solids in part of the water, then add the liquids.")))
    add(
        ProtocolStep(
            plain("Add water to bring the volume to "), bold(recipeMillilitres(scaled.finalVolMl)),
            plain(": "), bold(recipeMillilitres(scaled.waterMl)), plain(" of water. Mix."),
        ),
    )
    if (concentration != 1.0) {
        add(ProtocolStep(plain("This is a ${formatDecimals(concentration, 0, 3)}× stock: every amount is multiplied by it.")))
    }
}
