package com.example.cellaliquot

import android.app.Activity
import android.app.Instrumentation
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.espresso.Espresso
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.anyIntent
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cellaliquot.calc.AliquotInput
import com.example.cellaliquot.calc.DisplayOptions
import com.example.cellaliquot.calc.VolumeUnit
import com.example.cellaliquot.calc.planAliquots
import com.example.cellaliquot.data.InMemorySettingsStore
import com.example.cellaliquot.data.Settings
import com.example.cellaliquot.ui.AliquotApp
import com.example.cellaliquot.ui.ContactSheetTheme
import com.example.cellaliquot.ui.ResultsScreen
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Flows beyond the basics in AliquotUiTest: modes, settings, presets, copy, share, themes, back. */
@RunWith(AndroidJUnit4::class)
class AliquotUiFlowTest {

    @get:Rule val rule = createComposeRule()

    private lateinit var store: InMemorySettingsStore

    private fun launchApp(settings: Settings = Settings()): AliquotViewModel {
        store = InMemorySettingsStore(settings)
        val vm = AliquotViewModel(store)
        rule.setContent { ContactSheetTheme(dark = true) { AliquotApp(vm) } }
        return vm
    }

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performScrollTo().performTextClearance()
        rule.onNodeWithTag(tag).performTextInput(text)
    }

    private fun enterCase1() {
        type("stockMantissa", "2.4"); type("stockExponent", "6"); type("stockVolume", "10")
        type("targetMantissa", "1"); type("targetExponent", "6"); type("aliquotVolume", "1")
        rule.onNodeWithTag("advancedToggle").performScrollTo().performClick()
        type("overage", "0")
    }

    private fun calculate() {
        rule.onNodeWithTag("calculate").performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test fun specificNumberShowsTheNFieldAndMaxHidesIt() {
        launchApp()
        rule.onNodeWithTag("nField").assertDoesNotExist()
        rule.onNodeWithTag("modeSpecific").performScrollTo().performClick()
        rule.onNodeWithTag("modeSpecific").assertIsSelected()
        rule.onNodeWithTag("nField").assertIsDisplayed()
        rule.onNodeWithTag("modeMax").performClick()
        rule.onNodeWithTag("nField").assertDoesNotExist()
    }

    @Test fun specificNumberIsUsed() {
        launchApp()
        enterCase1()
        rule.onNodeWithTag("modeSpecific").performScrollTo().performClick()
        type("nField", "20")
        calculate()
        rule.onNodeWithTag("headline").assertTextEquals("20 aliquots of 1.00 mL")
    }

    @Test fun tooManyRequestedShowsInsufficient() {
        launchApp()
        enterCase1()
        rule.onNodeWithTag("modeSpecific").performScrollTo().performClick()
        type("nField", "30")
        calculate()
        rule.onNodeWithTag("headline").assertTextEquals("Only 24 of 30 aliquots possible")
    }

    @Test fun settingsRejectBadValuesAndSaveGoodOnes() {
        val vm = launchApp()
        rule.onNodeWithTag("openSettings").performClick()
        type("setMinPipette", "0")
        rule.onNodeWithTag("saveSettings").performScrollTo().performClick()
        rule.onNodeWithTag("error_setMinPipette").performScrollTo().assertIsDisplayed()
        assertEquals(Screen.SETTINGS, vm.state.value.screen)

        type("setMinPipette", "5")
        rule.onNodeWithTag("displayUnit_µL").performScrollTo().performClick()
        rule.onNodeWithTag("saveSettings").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(Screen.INPUT, vm.state.value.screen)
        assertEquals(5.0, vm.state.value.settings.minPipetteUl, 0.0)
        assertEquals(VolumeUnit.UL, vm.state.value.settings.forcedUnit)
    }

    @Test fun forcedMicrolitresChangeHowResultsRead() {
        launchApp(Settings(forcedUnit = VolumeUnit.UL))
        enterCase1()
        calculate()
        rule.onNodeWithText("Combine 10000.0 µL cell stock + 14000.0 µL medium (24000.0 µL total).").assertIsDisplayed()
    }

    @Test fun presetSaveAndLoad() {
        val vm = launchApp()
        enterCase1()
        calculate()
        rule.onNodeWithTag("savePreset").performScrollTo().performClick()
        rule.onNodeWithTag("presetName").performTextInput("HEK293")
        rule.onNodeWithTag("confirmPreset").performClick()
        rule.waitForIdle()
        assertEquals(listOf("HEK293"), vm.state.value.presets.map { it.name })

        rule.onNodeWithTag("editInputs").performClick()
        type("targetMantissa", "9")
        rule.onNodeWithText("HEK293").performScrollTo().performClick()
        rule.onNodeWithTag("targetMantissa").assertTextEquals("1")
    }

    @Test fun copyPutsTheProtocolOnTheClipboard() {
        launchApp()
        enterCase1()
        calculate()
        rule.onNodeWithTag("copy").performScrollTo().performClick()
        rule.waitForIdle()
        var clip = ""
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val cm = InstrumentationRegistry.getInstrumentation().targetContext
                .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clip = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        }
        assertTrue(clip, clip.startsWith("Cell aliquot plan — Dilute"))
        assertTrue(clip, clip.contains("1. Combine 10.00 mL cell stock + 14.00 mL medium (24.00 mL total)."))
    }

    @Test fun shareSendsPlainTextThroughAChooser() {
        Intents.init()
        try {
            intending(anyIntent()).respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, null))
            launchApp()
            enterCase1()
            calculate()
            rule.onNodeWithTag("share").performScrollTo().performClick()
            rule.waitForIdle()
            intended(
                allOf(
                    hasAction(Intent.ACTION_CHOOSER),
                    hasExtra(
                        equalTo(Intent.EXTRA_INTENT),
                        allOf(hasAction(Intent.ACTION_SEND), hasExtra(equalTo(Intent.EXTRA_TEXT), containsString("Combine 10.00 mL")))
                    )
                )
            )
        } finally {
            Intents.release()
        }
    }

    @Test fun showTheMathRevealsAndHidesTheWorking() {
        launchApp()
        enterCase1()
        calculate()
        rule.onNodeWithTag("workings").assertDoesNotExist()
        rule.onNodeWithTag("showMath").performScrollTo().performClick()
        rule.onNodeWithTag("workings").assertExists()
        // Opening scrolls the working into view: no manual scroll before these checks.
        rule.waitForIdle()
        rule.onNodeWithTag("showMath").assertIsDisplayed()
        rule.onNodeWithTag("workingStep2").assertIsDisplayed()
        rule.onNodeWithText("Stock to add (C₁V₁ = C₂V₂)").performScrollTo().assertIsDisplayed()
        // Case 1 with no overage: 24 aliquots, so 10.00 mL of stock in 24.00 mL total.
        rule.onNodeWithText("= 24 aliquots").assertExists()
        rule.onNodeWithText("= 10.00 mL").assertExists()
        rule.onNodeWithText("= 14.00 mL").assertExists()
        rule.onNodeWithText("HIDE THE MATH").performScrollTo().performClick()
        rule.onNodeWithTag("workings").assertDoesNotExist()
        rule.onNodeWithText("SHOW THE MATH").assertExists()
    }

    @Test fun backFromResultsReturnsToInputWithTheFormKept() {
        val vm = launchApp()
        enterCase1()
        calculate()
        assertEquals(Screen.RESULTS, vm.state.value.screen)
        Espresso.pressBack()
        rule.waitForIdle()
        assertEquals(Screen.INPUT, vm.state.value.screen)
        rule.onNodeWithTag("stockMantissa").assertTextEquals("2.4")
    }

    @Test fun lightThemeRenders() {
        val input = AliquotInput(2.4e6, 10.0, 1e6, 1.0, overage = 0.0)
        val r = ResultState(input, planAliquots(input), DisplayOptions())
        rule.setContent { ContactSheetTheme(dark = false) { ResultsScreen(r, {}, {}, {}, {}) } }
        rule.onNodeWithTag("headline").assertIsDisplayed()
        rule.onNodeWithTag("bleedLabel").assertTextEquals("DILUTE")
    }

    @Test fun doubleFontSizeKeepsTheProtocolReachable() {
        val input = AliquotInput(5e5, 20.0, 2e6, 0.5, nRequested = 8, overage = 0.0)
        val r = ResultState(input, planAliquots(input), DisplayOptions())
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 2f)) {
                ContactSheetTheme(dark = true) { ResultsScreen(r, {}, {}, {}, {}) }
            }
        }
        rule.onNodeWithTag("headline").assertIsDisplayed()
        rule.onNodeWithText("Spin down 18.82 mL of stock.").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("warnings").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("copy").performScrollTo().assertIsDisplayed()
    }

    @Test fun everyActionIsClickableAndAtLeast48dpTall() {
        launchApp()
        enterCase1()
        calculate()
        // "editInputs" sits in the fixed header above the scrolling column, so it
        // is always on screen and has no scrollable parent to scroll within.
        listOf("copy", "share", "savePreset", "showMath", "editInputs").forEach { tag ->
            val target = rule.onNodeWithTag(tag)
            val node = (if (tag == "editInputs") target else target.performScrollTo()).fetchSemanticsNode()
            assertTrue("$tag is not clickable", hasClickAction().matches(node))
            val heightDp = node.size.height / node.layoutInfo.density.density
            assertTrue("$tag is only ${heightDp}dp tall", heightDp >= 48f)
        }
    }
}
