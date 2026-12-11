package com.example.labtools.feature.western

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Screenshots for the user guide pages in docs/guide/western/ (antibody and buffer).
 * Each test types the worked example into the real screen, asserts the result text,
 * then saves the window into docs/guide/img/western/. Spec rows: W5–W10 (§3.3, §3.4).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuideScreenshotsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: LabToolsDatabase

    @Before
    fun setUp() {
        db = LabToolsDatabase.inMemory(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun showAntibody(dark: Boolean = false) {
        rule.setContent {
            LabToolsTheme(dark = dark) {
                AntibodyRoute(db.antibodyDao(), InMemorySettingsRepository())
            }
        }
    }

    private fun showBuffer(dark: Boolean = false) {
        rule.setContent {
            LabToolsTheme(dark = dark) {
                BufferRoute(db.bufferRecipeDao())
            }
        }
    }

    private fun shown(text: String): Boolean =
        rule.onAllNodesWithText(text, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performTextReplacement(text)
    }

    private fun addMolar(i: Int, name: String, mM: String, mw: String) {
        rule.onNodeWithTag("addComponent").performClick()
        type("name$i", name)
        type("molar$i", mM)
        type("mw$i", mw)
    }

    private fun saveScreenshot(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("../../docs/guide/img/western").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    // --- Antibody dilution (spec §3.3) ---

    /** Guide example W5: 1:1000 in 10 mL. */
    @Test
    fun W5_antibodyResults() {
        showAntibody()
        type("ratio", "1000")
        type("volume", "10")
        assertTrue(shown("10.0 µL"))
        assertTrue(shown("9.990 mL"))
        saveScreenshot("antibody-results")
    }

    /** Guide example W6: 1:5000 in 5 mL, minimum pipette 2 µL, so the app offers a pre-dilution or a larger total. */
    @Test
    fun W6_antibodyPreDilution() {
        showAntibody()
        type("ratio", "5000")
        type("volume", "5")
        assertTrue(shown("Option A: pre-dilute"))
        assertTrue(shown("Pre-dilute: add 10.0 µL of antibody to 90.0 µL of buffer (1:10)."))
        assertTrue(shown("Option B: raise the total to 10.000 mL"))
        assertTrue(shown("Add 2.0 µL of antibody to 9.998 mL of buffer."))
        saveScreenshot("antibody-pre-dilution")
    }

    /** Guide example W7: from a concentration, 1 mg/mL stock to 0.5 µg/mL in 10 mL. */
    @Test
    fun W7_antibodyFromConcentration() {
        showAntibody()
        rule.onNodeWithTag("kind_Concentration").performClick()
        type("stock", "1")
        type("target", "0.5")
        type("volume", "10")
        assertTrue(shown("5.0 µL"))
        saveScreenshot("antibody-concentration")
    }

    /** Guide example W8: 5 % milk in 20 mL of TBST. */
    @Test
    fun W8_antibodyWithMilk() {
        showAntibody()
        type("ratio", "1000")
        type("volume", "20")
        type("blockingPct", "5")
        assertTrue(shown("1.000 g"))
        assertTrue(shown("Make 20.000 mL of TBST with 5 % milk: weigh 1.000 g of milk and mix until dissolved."))
        saveScreenshot("antibody-blocking")
    }

    @Test
    fun antibodyDark() {
        showAntibody(dark = true)
        type("ratio", "1000")
        type("volume", "10")
        assertTrue(shown("9.990 mL"))
        saveScreenshot("antibody-dark")
    }

    // --- Buffer scaler (spec §3.4) ---

    /** Guide example W10: 1× TBST from the library (10× TBS and Tween-20), 1 L. */
    @Test
    fun W10_bufferFromLibrary() {
        showBuffer()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("recipe_1× TBST").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("recipe_1× TBST").performClick()
        rule.waitUntil(5_000) { shown("Measure 100 mL of 10× TBS.") }
        assertTrue(shown("100 mL"))
        assertTrue(shown("Measure 1.0 mL of Tween-20."))
        assertTrue(shown("899 mL"))
        assertTrue(shown("1× TBST: 1000 mL"))
        saveScreenshot("buffer-results")
    }

    /** Guide example W9: 1× Tris-glycine-SDS running buffer, typed component by component, 1 L. */
    @Test
    fun W9_bufferRunningBufferFromComponents() {
        showBuffer()
        addMolar(0, "Tris", "25", "121.14")
        addMolar(1, "Glycine", "192", "75.07")
        rule.onNodeWithTag("addComponent").performClick()
        type("name2", "SDS")
        rule.onNodeWithTag("kind2_% w/v").performClick()
        type("pct2", "0.1")
        assertTrue(shown("3.029 g"))
        assertTrue(shown("14.413 g"))
        assertTrue(shown("1.000 g"))
        saveScreenshot("buffer-running-buffer")
    }

    @Test
    fun bufferDark() {
        showBuffer(dark = true)
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("recipe_1× TBST").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("recipe_1× TBST").performClick()
        rule.waitUntil(5_000) { shown("Measure 100 mL of 10× TBS.") }
        saveScreenshot("buffer-dark")
    }
}
