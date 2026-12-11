package com.example.labtools.feature.compounds

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.Conc
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.data.CompoundEntity
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.toStored
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots for the user guide (docs/guide/compounds/). Each shot is made
 * after the test types the worked example's inputs into the real screen, and
 * each test asserts the key result text first, so a shot never shows a number
 * the app doesn't produce. Saves into docs/guide/img/compounds/.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuideScreenshotsTest {
    @get:org.junit.Rule val rule = composeHostRule()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performTextReplacement(text)
        rule.waitForIdle()
    }

    private fun pickUnit(tag: String, unitLabel: String) {
        rule.onNodeWithTag("${tag}Unit").performClick()
        rule.onNodeWithTag("${tag}Unit_$unitLabel").performClick()
        rule.waitForIdle()
    }

    /** Stock maker, spec D1 (and D5: the same result table shows 4.505 mg/mL). */
    @Test
    fun stockMaker_D1_results() {
        rule.setContent { LabToolsTheme { StockMakerRoute(FakeCompoundDao()) } }
        rule.waitForIdle()
        type("mw", "450.5")
        type("mass", "2.3")
        type("conc", "10")
        rule.onNodeWithTag("resultCell_1_1").assertTextEquals("510.5 µL")
        rule.assertShows("4.505 mg/mL")
        rule.saveGuideShot("stock-maker-results")
    }

    @Test
    fun stockMaker_D1_dark() {
        rule.setContent { LabToolsTheme(dark = true) { StockMakerRoute(FakeCompoundDao()) } }
        rule.waitForIdle()
        type("mw", "450.5")
        type("mass", "2.3")
        type("conc", "10")
        rule.assertShows("510.5 µL")
        rule.saveGuideShot("stock-maker-dark")
    }

    /** Working dilution, spec D3: 10 mM to 10 µM in 10 mL, no intermediate. */
    @Test
    fun workingDilution_D3_results() {
        rule.setContent {
            LabToolsTheme { WorkingDilutionRoute(FakeCompoundDao(), InMemorySettingsRepository()) }
        }
        rule.waitForIdle()
        type("c1", "10")
        type("c2", "10")
        type("v2", "10")
        rule.onNodeWithTag("resultCell_1_1").assertTextEquals("10.0 µL")
        rule.onNodeWithTag("resultCell_5_1").assertTextEquals("0.10 %")
        rule.saveGuideShot("working-dilution-results")
    }

    @Test
    fun workingDilution_D3_dark() {
        rule.setContent {
            LabToolsTheme(dark = true) { WorkingDilutionRoute(FakeCompoundDao(), InMemorySettingsRepository()) }
        }
        rule.waitForIdle()
        type("c1", "10")
        type("c2", "10")
        type("v2", "10")
        rule.assertShows("10.0 µL")
        rule.saveGuideShot("working-dilution-dark")
    }

    /**
     * Working dilution, spec D4: 10 mM to 1 µM in 10 mL. The 1 µL transfer is
     * below the 2 µL minimum, so the app makes a 1:10 intermediate. The vehicle
     * line is 0.10 % with a solvent intermediate, and 0.01 % with an aqueous one.
     */
    @Test
    fun workingDilution_D4_intermediate() {
        rule.setContent {
            LabToolsTheme { WorkingDilutionRoute(FakeCompoundDao(), InMemorySettingsRepository()) }
        }
        rule.waitForIdle()
        type("c1", "10")
        type("c2", "1")
        type("v2", "10")
        rule.assertShows("Make the 1:10 intermediate")
        rule.assertShows("9.990 mL of diluent")
        rule.assertShows("Final vehicle: 0.10 %")
        rule.saveGuideShot("working-dilution-intermediate")

        rule.onNodeWithTag("diluent_Aqueous").performClick()
        rule.waitForIdle()
        rule.assertShows("Final vehicle: 0.01 %")
        rule.saveGuideShot("working-dilution-intermediate-aqueous")
    }

    /** Compound library with two example compounds. There is no spec row for this screen. */
    @Test
    fun compoundLibrary_list() {
        val dao = FakeCompoundDao(
            listOf(
                CompoundEntity(
                    id = 1, name = "Compound A", mwGPerMol = 450.5, purity = 0.98, solvent = "DMSO",
                    stockConcsMm = listOf(10.0), maxSolubilityMm = 5.0,
                    maxAqueousConc = Conc(20.0, ConcUnit.UM).toStored(),
                ),
                CompoundEntity(id = 2, name = "Compound B", mwGPerMol = 300.0, purity = 1.0, solvent = "DMSO"),
            )
        )
        rule.setContent { LabToolsTheme { CompoundLibraryRoute(dao) } }
        rule.waitForIdle()
        rule.assertShows("Compound A")
        rule.assertShows("MW 450.5 g/mol")
        rule.saveGuideShot("compound-library-list")
    }

    @Test
    fun compoundLibrary_dark() {
        val dao = FakeCompoundDao(
            listOf(
                CompoundEntity(
                    id = 1, name = "Compound A", mwGPerMol = 450.5, purity = 0.98, solvent = "DMSO",
                    stockConcsMm = listOf(10.0), maxSolubilityMm = 5.0,
                ),
            )
        )
        rule.setContent { LabToolsTheme(dark = true) { CompoundLibraryRoute(dao) } }
        rule.waitForIdle()
        rule.assertShows("Compound A")
        rule.saveGuideShot("compound-library-dark")
    }
}

/** Saves the current screen as `docs/guide/img/compounds/<name>.png`, relative to the module directory. */
private fun AndroidComposeTestRule<*, ComponentActivity>.saveGuideShot(name: String) {
    waitForIdle()
    val view = activity.window.decorView
    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(bitmap))
    val dir = File("../../docs/guide/img/compounds")
    dir.mkdirs()
    FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
