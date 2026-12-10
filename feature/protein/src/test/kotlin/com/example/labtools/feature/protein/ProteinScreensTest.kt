package com.example.labtools.feature.protein

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.labtools.calc.protein.SampleConcentration
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.core.ui.PlateMode
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import java.io.File
import java.io.FileOutputStream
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.labtools.core.ui.PlateGrid

/**
 * Compose UI tests for the protein screens (spec §3.5, Western) and the
 * screenshots saved to docs/screens/protein/.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w800dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProteinScreensTest {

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

    /** The assay routes, switching to Loading once a handoff happens (as the app shell does). */
    private fun setApp() {
        rule.setContent {
            LabToolsTheme(dark = false) {
                var handoff by remember { mutableStateOf<List<SampleConcentration>?>(null) }
                val h = handoff
                if (h == null) {
                    ProteinAssayRoute(vm, onSendToLoading = { handoff = it })
                } else {
                    LoadingRoute(vm, handoff = h)
                }
            }
        }
    }

    private fun tab(label: String) {
        rule.onNodeWithTag("tab_$label").performClick()
        rule.waitForIdle()
    }

    private fun save(name: String) {
        rule.waitForIdle()
        val bitmap = captureRoot()
        val dir = File("../../docs/screens/protein").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * The whole window as a bitmap. Robolectric's paused looper never delivers the frame that
     * onRoot().captureToImage() waits for, so the decor view is drawn directly after the UI is idle.
     */
    private fun captureRoot(): Bitmap {
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        return bitmap
    }

    private fun setClipboard(text: String) {
        val clipboard = ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("od", text))
    }

    // ----- Interaction tests -----

    @Test
    fun pasteFromClipboard_showsReadyBanner_andCtrlConcentration() {
        vm.setUpScenarioALabels()
        setApp()
        setClipboard(odBlock(scenarioAOds))
        tab("Plate")
        rule.onNodeWithTag("pasteOds").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("READY – R = 0.9999, R² = 0.9998").assertExists()
        tab("Results")
        assertTrue(rule.onAllNodesWithText("1.831").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun statusBanner_emptyPlateSaysNoReadings() {
        setApp()
        rule.onNodeWithText("CHECK: no plate readings – paste the 8 × 12 block").assertExists()
    }

    @Test
    fun statusBanner_labelledWellWithoutOdAndUnknownLabel() {
        vm.setUpScenarioA(extraOds = mapOf("H12" to 0.300))
        setApp()
        vm.label("H11", "Ctrl")
        rule.waitForIdle()
        rule.onNodeWithText("CHECK: 1 labelled well(s) have no OD reading").assertExists()
        vm.label("H11", null)
        vm.label("H12", "Mystery")
        rule.waitForIdle()
        rule.onNodeWithText("CHECK: 1 sample well(s) are not in the sample list").assertExists()
    }

    @Test
    fun labelModes_applyLabelExcludeAndEmpty() {
        rule.setContent {
            LabToolsTheme(dark = false) {
                val state by vm.state.collectAsStateWithLifecycle()
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PlateGrid(
                        plate = state.plate.toPlateMap(),
                        mode = state.mode,
                        onModeChange = { vm.setMode(it) },
                        onEvent = { vm.onPlateEvent(it) },
                        brushLabel = state.brushLabel,
                        onBrushLabelChange = { vm.setBrushLabel(it) },
                    )
                }
            }
        }
        vm.setBrushLabel("Ctrl")
        rule.waitForIdle()
        rule.onNodeWithTag("well_H1").performScrollTo()
        rule.onNodeWithTag("well_H1").assertIsDisplayed()
        rule.onNodeWithTag("well_H1").performClick()
        rule.waitForIdle()
        assertEquals("Ctrl", vm.state.value.plate["H1"].label)

        rule.onNodeWithText(PlateMode.EXCLUDE.label).performClick()
        rule.onNodeWithTag("well_H2").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(vm.state.value.plate["H2"].excluded)

        rule.onNodeWithText(PlateMode.EMPTY.label).performClick()
        rule.onNodeWithTag("well_H3").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(vm.state.value.plate["H3"].empty)
    }

    @Test
    fun sendToLoading_thenLoadingShowsOtx5BelowTarget() {
        vm.setUpScenarioA()
        setApp()
        tab("Results")
        rule.onNodeWithTag("sendToLoading").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("heatReminder").assertTextEquals("Heat at 70 °C for 10 min before loading")
        rule.onNodeWithText("Below target: lane holds only 16.22 µg").assertExists()
    }

    @Test
    fun setupScreen_rejectsBadNumberAndAddsSample() {
        setApp()
        rule.onNodeWithTag("csrc.input").performTextReplacement("abc")
        rule.waitForIdle()
        rule.onNodeWithTag("csrc.error").assertExists()
        rule.onNodeWithTag("csrc.input").performTextReplacement("2")
        rule.onNodeWithTag("add_sample").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(1, vm.state.value.form.samples.size)
        rule.onNodeWithTag("sample_name_0").performTextReplacement("Ctrl")
        rule.waitForIdle()
        assertEquals("Ctrl", vm.state.value.form.samples.single().name)
    }

    // ----- Screenshots -----

    @Test
    fun screenshots() {
        vm.setUpScenarioA()
        setApp()
        save("setup")
        tab("Plate")
        save("plate")
        tab("Curve")
        save("curve")
        tab("Results")
        save("results")
        tab("Methods")
        save("methods")
        tab("Results")
        rule.onNodeWithTag("sendToLoading").performScrollTo().performClick()
        rule.waitForIdle()
        save("loading")
        assertTrue(File("../../docs/screens/protein/loading.png").exists())
    }
}
