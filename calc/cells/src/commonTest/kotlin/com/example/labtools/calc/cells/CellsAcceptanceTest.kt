package com.example.labtools.calc.cells

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Module spec §1.5, rows C1–C10: one test per row. Tolerances are half a unit
 * in the last digit the spec shows (for example "6.325 mL" is ±0.0005 mL).
 */
class CellsAcceptanceTest {

    private fun vessel(name: String): Vessel = DEFAULT_VESSELS.single { it.name == name }

    private val t75 = vessel("T75")
    private val t25 = vessel("T25")

    /** Td 24 h, lag 0, confluent 1e5 cells/cm² (C6–C9). */
    private val line = CellLine(
        name = "Test line",
        doublingTimeH = 24.0,
        lagH = 0.0,
        confluentDensityPerCm2 = 1e5
    )

    // C1: 96-well, 60 wells, 5,000 cells/well, 100 µL, overage 10 %, Cs 1.2e6
    // → seedConc 5.00e4/mL; totalVol 6.60 mL; totalCells 3.30e5; stock 275.0 µL; medium 6.325 mL
    @Test
    fun C1_seeding96Well() {
        val well96 = vessel("96-well")
        val plan = planSeeding(
            SeedingInput(
                vessel = well96,
                nWells = 60,
                mode = SeedingMode.CellsPerWell(5_000.0),
                workingVolMl = well96.workingVolMl,
                stockConc = 1.2e6,
                overage = 0.10
            )
        )
        val direct = assertIs<SeedingPlan.Direct>(plan)
        assertEquals(5_000.0, direct.cellsPerWell, 0.5)
        assertEquals(5.00e4, direct.seedConc, 0.005e4)
        assertEquals(6.60, direct.totalVolMl, 0.005)
        assertEquals(3.30e5, direct.totalCells, 0.005e5)
        assertEquals(275.0, direct.stockVolMl * 1000.0, 0.05) // µL
        assertEquals(6.325, direct.mediumVolMl, 0.0005)
    }

    // C2: 6-well, 6 wells, 2e4 cells/cm², 2 mL, overage 0, Cs 5e5
    // → cells/well 1.90e5; seedConc 9.50e4/mL; totalVol 12.00 mL; stock 2.28 mL; medium 9.72 mL
    @Test
    fun C2_seeding6WellByDensity() {
        val well6 = vessel("6-well")
        val plan = planSeeding(
            SeedingInput(
                vessel = well6,
                nWells = 6,
                mode = SeedingMode.CellsPerCm2(2e4),
                workingVolMl = 2.0,
                stockConc = 5e5,
                overage = 0.0
            )
        )
        val direct = assertIs<SeedingPlan.Direct>(plan)
        assertEquals(1.90e5, direct.cellsPerWell, 0.005e5)
        assertEquals(9.50e4, direct.seedConc, 0.005e4)
        assertEquals(12.00, direct.totalVolMl, 0.005)
        assertEquals(2.28, direct.stockVolMl, 0.005)
        assertEquals(9.72, direct.mediumVolMl, 0.005)
    }

    // C3: same as C2 but Cs 1e5, Vs 2 mL → Insufficient; maxWells 1
    @Test
    fun C3_seedingInsufficient() {
        val well6 = vessel("6-well")
        val plan = planSeeding(
            SeedingInput(
                vessel = well6,
                nWells = 6,
                mode = SeedingMode.CellsPerCm2(2e4),
                workingVolMl = 2.0,
                stockConc = 1e5,
                stockVolMl = 2.0,
                overage = 0.0
            )
        )
        val insufficient = assertIs<SeedingPlan.Insufficient>(plan)
        assertEquals(1, insufficient.maxWells)
    }

    // C4: Split A: Vr 10 mL, T75 → T75 (15 mL), 1:5 → transfer 2.00 mL + 13.00 mL medium; maxVessels 5
    @Test
    fun C4_splitRatioT75ToT75() {
        val plan = planSplitByRatio(
            SplitRatioInput(
                resuspendedVolMl = 10.0,
                sourceAreaCm2 = t75.areaCm2,
                ratioN = 5.0,
                destAreaCm2 = t75.areaCm2,
                destWorkingVolMl = t75.workingVolMl
            )
        )
        assertEquals(2.00, plan.transferVolMl, 0.005)
        assertEquals(13.00, plan.mediumVolMl, 0.005)
        assertEquals(5, plan.maxVessels)
    }

    // C5: Split A: Vr 10 mL, T75 → T25 (5 mL), 1:5 → transfer 0.667 mL + 4.333 mL medium
    @Test
    fun C5_splitRatioT75ToT25() {
        val plan = planSplitByRatio(
            SplitRatioInput(
                resuspendedVolMl = 10.0,
                sourceAreaCm2 = t75.areaCm2,
                ratioN = 5.0,
                destAreaCm2 = t25.areaCm2,
                destWorkingVolMl = t25.workingVolMl
            )
        )
        assertEquals(0.667, plan.transferVolMl, 0.0005)
        assertEquals(4.333, plan.mediumVolMl, 0.0005)
    }

    // C6: Passage forward: N0 1e6, T75, Td 24 h, lag 0, 48 h, confluent 1e5/cm² → 4.00e6 cells; 53.3 % confluence
    @Test
    fun C6_passageForward() {
        val forecast = planPassageForward(
            PassageForwardInput(n0 = 1e6, areaCm2 = t75.areaCm2, cellLine = line, hours = 48.0)
        )
        assertEquals(4.00e6, forecast.cells, 0.005e6)
        assertEquals(0.533, forecast.confluence, 0.0005) // 53.3 %
        assertFalse(NEAR_CONFLUENCE_WARNING in forecast.warnings)
    }

    // C7: Passage backward: T75, Td 24, lag 0, confluent 1e5/cm², 80 % at 72 h → N0 = 7.50e5
    @Test
    fun C7_passageBackward() {
        val plan = planPassageBackward(
            PassageBackwardInput(
                areaCm2 = t75.areaCm2,
                cellLine = line,
                targetConfluence = 0.80,
                hours = 72.0
            )
        )
        assertEquals(7.50e5, plan.n0, 0.005e5)
    }

    // C8: same as C7 with lag 12 h → N0 = 1.061e6
    @Test
    fun C8_passageBackwardWithLag() {
        val plan = planPassageBackward(
            PassageBackwardInput(
                areaCm2 = t75.areaCm2,
                cellLine = line.copy(lagH = 12.0),
                targetConfluence = 0.80,
                hours = 72.0
            )
        )
        assertEquals(1.061e6, plan.n0, 0.0005e6)
    }

    // C9: same as C7, current cells 8e6 → equivalent split ≈ 1:10.7
    @Test
    fun C9_passageBackwardSplitRatio() {
        val plan = planPassageBackward(
            PassageBackwardInput(
                areaCm2 = t75.areaCm2,
                cellLine = line,
                targetConfluence = 0.80,
                hours = 72.0,
                currentCells = 8e6
            )
        )
        val ratio = assertNotNull(plan.splitRatio)
        assertEquals(10.7, ratio, 0.05)
    }

    // C10: Doubling time: 1e6 → 4e6 in 48 h → Td = 24.0 h
    @Test
    fun C10_doublingTime() {
        assertEquals(24.0, doublingTime(n1 = 1e6, n2 = 4e6, deltaHours = 48.0), 0.05)
        assertTrue(validateDoublingTime(1e6, 4e6, 48.0).isEmpty())
    }

    // Not a spec row: C7 has no currentCells, so there is no split ratio.
    @Test
    fun C7_splitRatioNullWithoutCurrentCells() {
        val plan = planPassageBackward(
            PassageBackwardInput(
                areaCm2 = t75.areaCm2,
                cellLine = line,
                targetConfluence = 0.80,
                hours = 72.0
            )
        )
        assertNull(plan.splitRatio)
    }
}
