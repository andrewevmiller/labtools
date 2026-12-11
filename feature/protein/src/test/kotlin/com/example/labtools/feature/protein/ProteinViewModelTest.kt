package com.example.labtools.feature.protein

import androidx.test.core.app.ApplicationProvider
import com.example.labtools.calc.protein.AssayStatus
import com.example.labtools.calc.protein.Plate
import com.example.labtools.calc.protein.SampleConcentration
import com.example.labtools.calc.protein.WellResult
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import com.example.labtools.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProteinViewModelTest {

    private lateinit var db: LabToolsDatabase

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = LabToolsDatabase.inMemory(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun newVm(settings: Settings = Settings()) = ProteinViewModel(
        db.assayRunDao(), db.plateTemplateDao(), InMemorySettingsRepository(settings), clock = { 1_000L },
    )

    /** Waits (real time) until the state satisfies [done]: the DAO writes run on Room's executor. */
    private fun awaitState(vm: ProteinViewModel, done: (ProteinUiState) -> Boolean): ProteinUiState = runBlocking {
        withTimeout(5_000) {
            vm.state.first { done(it) }
        }
    }

    private fun ProteinViewModel.assay() = state.value.derived.assay

    // ----- Spec §3.5 scenario A -----

    @Test
    fun B1_plateChecksForScenarioA() {
        val vm = newVm()
        vm.setUpScenarioA()
        val checks = vm.assay().checks
        assertEquals(33, checks.readings)
        assertEquals(5, checks.standardsUsed)
        assertEquals(0, checks.labelledNoOd)
        assertEquals(0, checks.unknownLabels)
    }

    @Test
    fun B2_B3_B4_blankStandardsAndFit() {
        val vm = newVm()
        vm.setUpScenarioA()
        val a = vm.assay()
        assertEquals(0.098, a.blankOd, 1e-9)
        assertEquals(3, a.nEmpty)
        assertEquals(0.017000, a.standards[0].meanOd!!, 1e-9)
        assertEquals(0.1223333, a.standards[1].meanOd!!, 1e-6)
        assertEquals(0.2286667, a.standards[2].meanOd!!, 1e-6)
        assertEquals(0.4503333, a.standards[3].meanOd!!, 1e-6)
        assertEquals(0.8646667, a.standards[4].meanOd!!, 1e-6)
        assertEquals(false, a.standards[5].used)
        assertEquals(0.10623333, a.fit.slope!!, 1e-6)
        assertEquals(0.0179, a.fit.intercept!!, 1e-6)
        assertEquals(0.99991938, a.fit.r!!, 1e-6)
        assertEquals(0.99983876, a.fit.r2!!, 1e-6)
    }

    @Test
    fun B5_B6_B9_statusAndSamples() {
        val vm = newVm()
        vm.setUpScenarioA()
        val a = vm.assay()
        assertEquals("READY – R = 0.9999, R² = 0.9998", a.status.text)
        val ctrl = a.samples.single { it.name == "Ctrl" }
        assertEquals(3, ctrl.n)
        assertEquals(0.407, ctrl.meanOd!!, 1e-9)
        assertEquals(3.6626922, ctrl.ugPerWell!!, 1e-6)
        assertEquals(1.8313461, ctrl.ugPerUl!!, 1e-6)
        assertEquals("OK", ctrl.flag)
        val dilute = a.samples.single { it.name == "Dilute" }
        assertEquals(2, dilute.n)
        assertEquals(0.5629118, dilute.ugPerUl!!, 1e-6)
        assertEquals("Below 1", dilute.flag)
        assertEquals(1, dilute.excludedCount)
    }

    @Test
    fun B10_perWellGrid() {
        val vm = newVm()
        vm.setUpScenarioA()
        val grid = vm.assay().wells
        assertEquals(1.8642924, (grid["E1"] as WellResult.Value).ugPerUl, 1e-6)
        assertEquals(1.8313461, (grid["G1"] as WellResult.Value).ugPerUl, 1e-6)
        assertEquals("Excluded", grid["G4"]!!.text)
        assertEquals("Excluded", grid["A6"]!!.text)
        assertEquals("S0", grid["A1"]!!.text)
    }

    @Test
    fun B11_labelledWellWithoutOdAndUnknownLabel() {
        val vm = newVm()
        vm.setUpScenarioA(extraOds = mapOf("H12" to 0.300))
        vm.label("H11", "Ctrl")
        vm.label("H12", "Mystery")
        val a = vm.assay()
        assertEquals(34, a.checks.readings)
        assertEquals(1, a.checks.labelledNoOd)
        assertEquals(1, a.checks.unknownLabels)
        assertEquals("CHECK: 1 labelled well(s) have no OD reading", a.status.text)
        assertEquals("No OD", a.wells["H11"]!!.text)
        assertEquals(0.8664889, (a.wells["H12"] as WellResult.Value).ugPerUl, 1e-6)
    }

    @Test
    fun B12_clearingBsaVolumesGivesNoCurve() {
        val vm = newVm()
        vm.setUpScenarioA()
        vm.editForm { f -> f.copy(standards = f.standards.map { if (it.id == "S0") it else it.copy(bsaText = "") }) }
        val a = vm.assay()
        assertEquals(1, a.checks.standardsUsed)
        assertEquals(
            "CHECK: need at least 2 standards with a BSA volume and OD readings",
            a.status.text,
        )
    }

    @Test
    fun B13_emptyPlateNoReadings() {
        val vm = newVm()
        assertEquals("CHECK: no plate readings – paste the 8 × 12 block", vm.assay().status.text)
        assertTrue(vm.assay().status is AssayStatus.NoReadings)
    }

    @Test
    fun missingBsaSourceConcentrationAsksForIt() {
        val vm = newVm()
        vm.setUpScenarioA()
        vm.editForm { it.copy(csrcText = "") }
        assertEquals("CHECK: enter the BSA source concentration", vm.assay().status.text)
    }

    @Test
    fun unknownSampleLabelAsksForSampleList() {
        val vm = newVm()
        vm.setUpScenarioA(extraOds = mapOf("H12" to 0.300))
        vm.label("H12", "Mystery")
        assertEquals("CHECK: 1 sample well(s) are not in the sample list", vm.assay().status.text)
    }

    @Test
    fun pasteBlockCountsReadingsAndKeepsLabels() {
        val vm = newVm()
        vm.label("A1", "S0")
        vm.pasteOdBlock(odBlock(mapOf("A1" to 0.1, "B1" to 0.2)))
        assertEquals("S0", vm.state.value.plate["A1"].label)
        assertEquals("Pasted 2 readings.", vm.state.value.message)
        vm.pasteOdBlock("nothing here")
        assertEquals("No numbers found in the pasted text.", vm.state.value.message)
    }

    // ----- Plate templates and runs -----

    @Test
    fun saveAndLoadTemplateKeepsLabelsAndReadings() {
        val vm = newVm()
        vm.setUpScenarioA()
        vm.saveTemplate("Scenario A layout")
        val saved = awaitState(vm) { s -> s.templates.any { it.name == "Scenario A layout" } }
            .templates.single { it.name == "Scenario A layout" }
        // Clear the plate, then load the template back.
        vm.onPlateEvent(com.example.labtools.core.ui.PlateEvent.SetLabel(pos("E1"), null))
        vm.loadTemplate(saved)
        assertEquals("Ctrl", vm.state.value.plate["E1"].label)
        assertEquals(0.512, vm.state.value.plate["E1"].od!!, 1e-9)
        assertTrue(vm.state.value.plate["A6"].excluded)
    }

    @Test
    fun saveRunWritesAssayRun() {
        val vm = newVm()
        vm.setUpScenarioA()
        vm.saveRun("Run 1")
        val runs = runBlocking { withTimeout(5_000) { db.assayRunDao().observeAll().first { it.isNotEmpty() } } }
        assertEquals(1, runs.size)
        assertEquals("Run 1", runs[0].name)
        assertEquals(1_000L, runs[0].dateMillis)
    }

    // ----- Loading -----

    @Test
    fun sendToLoadingLeavesOutSamplesWithoutConcentration() {
        val vm = newVm()
        vm.setUpScenarioA()
        vm.editForm { it.copy(samples = it.samples + SampleForm("Unlabelled", "")) }
        val handed = vm.sendToLoading()
        assertEquals(listOf("Ctrl", "OTX-1", "OTX-5", "Dilute"), handed.map { it.name })
        assertEquals(listOf(1, 1, 2, 2), handed.map { it.gel })
    }

    @Test
    fun scenarioA_otx5BelowTargetFromSendToLoading() {
        val vm = newVm()
        vm.setUpScenarioA()
        vm.replaceLoadingSamples(vm.sendToLoading())
        val plan = vm.state.value.derived.loadingPlan
        assertEquals("Dilute", plan.lowestSample)
        assertEquals(0.5629118, plan.lowestConcUgPerUl!!, 1e-6)
        val otx5 = plan.rows.single { it.name == "OTX-5" }
        assertEquals("Below target: lane holds only 16.22 µg", otx5.status)
        assertEquals(16.220427, otx5.usedUg!!, 1e-6)
        assertEquals(7.317854, plan.rows.single { it.name == "Dilute" }.usedUg!!, 1e-6)
        val ctrl = plan.rows.single { it.name == "Ctrl" }
        assertEquals("OK", ctrl.status)
        assertEquals(10.920929, ctrl.lysateUl!!, 1e-6)
        assertEquals(2.079071, ctrl.waterUl!!, 1e-6)
        assertEquals(100.0, ctrl.totals!!.totalUl, 1e-6)
    }

    @Test
    fun scenarioB_adjustToLowestMessage() {
        val vm = newVm()
        vm.setUpScenarioA()
        vm.replaceLoadingSamples(vm.sendToLoading())
        vm.editLoading { it.copy(adjustToLowest = true) }
        assertEquals(
            "Adjusted: every sample loaded at 7.32 µg per lane – limited by Dilute (0.563 µg/µL).",
            vm.state.value.derived.loadingPlan.message,
        )
    }

    @Test
    fun W1_manualEntryDefaults() {
        val vm = newVm()
        vm.editLoading {
            it.copy(
                samples = listOf(
                    LoadingSampleForm("A", "2.0", ""),
                    LoadingSampleForm("B", "3.0", ""),
                ),
            )
        }
        val rows = vm.state.value.derived.loadingPlan.rows
        assertEquals(10.0, rows[0].lysateUl!!, 1e-6)
        assertEquals(3.0, rows[0].waterUl!!, 1e-6)
        assertEquals(6.6666667, rows[1].lysateUl!!, 1e-6)
        assertEquals(6.3333333, rows[1].waterUl!!, 1e-6)
        assertEquals(50.0, rows[0].totals!!.lysateUl, 1e-6)
        assertEquals(15.0, rows[0].totals!!.waterUl, 1e-6)
        assertEquals(100.0, rows[0].totals!!.totalUl, 1e-6)
    }

    @Test
    fun W3_minPipetteWarningFromSettings() {
        val vm = newVm()
        vm.editLoading { it.copy(samples = listOf(LoadingSampleForm("X", "15", ""))) }
        val row = vm.state.value.derived.loadingPlan.rows.single()
        assertEquals(1, row.warnings.size)
        assertTrue(row.warnings.single().lowercase().contains("dilut"))
    }

    @Test
    fun handoffSamplesAreKeptAsFixedConcentrations() {
        val vm = newVm()
        vm.replaceLoadingSamples(listOf(SampleConcentration("Ctrl", 1.5, 3)))
        val row = vm.state.value.loadingForm.samples.single()
        assertEquals(1.5, row.fixedUgPerUl!!, 1e-12)
        assertEquals("3", row.gelText)
    }

    @Test
    fun heatSettingComesFromSettingsRepository() {
        val vm = newVm(Settings(heatBeforeLoading = "95 °C for 5 min"))
        assertEquals("95 °C for 5 min", vm.state.value.settings.heatBeforeLoading)
    }

    @Test
    fun planWithNoSamplesSaysSo() {
        val plan = newVm().state.value.derived.loadingPlan
        assertEquals("No quantified samples yet – complete Setup and the Plate Map.", plan.message)
        assertEquals(Plate.defaultTemplate().wells.size, 96)
    }
}
