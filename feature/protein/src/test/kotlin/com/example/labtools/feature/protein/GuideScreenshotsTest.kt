package com.example.labtools.feature.protein

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots for the user guide (docs/guide/protein/). Each shot is set up by typing the
 * spec §3.5 golden inputs into the screens, and asserts the key result text is on screen.
 * Output: docs/guide/img/protein/.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h3000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuideScreenshotsTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: LabToolsDatabase
    private lateinit var vm: ProteinViewModel

    @Before
    fun setUp() {
        db = LabToolsDatabase.inMemory(ApplicationProvider.getApplicationContext())
        vm = ProteinViewModel(db.assayRunDao(), db.plateTemplateDao(), InMemorySettingsRepository(), clock = { 1_000L })
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun setApp(dark: Boolean = false) {
        rule.setContent {
            LabToolsTheme(dark = dark) {
                ProteinAssayRoute(vm, onSendToLoading = {})
            }
        }
    }

    private fun tab(label: String) {
        rule.onNodeWithTag("tab_$label").performClick()
        rule.waitForIdle()
    }

    private fun setClipboard(text: String) {
        val clipboard = ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("od", text))
    }

    /** Asserts that [text] is on screen (as a whole or as part of a node's text). */
    private fun assertShows(text: String) {
        rule.waitForIdle()
        assertTrue(
            "Expected on screen: $text",
            rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    private fun save(name: String) {
        rule.waitForIdle()
        val bitmap = captureRoot()
        val dir = File("../../docs/guide/img/protein").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * The whole window as a bitmap. Robolectric's paused looper never delivers the frame that
     * onRoot().captureToImage() waits for, so the decor view is drawn directly after the UI is idle.
     */
    private fun captureRoot(): Bitmap {
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    /** Types one sample row into the Loading screen (adds the row first). */
    private fun addLoadingSample(index: Int, name: String, conc: String, gel: String) {
        rule.onNodeWithTag("add_lsample").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("lsample_name_$index").performTextReplacement(name)
        rule.onNodeWithTag("lsample_conc_$index").performTextReplacement(conc)
        if (gel.isNotEmpty()) rule.onNodeWithTag("lsample_gel_$index").performTextReplacement(gel)
        rule.waitForIdle()
    }

    @Test
    fun assayScreens() {
        // Golden plate (spec 3.5, B1-B10): labels, exclusions, empty wells and Setup values, then paste the OD block.
        vm.setUpScenarioALabels()
        setClipboard(odBlock(scenarioAOds))
        setApp()
        tab("Plate")
        rule.onNodeWithTag("pasteOds").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Pasted 33 readings.").assertExists()
        assertShows("READY – R = 0.9999, R² = 0.9998")
        save("protein-plate")

        tab("Setup")
        assertShows("READY – R = 0.9999, R² = 0.9998")
        assertShows("Dilution factor (Vinit + Vsw) / Vinit = 2.000")
        save("protein-setup")

        tab("Curve")
        assertShows("0.10623333") // slope, B4
        assertShows("0.99983876") // R², B4
        save("protein-curve")

        tab("Results")
        assertShows("1.831") // Ctrl, B6 (1.8313461 µg/µL)
        assertShows("Below 1") // Dilute, B9
        // The flag column is at the right edge of a narrow phone: scroll the table to it.
        rule.onNodeWithText("Below 1").performScrollTo()
        save("protein-results")

        tab("Methods")
        assertShows("1.8313") // Ctrl example, B6
        save("protein-methods")
    }

    @Test
    fun checkStatusShot() {
        // B11: a labelled well (H11) with no OD reading.
        vm.setUpScenarioA()
        vm.label("H11", "Ctrl")
        setApp()
        tab("Plate")
        assertShows("CHECK: 1 labelled well(s) have no OD reading")
        // H11 is past column 7 on a narrow phone: scroll the plate sideways to it.
        rule.onNodeWithTag("well_H11").performScrollTo()
        save("protein-check")
    }

    @Test
    fun darkResultsShot() {
        vm.setUpScenarioA()
        setApp(dark = true)
        tab("Results")
        assertShows("Below 1")
        save("protein-dark")
    }

    @Test
    fun loadingOkShot() {
        // Loading W1: manual entry, workbook defaults.
        rule.setContent { LabToolsTheme(dark = false) { LoadingRoute(vm) } }
        addLoadingSample(0, "A", "2.0", "")
        addLoadingSample(1, "B", "3.0", "")
        assertShows("10.000000") // A lysate and volume for target, W1
        assertShows("100.000") // A totals for 5 lanes, W1
        rule.onAllNodesWithText("100.000")[0].performScrollTo()
        save("loading-ok")
    }

    @Test
    fun loadingBelowTargetShot() {
        // Loading W2: W1 plus C at 1.0 µg/µL, all on gel 1.
        rule.setContent { LabToolsTheme(dark = false) { LoadingRoute(vm) } }
        addLoadingSample(0, "A", "2.0", "1")
        addLoadingSample(1, "B", "3.0", "1")
        addLoadingSample(2, "C", "1.0", "1")
        assertShows("Below target: lane holds only 13.0 µg")
        assertShows("13.000") // load volume on gel 1, W2
        rule.onNodeWithText("Below target", substring = true).performScrollTo()
        save("loading-below-target")
    }
}
