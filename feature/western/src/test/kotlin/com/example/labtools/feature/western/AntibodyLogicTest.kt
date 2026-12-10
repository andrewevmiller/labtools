package com.example.labtools.feature.western

import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.western.BlockingAgent
import com.example.labtools.core.ui.QuantityEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure antibody logic: spec §3.5 W5, W6, W7, W8 through the form, plus input errors. */
class AntibodyLogicTest {

    private fun ratioForm(ratio: String, volume: String, unit: VolumeUnit = VolumeUnit.ML, blocking: String = "") =
        AntibodyForm(
            kind = DilutionKind.RATIO,
            ratio = ratio,
            volume = QuantityEntry(volume, unit),
            blockingPct = blocking,
        )

    @Test
    fun W5_ratio1to1000_in10mL_is10uL_plus9990mL() {
        val ev = evaluateAntibody(ratioForm("1000", "10"), minPipetteUl = 2.0)
        val plan = checkNotNull(ev.plan)
        assertEquals(10.0, plan!!.antibodyUl, 1e-9)
        assertEquals(9.990, plan.diluentMl, 1e-9)
        assertNull(plan.intermediate)
        assertNull(ev.raised)
        assertEquals("10.0 µL", microlitres(plan.antibodyUl))
        assertEquals("9.990 mL", millilitres(plan.diluentMl))
        assertTrue(plan.warnings.isEmpty())
    }

    @Test
    fun W6_ratio1to5000_in5mL_offersPreDilutionAndRaisedTotal() {
        val ev = evaluateAntibody(ratioForm("5000", "5"), minPipetteUl = 2.0)
        val plan = checkNotNull(ev.plan)!!
        assertEquals(1.0, plan.antibodyUl, 1e-9)
        val inter = checkNotNull(plan.intermediate)!!
        assertEquals(10, inter.factor)
        assertEquals(10.0, inter.stockUl, 1e-9)
        assertEquals(90.0, inter.diluentUl, 1e-9)
        assertEquals(10.0, inter.transferUl, 1e-9)
        assertEquals(4.990, plan.finalDiluentMl!!, 1e-9)
        assertEquals(10.0, checkNotNull(plan.raisedTotalMl), 1e-9)
        val raised = checkNotNull(ev.raised)!!
        assertEquals(10.0, raised.totalMl, 1e-9)
        assertEquals(2.0, raised.antibodyUl, 1e-9)
        assertEquals(9.998, raised.diluentMl, 1e-9)
        assertEquals("10.000 mL", millilitres(raised.totalMl))
        assertTrue(plan.warnings.any { it.startsWith("Antibody volume is below the minimum pipette volume") })
    }

    @Test
    fun W7_concentration_1mgPerMl_to_0p5ugPerMl_in10mL_is5uL() {
        val form = AntibodyForm(
            kind = DilutionKind.CONCENTRATION,
            stock = QuantityEntry("1", ConcUnit.MG_PER_ML),
            target = QuantityEntry("0.5", ConcUnit.UG_PER_ML),
            volume = QuantityEntry("10", VolumeUnit.ML),
        )
        val plan = checkNotNull(evaluateAntibody(form, 2.0).plan)!!
        assertEquals(5.0, plan.antibodyUl, 1e-9)
        assertEquals("5.0 µL", microlitres(plan.antibodyUl))
    }

    @Test
    fun W7_concentration_unitsAreConvertedBeforeTheMath() {
        // 1000 µg/mL stock is 1 mg/mL: the same answer as W7.
        val form = AntibodyForm(
            kind = DilutionKind.CONCENTRATION,
            stock = QuantityEntry("1000", ConcUnit.UG_PER_ML),
            target = QuantityEntry("500", ConcUnit.NG_PER_ML),
            volume = QuantityEntry("10", VolumeUnit.ML),
        )
        val plan = checkNotNull(evaluateAntibody(form, 2.0).plan)!!
        assertEquals(5.0, plan.antibodyUl, 1e-9)
    }

    @Test
    fun W8_fivePercentMilk_in20mL_is_1g() {
        val ev = evaluateAntibody(ratioForm("1000", "20", blocking = "5"), 2.0)
        val plan = checkNotNull(ev.plan)!!
        assertEquals(1.0, plan.blockingAgentG!!, 1e-9)
        assertEquals("1.000 g", grams(plan.blockingAgentG!!))
    }

    @Test
    fun blankBlocking_meansNoBlockingAgent() {
        val plan = checkNotNull(evaluateAntibody(ratioForm("1000", "20", blocking = " "), 2.0).plan)!!
        assertNull(plan.blockingAgentG)
    }

    @Test
    fun unitsOfVolumeAreConvertedToMl() {
        val plan = checkNotNull(evaluateAntibody(ratioForm("1000", "10000", VolumeUnit.UL), 2.0).plan)!!
        assertEquals(10.0, plan.totalMl, 1e-9)
    }

    @Test
    fun unreadableNumbersGiveAnErrorOnTheirField() {
        val ev = evaluateAntibody(ratioForm("1,2.3", "10"), 2.0)
        assertNull(ev.plan)
        assertEquals("Enter a number.", ev.errors[AntibodyField.RATIO])
        val vol = evaluateAntibody(ratioForm("1000", "abc"), 2.0)
        assertEquals("Enter a number.", vol.errors[AntibodyField.VOLUME])
        val blocking = evaluateAntibody(ratioForm("1000", "10", blocking = "x"), 2.0)
        assertEquals("Enter a number.", blocking.errors[AntibodyField.BLOCKING])
    }

    @Test
    fun membranesMustBeWholeNumbersOfOneOrMore() {
        val frac = AntibodyForm(membranes = "1.5", volume = QuantityEntry("10", VolumeUnit.ML))
        assertEquals("Enter a whole number, 1 or more.", evaluateAntibody(frac, 2.0).errors[AntibodyField.MEMBRANES])
        val zero = AntibodyForm(membranes = "0", volume = QuantityEntry("10", VolumeUnit.ML))
        checkNotNull(evaluateAntibody(zero, 2.0).errors[AntibodyField.MEMBRANES])
    }

    @Test
    fun ratioBelowOneIsAValidationErrorOnRatio() {
        val ev = evaluateAntibody(ratioForm("0.5", "10"), 2.0)
        assertNull(ev.plan)
        assertTrue(ev.errors.getValue(AntibodyField.RATIO).contains("at least 1"))
    }

    @Test
    fun targetAboveStockIsAValidationErrorOnTarget() {
        val form = AntibodyForm(
            kind = DilutionKind.CONCENTRATION,
            stock = QuantityEntry("1", ConcUnit.MG_PER_ML),
            target = QuantityEntry("2000", ConcUnit.UG_PER_ML),
            volume = QuantityEntry("10", VolumeUnit.ML),
        )
        checkNotNull(evaluateAntibody(form, 2.0).errors[AntibodyField.TARGET])
    }

    @Test
    fun secondWarningWhenEvenTheFullPreDilutionIsBelowTheMinimum() {
        // 1:1000000 in 1 mL: antibody 0.001 µL, pre-dilution 1:1000 transfers 1 µL (< 2 µL).
        val plan = checkNotNull(evaluateAntibody(ratioForm("1000000", "1"), 2.0).plan)!!
        assertEquals(2, plan.warnings.size)
        assertTrue(plan.warnings[1].startsWith("Even a 1:1000 pre-dilution"))
    }

    @Test
    fun protocolsCarryTheNumbersOfThePlan() {
        val ev = evaluateAntibody(ratioForm("5000", "5", blocking = "5"), 2.0)
        val plan = checkNotNull(ev.plan)!!
        val input = checkNotNull(ev.input)!!
        val option = preDiluteProtocol(plan, input).joinToString(" ") { it.text }
        assertTrue(option, option.contains("Pre-dilute: add 10.0 µL of antibody to 90.0 µL of buffer (1:10)."))
        assertTrue(option, option.contains("Add 10.0 µL of the pre-dilution to 4.990 mL of buffer."))
        val raised = raisedProtocol(checkNotNull(ev.raised), input).joinToString(" ") { it.text }
        assertTrue(raised, raised.contains("Add 2.0 µL of antibody to 9.998 mL of buffer."))
        assertTrue(raised, raised.contains("weigh 0.500 g of milk"))
        val direct = directProtocol(checkNotNull(evaluateAntibody(ratioForm("1000", "10"), 2.0).plan)!!,
            checkNotNull(evaluateAntibody(ratioForm("1000", "10"), 2.0).input)!!)
        assertEquals(2, direct.size)
    }

    @Test
    fun blockingAgentLabelsAreMilkAndBsa() {
        assertEquals("milk", BlockingAgent.MILK.label)
        assertEquals("BSA", BlockingAgent.BSA.label)
        assertFalse(evaluateAntibody(ratioForm("1000", "10"), 2.0).errors.isNotEmpty())
    }
}
