package com.example.labtools.feature.compounds

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.MassUnit
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.data.CompoundEntity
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

private val COMPOUND_A = CompoundEntity(
    id = 1, name = "Compound A", mwGPerMol = 450.5, purity = 0.99, solvent = "DMSO", maxSolubilityMm = 5.0
)

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StockMakerViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(vararg compounds: CompoundEntity) = StockMakerViewModel(FakeCompoundDao(compounds.toList()))

    @Test
    fun D1_stockMaker_solvesVolume() {
        val vm = vm()
        vm.edit { it.copy(mwText = "450.5", mass = mass("2.3", MassUnit.MG), conc = conc("10", ConcUnit.MM)) }
        val r = vm.state.value.result
        assertNotNull(r)
        assertEquals(0.5105, r!!.volumeMl, 0.0005)
        assertEquals("510.5 µL", fmtVolumeUl(r.volumeMl * 1000.0))
        assertEquals("4.505 mg/mL", fmtMgPerMl(r.mgPerMl))
    }

    @Test
    fun D2_stockMaker_solvesMass() {
        val vm = vm()
        vm.edit {
            it.copy(
                mwText = "1000", solveFor = StockTarget.MASS,
                volume = volume("2", com.example.labtools.calc.common.VolumeUnit.ML), conc = conc("50", ConcUnit.MM)
            )
        }
        val r = vm.state.value.result
        assertNotNull(r)
        assertEquals(100.0, r!!.massMg, 1e-9)
        assertEquals("100.0 mg", fmtMg(r.massMg))
    }

    @Test
    fun blankKnownField_isRequired() {
        val vm = vm()
        vm.edit { it.copy(mwText = "450.5", conc = conc("10", ConcUnit.MM)) }
        assertEquals("Enter a value.", vm.state.value.errors["massMg"])
        assertNull(vm.state.value.result)
    }

    @Test
    fun purityAboveOneHundredPercent_isAnError() {
        val vm = vm()
        vm.edit { it.copy(mwText = "450.5", purityText = "120", mass = mass("2", MassUnit.MG), conc = conc("10", ConcUnit.MM)) }
        assertTrue(vm.state.value.errors.containsKey("purity"))
        assertNull(vm.state.value.result)
    }

    @Test
    fun selectingCompound_fillsMwAndPurity_andWarnsAboveSolubility() {
        val vm = vm(COMPOUND_A)
        vm.selectCompound(COMPOUND_A)
        val s = vm.state.value
        assertEquals("450.5", s.form.mwText)
        assertEquals("99", s.form.purityText)
        vm.edit { it.copy(mass = mass("2.3", MassUnit.MG), conc = conc("10", ConcUnit.MM)) }
        assertTrue(vm.state.value.warnings.any { it.contains("above the compound's max solubility") })
    }

    @Test
    fun aliquots_countWholeAliquots() {
        val vm = vm()
        vm.edit {
            it.copy(
                mwText = "450.5", mass = mass("2.3", MassUnit.MG), conc = conc("10", ConcUnit.MM),
                aliquot = volume("100", com.example.labtools.calc.common.VolumeUnit.UL)
            )
        }
        assertEquals(5, vm.state.value.result!!.nAliquots)
    }

    private fun mass(text: String, unit: MassUnit) =
        com.example.labtools.core.ui.QuantityEntry(text, unit)

    private fun volume(text: String, unit: com.example.labtools.calc.common.VolumeUnit) =
        com.example.labtools.core.ui.QuantityEntry(text, unit)

    private fun conc(text: String, unit: ConcUnit) = com.example.labtools.core.ui.QuantityEntry(text, unit)
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h1600dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StockMakerScreenTest {
    @get:org.junit.Rule val rule = composeHostRule()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun show(vararg compounds: CompoundEntity) {
        val dao = FakeCompoundDao(compounds.toList())
        rule.setContent { LabToolsTheme { StockMakerRoute(dao) } }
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
    fun D1_throughUi_showsVolumeAndProtocol() {
        show()
        type("mw", "450.5")
        type("mass", "2.3")
        type("conc", "10")
        rule.onNodeWithTag("resultCell_1_1").assertTextEquals("510.5 µL")
        rule.assertShows("Dissolve in 510.5 µL")
    }

    @Test
    fun D2_throughUi_solvesMass() {
        show()
        rule.onNodeWithTag("solveFor_Mass").performClick()
        type("mw", "1000")
        type("volume", "2")
        type("conc", "50")
        rule.onNodeWithTag("resultCell_0_1").assertTextEquals("100.0 mg")
    }

    @Test
    fun parsingAndUnitSwitching_throughUi() {
        show()
        type("mw", "450,5") // a comma is a decimal separator
        type("mass", "1.2.3")
        rule.onNodeWithTag("error_mass").assertIsDisplayed()
        type("mass", "2,3")
        pickUnit("mass", "µg")
        rule.onNodeWithTag("mass").assertTextContains("2300")
        rule.onNodeWithTag("mass").assertIsDisplayed()
    }

    @Test
    fun solubilityWarning_throughUi_andScreenshot() {
        show(COMPOUND_A)
        rule.onNodeWithTag("compound").performClick()
        rule.onNodeWithTag("compoundOption_1").performClick()
        rule.waitForIdle()
        type("mass", "2.3")
        type("conc", "10")
        rule.onNodeWithTag("warnings").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("warning_0").assertTextContains("max solubility", substring = true)
        rule.saveScreenshot("stock_maker")
    }

    @Test
    fun aliquotWarning_andProtocolCopyVisible() {
        show()
        type("mw", "450.5")
        type("mass", "2.3")
        type("conc", "10")
        type("aliquot", "1000")
        // 510.5 µL of stock cannot hold a 1000 µL aliquot: the warning says so.
        rule.onNodeWithTag("warning_0").assertTextContains("larger than the stock volume", substring = true)
        rule.onNodeWithTag("protocolCopy").assertIsDisplayed()
    }
}
