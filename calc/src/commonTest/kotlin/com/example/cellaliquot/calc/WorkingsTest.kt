package com.example.cellaliquot.calc

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "Show the math": the working must read the same answers the protocol shows. */
class WorkingsTest {
    private val opts = DisplayOptions()
    private val case1 = AliquotInput(stockConc = 2.4e6, stockVolMl = 10.0, targetConc = 1e6, aliquotVolMl = 1.0, overage = 0.05)

    private fun List<WorkingStep>.step(title: String): WorkingStep =
        assertNotNull(firstOrNull { it.title == title }, "no step \"$title\" in ${map { it.title }}")

    @Test fun diluteWalksThroughEveryQuantityInOrder() {
        val plan = assertIs<AliquotPlan.Dilute>(planAliquots(case1))
        val steps = workingSteps(plan, case1, opts)
        assertEquals(
            listOf(
                "Cells in the stock", "Cells per aliquot", "Most aliquots possible", "Dilution factor",
                "Total volume to mix", "Stock to add (C₁V₁ = C₂V₂)", "Medium to add", "Per tube, mixed one at a time", "Check"
            ),
            steps.map { it.title }
        )
        assertEquals("2.40 × 10⁷ cells", steps.step("Cells in the stock").result)
        assertEquals("1.00 × 10⁶ cells", steps.step("Cells per aliquot").result)
        val max = steps.step("Most aliquots possible")
        assertEquals("2.40 × 10⁷ ÷ (1.00 × 10⁶ × 1.05) = 22.85", max.substitution)
        assertEquals("22 aliquots", max.result)
        assertEquals("2.4×", steps.step("Dilution factor").result)
        assertEquals("22 × 1.00 mL × 1.05", steps.step("Total volume to mix").substitution)
        assertEquals("23.10 mL", steps.step("Total volume to mix").result)
        assertEquals("9.63 mL", steps.step("Stock to add (C₁V₁ = C₂V₂)").result)
        assertEquals("13.48 mL", steps.step("Medium to add").result)
        assertEquals("416.7 µL stock + 583.3 µL medium", steps.step("Per tube, mixed one at a time").result)
        assertEquals("1.00 × 10⁶ cells/mL", steps.step("Check").result)
        assertEquals("Matches the target concentration.", steps.step("Check").note)
    }

    @Test fun diluteAnswersAreTheProtocolFigures() {
        val input = case1.copy(nRequested = 20, overage = 0.1)
        val plan = assertIs<AliquotPlan.Dilute>(planAliquots(input))
        val steps = workingSteps(plan, input, opts)
        assertEquals(opts.vol(plan.bulkTotalMl), steps.step("Total volume to mix").result)
        assertEquals(opts.vol(plan.bulkStockMl), steps.step("Stock to add (C₁V₁ = C₂V₂)").result)
        assertEquals(opts.vol(plan.bulkDiluentMl), steps.step("Medium to add").result)
        assertEquals("20 ≤ ${plan.maxN}", steps.step("Aliquots to make").substitution)
        assertEquals("20 aliquots", steps.step("Aliquots to make").result)
    }

    @Test fun noOverageDropsTheOverageTerm() {
        val input = case1.copy(overage = 0.0)
        val steps = workingSteps(planAliquots(input), input, opts)
        assertEquals("cells in the stock ÷ cells per aliquot", steps.step("Most aliquots possible").formula)
        assertEquals("2.40 × 10⁷ ÷ 1.00 × 10⁶ = 24.00", steps.step("Most aliquots possible").substitution)
        assertEquals("24 × 1.00 mL", steps.step("Total volume to mix").substitution)
    }

    @Test fun viabilityComesFirstAndFeedsTheRest() {
        val input = case1.copy(viability = 0.8)
        val plan = assertIs<AliquotPlan.Dilute>(planAliquots(input))
        val steps = workingSteps(plan, input, opts)
        assertEquals("Live-cell stock concentration", steps.first().title)
        assertEquals("2.40 × 10⁶ cells/mL × 80%", steps.first().substitution)
        assertEquals("1.92 × 10⁶ cells/mL", steps.first().result)
        assertTrue(steps.step("Cells in the stock").substitution.startsWith("1.92 × 10⁶ cells/mL"))
        assertEquals(opts.vol(plan.bulkStockMl), steps.step("Stock to add (C₁V₁ = C₂V₂)").result)
    }

    @Test fun noViabilityStepWithoutViability() {
        val steps = workingSteps(planAliquots(case1), case1, opts)
        assertTrue(steps.none { it.title == "Live-cell stock concentration" })
        assertTrue(steps.none { it.title == "Aliquots to make" })
    }

    @Test fun splitShowsTheTwoPercentTestAndCountsByVolume() {
        val input = AliquotInput(stockConc = 1.004e6, stockVolMl = 5.0, targetConc = 1e6, aliquotVolMl = 1.0, overage = 0.05)
        val plan = assertIs<AliquotPlan.SplitOnly>(planAliquots(input))
        val steps = workingSteps(plan, input, opts)
        val vs = steps.step("Stock versus target")
        assertEquals("+0.4%", vs.result)
        assertEquals("Within ±2%, so the stock is used as it is, without dilution.", vs.note)
        assertEquals("5.00 mL ÷ (1.00 mL × 1.05) = 4.76", steps.step("Most aliquots possible").substitution)
        assertEquals("4 aliquots", steps.step("Most aliquots possible").result)
        assertEquals("4.00 mL", steps.step("Stock dispensed").result)
    }

    @Test fun quotientIsCutNotRoundedBeforeRoundingDown() {
        // 2.2999 / 0.1 = 22.999: shown as 22.99, never 23.00, next to "22 aliquots".
        val input = AliquotInput(stockConc = 1e6, stockVolMl = 2.2999, targetConc = 1e6, aliquotVolMl = 0.1, overage = 0.0)
        val steps = workingSteps(planAliquots(input), input, opts)
        assertEquals("2.30 mL ÷ 100.0 µL = 22.99", steps.step("Most aliquots possible").substitution)
        assertEquals("22 aliquots", steps.step("Most aliquots possible").result)
    }

    @Test fun concentrateAccountsForSpinLoss() {
        val input = AliquotInput(stockConc = 5e5, stockVolMl = 20.0, targetConc = 2e6, aliquotVolMl = 0.5, nRequested = 8, overage = 0.0)
        val plan = assertIs<AliquotPlan.Concentrate>(planAliquots(input))
        val steps = workingSteps(plan, input, opts)
        assertEquals("1.00 × 10⁷ cells × (1 − 15%)", steps.step("Cells left after the spin").substitution)
        assertEquals("8.50 × 10⁶ cells", steps.step("Cells left after the spin").result)
        assertEquals("8.00 × 10⁶ cells", steps.step("Cells needed").result)
        assertEquals(opts.vol(plan.spinStockMl), steps.step("Stock to spin down").result)
        assertEquals("18.82 mL", steps.step("Stock to spin down").result)
        assertEquals(opts.vol(plan.resuspendMl), steps.step("Volume to resuspend in").result)
        assertEquals("4.00 mL", steps.step("Volume to resuspend in").result)
    }

    @Test fun insufficientShowsWhereTheShortfallComesFrom() {
        val input = AliquotInput(stockConc = 2.4e6, stockVolMl = 10.0, targetConc = 1e6, aliquotVolMl = 1.0, nRequested = 30, overage = 0.0)
        val plan = assertIs<AliquotPlan.Insufficient>(planAliquots(input))
        val steps = workingSteps(plan, input, opts)
        assertEquals("3.00 × 10⁷ cells", steps.step("Cells needed for 30 aliquots").result)
        assertEquals("3.00 × 10⁷ − 2.40 × 10⁷", steps.step("Shortfall").substitution)
        assertEquals("${formatCells(plan.shortfallCells)} cells", steps.step("Shortfall").result)
        assertEquals("24 aliquots", steps.step("Most aliquots possible").result)
    }

    @Test fun insufficientAfterSpinUsesRecoverableCells() {
        val input = AliquotInput(stockConc = 5e5, stockVolMl = 20.0, targetConc = 2e6, aliquotVolMl = 0.5, nRequested = 10, overage = 0.0, spinLoss = 0.15)
        val plan = assertIs<AliquotPlan.Insufficient>(planAliquots(input))
        val steps = workingSteps(plan, input, opts)
        assertEquals("cells needed − cells left after the spin", steps.step("Shortfall").formula)
        assertEquals("${formatCells(plan.shortfallCells)} cells", steps.step("Shortfall").result)
    }

    @Test fun zeroAliquotsSkipsTheVolumeSteps() {
        val input = AliquotInput(stockConc = 2.4e6, stockVolMl = 0.1, targetConc = 1e6, aliquotVolMl = 1.0, overage = 0.0)
        val plan = assertIs<AliquotPlan.Dilute>(planAliquots(input))
        assertEquals(0, plan.n)
        val steps = workingSteps(plan, input, opts)
        assertEquals("0 aliquots", steps.step("Most aliquots possible").result)
        assertTrue(steps.none { it.title == "Total volume to mix" || it.title == "Check" })
    }

    @Test fun forcedUnitAndDiluentNameReachTheWorking() {
        val o = DisplayOptions(forcedUnit = VolumeUnit.UL, diluentName = "PBS")
        val steps = workingSteps(planAliquots(case1), case1, o)
        assertEquals("9625.0 µL", steps.step("Stock to add (C₁V₁ = C₂V₂)").result)
        assertEquals("13475.0 µL", steps.step("PBS to add").result)
    }

    @Test fun randomInputsAlwaysGiveCompleteWorking() {
        val rng = Random(20261210)
        fun logUniform(lo: Double, hi: Double) = lo * kotlin.math.exp(rng.nextDouble() * kotlin.math.ln(hi / lo))
        var checked = 0
        repeat(5000) {
            val input = AliquotInput(
                stockConc = logUniform(1e4, 1e9),
                stockVolMl = logUniform(0.05, 100.0),
                targetConc = logUniform(1e4, 1e8),
                aliquotVolMl = logUniform(0.005, 5.0),
                nRequested = if (rng.nextBoolean()) rng.nextInt(1, 200) else null,
                overage = rng.nextDouble(0.0, 0.3),
                viability = if (rng.nextBoolean()) rng.nextDouble(0.3, 1.0) else null,
                spinLoss = rng.nextDouble(0.0, 0.5)
            )
            if (validate(input).isNotEmpty()) return@repeat
            val plan = planAliquots(input)
            val steps = workingSteps(plan, input, opts)
            checked++
            assertTrue(steps.size >= 2, "too few steps for $plan")
            assertEquals(
                "${maxN(plan)} ${if (maxN(plan) == 1) "aliquot" else "aliquots"}",
                steps.first { it.title == "Most aliquots possible" }.result
            )
            for (s in steps) {
                listOf(s.title, s.formula, s.substitution, s.result).forEach {
                    assertTrue(it.isNotBlank(), "blank field in $s")
                    assertFalse("NaN" in it || "Infinity" in it, "bad number in $s")
                }
            }
            if (plan is AliquotPlan.Dilute && plan.n > 0) {
                assertEquals("Matches the target concentration.", steps.first { it.title == "Check" }.note)
            }
            if (plan !is AliquotPlan.Insufficient && input.nRequested == null) {
                assertNull(steps.firstOrNull { it.title == "Aliquots to make" })
            }
        }
        assertTrue(checked > 3000, "only $checked valid inputs")
    }
}
