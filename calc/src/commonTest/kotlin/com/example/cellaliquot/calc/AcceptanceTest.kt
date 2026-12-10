package com.example.cellaliquot.calc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The acceptance table from section 8 of the build spec. */
class AcceptanceTest {

    // Tolerances from the spec: volumes ±0.01 mL / ±0.1 µL; counts exact.
    private val ML = 0.01
    private val UL = 0.1

    private val base = AliquotInput(stockConc = 2.4e6, stockVolMl = 10.0, targetConc = 1e6, aliquotVolMl = 1.0, overage = 0.0)

    private inline fun <reified T : AliquotPlan> planAs(input: AliquotInput): T {
        val plan = planAliquots(input)
        assertTrue(plan is T, "Expected ${T::class.simpleName} but got $plan")
        return plan as T
    }

    @Test fun case1DiluteMaxAliquotsNoOverage() {
        val p = planAs<AliquotPlan.Dilute>(base)
        assertEquals(24, p.maxN)
        assertEquals(24, p.n)
        assertEquals(10.00, p.bulkStockMl, absoluteTolerance = ML)
        assertEquals(14.00, p.bulkDiluentMl, absoluteTolerance = ML)
        assertEquals(24.00, p.bulkTotalMl, absoluteTolerance = ML)
        assertEquals(416.7, p.perTubeStockUl, absoluteTolerance = UL)
        assertEquals(583.3, p.perTubeDiluentUl, absoluteTolerance = UL)
        assertEquals(2.4, p.dilutionFactor, absoluteTolerance = 1e-9)
        assertTrue(p.warnings.isEmpty())
    }

    @Test fun case2DiluteWith5PercentOverageFloorsMax() {
        val p = planAs<AliquotPlan.Dilute>(base.copy(overage = 0.05))
        assertEquals(22, p.maxN) // floor(22.857)
    }

    @Test fun case3Dilute20Requested5PercentOverage() {
        val p = planAs<AliquotPlan.Dilute>(base.copy(nRequested = 20, overage = 0.05))
        assertEquals(20, p.n)
        assertEquals(21.00, p.bulkTotalMl, absoluteTolerance = ML)
        assertEquals(8.75, p.bulkStockMl, absoluteTolerance = ML)
        assertEquals(12.25, p.bulkDiluentMl, absoluteTolerance = ML)
    }

    @Test fun case4SplitOnly() {
        val p = planAs<AliquotPlan.SplitOnly>(
            AliquotInput(stockConc = 1e6, stockVolMl = 5.0, targetConc = 1e6, aliquotVolMl = 1.0, overage = 0.0)
        )
        assertEquals(5, p.maxN)
        assertEquals(5, p.n)
    }

    @Test fun case5ConcentrateWith15PercentSpinLoss() {
        val input = AliquotInput(
            stockConc = 5e5, stockVolMl = 20.0, targetConc = 2e6, aliquotVolMl = 0.5,
            overage = 0.0, spinLoss = 0.15
        )
        val max = planAs<AliquotPlan.Concentrate>(input)
        assertEquals(8, max.maxN)

        val p = planAs<AliquotPlan.Concentrate>(input.copy(nRequested = 8))
        assertEquals(8, p.n)
        assertEquals(18.82, p.spinStockMl, absoluteTolerance = ML)
        assertEquals(4.00, p.resuspendMl, absoluteTolerance = ML)
        assertTrue(p.warnings.any { it.contains("15% cell loss") && it.contains("Recount") })
    }

    @Test fun case6InsufficientWhenMoreRequestedThanPossible() {
        val p = planAs<AliquotPlan.Insufficient>(base.copy(nRequested = 30))
        assertEquals(30, p.requestedN)
        assertEquals(24, p.maxN)
        assertEquals(6.0e6, p.shortfallCells, absoluteTolerance = 1.0)
    }

    @Test fun case7ViabilityLowersEffectiveConcentration() {
        val input = base.copy(viability = 0.90)
        assertEquals(2.16e6, effectiveStockConc(input), absoluteTolerance = 1.0)
        val p = planAs<AliquotPlan.Dilute>(input)
        assertEquals(21, p.maxN)
    }

    @Test fun case8TinyPerTubeVolumeWarnsAboutPipetting() {
        val p = planAs<AliquotPlan.Dilute>(
            AliquotInput(stockConc = 1e8, stockVolMl = 1.0, targetConc = 1e5, aliquotVolMl = 1.0, nRequested = 10, overage = 0.0)
        )
        assertEquals(1.0, p.perTubeStockUl, absoluteTolerance = UL)
        assertTrue(p.warnings.contains(PER_TUBE_TOO_SMALL))
    }

    @Test fun case9ZeroOrNegativeConcentrationIsAValidationErrorWithNoPlan() {
        listOf(
            base.copy(stockConc = 0.0),
            base.copy(stockConc = -1e6),
            base.copy(targetConc = 0.0),
            base.copy(targetConc = -5.0)
        ).forEach { bad ->
            val errors = validate(bad)
            assertFalse(errors.isEmpty(), "Expected errors for $bad")
            assertFailsWith<IllegalArgumentException> { planAliquots(bad) }
        }
        assertEquals(listOf(ValidationError.StockConc), validate(base.copy(stockConc = 0.0)))
        assertEquals(listOf(ValidationError.TargetConc), validate(base.copy(targetConc = -5.0)))
    }

    @Test fun case10Within2PercentCountsAsSplitNotDilute() {
        val p = planAliquots(base.copy(stockConc = 1.01e6, targetConc = 1e6))
        assertTrue(p is AliquotPlan.SplitOnly, "Expected SplitOnly but got $p")
    }

    @Test fun roundTripBulkMixLandsOnTheTargetConcentration() {
        listOf(
            base,
            base.copy(overage = 0.05),
            base.copy(nRequested = 20, overage = 0.05),
            base.copy(viability = 0.9),
            AliquotInput(stockConc = 1e8, stockVolMl = 1.0, targetConc = 1e5, aliquotVolMl = 1.0, nRequested = 10)
        ).forEach { input ->
            val p = planAs<AliquotPlan.Dilute>(input)
            val effectiveCs = effectiveStockConc(input)
            val finalConc = p.bulkStockMl * effectiveCs / p.bulkTotalMl
            assertEquals(input.targetConc, finalConc, absoluteTolerance = input.targetConc * 1e-9)
            // Without viability, effective Cs is Cs: the spec's literal form.
            if (input.viability == null) {
                assertEquals(input.targetConc, p.bulkStockMl * input.stockConc / p.bulkTotalMl, absoluteTolerance = input.targetConc * 1e-9)
            }
        }
    }
}
