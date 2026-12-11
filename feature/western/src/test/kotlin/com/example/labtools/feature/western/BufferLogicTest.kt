package com.example.labtools.feature.western

import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.core.ui.QuantityEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure buffer logic: spec §3.5 W9 and W10 through the editor model, plus input errors. */
class BufferLogicTest {

    private fun molar(i: Long, name: String, value: String, mw: String) = ComponentDraft(
        key = i, kind = ComponentKind.MOLAR, name = name,
        molar = QuantityEntry(value, ConcUnit.MM), mw = mw,
    )

    private fun runningBuffer(): List<ComponentDraft> = listOf(
        molar(1, "Tris", "25", "121.14"),
        molar(2, "Glycine", "192", "75.07"),
        ComponentDraft(key = 3, kind = ComponentKind.PERCENT_WV, name = "SDS", pct = "0.1"),
    )

    private fun tbst(): List<ComponentDraft> = listOf(
        ComponentDraft(key = 1, kind = ComponentKind.STOCK, name = "10× TBS", stockX = "10", finalX = "1"),
        ComponentDraft(key = 2, kind = ComponentKind.PERCENT_VV, name = "Tween-20", pct = "0.1"),
    )

    private fun oneLitre() = QuantityEntry("1", VolumeUnit.L)

    @Test
    fun W9_runningBuffer1L_tris3029g_glycine14413g_sds1000g() {
        val ev = evaluateBuffer(runningBuffer(), "1× running buffer", oneLitre(), "1")
        assertTrue(ev.recipeErrors.toString(), ev.recipeErrors.isEmpty())
        val scaled = checkNotNull(ev.scaled)
        assertEquals("3.029 g", grams(checkNotNull(scaled.components[0].grams)))
        assertEquals("14.413 g", grams(checkNotNull(scaled.components[1].grams)))
        assertEquals("1.000 g", grams(checkNotNull(scaled.components[2].grams)))
        assertEquals(1000.0, scaled.waterMl, 1e-9)
        assertTrue(scaled.warnings.isEmpty())
    }

    @Test
    fun W10_tbst1L_is100mLTenTimesTBS_plus1mLTween_plus899mLWater() {
        val ev = evaluateBuffer(tbst(), "1× TBST", oneLitre(), "1")
        assertTrue(ev.recipeErrors.toString(), ev.recipeErrors.isEmpty())
        val scaled = checkNotNull(ev.scaled)
        assertEquals("100 mL", recipeMillilitres(checkNotNull(scaled.components[0].ml)))
        assertEquals("1.0 mL", recipeMillilitres(checkNotNull(scaled.components[1].ml)))
        assertEquals("899 mL", recipeMillilitres(scaled.waterMl))
    }

    @Test
    fun concentrationFactorMultipliesEveryAmount() {
        // 2× TBST: each amount doubles, so 200 mL of 10× TBS would be needed for a 2× 1 L stock.
        val ev = evaluateBuffer(tbst(), "TBST 2x", oneLitre(), "2")
        val scaled = checkNotNull(ev.scaled)
        assertEquals(200.0, checkNotNull(scaled.components[0].ml), 1e-9)
        assertEquals(2.0, checkNotNull(scaled.components[1].ml), 1e-9)
        assertEquals(798.0, scaled.waterMl, 1e-9)
    }

    @Test
    fun liquidsLargerThanTheFinalVolumeGiveANegativeWaterWarning() {
        val drafts = listOf(ComponentDraft(key = 1, kind = ComponentKind.PERCENT_VV, name = "Glycerol", pct = "150"))
        val scaled = checkNotNull(evaluateBuffer(drafts, "Too much", oneLitre(), "1").scaled)
        assertTrue(scaled.waterMl < 0.0)
        assertEquals(listOf("The liquid components exceed the final volume (water < 0)."), scaled.warnings)
    }

    @Test
    fun emptyRecipeIsAnError() {
        val ev = evaluateBuffer(emptyList(), "Empty", oneLitre(), "1")
        assertEquals(listOf("Add at least one component."), ev.recipeErrors)
        assertNull(ev.scaled)
    }

    @Test
    fun unreadableComponentNumbersNameTheComponent() {
        val drafts = listOf(molar(1, "Tris", "25", "abc"))
        val ev = evaluateBuffer(drafts, "Bad", oneLitre(), "1")
        assertNull(ev.recipe)
        assertEquals(listOf("Tris: enter the concentration and the molecular weight."), ev.recipeErrors)
        assertNull(ev.scaled)
    }

    @Test
    fun unnamedComponentIsAnError() {
        val ev = evaluateBuffer(listOf(molar(1, "", "25", "121.14")), "Unnamed", oneLitre(), "1")
        assertTrue(ev.recipeErrors.contains("Name every component."))
    }

    @Test
    fun nonPositiveConcentrationIsAValidationError() {
        val ev = evaluateBuffer(listOf(molar(1, "Tris", "0", "121.14")), "Zero", oneLitre(), "1")
        assertEquals(listOf("Tris: concentration must be greater than 0."), ev.recipeErrors)
    }

    @Test
    fun finalVolumeAndFactorAreCheckedBeforeScaling() {
        val blankVol = evaluateBuffer(tbst(), "x", QuantityEntry("", VolumeUnit.ML), "1")
        assertEquals(listOf("Enter the final volume."), blankVol.scaleErrors)
        val badN = evaluateBuffer(tbst(), "x", oneLitre(), "0")
        assertEquals(listOf("Concentration (n×) must be greater than 0."), badN.scaleErrors)
        assertNull(badN.scaled)
    }

    @Test
    fun finalVolumeUnitIsConvertedToMl() {
        val scaled = checkNotNull(evaluateBuffer(tbst(), "x", QuantityEntry("500", VolumeUnit.ML), "1").scaled)
        assertEquals(500.0, scaled.finalVolMl, 1e-9)
        assertEquals("50.0 mL", recipeMillilitres(checkNotNull(scaled.components[0].ml)))
    }

    @Test
    fun protocolWeighsSolidsAndMeasuresLiquids() {
        val scaled = checkNotNull(evaluateBuffer(tbst(), "TBST", oneLitre(), "1").scaled)
        val steps = bufferProtocol(scaled, 1.0).map { it.text }
        assertEquals("Measure 100 mL of 10× TBS.", steps[0])
        assertEquals("Measure 1.0 mL of Tween-20.", steps[1])
        assertTrue(steps.last(), steps.last().contains("Add water to bring the volume to 1000 mL: 899 mL of water."))
    }
}
