package com.example.labtools.feature.cells

import com.example.labtools.calc.cells.SeedingPlan
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.core.ui.QUANTITY_PARSE_ERROR
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.SCI_PARSE_ERROR
import com.example.labtools.core.ui.SciEntry
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ViewModel tests for the four cells tools: spec §1.5 rows C1–C10 plus input edge cases. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CellsViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun seeding(
        settings: Settings = Settings(),
        vessels: FakeVesselDao = FakeVesselDao(),
        lines: FakeCellLineDao = FakeCellLineDao(),
    ) = SeedingViewModel(vessels, lines, InMemorySettingsRepository(settings))

    // -----------------------------------------------------------------------
    // 1.1 Seeding
    // -----------------------------------------------------------------------

    @Test
    fun C1_seeding96Well() {
        val vm = seeding()
        vm.selectVessel(1) // 96-well, 100 µL working volume
        vm.setNWells("60")
        vm.setAmount(SciEntry("5", "3")) // 5,000 cells/well
        vm.setStockConc(SciEntry("1.2", "6"))
        vm.setOverage("10")
        val outcome = vm.state.value.outcome!!
        val plan = outcome.rows.single().plan as SeedingPlan.Direct
        assertEquals(5.0e4, plan.seedConc, 1e-6)
        assertEquals(6.6, plan.totalVolMl, 1e-9)
        assertEquals(3.3e5, plan.totalCells, 1e-6)
        assertEquals(0.275, plan.stockVolMl, 1e-9)
        assertEquals(6.325, plan.mediumVolMl, 0.0005)
        assertEquals(
            "Mix 275.0 µL cell suspension + 6.33 mL medium (6.60 mL at 5.00 × 10⁴ cells/mL). " +
                "Dispense 100 µL/well into 60 wells.",
            outcome.steps.single().text,
        )
    }

    @Test
    fun C2_seeding6WellCellsPerCm2() {
        val vm = seeding()
        vm.selectVessel(2) // 6-well: 9.5 cm², 2 mL
        vm.setNWells("6")
        vm.setMode(SeedingModeKind.PER_CM2)
        vm.setAmount(SciEntry("2", "4"))
        vm.setStockConc(SciEntry("5", "5"))
        vm.setOverage("0")
        val plan = vm.state.value.outcome!!.rows.single().plan as SeedingPlan.Direct
        assertEquals(1.9e5, plan.cellsPerWell, 1e-6)
        assertEquals(9.5e4, plan.seedConc, 1e-6)
        assertEquals(12.0, plan.totalVolMl, 1e-9)
        assertEquals(2.28, plan.stockVolMl, 1e-9)
        assertEquals(9.72, plan.mediumVolMl, 1e-9)
    }

    @Test
    fun C3_seeding6WellInsufficient() {
        val vm = seeding()
        vm.selectVessel(2)
        vm.setNWells("6")
        vm.setMode(SeedingModeKind.PER_CM2)
        vm.setAmount(SciEntry("2", "4"))
        vm.setStockConc(SciEntry("1", "5"))
        vm.setOverage("0")
        vm.setStockVol(QuantityEntry("2", VolumeUnit.ML))
        val plan = vm.state.value.outcome!!.rows.single().plan as SeedingPlan.Insufficient
        assertEquals(1, plan.maxWells)
    }

    @Test
    fun seedingDefaults_useVesselVolumeAndSettingsOverage() {
        val vm = seeding(settings = Settings(defaultOverage = 0.2))
        val f = vm.state.value.form
        assertEquals(1L, f.vesselId) // first vessel in the library
        assertEquals("0.1", f.workingVol.text)
        assertEquals("20", f.overage)
    }

    @Test
    fun seedingVesselChange_resetsWorkingVolume() {
        val vm = seeding()
        vm.selectVessel(4) // T75: 15 mL
        assertEquals("15", vm.state.value.form.workingVol.text)
    }

    @Test
    fun seedingParseError_showsErrorAndNoResult() {
        val vm = seeding()
        vm.setAmount(SciEntry("1.5x", "6"))
        assertEquals(SCI_PARSE_ERROR, vm.state.value.errors["amount"])
        assertNull(vm.state.value.outcome)
    }

    @Test
    fun seedingBadWellCount_showsError() {
        val vm = seeding()
        vm.setNWells("0")
        assertNotNull(vm.state.value.errors["nWells"])
        vm.setNWells("abc")
        assertNotNull(vm.state.value.errors["nWells"])
        assertNull(vm.state.value.outcome)
    }

    @Test
    fun seedingBadWorkingVolume_showsError() {
        val vm = seeding()
        vm.setWorkingVol(QuantityEntry("1,2,3", VolumeUnit.ML))
        assertEquals(QUANTITY_PARSE_ERROR, vm.state.value.errors["workingVol"])
    }

    @Test
    fun seedingConcentratePath_whenStockTooDilute() {
        val vm = seeding()
        vm.selectVessel(1)
        vm.setMode(SeedingModeKind.PER_ML)
        vm.setAmount(SciEntry("5", "4")) // 5e4 cells/mL target
        vm.setStockConc(SciEntry("1", "4")) // stock only 1e4 cells/mL
        val plan = vm.state.value.outcome!!.rows.single().plan
        assertTrue(plan is SeedingPlan.Concentrate)
    }

    @Test
    fun seedingDensityBelowLineMinimum_warns() {
        val vm = seeding()
        vm.selectVessel(2)
        vm.setMode(SeedingModeKind.PER_CM2)
        vm.setAmount(SciEntry("2", "4")) // 2e4 cells/cm², HeLa minimum is 1e5
        vm.selectCellLine(1)
        val warnings = vm.state.value.outcome!!.warnings
        assertTrue(warnings.any { it.contains("is below the minimum seeding density of HeLa") })
    }

    @Test
    fun seedingSeries_givesOneRowPerDensity() {
        val vm = seeding()
        vm.selectVessel(1)
        vm.setSeriesEnabled(true)
        val rows = vm.state.value.outcome!!.rows
        assertEquals(2, rows.size)
        assertEquals("Row 1", rows[0].label)
        assertEquals("Row 2", rows[1].label)
    }

    // -----------------------------------------------------------------------
    // 1.2 Split
    // -----------------------------------------------------------------------

    @Test
    fun C4_splitT75toT75() {
        val vm = SplitViewModel(FakeVesselDao())
        vm.selectDest(4) // T75 → T75, 15 mL
        vm.setResuspended(QuantityEntry("10", VolumeUnit.ML))
        vm.setRatioN("5")
        vm.setSourceArea("75")
        val plan = vm.state.value.outcome!!.plan
        assertEquals(2.0, plan.transferVolMl, 1e-9)
        assertEquals(13.0, plan.mediumVolMl, 1e-9)
        assertEquals(5, plan.maxVessels)
    }

    @Test
    fun C5_splitT75toT25() {
        val vm = SplitViewModel(FakeVesselDao())
        vm.selectDest(3) // T25: 25 cm², 5 mL
        vm.setResuspended(QuantityEntry("10", VolumeUnit.ML))
        vm.setRatioN("5")
        vm.setSourceArea("75")
        val plan = vm.state.value.outcome!!.plan
        assertEquals(0.667, plan.transferVolMl, 0.0005)
        assertEquals(4.333, plan.mediumVolMl, 0.0005)
    }

    @Test
    fun splitCount_transfersTargetOverStock() {
        val vm = SplitViewModel(FakeVesselDao())
        vm.setMode(SplitModeKind.COUNT)
        vm.setStockConc(SciEntry("1", "6"))
        vm.setTarget(SciEntry("2", "5")) // 2e5 cells per vessel
        vm.setResuspended(QuantityEntry("", VolumeUnit.ML)) // not given, so no max-vessels check
        vm.selectDest(3)
        val plan = vm.state.value.outcome!!.plan
        assertEquals(0.2, plan.transferVolMl, 1e-9)
        assertNull(plan.maxVessels) // no resuspended volume given
    }

    @Test
    fun splitBadRatio_showsError() {
        val vm = SplitViewModel(FakeVesselDao())
        vm.setRatioN("0")
        assertNotNull(vm.state.value.errors["ratioN"])
        assertNull(vm.state.value.outcome)
    }

    // -----------------------------------------------------------------------
    // 1.3 Passage planner
    // -----------------------------------------------------------------------

    private fun passage() = PassageViewModel(FakeVesselDao(), FakeCellLineDao())

    @Test
    fun C6_passageForward() {
        val vm = passage()
        vm.selectVessel(4) // T75
        vm.setN0(SciEntry("1", "6"))
        vm.setHours("48")
        val rows = vm.state.value.outcome!!.tableRows.toMap()
        assertEquals("4.00 × 10⁶", rows["Predicted cells"])
        assertEquals("53.3 %", rows["Confluence"])
    }

    @Test
    fun C7_passageBackward() {
        val vm = passage()
        vm.selectVessel(4)
        vm.setMode(PassageModeKind.BACKWARD)
        vm.setTargetConfluence("80")
        vm.setHours("72")
        assertEquals("7.500 × 10⁵", vm.state.value.outcome!!.tableRows.toMap()["Seed now (N0)"])
    }

    @Test
    fun C8_passageBackwardWithLag() {
        val vm = passage()
        vm.selectVessel(4)
        vm.setMode(PassageModeKind.BACKWARD)
        vm.setTargetConfluence("80")
        vm.setHours("72")
        vm.setLag("12")
        assertEquals("1.061 × 10⁶", vm.state.value.outcome!!.tableRows.toMap()["Seed now (N0)"])
    }

    @Test
    fun C9_passageBackwardEquivalentSplit() {
        val vm = passage()
        vm.selectVessel(4)
        vm.setMode(PassageModeKind.BACKWARD)
        vm.setTargetConfluence("80")
        vm.setHours("72")
        vm.setCurrentCells(SciEntry("8", "6"))
        assertEquals("≈1:10.7", vm.state.value.outcome!!.tableRows.toMap()["Equivalent split"])
    }

    @Test
    fun passageCellLinePick_fillsGrowthFields() {
        val vm = PassageViewModel(FakeVesselDao(), FakeCellLineDao())
        vm.selectCellLine(2) // HEK293: 30 h doubling
        assertEquals("30", vm.state.value.form.doublingTimeH)
    }

    // -----------------------------------------------------------------------
    // 1.4 Doubling time
    // -----------------------------------------------------------------------

    @Test
    fun C10_doublingTime() {
        val vm = DoublingTimeViewModel(FakeCellLineDao())
        vm.setN1(SciEntry("1", "6"))
        vm.setN2(SciEntry("4", "6"))
        vm.setDeltaHours("48")
        assertEquals(24.0, vm.state.value.doublingHours!!, 1e-9)
    }

    @Test
    fun doublingTime_countsMustGrow() {
        val vm = DoublingTimeViewModel(FakeCellLineDao())
        vm.setN1(SciEntry("4", "6"))
        vm.setN2(SciEntry("1", "6"))
        vm.setDeltaHours("48")
        assertNotNull(vm.state.value.errors["n2"])
        assertNull(vm.state.value.doublingHours)
    }

    @Test
    fun doublingTime_saveToCellLine_writesDoublingTime() {
        val lines = FakeCellLineDao()
        val vm = DoublingTimeViewModel(lines)
        vm.setN1(SciEntry("1", "6"))
        vm.setN2(SciEntry("4", "6"))
        vm.setDeltaHours("48")
        vm.selectCellLine(1)
        vm.saveToCellLine()
        assertEquals(listOf(1L to 24.0), lines.savedDoublingTimes)
        assertEquals("Saved 24.0 h to HeLa.", vm.state.value.message)
    }

    @Test
    fun doublingTime_saveWithoutLine_doesNotWrite() {
        val lines = FakeCellLineDao()
        val vm = DoublingTimeViewModel(lines)
        vm.setN1(SciEntry("1", "6"))
        vm.setN2(SciEntry("4", "6"))
        vm.setDeltaHours("48")
        vm.saveToCellLine()
        assertTrue(lines.savedDoublingTimes.isEmpty())
        assertEquals("Choose a cell line to save to.", vm.state.value.message)
    }
}
