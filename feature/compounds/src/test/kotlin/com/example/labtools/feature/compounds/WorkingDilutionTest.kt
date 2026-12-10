package com.example.labtools.feature.compounds

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.compounds.IntermediateDiluent
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.data.CompoundEntity
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.Settings
import com.example.labtools.data.toStored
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
import org.robolectric.annotation.GraphicsMode

private fun c(v: String, u: ConcUnit) = QuantityEntry(v, u)
private fun v(t: String, u: VolumeUnit) = QuantityEntry(t, u)

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkingDilutionViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(
        settings: Settings = Settings(),
        vararg compounds: CompoundEntity
    ): WorkingDilutionViewModel {
        val repo = InMemorySettingsRepository(settings)
        return WorkingDilutionViewModel(FakeCompoundDao(compounds.toList()), repo)
    }

    @Test
    fun D3_noIntermediate_vehicle0Point1() {
        val vm = vm()
        vm.edit { it.copy(c1 = c("10", ConcUnit.MM), c2 = c("10", ConcUnit.UM), v2 = v("10", VolumeUnit.ML)) }
        val r = vm.state.value.result
        assertNotNull(r)
        assertEquals(10.0, r!!.v1Ul, 1e-6)
        assertNull(r.intermediate)
        assertEquals(9990.0, r.diluentUl, 1e-6)
        assertEquals(0.001, r.vehicleFraction, 1e-12)
        assertTrue(vm.state.value.errors.isEmpty())
    }

    @Test
    fun D4_intermediateInSolvent_vehicle0Point1() {
        val vm = vm()
        vm.edit { it.copy(c1 = c("10", ConcUnit.MM), c2 = c("1", ConcUnit.UM), v2 = v("10", VolumeUnit.ML)) }
        val r = vm.state.value.result
        assertNotNull(r)
        assertEquals(1.0, r!!.v1Ul, 1e-6)
        val inter = r.intermediate
        assertNotNull(inter)
        assertEquals(10, inter!!.factor)
        assertEquals(10.0, inter.stockUl, 1e-9)
        assertEquals(90.0, inter.diluentUl, 1e-9)
        assertEquals(0.001, r.vehicleFraction, 1e-12)
    }

    @Test
    fun D4_intermediateInAqueous_vehicle0Point01() {
        val vm = vm()
        vm.edit {
            it.copy(
                c1 = c("10", ConcUnit.MM), c2 = c("1", ConcUnit.UM), v2 = v("10", VolumeUnit.ML),
                intermediateDiluent = IntermediateDiluent.AQUEOUS
            )
        }
        assertEquals(0.0001, vm.state.value.result!!.vehicleFraction, 1e-12)
    }

    @Test
    fun c2AboveC1_isAnErrorOnC2() {
        val vm = vm()
        vm.edit { it.copy(c1 = c("1", ConcUnit.UM), c2 = c("2", ConcUnit.UM), v2 = v("10", VolumeUnit.ML)) }
        assertTrue(vm.state.value.errors.containsKey("c2"))
        assertNull(vm.state.value.result)
    }

    @Test
    fun vehicleAboveMax_warns() {
        val vm = vm()
        vm.edit { it.copy(c1 = c("10", ConcUnit.MM), c2 = c("10", ConcUnit.UM), v2 = v("1", VolumeUnit.ML)) }
        val warnings = vm.state.value.result!!.warnings
        assertTrue(warnings.any { it.startsWith("Final vehicle 1.00 %") && it.contains("above the max 0.10 %") })
    }

    @Test
    fun aboveMaxAqueous_warnsMayPrecipitate_fromCompound() {
        val compound = CompoundEntity(
            id = 1, name = "A", mwGPerMol = 450.5, maxAqueousConc = Conc(5.0, ConcUnit.UM).toStored()
        )
        val vm = vm(Settings(), compound)
        vm.selectCompound(compound)
        vm.edit { it.copy(c1 = c("10", ConcUnit.MM), c2 = c("10", ConcUnit.UM), v2 = v("10", VolumeUnit.ML)) }
        assertTrue(vm.state.value.result!!.warnings.any { it.contains("may precipitate") })
    }

    @Test
    fun settings_minPipetteAndMaxVehicle_areUsed() {
        // V1 = 10 µL is below a 20 µL minimum pipette, so an intermediate is needed.
        val vm = vm(Settings(minPipetteUl = 20.0))
        vm.edit { it.copy(c1 = c("10", ConcUnit.MM), c2 = c("10", ConcUnit.UM), v2 = v("10", VolumeUnit.ML)) }
        assertNotNull(vm.state.value.result!!.intermediate)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkingDilutionScreenTest {
    @get:org.junit.Rule val rule = composeHostRule()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun show(vararg compounds: CompoundEntity) {
        val dao = FakeCompoundDao(compounds.toList())
        val settings = InMemorySettingsRepository()
        rule.setContent { LabToolsTheme { WorkingDilutionRoute(dao, settings) } }
        rule.waitForIdle()
    }

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performTextReplacement(text)
        rule.waitForIdle()
    }

    private fun pickUnit(tag: String, unitLabel: String) {
        rule.onNodeWithTag("${tag}Unit").performClick()
        rule.onNodeWithTag("${tag}Unit_$unitLabel").performClick()
        rule.waitForIdle()
    }

    @Test
    fun D3_throughUi() {
        show()
        type("c1", "10")
        type("c2", "10")
        type("v2", "10")
        rule.onNodeWithTag("resultCell_1_1").assertTextEquals("10.0 µL")
        rule.onNodeWithTag("resultCell_4_1").assertTextEquals("9.990 mL")
        rule.onNodeWithTag("resultCell_5_1").assertTextEquals("0.10 %")
    }

    @Test
    fun D4_throughUi_showsBothStepsAndVehicle() {
        show()
        type("c1", "10")
        type("c2", "1")
        type("v2", "10")
        rule.assertShows("Make the 1:10 intermediate")
        rule.assertShows("9.990 mL of diluent")
        rule.assertShows("Final vehicle: 0.10 %")
        rule.onNodeWithTag("diluent_Aqueous").performClick()
        rule.waitForIdle()
        rule.assertShows("Final vehicle: 0.01 %")
        rule.saveScreenshot("working_dilution")
    }

    @Test
    fun parsingAndUnitSwitching_throughUi() {
        show()
        type("c1", "1.2.3")
        rule.onNodeWithTag("error_c1").assertIsDisplayed()
        type("c1", "10")
        pickUnit("c1", "µM")
        rule.onNodeWithTag("c1").assertTextContains("10000")
    }

    @Test
    fun c2AboveC1_showsErrorUnderC2() {
        show()
        type("c1", "1") // 1 mM
        type("v2", "10")
        pickUnit("c2", "mM")
        type("c2", "2") // 2 mM: more than the stock, so not a dilution
        rule.onNodeWithTag("error_c2").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun vehicleAndPrecipitateWarnings_throughUi() {
        val compound = CompoundEntity(
            id = 7, name = "Compound B", mwGPerMol = 300.0, maxAqueousConc = Conc(5.0, ConcUnit.UM).toStored()
        )
        show(compound)
        rule.onNodeWithTag("compound").performClick()
        rule.onNodeWithTag("compoundOption_7").performClick()
        rule.waitForIdle()
        type("c1", "10")
        type("c2", "10")
        type("v2", "1")
        rule.onNodeWithTag("warnings").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("warning_0").assertTextContains("above the max 0.10 %", substring = true)
        type("v2", "10")
        rule.onNodeWithTag("warning_0").assertTextContains("may precipitate", substring = true)
    }
}
