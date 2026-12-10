package com.example.labtools.core.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.MassUnit
import com.example.labtools.calc.common.VolumeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuantityFieldTest {
    @get:Rule val rule = createComposeRule()

    private fun pickUnit(tag: String, unitLabel: String) {
        rule.onNodeWithTag("${tag}Unit").performClick()
        rule.onNodeWithTag("${tag}Unit_$unitLabel").performClick()
        rule.waitForIdle()
    }

    @Test
    fun volume_switchingUnitConvertsTheTypedValue() {
        var entry by mutableStateOf(QuantityEntry("", VolumeUnit.UL))
        rule.setContent {
            LabToolsTheme { QuantityField("Stock volume", entry, { entry = it }, QuantityUnits.volume(), tag = "vol") }
        }
        rule.onNodeWithTag("vol").performTextInput("1500")
        rule.waitForIdle()
        assertEquals(1500.0, entry.value!!, 0.0)
        assertEquals(VolumeUnit.UL, entry.unit)

        pickUnit("vol", "mL")
        assertEquals("1.5", entry.text)
        assertEquals(VolumeUnit.ML, entry.unit)
        assertEquals(1.5, entry.value!!, 0.0)
        rule.onNodeWithTag("volUnit").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "mL"))

        pickUnit("vol", "nL")
        assertEquals("1500000", entry.text)
        assertEquals(VolumeUnit.NL, entry.unit)

        pickUnit("vol", "L")
        assertEquals("0.0015", entry.text)
        assertEquals(VolumeUnit.L, entry.unit)
    }

    @Test
    fun concentration_restrictedToMolar_offersOnlyMolarUnits_andConverts() {
        var entry by mutableStateOf(QuantityEntry("10", ConcUnit.UM))
        rule.setContent {
            LabToolsTheme {
                QuantityField("Working conc.", entry, { entry = it }, QuantityUnits.concentration(QuantityUnits.MOLAR_UNITS), tag = "conc")
            }
        }
        rule.onNodeWithTag("concUnit").performClick()
        rule.onNodeWithTag("concUnit_nM").assertIsDisplayed()
        rule.onNodeWithTag("concUnit_µg/mL").assertDoesNotExist()
        rule.onNodeWithTag("concUnit_nM").performClick()
        rule.waitForIdle()
        assertEquals("10000", entry.text)
        assertEquals(ConcUnit.NM, entry.unit)
    }

    @Test
    fun concentration_molarToMass_convertsWithMw_keepsNumberWithout() {
        var entry by mutableStateOf(QuantityEntry("1", ConcUnit.MM))
        var mw by mutableStateOf<Double?>(342.3)
        rule.setContent {
            LabToolsTheme {
                QuantityField("Stock", entry, { entry = it }, QuantityUnits.concentration(mwGPerMol = mw), tag = "stock")
            }
        }
        // 1 mM × 342.3 g/mol = 0.3423 g/L = 0.3423 mg/mL.
        pickUnit("stock", "mg/mL")
        assertEquals("0.3423", entry.text)
        assertEquals(ConcUnit.MG_PER_ML, entry.unit)

        // Without a molecular weight the number can't be converted: only the unit changes.
        mw = null
        rule.waitForIdle()
        pickUnit("stock", "µM")
        assertEquals("0.3423", entry.text)
        assertEquals(ConcUnit.UM, entry.unit)
    }

    @Test
    fun mass_switchingUnitConverts() {
        var entry by mutableStateOf(QuantityEntry("2.5", MassUnit.MG))
        rule.setContent {
            LabToolsTheme { QuantityField("Powder", entry, { entry = it }, QuantityUnits.mass(), tag = "mass") }
        }
        pickUnit("mass", "µg")
        assertEquals("2500", entry.text)
        assertEquals(MassUnit.UG, entry.unit)
    }

    @Test
    fun unparseableText_showsError_andIsKeptWhenSwitchingUnit() {
        var entry by mutableStateOf(QuantityEntry("", VolumeUnit.UL))
        rule.setContent {
            LabToolsTheme { QuantityField("Volume", entry, { entry = it }, QuantityUnits.volume(), tag = "vol") }
        }
        rule.onNodeWithTag("error_vol").assertDoesNotExist()
        rule.onNodeWithTag("vol").performTextInput("1.2.3")
        rule.waitForIdle()
        assertNull(entry.value)
        rule.onNodeWithTag("error_vol").assertIsDisplayed()

        pickUnit("vol", "mL")
        assertEquals("1.2.3", entry.text)
        assertEquals(VolumeUnit.ML, entry.unit)

        rule.onNodeWithTag("vol").performTextReplacement("0.25")
        rule.waitForIdle()
        assertEquals(0.25, entry.value!!, 0.0)
        rule.onNodeWithTag("error_vol").assertDoesNotExist()
    }

    @Test
    fun fieldAndUnitButtonHaveContentDescriptions() {
        rule.setContent {
            LabToolsTheme { QuantityField("Volume", QuantityEntry("1", VolumeUnit.UL), {}, QuantityUnits.volume(), tag = "vol") }
        }
        rule.onNodeWithTag("vol").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Volume in µL")))
        rule.onNodeWithTag("volUnit").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Volume unit")))
    }

    @Test
    fun convertedTo_keepsTinyValues() {
        val units = QuantityUnits.volume()
        assertEquals("0.000000005", QuantityEntry("5", VolumeUnit.NL).convertedTo(VolumeUnit.L, units).text)
        assertEquals("333.333333", QuantityEntry("0.333333333", VolumeUnit.ML).convertedTo(VolumeUnit.UL, units).text)
        assertEquals("0", QuantityEntry("0", VolumeUnit.ML).convertedTo(VolumeUnit.UL, units).text)
        // Same unit: unchanged, text and all.
        assertEquals(QuantityEntry("1.50", VolumeUnit.ML), QuantityEntry("1.50", VolumeUnit.ML).convertedTo(VolumeUnit.ML, units))
    }
}
