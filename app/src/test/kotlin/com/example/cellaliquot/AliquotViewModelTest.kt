package com.example.cellaliquot

import com.example.cellaliquot.calc.AliquotPlan
import com.example.cellaliquot.calc.ValidationError.Field
import com.example.cellaliquot.calc.VolumeUnit
import com.example.cellaliquot.data.InMemorySettingsStore
import com.example.cellaliquot.data.Preset
import com.example.cellaliquot.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ViewModel logic on the JVM, with an in-memory store instead of DataStore. */
@OptIn(ExperimentalCoroutinesApi::class)
class AliquotViewModelTest {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(settings: Settings = Settings(), presets: List<Preset> = emptyList()) =
        AliquotViewModel(InMemorySettingsStore(settings, presets))

    /** Acceptance case 1 typed into the form. */
    private fun AliquotViewModel.enterCase1() = updateForm {
        copy(
            stockMantissa = "2.4", stockExponent = "6", stockVolume = "10",
            targetMantissa = "1", targetExponent = "6", aliquotVolume = "1", overagePct = "0"
        )
    }

    @Test fun calculateParsesTheFormAndShowsResults() {
        val vm = vm()
        vm.enterCase1()
        vm.calculate()
        val s = vm.state.value
        assertEquals(Screen.RESULTS, s.screen)
        val plan = s.result!!.plan as AliquotPlan.Dilute
        assertEquals(24, plan.n)
        assertEquals(2.4e6, s.result!!.input.stockConc, 0.0)
        assertEquals(1.0, s.result!!.input.aliquotVolMl, 0.0)
    }

    @Test fun eachBlankRequiredFieldGetsItsOwnError() {
        val vm = vm()
        vm.updateForm { copy(stockExponent = "6", targetExponent = "6") }
        vm.calculate()
        val e = vm.state.value.errors
        assertEquals(setOf(Field.STOCK_CONC, Field.STOCK_VOL, Field.TARGET_CONC, Field.ALIQUOT_VOL), e.keys)
        assertEquals(Screen.INPUT, vm.state.value.screen)
    }

    @Test fun validationErrorsMapToTheirField() {
        val vm = vm()
        vm.enterCase1()
        vm.updateForm { copy(stockMantissa = "0") }
        vm.calculate()
        assertEquals("Stock concentration must be greater than 0.", vm.state.value.errors[Field.STOCK_CONC])
    }

    @Test fun specificNMustBeAWholeNumber() {
        val vm = vm()
        vm.enterCase1()
        vm.updateForm { copy(specificN = true, nText = "2.5") }
        vm.calculate()
        assertTrue(Field.N in vm.state.value.errors)
        vm.updateForm { copy(nText = "20") }
        vm.calculate()
        assertEquals(20, (vm.state.value.result!!.plan as AliquotPlan.Dilute).n)
    }

    @Test fun maxModeIgnoresTheNField() {
        val vm = vm()
        vm.enterCase1()
        vm.updateForm { copy(specificN = false, nText = "garbage") }
        vm.calculate()
        assertNull(vm.state.value.result!!.input.nRequested)
    }

    @Test fun blankOptionalFieldsFallBackToDefaults() {
        val vm = vm(Settings(defaultOverage = 0.1, defaultSpinLoss = 0.2))
        vm.enterCase1()
        vm.updateForm { copy(overagePct = "", spinLossPct = "", viabilityPct = "") }
        vm.calculate()
        val input = vm.state.value.result!!.input
        assertEquals(0.1, input.overage, 1e-12)
        assertEquals(0.2, input.spinLoss, 1e-12)
        assertNull(input.viability)
    }

    @Test fun percentagesAreStoredAsFractions() {
        val vm = vm()
        vm.enterCase1()
        vm.updateForm { copy(overagePct = "5", viabilityPct = "90", spinLossPct = "15") }
        vm.calculate()
        val input = vm.state.value.result!!.input
        assertEquals(0.05, input.overage, 1e-12)
        assertEquals(0.9, input.viability!!, 1e-12)
        assertEquals(0.15, input.spinLoss, 1e-12)
    }

    @Test fun anAdvancedFieldErrorOpensTheAdvancedSection() {
        val vm = vm()
        vm.enterCase1()
        vm.updateForm { copy(advancedOpen = false, viabilityPct = "150") }
        vm.calculate()
        assertTrue(Field.VIABILITY in vm.state.value.errors)
        assertTrue(vm.state.value.form.advancedOpen)
    }

    @Test fun editingTheFormClearsErrors() {
        val vm = vm()
        vm.calculate()
        assertTrue(vm.state.value.errors.isNotEmpty())
        vm.updateForm { copy(stockMantissa = "1") }
        assertTrue(vm.state.value.errors.isEmpty())
    }

    @Test fun settingsSeedTheFormOnlyOnce() = runTest {
        val store = InMemorySettingsStore(Settings(defaultOverage = 0.08, defaultSpinLoss = 0.12))
        val vm = AliquotViewModel(store)
        assertEquals("8", vm.state.value.form.overagePct)
        assertEquals("12", vm.state.value.form.spinLossPct)
        vm.updateForm { copy(overagePct = "3") }
        store.saveSettings(Settings(defaultOverage = 0.2))
        assertEquals("3", vm.state.value.form.overagePct) // typing wins
        assertEquals(0.2, vm.state.value.settings.defaultOverage, 1e-12) // settings still update
    }

    @Test fun minPipetteSettingFlowsIntoTheInput() {
        val vm = vm(Settings(minPipetteUl = 5.0))
        vm.enterCase1()
        vm.calculate()
        assertEquals(5.0, vm.state.value.result!!.input.minPipetteUl, 0.0)
    }

    @Test fun displaySettingsFlowIntoTheResult() {
        val vm = vm(Settings(precisionUl = 0.01, forcedUnit = VolumeUnit.UL))
        vm.enterCase1()
        vm.calculate()
        val opts = vm.state.value.result!!.options
        assertEquals(2, opts.ulDecimals)
        assertEquals(VolumeUnit.UL, opts.forcedUnit)
    }

    @Test fun unitToggleConvertsAndStoresMl() {
        val vm = vm()
        vm.enterCase1()
        vm.setAliquotUnit(VolumeUnit.UL)
        assertEquals("1000", vm.state.value.form.aliquotVolume)
        vm.setStockUnit(VolumeUnit.UL)
        assertEquals("10000", vm.state.value.form.stockVolume)
        vm.calculate()
        assertEquals(1.0, vm.state.value.result!!.input.aliquotVolMl, 1e-12)
        assertEquals(10.0, vm.state.value.result!!.input.stockVolMl, 1e-12)
    }

    @Test fun navigation() {
        val vm = vm()
        vm.enterCase1()
        vm.calculate()
        assertEquals(Screen.RESULTS, vm.state.value.screen)
        vm.navigate(Screen.INPUT)
        assertEquals(Screen.INPUT, vm.state.value.screen)
        assertEquals("2.4", vm.state.value.form.stockMantissa) // form kept for editing
        vm.navigate(Screen.SETTINGS)
        assertEquals(Screen.SETTINGS, vm.state.value.screen)
    }

    @Test fun saveSettingsPersistsAndReturnsToInput() = runTest {
        val store = InMemorySettingsStore()
        val vm = AliquotViewModel(store)
        vm.navigate(Screen.SETTINGS)
        val s = Settings(minPipetteUl = 1.0, precisionUl = 1.0, defaultOverage = 0.1, defaultSpinLoss = 0.2, forcedUnit = VolumeUnit.ML)
        vm.saveSettings(s)
        assertEquals(s, store.settings.first())
        assertEquals(Screen.INPUT, vm.state.value.screen)
        assertEquals("Settings saved", vm.state.value.message)
        vm.consumeMessage()
        assertNull(vm.state.value.message)
    }

    @Test fun presetsSaveApplyReplaceAndDelete() = runTest {
        val store = InMemorySettingsStore()
        val vm = AliquotViewModel(store)
        vm.updateForm { copy(targetMantissa = "2", targetExponent = "5", aliquotVolume = "250", aliquotUnit = VolumeUnit.UL) }
        vm.savePreset("  HEK293  ")
        assertEquals(listOf("HEK293"), vm.state.value.presets.map { it.name })

        vm.updateForm { copy(targetMantissa = "", aliquotVolume = "", aliquotUnit = VolumeUnit.ML) }
        vm.applyPreset(vm.state.value.presets.single())
        val f = vm.state.value.form
        assertEquals("2", f.targetMantissa)
        assertEquals("5", f.targetExponent)
        assertEquals("250", f.aliquotVolume)
        assertEquals(VolumeUnit.UL, f.aliquotUnit)

        vm.updateForm { copy(targetMantissa = "3") }
        vm.savePreset("HEK293") // same name replaces
        assertEquals(1, vm.state.value.presets.size)
        assertEquals("3", vm.state.value.presets.single().targetMantissa)

        vm.deletePreset("HEK293")
        assertTrue(vm.state.value.presets.isEmpty())
    }

    @Test fun blankPresetNameIsIgnored() {
        val vm = vm()
        vm.savePreset("   ")
        assertTrue(vm.state.value.presets.isEmpty())
        assertFalse(vm.state.value.message?.contains("saved") == true)
    }

    @Test fun showMessageSetsASnackbarMessage() {
        val vm = vm()
        vm.showMessage("Protocol copied")
        assertEquals("Protocol copied", vm.state.value.message)
    }
}
