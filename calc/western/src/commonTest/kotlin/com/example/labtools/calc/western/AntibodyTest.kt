package com.example.labtools.calc.western

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Spec §3.3 antibody dilution (with §0.4 intermediate); §3.5 rows W5–W8. */
class AntibodyTest {

    // -----------------------------------------------------------------------
    // Spec rows
    // -----------------------------------------------------------------------

    @Test
    fun W5_ratio1to1000In10Ml() {
        val p = planAntibody(AntibodyInput(mode = AntibodyMode.Ratio(1000.0), volPerMembraneMl = 10.0))
        assertEquals(10.0, p.totalMl, 0.0005)
        assertEquals(10.0, p.antibodyUl, 0.05)       // "10.0 µL"
        assertEquals(9.990, p.diluentMl, 0.0005)     // "9.990 mL"
        assertNull(p.intermediate)
        assertNull(p.raisedTotalMl)
    }

    @Test
    fun W6_ratio1to5000In5MlMinPipette2_intermediateOrRaiseVolume() {
        val p = planAntibody(
            AntibodyInput(mode = AntibodyMode.Ratio(5000.0), volPerMembraneMl = 5.0, minPipetteUl = 2.0)
        )
        assertEquals(5.0, p.totalMl, 0.0005)
        assertEquals(1.0, p.antibodyUl, 0.05)        // "1.0 µL"

        // Option 1: 1:10 pre-dilution (10 µL Ab + 90 µL diluent), then 10 µL of it + 4.990 mL.
        val i = assertNotNull(p.intermediate)
        assertEquals(10, i.factor)
        assertEquals(10.0, i.stockUl, 0.05)
        assertEquals(90.0, i.diluentUl, 0.05)
        assertEquals(10.0, i.transferUl, 0.05)
        assertEquals(4.990, assertNotNull(p.finalDiluentMl), 0.0005)

        // Option 2: raise the total volume to 10 mL (2 µL antibody).
        assertEquals(10.0, assertNotNull(p.raisedTotalMl), 0.05)
    }

    @Test
    fun W7_concentration1MgPerMlTo0_5UgPerMlIn10Ml() {
        val p = planAntibody(
            AntibodyInput(
                mode = AntibodyMode.Concentration(stockMgPerMl = 1.0, targetUgPerMl = 0.5),
                volPerMembraneMl = 10.0
            )
        )
        assertEquals(5.0, p.antibodyUl, 0.05)        // "5.0 µL"
        assertEquals(10.0 - 0.005, p.diluentMl, 1e-9)
        assertNull(p.intermediate)
    }

    @Test
    fun W8_fivePercentMilkIn20Ml() {
        val p = planAntibody(
            AntibodyInput(
                mode = AntibodyMode.Ratio(1000.0),
                volPerMembraneMl = 20.0,
                blockingPct = 5.0,
                blockingAgent = BlockingAgent.MILK
            )
        )
        assertEquals(1.00, assertNotNull(p.blockingAgentG), 0.005)   // "1.00 g"
    }

    // -----------------------------------------------------------------------
    // Other cases
    // -----------------------------------------------------------------------

    @Test
    fun antibody_concentrationModeWithSeveralMembranes() {
        // 3 × 5 mL = 15 mL at 1 µg/mL from 2 mg/mL: 15 µg / 2 µg/µL = 7.5 µL.
        val p = planAntibody(
            AntibodyInput(
                mode = AntibodyMode.Concentration(stockMgPerMl = 2.0, targetUgPerMl = 1.0),
                nMembranes = 3,
                volPerMembraneMl = 5.0
            )
        )
        assertEquals(15.0, p.totalMl, 1e-9)
        assertEquals(7.5, p.antibodyUl, 1e-9)
        assertEquals(15.0 - 0.0075, p.diluentMl, 1e-9)
        assertNull(p.intermediate)
        assertNull(p.raisedTotalMl)
    }

    @Test
    fun antibody_ratioModeWithSeveralMembranes() {
        // 4 × 2.5 mL = 10 mL at 1:2000 = 5 µL.
        val p = planAntibody(
            AntibodyInput(mode = AntibodyMode.Ratio(2000.0), nMembranes = 4, volPerMembraneMl = 2.5)
        )
        assertEquals(10.0, p.totalMl, 1e-9)
        assertEquals(5.0, p.antibodyUl, 1e-9)
    }

    @Test
    fun antibody_blockingGramsForMilkUsesTotalVolume() {
        // 2 × 10 mL at 5 % milk = 1.0 g.
        val p = planAntibody(
            AntibodyInput(
                mode = AntibodyMode.Ratio(1000.0),
                nMembranes = 2,
                volPerMembraneMl = 10.0,
                blockingPct = 5.0,
                blockingAgent = BlockingAgent.MILK
            )
        )
        assertEquals(1.0, assertNotNull(p.blockingAgentG), 1e-9)
    }

    @Test
    fun antibody_blockingGramsForBsa() {
        // 3 % BSA in 15 mL = 0.45 g.
        val p = planAntibody(
            AntibodyInput(
                mode = AntibodyMode.Ratio(1000.0),
                volPerMembraneMl = 15.0,
                blockingPct = 3.0,
                blockingAgent = BlockingAgent.BSA
            )
        )
        assertEquals(0.45, assertNotNull(p.blockingAgentG), 1e-9)
    }

    @Test
    fun antibody_noBlockingAgentGivesNullGrams() {
        val p = planAntibody(AntibodyInput(mode = AntibodyMode.Ratio(1000.0), volPerMembraneMl = 10.0))
        assertNull(p.blockingAgentG)
    }

    @Test
    fun antibody_noIntermediateOrRaisedVolumeWhenAboveMinPipette() {
        // 1:500 in 10 mL = 20 µL, well above 2 µL.
        val p = planAntibody(AntibodyInput(mode = AntibodyMode.Ratio(500.0), volPerMembraneMl = 10.0))
        assertEquals(20.0, p.antibodyUl, 1e-9)
        assertNull(p.intermediate)
        assertNull(p.finalDiluentMl)
        assertNull(p.raisedTotalMl)
    }

    @Test
    fun antibody_concentrationModeBelowMinPipetteOffersBothOptions() {
        // 0.1 µg/mL from 1 mg/mL in 10 mL = 1.0 µL < 2 µL.
        // Raised total: 2 µL × 1000 µg/mL / 0.1 µg/mL = 20 mL.
        val p = planAntibody(
            AntibodyInput(
                mode = AntibodyMode.Concentration(stockMgPerMl = 1.0, targetUgPerMl = 0.1),
                volPerMembraneMl = 10.0,
                minPipetteUl = 2.0
            )
        )
        assertEquals(1.0, p.antibodyUl, 1e-9)
        val i = assertNotNull(p.intermediate)
        assertEquals(10, i.factor)
        assertEquals(10.0, i.transferUl, 1e-9)
        assertEquals(10.0 - 0.010, assertNotNull(p.finalDiluentMl), 1e-9)
        assertEquals(20.0, assertNotNull(p.raisedTotalMl), 1e-9)
    }

    // -----------------------------------------------------------------------
    // Validation
    // -----------------------------------------------------------------------
    // Field names for values inside AntibodyMode use the mode's own property
    // name (n, stockMgPerMl, targetUgPerMl): see docs/QUESTIONS.md Q14.

    private val valid = AntibodyInput(
        mode = AntibodyMode.Ratio(1000.0),
        nMembranes = 1,
        volPerMembraneMl = 10.0,
        blockingPct = 5.0
    )

    private fun assertAbError(input: AntibodyInput, field: String) {
        val errors = validateAntibody(input)
        assertTrue(errors.any { it.field == field }, "expected FieldError on $field, got $errors")
        assertFailsWith<IllegalArgumentException> { planAntibody(input) }
    }

    @Test
    fun antibody_validInputHasNoErrors() {
        assertTrue(validateAntibody(valid).isEmpty())
        assertTrue(
            validateAntibody(
                valid.copy(mode = AntibodyMode.Concentration(1.0, 0.5), blockingPct = null)
            ).isEmpty()
        )
    }

    @Test
    fun antibody_nMembranesZeroIsError() = assertAbError(valid.copy(nMembranes = 0), "nMembranes")

    @Test
    fun antibody_volPerMembraneZeroIsError() =
        assertAbError(valid.copy(volPerMembraneMl = 0.0), "volPerMembraneMl")

    @Test
    fun antibody_volPerMembraneNegativeIsError() =
        assertAbError(valid.copy(volPerMembraneMl = -1.0), "volPerMembraneMl")

    @Test
    fun antibody_blockingPctZeroIsError() = assertAbError(valid.copy(blockingPct = 0.0), "blockingPct")

    @Test
    fun antibody_blockingPctNegativeIsError() = assertAbError(valid.copy(blockingPct = -5.0), "blockingPct")

    @Test
    fun antibody_minPipetteZeroIsError() = assertAbError(valid.copy(minPipetteUl = 0.0), "minPipetteUl")

    @Test
    fun antibody_ratioZeroIsError() = assertAbError(valid.copy(mode = AntibodyMode.Ratio(0.0)), "n")

    @Test
    fun antibody_ratioNegativeIsError() = assertAbError(valid.copy(mode = AntibodyMode.Ratio(-100.0)), "n")

    @Test
    fun antibody_stockConcentrationZeroIsError() =
        assertAbError(valid.copy(mode = AntibodyMode.Concentration(0.0, 0.5)), "stockMgPerMl")

    @Test
    fun antibody_targetConcentrationZeroIsError() =
        assertAbError(valid.copy(mode = AntibodyMode.Concentration(1.0, 0.0)), "targetUgPerMl")

    @Test
    fun antibody_targetConcentrationNegativeIsError() =
        assertAbError(valid.copy(mode = AntibodyMode.Concentration(1.0, -0.5)), "targetUgPerMl")

    // Ratio 0 < n ≤ 1 (and target > stock) is not tested: unspecified, see QUESTIONS.md Q15.
}
