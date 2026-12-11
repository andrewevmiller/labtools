package com.example.labtools.calc.cells

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Seeding, split, passage and doubling-time paths beyond the §1.5 rows.
 * Warning wording is asserted only where the spec quotes it
 * (NEAR_CONFLUENCE_WARNING); otherwise by presence or count.
 */
class CellsBehaviourTest {

    private fun vessel(name: String): Vessel = DEFAULT_VESSELS.single { it.name == name }

    private val well96 = vessel("96-well")
    private val well24 = vessel("24-well")
    private val well6 = vessel("6-well")
    private val t25 = vessel("T25")
    private val t75 = vessel("T75")
    private val t175 = vessel("T175")

    private fun rel(expected: Double) = kotlin.math.abs(expected) * 1e-9

    /** C1 input: 96-well, 60 wells, 5,000 cells/well, 0.1 mL, overage 10 %, Cs 1.2e6. */
    private val c1 = SeedingInput(
        vessel = well96,
        nWells = 60,
        mode = SeedingMode.CellsPerWell(5_000.0),
        workingVolMl = 0.1,
        stockConc = 1.2e6,
        overage = 0.10
    )

    // -----------------------------------------------------------------------
    // Seeding: paths
    // -----------------------------------------------------------------------

    @Test
    fun seeding_directWhenStockIsConcentratedEnough() {
        val plan = assertIs<SeedingPlan.Direct>(planSeeding(c1))
        assertEquals(plan.totalVolMl, plan.stockVolMl + plan.mediumVolMl, 1e-12)
    }

    @Test
    fun seeding_directWhenStockVolumeIsSufficient() {
        // CsEff × Vs = 1.2e6 ≥ totalCells 3.3e5
        val plan = assertIs<SeedingPlan.Direct>(planSeeding(c1.copy(stockVolMl = 1.0)))
        assertEquals(0.275, plan.stockVolMl, 1e-9)
    }

    @Test
    fun seeding_concentrateWhenStockTooDilute() {
        // CsEff 2e4 < seedConc 5e4. Q4: spin = totalCells / CsEff / (1 − spinLoss); resuspend in totalVol.
        val plan = assertIs<SeedingPlan.Concentrate>(planSeeding(c1.copy(stockConc = 2e4)))
        assertEquals(5_000.0, plan.cellsPerWell, rel(5_000.0))
        assertEquals(5e4, plan.seedConc, rel(5e4))
        assertEquals(6.6, plan.totalVolMl, 1e-9)
        assertEquals(3.3e5, plan.totalCells, rel(3.3e5))
        assertEquals(3.3e5 / 2e4 / 0.85, plan.spinStockMl, 1e-9)
        assertEquals(6.6, plan.resuspendMl, 1e-9)
    }

    @Test
    fun seeding_concentrateUsesTheGivenSpinLoss() {
        val plan = assertIs<SeedingPlan.Concentrate>(
            planSeeding(c1.copy(stockConc = 2e4, spinLoss = 0.0))
        )
        assertEquals(3.3e5 / 2e4, plan.spinStockMl, 1e-9)
    }

    @Test
    fun seeding_insufficientWithMaxWells() {
        // Cs 1.2e6, Vs 0.2 mL → 2.4e5 cells available < 3.3e5 needed.
        // maxWells = floor(2.4e5 / (5000 × 1.1)) = floor(43.6) = 43
        val plan = assertIs<SeedingPlan.Insufficient>(planSeeding(c1.copy(stockVolMl = 0.2)))
        assertEquals(43, plan.maxWells)
        assertEquals(3.3e5, plan.totalCells, rel(3.3e5))
        assertEquals(2.4e5, plan.availableCells, rel(2.4e5))
        assertEquals(5_000.0, plan.cellsPerWell, rel(5_000.0))
        assertEquals(5e4, plan.seedConc, rel(5e4))
    }

    @Test
    fun seeding_insufficientIsCheckedBeforeConcentrate() {
        // Q4: CsEff 2e4 < seedConc (Concentrate), but 2e4 × 10 mL = 2e5 < 3.3e5 → Insufficient.
        // maxWells = floor(2e5 / 5500) = 36
        val plan = assertIs<SeedingPlan.Insufficient>(
            planSeeding(c1.copy(stockConc = 2e4, stockVolMl = 10.0))
        )
        assertEquals(36, plan.maxWells)
        assertEquals(2e5, plan.availableCells, rel(2e5))
    }

    @Test
    fun seeding_maxWellsUsesSafeFloor() {
        // C1 with Cs 1e5, Vs 1.265 mL: 1.265e5 / 5500 is exactly 23, but 22.999999999999996 in binary.
        val plan = assertIs<SeedingPlan.Insufficient>(
            planSeeding(c1.copy(stockConc = 1e5, stockVolMl = 1.265))
        )
        assertEquals(23, plan.maxWells)
    }

    // -----------------------------------------------------------------------
    // Seeding: modes
    // -----------------------------------------------------------------------

    @Test
    fun seedingMode_cellsPerWellUsesTheGivenWorkingVolume() {
        // Vw 0.2 mL rather than the vessel's 0.1 mL default: seedConc = 5000 / 0.2.
        val plan = planSeeding(c1.copy(workingVolMl = 0.2))
        assertEquals(5_000.0, plan.cellsPerWell, rel(5_000.0))
        assertEquals(2.5e4, plan.seedConc, rel(2.5e4))
        val direct = assertIs<SeedingPlan.Direct>(plan)
        assertEquals(60 * 0.2 * 1.1, direct.totalVolMl, 1e-9)
    }

    @Test
    fun seedingMode_cellsPerCm2UsesVesselArea() {
        // 24-well (1.9 cm²), 1e4/cm² → 1.9e4 cells/well; Vw 0.5 → 3.8e4/mL.
        val plan = planSeeding(
            SeedingInput(
                vessel = well24, nWells = 4, mode = SeedingMode.CellsPerCm2(1e4),
                workingVolMl = 0.5, stockConc = 1e6, overage = 0.0
            )
        )
        assertEquals(1.9e4, plan.cellsPerWell, rel(1.9e4))
        assertEquals(3.8e4, plan.seedConc, rel(3.8e4))
    }

    @Test
    fun seedingMode_cellsPerMlInWorkingVolume() {
        // 24-well, 1e5 cells/mL in 0.5 mL → 5e4 cells/well; 4 wells, overage 0 → 2 mL, 2e5 cells.
        // Cs 1e6 → stock 0.2 mL, medium 1.8 mL.
        val plan = assertIs<SeedingPlan.Direct>(
            planSeeding(
                SeedingInput(
                    vessel = well24, nWells = 4, mode = SeedingMode.CellsPerMl(1e5),
                    workingVolMl = 0.5, stockConc = 1e6, overage = 0.0
                )
            )
        )
        assertEquals(5e4, plan.cellsPerWell, rel(5e4))
        assertEquals(1e5, plan.seedConc, rel(1e5))
        assertEquals(2.0, plan.totalVolMl, 1e-9)
        assertEquals(2e5, plan.totalCells, rel(2e5))
        assertEquals(0.2, plan.stockVolMl, 1e-9)
        assertEquals(1.8, plan.mediumVolMl, 1e-9)
    }

    // -----------------------------------------------------------------------
    // Seeding: viability
    // -----------------------------------------------------------------------

    @Test
    fun seeding_viabilityLowersEffectiveStockConc() {
        // CsEff = 1.2e6 × 0.5 = 6e5 → stock = 3.3e5 / 6e5 = 0.55 mL, medium 6.05 mL.
        val plan = assertIs<SeedingPlan.Direct>(planSeeding(c1.copy(viability = 0.5)))
        assertEquals(0.55, plan.stockVolMl, 1e-9)
        assertEquals(6.05, plan.mediumVolMl, 1e-9)
    }

    @Test
    fun seeding_viabilityCanTipIntoConcentrate() {
        // Cs 6e4 ≥ seedConc 5e4 is Direct; with viability 0.5, CsEff 3e4 < 5e4 is Concentrate.
        assertIs<SeedingPlan.Direct>(planSeeding(c1.copy(stockConc = 6e4)))
        val plan = assertIs<SeedingPlan.Concentrate>(
            planSeeding(c1.copy(stockConc = 6e4, viability = 0.5))
        )
        assertEquals(3.3e5 / 3e4 / 0.85, plan.spinStockMl, 1e-9)
    }

    @Test
    fun seeding_viabilityLowersAvailableCellsForSufficiency() {
        // C2 numbers (1.9e5 cells/well, 6 wells, overage 0). Cs 2e5, Vs 2 mL.
        val base = SeedingInput(
            vessel = well6, nWells = 6, mode = SeedingMode.CellsPerCm2(2e4),
            workingVolMl = 2.0, stockConc = 2e5, stockVolMl = 2.0, overage = 0.0
        )
        // No viability: 4e5 available → maxWells floor(4e5 / 1.9e5) = 2.
        assertEquals(2, assertIs<SeedingPlan.Insufficient>(planSeeding(base)).maxWells)
        // Viability 0.5: CsEff × Vs = 2e5 → maxWells 1.
        val plan = assertIs<SeedingPlan.Insufficient>(planSeeding(base.copy(viability = 0.5)))
        assertEquals(1, plan.maxWells)
        assertEquals(2e5, plan.availableCells, rel(2e5))
    }

    @Test
    fun seeding_viabilityOfOneChangesNothing() {
        val a = assertIs<SeedingPlan.Direct>(planSeeding(c1))
        val b = assertIs<SeedingPlan.Direct>(planSeeding(c1.copy(viability = 1.0)))
        assertEquals(a.stockVolMl, b.stockVolMl, 1e-12)
    }

    // -----------------------------------------------------------------------
    // Seeding: density warnings (cell line)
    // -----------------------------------------------------------------------

    /** Confluent 1e5/cm², minimum seeding 1e4/cm². */
    private val profiled = CellLine(
        name = "Profiled",
        doublingTimeH = 24.0,
        confluentDensityPerCm2 = 1e5,
        minSeedingDensityPerCm2 = 1e4
    )

    /** 6-well, 6 wells, 2 mL, overage 0, Cs 1e7 (Direct for every density used here). */
    private fun sixWellAt(density: Double, line: CellLine? = profiled) = SeedingInput(
        vessel = well6, nWells = 6, mode = SeedingMode.CellsPerCm2(density),
        workingVolMl = 2.0, stockConc = 1e7, overage = 0.0, cellLine = line
    )

    @Test
    fun seedingWarning_noneWithinTheCellLineRange() {
        val plan = assertIs<SeedingPlan.Direct>(planSeeding(sixWellAt(2e4)))
        assertTrue(plan.warnings.isEmpty(), "Unexpected warnings: ${plan.warnings}")
    }

    @Test
    fun seedingWarning_belowMinSeedingDensity() {
        val plan = assertIs<SeedingPlan.Direct>(planSeeding(sixWellAt(5e3)))
        assertEquals(1, plan.warnings.size, "Warnings: ${plan.warnings}")
    }

    @Test
    fun seedingWarning_aboveConfluentDensity() {
        val plan = assertIs<SeedingPlan.Direct>(planSeeding(sixWellAt(1.5e5)))
        assertEquals(1, plan.warnings.size, "Warnings: ${plan.warnings}")
    }

    @Test
    fun seedingWarning_noneWithoutACellLine() {
        assertTrue(planSeeding(sixWellAt(5e3, line = null)).warnings.isEmpty())
        assertTrue(planSeeding(sixWellAt(1.5e5, line = null)).warnings.isEmpty())
    }

    @Test
    fun seedingWarning_noMinimumWarningWhenTheLineHasNoMinimum() {
        val plan = planSeeding(sixWellAt(5e3, line = profiled.copy(minSeedingDensityPerCm2 = null)))
        assertTrue(plan.warnings.isEmpty(), "Unexpected warnings: ${plan.warnings}")
    }

    @Test
    fun seedingWarning_cellsPerWellModeIsConvertedToDensity() {
        // 96-well (0.32 cm²), 10 wells, Cs 1e6.
        fun at(cells: Double) = planSeeding(
            SeedingInput(
                vessel = well96, nWells = 10, mode = SeedingMode.CellsPerWell(cells),
                workingVolMl = 0.1, stockConc = 1e6, cellLine = profiled
            )
        )
        // 1e4 cells/well = 31,250/cm²: in range.
        assertTrue(at(1e4).warnings.isEmpty(), "Unexpected warnings: ${at(1e4).warnings}")
        // 1,000 cells/well = 3,125/cm²: below the 1e4/cm² minimum.
        assertEquals(1, at(1_000.0).warnings.size)
    }

    // -----------------------------------------------------------------------
    // Seeding: density series
    // -----------------------------------------------------------------------

    @Test
    fun seedingSeries_plansEachRowInOrder() {
        val rows = listOf(
            SeriesRow(SeedingMode.CellsPerWell(5_000.0), 60),
            SeriesRow(SeedingMode.CellsPerWell(20_000.0), 12),
            SeriesRow(SeedingMode.CellsPerCm2(1e4), 24),
            SeriesRow(SeedingMode.CellsPerMl(1e4), 6)
        )
        val plans = planSeedingSeries(c1, rows)
        assertEquals(4, plans.size)

        assertEquals(5_000.0, plans[0].cellsPerWell, rel(5_000.0))
        assertEquals(20_000.0, plans[1].cellsPerWell, rel(20_000.0))
        assertEquals(3_200.0, plans[2].cellsPerWell, rel(3_200.0)) // 1e4 × 0.32 cm²
        assertEquals(1_000.0, plans[3].cellsPerWell, rel(1_000.0)) // 1e4/mL × 0.1 mL

        // Each row uses its own nWells with the base's Vw and overage.
        val first = assertIs<SeedingPlan.Direct>(plans[0])
        assertEquals(60 * 0.1 * 1.1, first.totalVolMl, 1e-9)
        val second = assertIs<SeedingPlan.Direct>(plans[1])
        assertEquals(12 * 0.1 * 1.1, second.totalVolMl, 1e-9)
        val last = assertIs<SeedingPlan.Direct>(plans[3])
        assertEquals(6 * 0.1 * 1.1, last.totalVolMl, 1e-9)
    }

    @Test
    fun seedingSeries_matchesPlanningEachRowAlone() {
        val rows = listOf(
            SeriesRow(SeedingMode.CellsPerWell(40_000.0), 30),
            SeriesRow(SeedingMode.CellsPerWell(2_500.0), 96)
        )
        val plans = planSeedingSeries(c1, rows)
        assertEquals(
            planSeeding(c1.copy(mode = rows[0].mode, nWells = 30)),
            plans[0]
        )
        assertEquals(
            planSeeding(c1.copy(mode = rows[1].mode, nWells = 96)),
            plans[1]
        )
    }

    // -----------------------------------------------------------------------
    // Split mode A
    // -----------------------------------------------------------------------

    @Test
    fun splitRatio_fractionAndNoWarningInTheNormalCase() {
        val plan = planSplitByRatio(
            SplitRatioInput(10.0, t75.areaCm2, 5.0, t75.areaCm2, t75.workingVolMl)
        )
        assertEquals(0.2, plan.fraction!!, 1e-12)
        assertTrue(plan.warnings.isEmpty(), "Unexpected warnings: ${plan.warnings}")
    }

    @Test
    fun splitRatio_warnsWhenTransferExceedsDestinationVolume() {
        // T25 → T175 at 1:1 with Vr 10 mL: fraction 7, transfer 70 mL > Vnew 30 mL.
        val plan = planSplitByRatio(
            SplitRatioInput(10.0, t25.areaCm2, 1.0, t175.areaCm2, t175.workingVolMl)
        )
        assertEquals(70.0, plan.transferVolMl, 1e-9)
        assertEquals(-40.0, plan.mediumVolMl, 1e-9)
        assertEquals(1, plan.warnings.size, "Warnings: ${plan.warnings}")
        assertEquals(0, plan.maxVessels)
    }

    @Test
    fun splitRatio_maxVesselsFloors() {
        // T75 → T25 at 1:2 with Vr 10 mL: transfer 10/6 mL → 6.
        // C5 (T75 → T25 at 1:5): transfer 0.667 mL → 15.
        // T75 → 6-well (9.5 cm²) at 1:1 with Vr 10 mL: transfer 1.267 mL → floor(7.89) = 7.
        val toT25 = planSplitByRatio(SplitRatioInput(10.0, t75.areaCm2, 2.0, t25.areaCm2, t25.workingVolMl))
        assertEquals(6, toT25.maxVessels)
        val c5 = planSplitByRatio(SplitRatioInput(10.0, t75.areaCm2, 5.0, t25.areaCm2, t25.workingVolMl))
        assertEquals(15, c5.maxVessels)
        val toWell6 = planSplitByRatio(SplitRatioInput(10.0, t75.areaCm2, 1.0, well6.areaCm2, well6.workingVolMl))
        assertEquals(7, toWell6.maxVessels)
    }

    @Test
    fun splitRatio_maxVesselsUsesSafeFloor() {
        // Vr 0.9 mL, 1:10 → transfer 0.09 mL; 0.9 / 0.09 is 9.999999999999998 in binary.
        val plan = planSplitByRatio(SplitRatioInput(0.9, t75.areaCm2, 10.0, t75.areaCm2, t75.workingVolMl))
        assertEquals(10, plan.maxVessels)
    }

    // -----------------------------------------------------------------------
    // Split mode B
    // -----------------------------------------------------------------------

    @Test
    fun splitCount_cellsPerVessel() {
        // Cs 1e6, 2e6 cells into a T75 (15 mL), Vr 10 mL → transfer 2 mL, medium 13 mL, 5 vessels.
        val plan = planSplitByCount(
            SplitCountInput(
                stockConc = 1e6, target = SplitTarget.CellsPerVessel(2e6),
                destAreaCm2 = t75.areaCm2, destWorkingVolMl = t75.workingVolMl,
                resuspendedVolMl = 10.0
            )
        )
        assertNull(plan.fraction)
        assertEquals(2.0, plan.transferVolMl, 1e-9)
        assertEquals(13.0, plan.mediumVolMl, 1e-9)
        assertEquals(5, plan.maxVessels)
        assertTrue(plan.warnings.isEmpty(), "Unexpected warnings: ${plan.warnings}")
    }

    @Test
    fun splitCount_cellsPerCm2() {
        // 2e4/cm² × 75 cm² = 1.5e6 cells; Cs 1e6 → 1.5 mL + 13.5 mL; Vr 10 → floor(6.67) = 6.
        val plan = planSplitByCount(
            SplitCountInput(
                stockConc = 1e6, target = SplitTarget.CellsPerCm2(2e4),
                destAreaCm2 = t75.areaCm2, destWorkingVolMl = t75.workingVolMl,
                resuspendedVolMl = 10.0
            )
        )
        assertNull(plan.fraction)
        assertEquals(1.5, plan.transferVolMl, 1e-9)
        assertEquals(13.5, plan.mediumVolMl, 1e-9)
        assertEquals(6, plan.maxVessels)
    }

    @Test
    fun splitCount_maxVesselsNullWithoutResuspendedVolume() {
        val perVessel = planSplitByCount(
            SplitCountInput(1e6, SplitTarget.CellsPerVessel(2e6), t75.areaCm2, t75.workingVolMl)
        )
        assertNull(perVessel.maxVessels)
        val perCm2 = planSplitByCount(
            SplitCountInput(1e6, SplitTarget.CellsPerCm2(2e4), t75.areaCm2, t75.workingVolMl)
        )
        assertNull(perCm2.maxVessels)
        assertEquals(1.5, perCm2.transferVolMl, 1e-9)
    }

    @Test
    fun splitCount_warnsWhenTransferExceedsDestinationVolume() {
        // Cs 1e5, 2e6 cells → 20 mL > 15 mL.
        val plan = planSplitByCount(
            SplitCountInput(1e5, SplitTarget.CellsPerVessel(2e6), t75.areaCm2, t75.workingVolMl)
        )
        assertEquals(20.0, plan.transferVolMl, 1e-9)
        assertEquals(1, plan.warnings.size, "Warnings: ${plan.warnings}")
    }

    // -----------------------------------------------------------------------
    // Passage planner
    // -----------------------------------------------------------------------

    private val line = CellLine(name = "Test line", doublingTimeH = 24.0, lagH = 0.0, confluentDensityPerCm2 = 1e5)

    @Test
    fun cellsAt_growthModel() {
        assertEquals(4e6, cellsAt(1e6, 48.0, 0.0, 24.0), rel(4e6))
        assertEquals(1e6, cellsAt(1e6, 10.0, 12.0, 24.0), rel(1e6)) // t < lag
        assertEquals(1e6, cellsAt(1e6, 12.0, 12.0, 24.0), rel(1e6)) // t = lag
        assertEquals(2e6, cellsAt(1e6, 36.0, 12.0, 24.0), rel(2e6))
    }

    @Test
    fun passageForward_noGrowthUpToLag() {
        val lagged = line.copy(lagH = 12.0)
        val before = planPassageForward(PassageForwardInput(1e6, t75.areaCm2, lagged, hours = 10.0))
        assertEquals(1e6, before.cells, rel(1e6))
        val at = planPassageForward(PassageForwardInput(1e6, t75.areaCm2, lagged, hours = 12.0))
        assertEquals(1e6, at.cells, rel(1e6))
        assertEquals(7.5e6, at.confluentCells, rel(7.5e6))
        assertEquals(1e6 / 7.5e6, at.confluence, 1e-9)
    }

    @Test
    fun passageForward_confluentCellsIsDensityTimesArea() {
        val forecast = planPassageForward(PassageForwardInput(1e6, t75.areaCm2, line, hours = 48.0))
        assertEquals(7.5e6, forecast.confluentCells, rel(7.5e6))
        assertEquals(4e6 / 7.5e6, forecast.confluence, 1e-9)
    }

    @Test
    fun passageForward_nearConfluenceWarning() {
        // 72 h: 8e6 cells / 7.5e6 = 107 % > 90 %.
        val forecast = planPassageForward(PassageForwardInput(1e6, t75.areaCm2, line, hours = 72.0))
        assertEquals(8e6, forecast.cells, rel(8e6))
        assertTrue(NEAR_CONFLUENCE_WARNING in forecast.warnings, "Warnings: ${forecast.warnings}")
    }

    @Test
    fun passageForward_nearConfluenceWarningJustAbove90Percent() {
        // Lag 12 h, 6 h in: no growth. N0 6.8e6 on a T75: 90.7 % → warn. N0 6.7e6: 89.3 % → no warning.
        val lagged = line.copy(lagH = 12.0)
        val above = planPassageForward(PassageForwardInput(6.8e6, t75.areaCm2, lagged, hours = 6.0))
        assertTrue(NEAR_CONFLUENCE_WARNING in above.warnings, "Warnings: ${above.warnings}")
        val below = planPassageForward(PassageForwardInput(6.7e6, t75.areaCm2, lagged, hours = 6.0))
        assertFalse(NEAR_CONFLUENCE_WARNING in below.warnings, "Warnings: ${below.warnings}")
    }

    @Test
    fun passageForward_nearConfluenceWarningTextIsExact() {
        assertEquals("Growth slows near confluence; prediction overestimates.", NEAR_CONFLUENCE_WARNING)
    }

    private fun c7(line: CellLine = this.line, hours: Double = 72.0, currentCells: Double? = null) =
        PassageBackwardInput(
            areaCm2 = t75.areaCm2, cellLine = line, targetConfluence = 0.8,
            hours = hours, currentCells = currentCells
        )

    @Test
    fun passageBackward_targetCellsAndNoWarnings() {
        val plan = planPassageBackward(c7())
        assertEquals(6e6, plan.targetCells, rel(6e6))
        assertTrue(plan.warnings.isEmpty(), "Unexpected warnings: ${plan.warnings}")
    }

    @Test
    fun passageBackward_beforeLagSeedsTheTargetAndWarns() {
        // Q10: t < lag → N0 = targetCells, plus the t < lag warning.
        val plan = planPassageBackward(c7(line = line.copy(lagH = 12.0), hours = 6.0))
        assertEquals(6e6, plan.targetCells, rel(6e6))
        assertEquals(6e6, plan.n0, rel(6e6))
        assertEquals(1, plan.warnings.size, "Warnings: ${plan.warnings}")
    }

    @Test
    fun passageBackward_atLagSeedsTheTargetWithoutWarning() {
        val plan = planPassageBackward(c7(line = line.copy(lagH = 12.0), hours = 12.0))
        assertEquals(6e6, plan.n0, rel(6e6))
        assertTrue(plan.warnings.isEmpty(), "Unexpected warnings: ${plan.warnings}")
    }

    @Test
    fun passageBackward_warnsWhenN0IsBelowMinSeedingDensity() {
        // N0 7.5e5 on 75 cm² = 1e4/cm².
        val low = planPassageBackward(c7(line = line.copy(minSeedingDensityPerCm2 = 2e4)))
        assertEquals(1, low.warnings.size, "Warnings: ${low.warnings}")
        val fine = planPassageBackward(c7(line = line.copy(minSeedingDensityPerCm2 = 5e3)))
        assertTrue(fine.warnings.isEmpty(), "Unexpected warnings: ${fine.warnings}")
    }

    @Test
    fun passageBackward_splitRatioIsCurrentCellsOverN0() {
        val plan = planPassageBackward(c7(currentCells = 8e6))
        assertEquals(8e6 / 7.5e5, plan.splitRatio!!, 1e-9)
        assertNull(planPassageBackward(c7()).splitRatio)
    }

    // -----------------------------------------------------------------------
    // Doubling time
    // -----------------------------------------------------------------------

    @Test
    fun doublingTime_oneDoubling() {
        assertEquals(30.0, doublingTime(2e5, 4e5, 30.0), 1e-9)
    }
}
