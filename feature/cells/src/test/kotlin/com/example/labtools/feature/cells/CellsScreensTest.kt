package com.example.labtools.feature.cells

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.data.InMemorySettingsRepository
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Compose UI tests for the four cells screens, plus a PNG of each screen in docs/screens/cells. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CellsScreensTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /** Saves the current root as docs/screens/cells/<name>.png (the module directory is the working directory). */
    private fun screenshot(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("../../docs/screens/cells").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun setSeeding() = rule.setContent {
        LabToolsTheme(dark = false) {
            SeedingRoute(FakeVesselDao(), FakeCellLineDao(), InMemorySettingsRepository())
        }
    }

    @Test
    fun seeding_badAmountShowsParseError() {
        setSeeding()
        rule.onNodeWithTag("amountMantissa").performTextReplacement("1.5x")
        rule.onNodeWithTag("error_amount").assertIsDisplayed()
    }

    @Test
    fun seeding_workingVolumeUnitSwitchConvertsValue() {
        setSeeding()
        // The 96-well default is 0.1 mL; switching to µL shows 100.
        rule.onNodeWithTag("workingVolUnit").performScrollTo().performClick()
        rule.onNodeWithTag("workingVolUnit_µL").performScrollTo().performClick()
        rule.onNodeWithText("100").assertIsDisplayed()
    }

    @Test
    fun seeding_directResultShowsProtocolAndTable() {
        setSeeding()
        rule.onNodeWithTag("resultTable").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Total cells").assertIsDisplayed()
        rule.onNodeWithText("Dispense", substring = true).assertIsDisplayed()
        screenshot("seeding")
    }

    @Test
    fun seeding_densityBelowLineMinimumShowsWarning() {
        setSeeding()
        rule.onNodeWithTag("cellLineField").performScrollTo().performClick()
        rule.onNodeWithTag("cellLineOption_1").performScrollTo().performClick() // HeLa, minimum 1e5 cells/cm²
        rule.onNodeWithText("below the minimum seeding density", substring = true).assertIsDisplayed()
    }

    @Test
    fun seeding_badWellCountShowsError() {
        setSeeding()
        rule.onNodeWithTag("nWells").performTextReplacement("0")
        rule.onNodeWithTag("error_nWells").assertIsDisplayed()
    }

    @Test
    fun split_ratioResultShowsTransferVolume() {
        rule.setContent {
            LabToolsTheme(dark = false) { SplitRoute(FakeVesselDao()) }
        }
        rule.onNodeWithTag("destVesselField").performScrollTo().performClick()
        rule.onNodeWithTag("destVesselOption_3").performScrollTo().performClick() // T75, 15 mL
        rule.onNodeWithText("Transfer volume").assertIsDisplayed()
        rule.onNodeWithText("2.00 mL").assertIsDisplayed()
        rule.onNodeWithTag("protocol").performScrollTo()
        screenshot("split")
    }

    @Test
    fun passage_forwardWarnsNearConfluence() {
        rule.setContent {
            LabToolsTheme(dark = false) { PassageRoute(FakeVesselDao(), FakeCellLineDao()) }
        }
        // 96-well area with 1e6 cells for 48 h grows well past confluence.
        rule.onNodeWithText("Growth slows near confluence; prediction overestimates.").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("protocol").performScrollTo()
        screenshot("passage")
    }

    @Test
    fun doublingTime_resultAndSaveWithoutLine() {
        rule.setContent {
            LabToolsTheme(dark = false) { DoublingTimeRoute(FakeCellLineDao()) }
        }
        rule.onNodeWithText("24.0 h").assertIsDisplayed()
        rule.onNodeWithTag("saveToCellLine").performScrollTo().performClick()
        rule.onNodeWithTag("saveMessage").assertTextContains("Choose a cell line", substring = true)
        rule.onNodeWithTag("protocol").performScrollTo()
        screenshot("doubling_time")
    }
}
