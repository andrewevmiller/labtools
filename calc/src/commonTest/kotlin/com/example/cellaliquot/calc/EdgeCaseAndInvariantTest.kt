package com.example.cellaliquot.calc

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Boundaries the acceptance table does not pin down. */
class BoundaryTest {
    private fun at(stockConc: Double) =
        AliquotInput(stockConc = stockConc, stockVolMl = 10.0, targetConc = 1e6, aliquotVolMl = 1.0, overage = 0.0)

    @Test fun exactlyTwoPercentAboveIsSplit() { assertIs<AliquotPlan.SplitOnly>(planAliquots(at(1.02e6))) }

    @Test fun exactlyTwoPercentBelowIsSplit() { assertIs<AliquotPlan.SplitOnly>(planAliquots(at(0.98e6))) }

    @Test fun justOverTwoPercentAboveIsDilute() { assertIs<AliquotPlan.Dilute>(planAliquots(at(1.0201e6))) }

    @Test fun justOverTwoPercentBelowIsConcentrate() { assertIs<AliquotPlan.Concentrate>(planAliquots(at(0.9799e6))) }

    @Test fun viabilityCanTipTheCase() {
        // 1.1e6 raw is Dilute; at 90 % viable it is 0.99e6, inside ±2 % → Split.
        assertIs<AliquotPlan.SplitOnly>(planAliquots(at(1.1e6).copy(viability = 0.9)))
    }

    @Test fun floorGuardKeepsWholeNumbers() {
        // 0.1 + 0.2 style error: 0.3 mL stock / 0.1 mL aliquots must give 3, not 2.
        val p = planAliquots(AliquotInput(1e6, 0.3, 1e6, 0.1, overage = 0.0))
        assertEquals(3, maxN(p))
        // 2.4e6 × 0.7 mL / 1e6 per 0.1 mL... must give 16 exactly.
        val d = planAliquots(AliquotInput(2.4e6, 0.7, 1e6, 0.1, overage = 0.0))
        assertEquals(16, maxN(d))
    }

    @Test fun requestingExactlyMaxSucceedsAndOneMoreIsInsufficient() {
        val base = AliquotInput(2.4e6, 10.0, 1e6, 1.0, overage = 0.05)
        val max = maxN(planAliquots(base))
        assertIs<AliquotPlan.Dilute>(planAliquots(base.copy(nRequested = max)))
        assertIs<AliquotPlan.Insufficient>(planAliquots(base.copy(nRequested = max + 1)))
    }

    @Test fun zeroOverageAndZeroSpinLossAreAllowed() {
        val p = planAliquots(AliquotInput(5e5, 20.0, 2e6, 0.5, overage = 0.0, spinLoss = 0.0))
        assertIs<AliquotPlan.Concentrate>(p)
        assertEquals(10, p.maxN) // 1e7 cells / 1e6 per aliquot, nothing lost
    }

    @Test fun oneHundredPercentViabilityMatchesNoViability() {
        val a = planAliquots(at(2.4e6))
        val b = planAliquots(at(2.4e6).copy(viability = 1.0))
        assertEquals(a, b)
    }
}

/** Case combinations the acceptance table does not cover. */
class CombinationTest {
    @Test fun viabilityWithConcentrate() {
        // 5e5 × 80 % = 4e5 effective; 20 mL → 8e6 viable; × 0.85 → 6.8e6 recoverable.
        val input = AliquotInput(5e5, 20.0, 2e6, 0.5, overage = 0.0, viability = 0.8, spinLoss = 0.15)
        val p = assertIs<AliquotPlan.Concentrate>(planAliquots(input))
        assertEquals(6, p.maxN)
        // Spin volume uses the effective concentration: 6e6 / 4e5 / 0.85.
        assertEquals(6e6 / 4e5 / 0.85, p.spinStockMl, absoluteTolerance = 1e-9)
        assertEquals(3.0, p.resuspendMl, absoluteTolerance = 1e-9)
    }

    @Test fun overageWithSplit() {
        val p = assertIs<AliquotPlan.SplitOnly>(planAliquots(AliquotInput(1e6, 5.0, 1e6, 1.0, overage = 0.05)))
        assertEquals(4, p.maxN) // floor(5 / 1.05) = 4
    }

    @Test fun overageWithConcentrate() {
        val input = AliquotInput(5e5, 20.0, 2e6, 0.5, nRequested = 7, overage = 0.05, spinLoss = 0.15)
        val p = assertIs<AliquotPlan.Concentrate>(planAliquots(input))
        assertEquals(8, p.maxN) // floor(8.5e6 / 1.05e6) = 8
        assertEquals(7 * 1e6 * 1.05 / 2e6, p.resuspendMl, absoluteTolerance = 1e-9)
    }

    @Test fun insufficientFromSplit() {
        val p = assertIs<AliquotPlan.Insufficient>(planAliquots(AliquotInput(1e6, 5.0, 1e6, 1.0, nRequested = 6, overage = 0.0)))
        assertEquals(5, p.maxN)
        assertEquals(1e6, p.shortfallCells, absoluteTolerance = 1.0)
    }

    @Test fun insufficientFromConcentrateUsesRecoverableCells() {
        val p = assertIs<AliquotPlan.Insufficient>(
            planAliquots(AliquotInput(5e5, 20.0, 2e6, 0.5, nRequested = 10, overage = 0.0, spinLoss = 0.15))
        )
        assertEquals(8, p.maxN)
        // 10 × 1e6 needed − 8.5e6 recoverable (not the 1e7 before spinning).
        assertEquals(1.5e6, p.shortfallCells, absoluteTolerance = 1.0)
    }
}

/** Properties that must hold for any valid input. Seeded, so failures reproduce. */
class InvariantTest {
    private val rng = Random(20261209)

    private fun randomInput(): AliquotInput {
        fun logUniform(lo: Double, hi: Double) = lo * kotlin.math.exp(rng.nextDouble() * kotlin.math.ln(hi / lo))
        return AliquotInput(
            stockConc = logUniform(1e4, 1e9),
            stockVolMl = logUniform(0.05, 100.0),
            targetConc = logUniform(1e4, 1e8),
            aliquotVolMl = logUniform(0.005, 5.0),
            overage = rng.nextDouble(0.0, 0.3),
            viability = if (rng.nextBoolean()) rng.nextDouble(0.3, 1.0) else null,
            spinLoss = rng.nextDouble(0.0, 0.5)
        )
    }

    private fun usableCells(i: AliquotInput, plan: AliquotPlan): Double {
        val available = i.stockConc * i.stockVolMl * (i.viability ?: 1.0)
        return if (plan is AliquotPlan.Concentrate) available * (1 - i.spinLoss) else available
    }

    @Test fun invariantsHoldForRandomInputs() {
        var checked = 0
        repeat(5000) {
            val input = randomInput()
            if (validate(input).isNotEmpty()) return@repeat
            val plan = planAliquots(input)
            val perAliquot = input.targetConc * input.aliquotVolMl * (1 + input.overage)
            checked++
            when (plan) {
                is AliquotPlan.Dilute -> {
                    assertEquals(plan.bulkTotalMl, plan.bulkStockMl + plan.bulkDiluentMl, absoluteTolerance = 1e-9 * (1 + plan.bulkTotalMl))
                    assertTrue(plan.bulkStockMl >= 0 && plan.bulkDiluentMl >= 0, "negative volume in $plan")
                    assertTrue(plan.bulkStockMl <= input.stockVolMl * (1 + 1e-9), "uses more stock than exists: $plan")
                    assertEquals(input.aliquotVolMl * 1000, plan.perTubeStockUl + plan.perTubeDiluentUl, absoluteTolerance = 1e-6)
                    if (plan.n > 0) {
                        val effective = effectiveStockConc(input)
                        assertEquals(input.targetConc, plan.bulkStockMl * effective / plan.bulkTotalMl, absoluteTolerance = input.targetConc * 1e-9)
                    }
                    assertTrue(plan.n <= plan.maxN)
                }
                is AliquotPlan.Concentrate -> {
                    val cellsNeeded = plan.n * perAliquot
                    assertEquals(cellsNeeded, plan.resuspendMl * input.targetConc, absoluteTolerance = cellsNeeded * 1e-9 + 1e-6)
                    assertTrue(plan.spinStockMl <= input.stockVolMl * (1 + 1e-6), "spins more than exists: $plan for $input")
                    assertTrue(plan.n <= plan.maxN)
                }
                is AliquotPlan.SplitOnly -> {
                    assertTrue(plan.n * input.aliquotVolMl * (1 + input.overage) <= input.stockVolMl * (1 + 1e-9))
                }
                is AliquotPlan.Insufficient -> error("no N was requested, so this cannot be Insufficient: $input")
            }
            // maxN is the largest count that fits: one more would need more than is usable.
            val maxN = maxN(plan)
            if (plan !is AliquotPlan.SplitOnly) {
                assertTrue((maxN + 1) * perAliquot > usableCells(input, plan) * (1 - 1e-9), "maxN too small for $input")
            }
        }
        assertTrue(checked > 1000, "too few valid random inputs: $checked")
    }

    @Test fun moreStockNeverLowersMaxN() {
        repeat(2000) {
            val input = randomInput()
            if (validate(input).isNotEmpty()) return@repeat
            val more = input.copy(stockVolMl = input.stockVolMl * 1.5)
            if (validate(more).isNotEmpty()) return@repeat
            assertTrue(maxN(planAliquots(more)) >= maxN(planAliquots(input)), "more stock lowered maxN for $input")
        }
    }

    @Test fun requestedNWithinMaxIsNeverInsufficient() {
        repeat(2000) {
            val input = randomInput()
            if (validate(input).isNotEmpty()) return@repeat
            val max = maxN(planAliquots(input))
            if (max < 1) return@repeat
            val n = 1 + rng.nextInt(max)
            val plan = planAliquots(input.copy(nRequested = n))
            assertTrue(plan !is AliquotPlan.Insufficient, "n=$n ≤ max=$max but got $plan")
        }
    }
}

/** Display rounding and formatting edges. */
class DisplayEdgeTest {
    @Test fun halvesRoundAwayFromZero() {
        assertEquals("0.13", fixed(0.125, 2))
        assertEquals("-0.13", fixed(-0.125, 2))
        assertEquals("3", fixed(2.5, 0))
        assertEquals("0.0", fixed(-0.04, 1)) // no "-0.0"
    }

    @Test fun scientificCarryRollsOver() {
        assertEquals("1.00 × 10⁷", formatCells(9.996e6))
        assertEquals("9.99 × 10⁶", formatCells(9.994e6))
        assertEquals("1.00 × 10⁰", formatCells(1.0))
        assertEquals("5.00 × 10⁻³", formatCells(0.005))
    }

    @Test fun largeAndSmallVolumes() {
        assertEquals("1000.00 mL", formatVolume(1000.0))
        assertEquals("1.00 mL", formatVolume(1.0))
        assertEquals("999.9 µL", formatVolume(0.99994))
        assertEquals("0.0 µL", formatVolume(0.00001))
        assertEquals("0.01 µL", formatVolume(0.00001, ulDecimals = 2))
    }

    @Test fun parsingEdges() {
        assertEquals(null, parseSci("1", "31"))
        assertEquals(null, parseSci("1", "-31"))
        assertEquals(1e30, parseSci("1", "30")!!, absoluteTolerance = 1e16)
        assertEquals(2.5e6, parseSci(" 2.5 ", " 6 ")!!, absoluteTolerance = 1e-6)
        assertEquals(null, parseDecimal("1.2.3"))
        assertEquals(null, parseDecimal("   "))
        assertEquals(null, parseDecimal("NaN"))
        assertEquals(null, parseDecimal("Infinity"))
    }

    @Test fun plainNumberDropsTrailingZeros() {
        assertEquals("1000", plainNumber(1000.0))
        assertEquals("0.25", plainNumber(0.25))
        assertEquals("0.000001", plainNumber(1e-6))
        assertEquals("0", plainNumber(1e-8))
    }

    @Test fun intermediateDilutionPicksSmallestWorkingFactor() {
        // 0.5 µL bulk stock, 2 µL minimum → needs ×4 → suggests 1:10 (and 5.0 µL of it).
        val w = intermediateDilutionWarning(bulkStockUl = 0.5, minPipetteUl = 2.0, dilutionFactor = 1000.0)
        assertTrue("1:10 intermediate" in w && "5.0 µL" in w, w)
        // 0.01 µL → needs ×200 → 1:1000.
        val w2 = intermediateDilutionWarning(bulkStockUl = 0.01, minPipetteUl = 2.0, dilutionFactor = 1e5)
        assertTrue("1:1000 intermediate" in w2, w2)
    }
}
