package com.example.labtools.calc.western

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Spec §3.2 gel recipe; §3.5 row W4. */
class GelTest {

    private fun amount(recipe: GelRecipe, name: String): GelAmount =
        recipe.amounts.single { it.name == name }

    // -----------------------------------------------------------------------
    // Spec rows
    // -----------------------------------------------------------------------

    @Test
    fun W4_resolving12Percent10Ml() {
        val r = planGel(GelInput(percent = 12.0, nGels = 1, volPerGelMl = 10.0, overage = 0.0))
        assertEquals(10.0, r.totalMl, 0.0005)
        assertEquals(4.000, amount(r, "30% acrylamide/bis").ml, 0.0005)
        assertEquals(2.500, amount(r, "1.5 M Tris pH 8.8").ml, 0.0005)
        assertEquals(0.100, amount(r, "10% SDS").ml, 0.0005)
        assertEquals(0.100, amount(r, "10% APS").ml, 0.0005)
        assertEquals(0.004, amount(r, "TEMED").ml, 0.0005)
        assertEquals(3.296, r.waterMl, 0.0005)
        assertTrue(r.warnings.isEmpty(), "no warning expected, got ${r.warnings}")
    }

    // -----------------------------------------------------------------------
    // Order of amounts
    // -----------------------------------------------------------------------

    @Test
    fun gel_amountsOrder_acrylamideFixedWaterThenAddLast() {
        val r = planGel(GelInput(percent = 12.0, volPerGelMl = 10.0))
        assertEquals(6, r.amounts.size, "acrylamide + Tris + SDS + water + APS + TEMED")

        assertEquals("30% acrylamide/bis", r.amounts[0].name)
        assertFalse(r.amounts[0].addLast)
        assertEquals("1.5 M Tris pH 8.8", r.amounts[1].name)
        assertFalse(r.amounts[1].addLast)
        assertEquals("10% SDS", r.amounts[2].name)
        assertFalse(r.amounts[2].addLast)

        // Water: its name isn't in the contract; identify it by position and volume.
        assertFalse(r.amounts[3].addLast)
        assertEquals(r.waterMl, r.amounts[3].ml, 1e-9)

        assertEquals("10% APS", r.amounts[4].name)
        assertTrue(r.amounts[4].addLast)
        assertEquals("TEMED", r.amounts[5].name)
        assertTrue(r.amounts[5].addLast)
    }

    @Test
    fun gel_addLastComponentsComeLastEvenIfListedFirstInTemplate() {
        val template = GelTemplate(
            name = "Custom",
            baseVolMl = 10.0,
            components = listOf(
                GelComponent("TEMED", 0.004, addLast = true),
                GelComponent("Buffer", 2.5),
                GelComponent("10% APS", 0.1, addLast = true),
                GelComponent("10% SDS", 0.1)
            )
        )
        val r = planGel(GelInput(percent = 12.0, volPerGelMl = 10.0, template = template))
        assertEquals(6, r.amounts.size)
        assertEquals("30% acrylamide/bis", r.amounts[0].name)
        assertEquals("Buffer", r.amounts[1].name)
        assertEquals("10% SDS", r.amounts[2].name)
        assertEquals(r.waterMl, r.amounts[3].ml, 1e-9)
        assertFalse(r.amounts[3].addLast)
        // addLast ones in template order.
        assertEquals("TEMED", r.amounts[4].name)
        assertEquals("10% APS", r.amounts[5].name)
        assertTrue(r.amounts[4].addLast && r.amounts[5].addLast)
    }

    // -----------------------------------------------------------------------
    // Linear scaling
    // -----------------------------------------------------------------------

    @Test
    fun gel_scalesWithNGelsVolPerGelAndOverage() {
        // 2 gels × 7.5 mL × 1.10 = 16.5 mL = 1.65 × the 10 mL template.
        val r = planGel(GelInput(percent = 12.0, nGels = 2, volPerGelMl = 7.5, overage = 0.10))
        assertEquals(16.5, r.totalMl, 1e-9)
        assertEquals(6.6, amount(r, "30% acrylamide/bis").ml, 1e-9)
        assertEquals(4.125, amount(r, "1.5 M Tris pH 8.8").ml, 1e-9)
        assertEquals(0.165, amount(r, "10% SDS").ml, 1e-9)
        assertEquals(0.165, amount(r, "10% APS").ml, 1e-9)
        assertEquals(0.0066, amount(r, "TEMED").ml, 1e-9)
        assertEquals(5.4384, r.waterMl, 1e-9)
    }

    @Test
    fun gel_scalingIsLinearInNGels() {
        val one = planGel(GelInput(percent = 10.0, nGels = 1, volPerGelMl = 5.0))
        val three = planGel(GelInput(percent = 10.0, nGels = 3, volPerGelMl = 5.0))
        assertEquals(3 * one.totalMl, three.totalMl, 1e-9)
        assertEquals(3 * one.waterMl, three.waterMl, 1e-9)
        assertEquals(one.amounts.size, three.amounts.size)
        one.amounts.zip(three.amounts).forEach { (a, b) ->
            assertEquals(a.name, b.name)
            assertEquals(3 * a.ml, b.ml, 1e-9, "component ${a.name}")
        }
    }

    @Test
    fun gel_scalingIsLinearInVolPerGel() {
        val small = planGel(GelInput(percent = 8.0, volPerGelMl = 4.0))
        val big = planGel(GelInput(percent = 8.0, volPerGelMl = 10.0))
        small.amounts.zip(big.amounts).forEach { (a, b) ->
            assertEquals(2.5 * a.ml, b.ml, 1e-9, "component ${a.name}")
        }
    }

    @Test
    fun gel_scalingIsLinearInOverage() {
        val base = planGel(GelInput(percent = 12.0, volPerGelMl = 10.0, overage = 0.0))
        val extra = planGel(GelInput(percent = 12.0, volPerGelMl = 10.0, overage = 0.25))
        assertEquals(12.5, extra.totalMl, 1e-9)
        base.amounts.zip(extra.amounts).forEach { (a, b) ->
            assertEquals(1.25 * a.ml, b.ml, 1e-9, "component ${a.name}")
        }
    }

    // -----------------------------------------------------------------------
    // Stacking template
    // -----------------------------------------------------------------------

    @Test
    fun gel_stacking4PercentIn5Ml() {
        val r = planGel(GelInput(percent = 4.0, volPerGelMl = 5.0, template = DEFAULT_STACKING))
        assertEquals(5.0, r.totalMl, 1e-9)
        assertEquals(4.0 / 30.0 * 5.0, amount(r, "30% acrylamide/bis").ml, 1e-9) // 0.6667
        assertEquals(0.63, amount(r, "1.0 M Tris pH 6.8").ml, 1e-9)
        assertEquals(0.05, amount(r, "10% SDS").ml, 1e-9)
        assertEquals(0.05, amount(r, "10% APS").ml, 1e-9)
        assertEquals(0.005, amount(r, "TEMED").ml, 1e-9)
        assertEquals(5.0 - 4.0 / 30.0 * 5.0 - 0.63 - 0.05 - 0.05 - 0.005, r.waterMl, 1e-9) // 3.5983
        assertEquals("10% APS", r.amounts[4].name)
        assertEquals("TEMED", r.amounts[5].name)
        assertTrue(r.warnings.isEmpty())
    }

    // -----------------------------------------------------------------------
    // Warning
    // -----------------------------------------------------------------------

    @Test
    fun gel_warnsWhenComponentsExceedVolume() {
        // 25 %: acrylamide 8.333 + 2.704 fixed > 10 mL, so water < 0.
        val r = planGel(GelInput(percent = 25.0, volPerGelMl = 10.0))
        assertTrue(r.warnings.isNotEmpty(), "expected a warning when water < 0")
    }

    @Test
    fun gel_warnsWhenFixedComponentsAloneExceedVolume() {
        val template = GelTemplate(
            name = "Overfull",
            baseVolMl = 10.0,
            components = listOf(GelComponent("Buffer", 11.0))
        )
        val r = planGel(GelInput(percent = 6.0, volPerGelMl = 10.0, template = template))
        assertTrue(r.warnings.isNotEmpty())
    }

    // -----------------------------------------------------------------------
    // Validation
    // -----------------------------------------------------------------------

    private val valid = GelInput(percent = 12.0, nGels = 1, volPerGelMl = 10.0, overage = 0.1)

    private fun assertGelError(input: GelInput, field: String) {
        val errors = validateGel(input)
        assertTrue(errors.any { it.field == field }, "expected FieldError on $field, got $errors")
        assertFailsWith<IllegalArgumentException> { planGel(input) }
    }

    @Test
    fun gel_validInputHasNoErrors() {
        assertTrue(validateGel(valid).isEmpty())
    }

    @Test
    fun gel_percentZeroIsError() = assertGelError(valid.copy(percent = 0.0), "percent")

    @Test
    fun gel_percentNegativeIsError() = assertGelError(valid.copy(percent = -5.0), "percent")

    @Test
    fun gel_nGelsZeroIsError() = assertGelError(valid.copy(nGels = 0), "nGels")

    @Test
    fun gel_nGelsNegativeIsError() = assertGelError(valid.copy(nGels = -1), "nGels")

    @Test
    fun gel_volPerGelZeroIsError() = assertGelError(valid.copy(volPerGelMl = 0.0), "volPerGelMl")

    @Test
    fun gel_volPerGelNegativeIsError() = assertGelError(valid.copy(volPerGelMl = -1.0), "volPerGelMl")

    @Test
    fun gel_negativeOverageIsError() = assertGelError(valid.copy(overage = -0.1), "overage")

    @Test
    fun gel_zeroOverageIsValid() {
        assertTrue(validateGel(valid.copy(overage = 0.0)).isEmpty())
    }
}
