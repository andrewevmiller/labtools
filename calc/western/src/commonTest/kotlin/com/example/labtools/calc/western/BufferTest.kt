package com.example.labtools.calc.western

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Spec §3.4 buffer/recipe scaler; §3.5 rows W9–W10. */
class BufferTest {

    private fun comp(r: ScaledRecipe, name: String): ScaledComponent = r.components.single { it.name == name }

    private fun grams(r: ScaledRecipe, name: String): Double {
        val c = comp(r, name)
        assertNull(c.ml, "$name is a solid: ml should be null")
        return assertNotNull(c.grams, "$name is a solid: grams should be set")
    }

    private fun ml(r: ScaledRecipe, name: String): Double {
        val c = comp(r, name)
        assertNull(c.grams, "$name is a liquid: grams should be null")
        return assertNotNull(c.ml, "$name is a liquid: ml should be set")
    }

    private val runningBuffer = BufferRecipe(
        "1× Tris-glycine-SDS running buffer",
        listOf(
            BufferComponent.Molar("Tris", mM = 25.0, mwGPerMol = 121.14),
            BufferComponent.Molar("Glycine", mM = 192.0, mwGPerMol = 75.07),
            BufferComponent.PercentWV("SDS", pct = 0.1)
        )
    )

    // -----------------------------------------------------------------------
    // Spec rows
    // -----------------------------------------------------------------------

    @Test
    fun W9_runningBuffer1L() {
        val r = scaleRecipe(runningBuffer, finalVolMl = 1000.0)
        assertEquals(1000.0, r.finalVolMl, 1e-9)
        assertEquals(3.029, grams(r, "Tris"), 0.0005)
        assertEquals(14.413, grams(r, "Glycine"), 0.0005)
        assertEquals(1.000, grams(r, "SDS"), 0.0005)
        // Solids don't take up liquid volume.
        assertEquals(1000.0, r.waterMl, 1e-9)
    }

    @Test
    fun W10_tbstFrom10xTbs1L() {
        val tbst = BufferRecipe(
            "1× TBST",
            listOf(
                BufferComponent.FromStock("10× TBS", stockX = 10.0),
                BufferComponent.PercentVV("Tween-20", pct = 0.1)
            )
        )
        val r = scaleRecipe(tbst, finalVolMl = 1000.0)
        assertEquals(100.0, ml(r, "10× TBS"), 0.5)     // "100 mL"
        assertEquals(1.0, ml(r, "Tween-20"), 0.05)     // "1.0 mL"
        assertEquals(899.0, r.waterMl, 0.5)            // "899 mL"
        assertTrue(r.warnings.isEmpty())
    }

    // -----------------------------------------------------------------------
    // Each component type
    // -----------------------------------------------------------------------

    @Test
    fun buffer_componentsInRecipeOrder() {
        val r = scaleRecipe(runningBuffer, 1000.0)
        assertEquals(listOf("Tris", "Glycine", "SDS"), r.components.map { it.name })
    }

    @Test
    fun buffer_molarGrams() {
        // 150 mM NaCl (58.44) in 500 mL: 0.150 × 58.44 × 0.5 = 4.383 g.
        val r = scaleRecipe(BufferRecipe("x", listOf(BufferComponent.Molar("NaCl", 150.0, 58.44))), 500.0)
        assertEquals(4.383, grams(r, "NaCl"), 1e-9)
    }

    @Test
    fun buffer_percentWVGrams() {
        // 2 % w/v in 250 mL = 5 g.
        val r = scaleRecipe(BufferRecipe("x", listOf(BufferComponent.PercentWV("Agarose", 2.0))), 250.0)
        assertEquals(5.0, grams(r, "Agarose"), 1e-9)
    }

    @Test
    fun buffer_percentVVMl() {
        // 20 % v/v methanol in 1 L = 200 mL; water 800 mL.
        val r = scaleRecipe(BufferRecipe("x", listOf(BufferComponent.PercentVV("Methanol", 20.0))), 1000.0)
        assertEquals(200.0, ml(r, "Methanol"), 1e-9)
        assertEquals(800.0, r.waterMl, 1e-9)
    }

    @Test
    fun buffer_fromStockMl() {
        // 5× stock to 1× in 500 mL = 100 mL.
        val r = scaleRecipe(BufferRecipe("x", listOf(BufferComponent.FromStock("5× buffer", 5.0))), 500.0)
        assertEquals(100.0, ml(r, "5× buffer"), 1e-9)
        assertEquals(400.0, r.waterMl, 1e-9)
    }

    @Test
    fun buffer_fromStockWithFinalXOtherThanOne() {
        // 20× stock to 2× in 500 mL = 500 × 2 / 20 = 50 mL.
        val r = scaleRecipe(
            BufferRecipe("x", listOf(BufferComponent.FromStock("20× stock", stockX = 20.0, finalX = 2.0))),
            500.0
        )
        assertEquals(50.0, ml(r, "20× stock"), 1e-9)
        assertEquals(450.0, r.waterMl, 1e-9)
    }

    @Test
    fun buffer_scalesLinearlyWithFinalVolume() {
        val oneL = scaleRecipe(runningBuffer, 1000.0)
        val halfL = scaleRecipe(runningBuffer, 500.0)
        oneL.components.zip(halfL.components).forEach { (a, b) ->
            assertEquals(assertNotNull(a.grams) / 2, assertNotNull(b.grams), 1e-9, a.name)
        }
    }

    // -----------------------------------------------------------------------
    // n× concentration
    // -----------------------------------------------------------------------

    @Test
    fun buffer_concentration10MakesA10xStock() {
        // 1× TBS (20 mM Tris, 150 mM NaCl) + 0.1 % Tween, made as 10× in 1 L.
        val tbs = BufferRecipe(
            "1× TBS",
            listOf(
                BufferComponent.Molar("Tris", 20.0, 121.14),
                BufferComponent.Molar("NaCl", 150.0, 58.44),
                BufferComponent.PercentWV("SDS", 0.1),
                BufferComponent.PercentVV("Tween-20", 0.1)
            )
        )
        val r = scaleRecipe(tbs, finalVolMl = 1000.0, concentration = 10.0)
        assertEquals(24.228, grams(r, "Tris"), 1e-9)     // 0.2 M × 121.14
        assertEquals(87.66, grams(r, "NaCl"), 1e-9)      // 1.5 M × 58.44
        assertEquals(10.0, grams(r, "SDS"), 1e-9)        // 1 % w/v
        assertEquals(10.0, ml(r, "Tween-20"), 1e-9)      // 1 % v/v
        assertEquals(990.0, r.waterMl, 1e-9)
    }

    @Test
    fun buffer_concentrationAppliesToFromStock() {
        // 2× version of "1× from a 10× stock" in 1 L = 200 mL.
        val r = scaleRecipe(
            BufferRecipe("x", listOf(BufferComponent.FromStock("10× TBS", 10.0))),
            1000.0,
            concentration = 2.0
        )
        assertEquals(200.0, ml(r, "10× TBS"), 1e-9)
        assertEquals(800.0, r.waterMl, 1e-9)
    }

    @Test
    fun buffer_concentrationOneIsAsWritten() {
        val asWritten = scaleRecipe(runningBuffer, 1000.0)
        val explicit = scaleRecipe(runningBuffer, 1000.0, concentration = 1.0)
        assertEquals(asWritten, explicit)
    }

    // -----------------------------------------------------------------------
    // Water
    // -----------------------------------------------------------------------

    @Test
    fun buffer_waterIsFinalVolumeMinusLiquidsOnly() {
        // Liquids: 100 mL (10× stock) + 200 mL (20 % methanol) = 300 mL.
        // Solids (Tris, SDS) are ignored: water = 700 mL.
        val transfer = BufferRecipe(
            "Transfer",
            listOf(
                BufferComponent.Molar("Tris", 25.0, 121.14),
                BufferComponent.FromStock("10× stock", 10.0),
                BufferComponent.PercentWV("SDS", 0.05),
                BufferComponent.PercentVV("Methanol", 20.0)
            )
        )
        val r = scaleRecipe(transfer, 1000.0)
        assertEquals(700.0, r.waterMl, 1e-9)
    }

    // -----------------------------------------------------------------------
    // Validation
    // -----------------------------------------------------------------------
    // Errors inside a component use that component's property name (mM,
    // mwGPerMol, pct, stockX, finalX); an empty recipe uses "components".
    // See docs/QUESTIONS.md Q14.

    private fun assertRecipeError(recipe: BufferRecipe, finalVolMl: Double, concentration: Double, field: String) {
        val errors = validateRecipe(recipe, finalVolMl, concentration)
        assertTrue(errors.any { it.field == field }, "expected FieldError on $field, got $errors")
        assertFailsWith<IllegalArgumentException> { scaleRecipe(recipe, finalVolMl, concentration) }
    }

    private fun single(c: BufferComponent) = BufferRecipe("x", listOf(c))

    @Test
    fun buffer_validInputHasNoErrors() {
        assertTrue(validateRecipe(runningBuffer, 1000.0).isEmpty())
        assertTrue(validateRecipe(runningBuffer, 1000.0, 10.0).isEmpty())
    }

    @Test
    fun buffer_finalVolumeZeroIsError() = assertRecipeError(runningBuffer, 0.0, 1.0, "finalVolMl")

    @Test
    fun buffer_finalVolumeNegativeIsError() = assertRecipeError(runningBuffer, -100.0, 1.0, "finalVolMl")

    @Test
    fun buffer_concentrationZeroIsError() = assertRecipeError(runningBuffer, 1000.0, 0.0, "concentration")

    @Test
    fun buffer_concentrationNegativeIsError() = assertRecipeError(runningBuffer, 1000.0, -1.0, "concentration")

    @Test
    fun buffer_emptyRecipeIsError() =
        assertRecipeError(BufferRecipe("Empty", emptyList()), 1000.0, 1.0, "components")

    @Test
    fun buffer_molarConcentrationZeroIsError() =
        assertRecipeError(single(BufferComponent.Molar("Tris", 0.0, 121.14)), 1000.0, 1.0, "mM")

    @Test
    fun buffer_molarMwZeroIsError() =
        assertRecipeError(single(BufferComponent.Molar("Tris", 25.0, 0.0)), 1000.0, 1.0, "mwGPerMol")

    @Test
    fun buffer_molarMwNegativeIsError() =
        assertRecipeError(single(BufferComponent.Molar("Tris", 25.0, -121.14)), 1000.0, 1.0, "mwGPerMol")

    @Test
    fun buffer_percentWVZeroIsError() =
        assertRecipeError(single(BufferComponent.PercentWV("SDS", 0.0)), 1000.0, 1.0, "pct")

    @Test
    fun buffer_percentVVNegativeIsError() =
        assertRecipeError(single(BufferComponent.PercentVV("Tween-20", -0.1)), 1000.0, 1.0, "pct")

    @Test
    fun buffer_stockXZeroIsError() =
        assertRecipeError(single(BufferComponent.FromStock("TBS", 0.0)), 1000.0, 1.0, "stockX")

    @Test
    fun buffer_finalXZeroIsError() =
        assertRecipeError(single(BufferComponent.FromStock("TBS", 10.0, finalX = 0.0)), 1000.0, 1.0, "finalX")
}
