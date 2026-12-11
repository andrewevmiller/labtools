package com.example.labtools.feature.cells

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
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

/**
 * Filled-in screenshots for the user guide (docs/guide/cells/). Each test types the
 * worked example's inputs from docs/specs/labtools-module-specs.md section 1.5 into the
 * real screen, asserts the key result is on screen, then saves the PNG to
 * docs/guide/img/cells/. The module directory is the working directory.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuideScreenshotsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /** Saves the current root as docs/guide/img/cells/<name>.png. */
    private fun shot(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("../../docs/guide/img/cells").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun setSeeding(dark: Boolean = false) = rule.setContent {
        LabToolsTheme(dark = dark) {
            SeedingRoute(FakeVesselDao(), FakeCellLineDao(), InMemorySettingsRepository())
        }
    }

    private fun setSplit(dark: Boolean = false) = rule.setContent {
        LabToolsTheme(dark = dark) { SplitRoute(FakeVesselDao()) }
    }

    private fun setPassage(dark: Boolean = false) = rule.setContent {
        LabToolsTheme(dark = dark) { PassageRoute(FakeVesselDao(), FakeCellLineDao()) }
    }

    private fun setDoublingTime(dark: Boolean = false) = rule.setContent {
        LabToolsTheme(dark = dark) { DoublingTimeRoute(FakeCellLineDao()) }
    }

    /** Worked example C1: 96-well, 60 wells, 5,000 cells/well, 100 µL, overage 10 %, Cs 1.2e6. */
    private fun fillSeedingC1() {
        rule.onNodeWithTag("nWells").performTextReplacement("60")
        rule.onNodeWithTag("amountMantissa").performTextReplacement("5")
        rule.onNodeWithTag("amountExponent").performTextReplacement("3")
        rule.onNodeWithTag("workingVolUnit").performScrollTo().performClick()
        rule.onNodeWithTag("workingVolUnit_µL").performScrollTo().performClick()
        rule.onNodeWithTag("workingVol").performTextReplacement("100")
        rule.onNodeWithTag("stockConcMantissa").performTextReplacement("1.2")
        rule.onNodeWithTag("stockConcExponent").performTextReplacement("6")
        rule.onNodeWithTag("overage").performTextReplacement("10")
    }

    @Test
    fun seeding_c1_results() {
        setSeeding()
        fillSeedingC1()
        rule.onNodeWithTag("resultTable").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Total cells").assertIsDisplayed()
        rule.onNodeWithText("Dispense", substring = true).assertIsDisplayed()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        shot("seeding-results")
    }

    @Test
    fun seeding_c1_dark() {
        setSeeding(dark = true)
        fillSeedingC1()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        shot("seeding-dark")
    }

    /** Worked example C3: 6-well, 6 wells, 2e4 cells/cm², 2 mL, overage 0, Cs 1e5, 2 mL of stock. */
    @Test
    fun seeding_c3_insufficient() {
        setSeeding()
        rule.onNodeWithTag("vesselField").performScrollTo().performClick()
        rule.onNodeWithTag("vesselOption_1").performScrollTo().performClick() // 6-well
        rule.onNodeWithTag("nWells").performTextReplacement("6")
        rule.onNodeWithTag("mode_cells/cm²").performScrollTo().performClick()
        rule.onNodeWithTag("amountMantissa").performTextReplacement("2")
        rule.onNodeWithTag("amountExponent").performTextReplacement("4")
        rule.onNodeWithTag("workingVol").performTextReplacement("2")
        rule.onNodeWithTag("stockConcMantissa").performTextReplacement("1")
        rule.onNodeWithTag("stockConcExponent").performTextReplacement("5")
        rule.onNodeWithTag("stockVol").performScrollTo().performTextReplacement("2")
        rule.onNodeWithTag("overage").performTextReplacement("0")
        rule.onNodeWithText("Max wells").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Not enough stock", substring = true).performScrollTo().assertIsDisplayed()
        shot("seeding-insufficient")
    }

    /** Worked example C4: source 75 cm², 10 mL resuspended, 1:5, T75 destination (75 cm², 15 mL). */
    private fun fillSplitC4() {
        rule.onNodeWithTag("destVesselField").performScrollTo().performClick()
        rule.onNodeWithTag("destVesselOption_3").performScrollTo().performClick() // T75
        rule.onNodeWithTag("sourceArea").performTextReplacement("75")
        rule.onNodeWithTag("resuspended").performTextReplacement("10")
        rule.onNodeWithTag("ratioN").performTextReplacement("5")
        rule.onNodeWithTag("destArea").performTextReplacement("75")
        rule.onNodeWithTag("destVol").performTextReplacement("15")
    }

    @Test
    fun split_c4_results() {
        setSplit()
        fillSplitC4()
        rule.onNodeWithText("2.00 mL").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        shot("split-results")
    }

    @Test
    fun split_c4_dark() {
        setSplit(dark = true)
        fillSplitC4()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        shot("split-dark")
    }

    /** Worked example C6: T75, N0 1e6, Td 24 h, lag 0, confluent 1e5 cells/cm², 48 h. */
    private fun fillPassageForwardC6() {
        rule.onNodeWithTag("vesselField").performScrollTo().performClick()
        rule.onNodeWithTag("vesselOption_3").performScrollTo().performClick() // T75
        rule.onNodeWithTag("doublingTime").performScrollTo().performTextReplacement("24")
        rule.onNodeWithTag("lag").performTextReplacement("0")
        rule.onNodeWithTag("confluentMantissa").performTextReplacement("1")
        rule.onNodeWithTag("confluentExponent").performTextReplacement("5")
        rule.onNodeWithTag("hours").performTextReplacement("48")
        rule.onNodeWithTag("n0Mantissa").performTextReplacement("1")
        rule.onNodeWithTag("n0Exponent").performTextReplacement("6")
    }

    @Test
    fun passage_c6_forward() {
        setPassage()
        fillPassageForwardC6()
        rule.onNodeWithText("53.3 %").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        shot("passage-forward-results")
    }

    @Test
    fun passage_c6_dark() {
        setPassage(dark = true)
        fillPassageForwardC6()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        shot("passage-dark")
    }

    /** Worked example C7: T75, Td 24 h, lag 0, confluent 1e5 cells/cm², 80 % at 72 h. */
    @Test
    fun passage_c7_backward() {
        setPassage()
        rule.onNodeWithTag("passageMode_Ready at a given time").performScrollTo().performClick()
        rule.onNodeWithTag("vesselField").performScrollTo().performClick()
        rule.onNodeWithTag("vesselOption_3").performScrollTo().performClick() // T75
        rule.onNodeWithTag("doublingTime").performScrollTo().performTextReplacement("24")
        rule.onNodeWithTag("lag").performTextReplacement("0")
        rule.onNodeWithTag("confluentMantissa").performTextReplacement("1")
        rule.onNodeWithTag("confluentExponent").performTextReplacement("5")
        rule.onNodeWithTag("hours").performTextReplacement("72")
        rule.onNodeWithTag("targetConfluence").performTextReplacement("80")
        rule.onNodeWithText("Seed now (N0)").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        shot("passage-backward-results")
    }

    /** Worked example C10: 1e6 → 4e6 cells in 48 h. */
    @Test
    fun doublingTime_c10_results() {
        setDoublingTime()
        rule.onNodeWithText("24.0 h").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("protocol").performScrollTo().assertIsDisplayed()
        shot("doubling-time-results")
    }

    @Test
    fun doublingTime_c10_dark() {
        setDoublingTime(dark = true)
        rule.onNodeWithText("24.0 h").performScrollTo().assertIsDisplayed()
        shot("doubling-time-dark")
    }
}
