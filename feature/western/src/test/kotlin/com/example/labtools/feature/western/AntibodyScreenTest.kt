package com.example.labtools.feature.western

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import android.graphics.Canvas
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Compose UI tests for the antibody screen: input parsing, unit switching, results and warnings (spec §3.3, W5–W8). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w420dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AntibodyScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: LabToolsDatabase

    @Before
    fun setUp() {
        db = LabToolsDatabase.inMemory(ApplicationProvider.getApplicationContext())
        rule.setContent {
            LabToolsTheme(dark = false) {
                AntibodyRoute(db.antibodyDao(), InMemorySettingsRepository())
            }
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun shown(text: String): Boolean =
        rule.onAllNodesWithText(text, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performTextReplacement(text)
    }

    private fun saveScreenshot(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("../../docs/screens/western/$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun W5_ratio1to1000_in10mL_showsTenMicrolitresAndNineThousandNineHundredNinetyMicrolitres() {
        type("ratio", "1000")
        type("volume", "10")
        assertTrue(shown("10.0 µL"))
        assertTrue(shown("9.990 mL"))
        rule.onNodeWithTag("warnings").assertDoesNotExist()
        saveScreenshot("antibody")
    }

    @Test
    fun W6_ratio1to5000_in5mL_offersPreDilutionAndRaisedTotal() {
        type("ratio", "5000")
        type("volume", "5")
        assertTrue(shown("Option A: pre-dilute"))
        assertTrue(shown("Option B: raise the total to 10.000 mL"))
        assertTrue(shown("Pre-dilute: add 10.0 µL of antibody to 90.0 µL of buffer (1:10)."))
        assertTrue(shown("Add 10.0 µL of the pre-dilution to 4.990 mL of buffer."))
        assertTrue(shown("Add 2.0 µL of antibody to 9.998 mL of buffer."))
        rule.onNodeWithTag("warnings").assertExists()
        rule.onNodeWithTag("warning_0").assertExists()
        saveScreenshot("antibody_pre_dilution")
    }

    @Test
    fun W7_concentration_1mgPerMl_to_0p5ugPerMl_in10mL_is5microlitres() {
        rule.onNodeWithTag("kind_Concentration").performClick()
        type("stock", "1")
        type("target", "0.5")
        type("volume", "10")
        assertTrue(shown("5.0 µL"))
    }

    @Test
    fun W8_fivePercentMilk_in20mL_weighsOneGram() {
        type("ratio", "1000")
        type("volume", "20")
        type("blockingPct", "5")
        assertTrue(shown("1.000 g"))
        assertTrue(shown("milk to weigh"))
        assertTrue(shown("Make 20.000 mL of TBST with 5 % milk: weigh 1.000 g of milk and mix until dissolved."))
    }

    @Test
    fun unreadableNumber_showsInlineError() {
        type("ratio", "1,2.3")
        assertTrue(shown("Enter a number."))
        rule.onNodeWithTag("ratio").assertTextContains("1,2.3")
    }

    @Test
    fun membranesMustBeWholeNumbers() {
        type("membranes", "1.5")
        assertTrue(shown("Enter a whole number, 1 or more."))
    }

    @Test
    fun volumeUnitSwitchConvertsTheTypedNumber() {
        type("volume", "10")
        rule.onNodeWithTag("volumeUnit").performClick()
        rule.onNodeWithTag("volumeUnit_µL").performClick()
        rule.onNodeWithTag("volume").assertTextContains("10000")
    }

    @Test
    fun warningType_secondPreDilutionStillBelowMinimum() {
        type("ratio", "1000000")
        type("volume", "1")
        rule.onNodeWithTag("warning_1").assertTextContains("Even a 1:1000 pre-dilution leaves the transfer below the minimum pipette volume.")
    }

    @Test
    fun saveAndDelete_roundTripsThroughTheDatabase() {
        type("ratio", "2000")
        type("saveName", "anti-GAPDH")
        type("saveHost", "rabbit")
        rule.onNodeWithTag("saveNew").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("saved_anti-GAPDH").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(shown("rabbit"))
        assertTrue(shown("1:2000"))
        rule.onNodeWithTag("saved_anti-GAPDH").performClick()
        rule.onNodeWithTag("deleteSaved").performClick()
        rule.waitUntil(5_000) { shown("Deleted.") }
        assertTrue(rule.onAllNodesWithTag("saved_anti-GAPDH").fetchSemanticsNodes().isEmpty())
    }
}
