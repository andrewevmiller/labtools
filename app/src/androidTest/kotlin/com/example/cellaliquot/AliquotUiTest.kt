package com.example.cellaliquot

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.cellaliquot.calc.AliquotInput
import com.example.cellaliquot.calc.DisplayOptions
import com.example.cellaliquot.calc.planAliquots
import com.example.cellaliquot.data.InMemorySettingsStore
import com.example.cellaliquot.ui.AliquotApp
import com.example.cellaliquot.ui.ContactSheetTheme
import com.example.cellaliquot.ui.ResultsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AliquotUiTest {

    @get:Rule val rule = createComposeRule()

    private fun launchApp(): AliquotViewModel {
        val vm = AliquotViewModel(InMemorySettingsStore())
        rule.setContent { ContactSheetTheme(dark = true) { AliquotApp(vm) } }
        return vm
    }

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performScrollTo().performTextClearance()
        rule.onNodeWithTag(tag).performTextInput(text)
    }

    private fun enterAcceptanceCase1(overage: String = "0") {
        type("stockMantissa", "2.4"); type("stockExponent", "6")
        type("stockVolume", "10")
        type("targetMantissa", "1"); type("targetExponent", "6")
        type("aliquotVolume", "1")
        rule.onNodeWithTag("advancedToggle").performScrollTo().performClick()
        type("overage", overage)
    }

    @Test fun mantissaAndExponentAreParsed() {
        val vm = launchApp()
        enterAcceptanceCase1()
        rule.onNodeWithTag("calculate").performScrollTo().performClick()
        rule.waitForIdle()
        val input = vm.state.value.result!!.input
        assertEquals(2.4e6, input.stockConc, 0.0)
        assertEquals(1e6, input.targetConc, 0.0)
        rule.onNodeWithTag("headline").assertTextEquals("24 aliquots of 1.00 mL")
    }

    @Test fun unitToggleConvertsTheTypedValue() {
        val vm = launchApp()
        type("aliquotVolume", "1")
        rule.onNodeWithTag("aliquotVolumeUnit_µL").performClick()
        rule.onNodeWithTag("aliquotVolume").assertTextEquals("1000")
        rule.onNodeWithTag("aliquotVolumeUnit_mL").performClick()
        rule.onNodeWithTag("aliquotVolume").assertTextEquals("1")
        assertEquals("1", vm.state.value.form.aliquotVolume)
    }

    @Test fun microlitreEntryIsStoredInMl() {
        val vm = launchApp()
        enterAcceptanceCase1()
        rule.onNodeWithTag("aliquotVolumeUnit_µL").performScrollTo().performClick()
        type("aliquotVolume", "500")
        rule.onNodeWithTag("calculate").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(0.5, vm.state.value.result!!.input.aliquotVolMl, 1e-12)
    }

    @Test fun zeroConcentrationShowsAnInlineError() {
        launchApp()
        enterAcceptanceCase1()
        type("stockMantissa", "0")
        rule.onNodeWithTag("calculate").performScrollTo().performClick()
        rule.onNodeWithTag("error_stock").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Stock concentration must be greater than 0.").assertIsDisplayed()
    }

    @Test fun blankFieldShowsAnInlineError() {
        launchApp()
        rule.onNodeWithTag("calculate").performScrollTo().performClick()
        rule.onNodeWithTag("error_stockVolume").performScrollTo().assertIsDisplayed()
    }

    // --- Results screen, one test per case -----------------------------------

    private fun showResult(input: AliquotInput) {
        val r = ResultState(input, planAliquots(input), DisplayOptions())
        rule.setContent { ContactSheetTheme(dark = true) { ResultsScreen(r, {}, {}, {}, {}) } }
    }

    @Test fun resultsRenderDilute() {
        showResult(AliquotInput(2.4e6, 10.0, 1e6, 1.0, overage = 0.0))
        rule.onNodeWithTag("caseLine").assertTextContains("Dilute", substring = true)
        rule.onNodeWithTag("bleedLabel").assertTextEquals("DILUTE")
        rule.onNodeWithText("Combine 10.00 mL cell stock + 14.00 mL medium (24.00 mL total).").assertIsDisplayed()
        rule.onNodeWithTag("perTube").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("416.7 µL").assertExists()
    }

    @Test fun resultsRenderSplitOnly() {
        showResult(AliquotInput(1e6, 5.0, 1e6, 1.0, overage = 0.0))
        rule.onNodeWithTag("caseLine").assertTextContains("Split only", substring = true)
        rule.onNodeWithTag("headline").assertTextEquals("5 aliquots of 1.00 mL")
        rule.onNodeWithTag("perTube").assertDoesNotExist()
    }

    @Test fun resultsRenderConcentrate() {
        showResult(AliquotInput(5e5, 20.0, 2e6, 0.5, nRequested = 8, overage = 0.0))
        rule.onNodeWithTag("caseLine").assertTextContains("Concentrate", substring = true)
        rule.onNodeWithText("Spin down 18.82 mL of stock.").assertIsDisplayed()
        rule.onNodeWithTag("warnings").performScrollTo().assertIsDisplayed()
    }

    @Test fun resultsRenderInsufficient() {
        showResult(AliquotInput(2.4e6, 10.0, 1e6, 1.0, nRequested = 30, overage = 0.0))
        rule.onNodeWithTag("caseLine").assertTextContains("Insufficient", substring = true)
        rule.onNodeWithTag("headline").assertTextEquals("Only 24 of 30 aliquots possible")
    }
}
