package com.example.labtools.feature.western

import android.graphics.Bitmap
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import android.graphics.Canvas
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.labtools.core.ui.LabToolsTheme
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

/** Compose UI tests for the buffer scaler: library, component editor, unit switching, results and warnings (spec §3.4, W9, W10). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w420dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BufferScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: LabToolsDatabase

    @Before
    fun setUp() {
        db = LabToolsDatabase.inMemory(ApplicationProvider.getApplicationContext())
        rule.setContent {
            LabToolsTheme(dark = false) {
                BufferRoute(db.bufferRecipeDao())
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

    private fun addMolar(i: Int, name: String, mM: String, mw: String) {
        rule.onNodeWithTag("addComponent").performClick()
        type("name$i", name)
        type("molar$i", mM)
        type("mw$i", mw)
    }

    @Test
    fun W10_tbstFromLibrary_1L_is100mLTenXTBS_1mLTween_899mLWater() {
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("recipe_1× TBST").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("recipe_1× TBST").performClick()
        rule.waitUntil(5_000) { shown("Measure 100 mL of 10× TBS.") }
        assertTrue(shown("100 mL"))
        assertTrue(shown("1.0 mL"))
        assertTrue(shown("899 mL"))
        assertTrue(shown("Measure 1.0 mL of Tween-20."))
        assertTrue(shown("1× TBST: 1000 mL"))
        rule.onNodeWithTag("warnings").assertDoesNotExist()
        saveScreenshot("buffer")
    }

    @Test
    fun W9_runningBuffer1L_built_fromComponents_tris3029g_glycine14413g_sds1000g() {
        addMolar(0, "Tris", "25", "121.14")
        addMolar(1, "Glycine", "192", "75.07")
        rule.onNodeWithTag("addComponent").performClick()
        type("name2", "SDS")
        rule.onNodeWithTag("kind2_% w/v").performClick()
        type("pct2", "0.1")
        assertTrue(shown("3.029 g"))
        assertTrue(shown("14.413 g"))
        assertTrue(shown("1.000 g"))
        assertTrue(shown("Weigh 3.029 g of Tris."))
    }

    @Test
    fun unreadableComponentNumber_isReportedInTheFixCard() {
        addMolar(0, "Tris", "x", "121.14")
        rule.onNodeWithTag("molar0").assertTextContains("x")
        assertTrue(shown("Enter a number."))
        assertTrue(shown("Tris: enter the concentration and the molecular weight."))
    }

    @Test
    fun finalVolumeUnitSwitchConvertsTheTypedNumber() {
        rule.onNodeWithTag("finalVolUnit").performClick()
        rule.onNodeWithTag("finalVolUnit_mL").performClick()
        rule.onNodeWithTag("finalVol").assertTextContains("1000")
    }

    @Test
    fun warningType_liquidsLargerThanTheFinalVolume() {
        rule.onNodeWithTag("addComponent").performClick()
        type("name0", "Glycerol")
        rule.onNodeWithTag("kind0_% v/v").performClick()
        type("pct0", "150")
        rule.onNodeWithTag("warnings").assertExists()
        rule.onNodeWithTag("warning_0").assertTextContains("The liquid components exceed the final volume (water < 0).")
    }

    @Test
    fun saveFromTheEditor_appearsInTheLibrary() {
        addMolar(0, "Tris", "25", "121.14")
        type("recipeName", "Tris stock")
        rule.onNodeWithTag("saveAsNew").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("recipe_Tris stock").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(shown("Saved Tris stock."))
    }
}
