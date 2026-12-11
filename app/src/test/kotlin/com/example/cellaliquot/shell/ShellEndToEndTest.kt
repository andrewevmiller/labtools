package com.example.cellaliquot.shell

import android.app.Application
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.cellaliquot.data.InMemorySettingsStore
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.core.ui.PlateEvent
import com.example.labtools.core.ui.WellPosition
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import com.example.labtools.feature.protein.ProteinViewModel
import com.example.labtools.feature.protein.SampleForm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Gate 4: the handoff chains, the log and its export, favourites and settings,
 * all driven through the real shell with an in-memory database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w800dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShellEndToEndTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var app: Application
    private lateinit var db: LabToolsDatabase
    private lateinit var settings: InMemorySettingsRepository
    private lateinit var favourites: InMemoryFavourites
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = LabToolsDatabase.inMemory(app)
        settings = InMemorySettingsRepository()
        favourites = InMemoryFavourites()
        container = AppContainer(db, settings, favourites, InMemorySettingsStore(), clock = { 1_765_000_000_000L })
    }

    @After
    fun tearDown() {
        // The compose rule finishes the activity only after @After, so stop it
        // first: otherwise its Room flows can query the closed database (flaky).
        rule.activityRule.scenario.close()
        db.close()
    }

    private fun launch() {
        rule.setContent { LabToolsTheme(dark = false) { LabToolsApp(container) } }
        rule.waitForIdle()
    }

    private fun open(toolId: String) {
        rule.onNodeWithTag("tool_$toolId").performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun click(tag: String) {
        // Bars and buttons outside a scroll container can't be scrolled to; they are already on screen.
        runCatching { rule.onNodeWithTag(tag).performScrollTo() }
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performScrollTo().performTextClearance()
        rule.onNodeWithTag(tag).performTextInput(text)
    }

    private fun waitFor(timeoutMs: Long = 10_000, condition: () -> Boolean) {
        rule.waitUntil(timeoutMs) { rule.waitForIdle(); condition() }
    }

    // ---- handoffs ------------------------------------------------------------------------

    @Test
    fun aliquotResult_toSeeding_showsCsAndViability() {
        launch()
        open("aliquot")
        type("stockMantissa", "2.4"); type("stockExponent", "6"); type("stockVolume", "10")
        type("targetMantissa", "1"); type("targetExponent", "6"); type("aliquotVolume", "1")
        click("advancedToggle")
        type("viability", "90")
        click("calculate")
        click("useInSeeding")

        rule.onNodeWithTag("stockConcMantissa").assertTextEquals("2.4")
        rule.onNodeWithTag("stockConcExponent").assertTextEquals("6")
        rule.onNodeWithTag("viability").assertTextEquals("90")
    }

    @Test
    fun aliquotWithoutViability_toSeeding_leavesViabilityBlank() {
        launch()
        open("aliquot")
        type("stockMantissa", "2.4"); type("stockExponent", "6"); type("stockVolume", "10")
        type("targetMantissa", "1"); type("targetExponent", "6"); type("aliquotVolume", "1")
        click("calculate")
        click("useInSeeding")

        rule.onNodeWithTag("stockConcMantissa").assertTextEquals("2.4")
        rule.onNodeWithTag("viability").assertTextEquals("")
    }

    @Test
    fun passage_toSeeding_prefillsN0AsCellsPerVessel() {
        launch()
        open("passage")
        type("n0Mantissa", "3"); type("n0Exponent", "5")
        click("useInSeeding")

        rule.onNodeWithTag("amountMantissa").assertTextEquals("3")
        rule.onNodeWithTag("amountExponent").assertTextEquals("5")
        rule.onNodeWithTag("nWells").assertTextEquals("1")
        // Back returns to the passage planner.
        click("navBack")
        rule.onNodeWithTag("n0Mantissa").assertTextEquals("3")
    }

    @Test
    fun stockMaker_toWorkingDilution_prefillsC1AndCompound() {
        launch()
        val compound = com.example.labtools.data.CompoundEntity(name = "Testamide", mwGPerMol = 300.0, purity = 0.98)
            .let { it.copy(id = runBlocking { db.compoundDao().insert(it) }) }
        open("stock")
        click("compound")
        rule.onNodeWithTag("compoundOption_${compound.id}").performClick()
        type("mass", "5")
        type("conc", "10")
        click("useInWorkingDilution")

        rule.onNodeWithTag("c1").assertTextEquals("10")
        rule.onNodeWithTag("compound").assertTextContains(compound.name, substring = true)
        rule.onNodeWithTag("mw").assertTextEquals("300")
    }

    @Test
    fun bsaAssay_toLoading_flagsOtx5() {
        launch()
        open("protein")
        val vm = ViewModelProvider(rule.activity)[ProteinViewModel::class.java]
        rule.runOnUiThread { vm.setUpScenarioA() }
        rule.waitForIdle()
        click("tab_Results")
        click("sendToLoading")

        rule.onNodeWithTag("heatReminder").assertTextEquals("Heat at 70 °C for 10 min before loading")
        rule.onNodeWithText("Below target: lane holds only 16.22 µg").assertExists()
        // The same ViewModel serves both screens: going back, the assay is still there.
        click("navBack")
        click("tab_Results")
        rule.onNodeWithTag("sendToLoading").assertExists()
    }

    // ---- log -----------------------------------------------------------------------------

    @Test
    fun saveToLog_thenOpenLog_thenExportCsv() {
        launch()
        open("doubling")
        click("saveToLog")
        waitFor { runBlocking { db.logEntryDao().getAllChronological() }.isNotEmpty() }

        val saved = runBlocking { db.logEntryDao().getAllChronological() }.single()
        assertEquals("Doubling time", saved.tool)
        assertEquals(1_765_000_000_000L, saved.dateMillis)
        assertTrue(saved.inputsJson, saved.inputsJson.startsWith("{") && saved.inputsJson.contains("\"deltaHours\":\"48\""))
        assertTrue(saved.protocolText, saved.protocolText.startsWith("Doubling time\n\n1. "))

        click("navHome")
        click("openLog")
        waitFor { runCatching { rule.onNodeWithTag("log_${saved.id}").assertIsDisplayed() }.isSuccess }
        click("exportCsv")
        waitFor { shadowOf(app).peekNextStartedActivity() != null }

        val chooser = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals("text/csv", send.type)
        assertTrue(send.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)!!.toString().contains("fileprovider"))
        val csv = File(File(app.cacheDir, "exports"), "labtools-log.csv").readText()
        assertTrue(csv.startsWith("﻿Date,Tool,Inputs,Protocol\r\n"))
        assertTrue(csv, csv.contains(",Doubling time,"))
    }

    @Test
    fun log_listsNewestFirst_showsDetail_andDeletes() {
        runBlocking {
            val dao = db.logEntryDao()
            dao.insert(com.example.labtools.data.LogEntryEntity(dateMillis = 1_000_000_000_000L, tool = "Older", inputsJson = "{}", protocolText = "1. old"))
            dao.insert(com.example.labtools.data.LogEntryEntity(dateMillis = 1_700_000_000_000L, tool = "Newer", inputsJson = "{\"a\":1}", protocolText = "1. new step"))
        }
        launch()
        click("openLog")
        val ids = runBlocking { db.logEntryDao().observeAll().first() }
        waitFor { runCatching { rule.onNodeWithTag("log_${ids[1].id}").assertIsDisplayed() }.isSuccess }
        assertEquals(listOf("Newer", "Older"), ids.map { it.tool })
        val top = rule.onNodeWithTag("log_${ids[0].id}").fetchSemanticsNode().positionInRoot.y
        val bottom = rule.onNodeWithTag("log_${ids[1].id}").fetchSemanticsNode().positionInRoot.y
        assertTrue(top < bottom)

        click("log_${ids[0].id}")
        rule.onNodeWithTag("logProtocol").assertTextEquals("1. new step")
        rule.onNodeWithTag("logInputs").assertTextEquals("{\"a\":1}")
        click("deleteLogEntry")
        click("confirmDeleteLog")
        waitFor { runBlocking { db.logEntryDao().getAllChronological() }.size == 1 }
        rule.onNodeWithTag("log_${ids[1].id}").assertIsDisplayed()
    }

    // ---- favourites ----------------------------------------------------------------------

    @Test
    fun starringATool_putsItFirst() {
        launch()
        rule.onNodeWithTag("favourites").assertDoesNotExist()
        click("star_buffer")
        waitFor { runBlocking { favourites.favourites.first() } == setOf("buffer") }
        rule.onNodeWithTag("fav_buffer").assertIsDisplayed()

        // Inside its group the starred tool leads: top-left, ahead of the BSA assay.
        val buffer = rule.onNodeWithTag("tool_buffer").fetchSemanticsNode().positionInRoot
        val assay = rule.onNodeWithTag("tool_protein").fetchSemanticsNode().positionInRoot
        assertEquals(buffer.y, assay.y, 0.5f)
        assertTrue(buffer.x < assay.x)
        // And the Favourites section sits above every group.
        val fav = rule.onNodeWithTag("fav_buffer").fetchSemanticsNode().positionInRoot
        val seeding = rule.onNodeWithTag("tool_seeding").fetchSemanticsNode().positionInRoot
        assertTrue(fav.y < seeding.y)

        click("star_buffer")
        waitFor { runBlocking { favourites.favourites.first() }.isEmpty() }
        rule.onNodeWithTag("favourites").assertDoesNotExist()
    }

    @Test
    fun favouritesSection_followsCatalogueOrder() {
        favourites = InMemoryFavourites(setOf("buffer", "seeding"))
        container = AppContainer(db, settings, favourites, InMemorySettingsStore())
        launch()
        val seeding = rule.onNodeWithTag("fav_seeding").fetchSemanticsNode().positionInRoot
        val buffer = rule.onNodeWithTag("fav_buffer").fetchSemanticsNode().positionInRoot
        assertEquals(seeding.y, buffer.y, 0.5f)
        assertTrue(seeding.x < buffer.x)
    }

    // ---- settings ------------------------------------------------------------------------

    @Test
    fun settings_showErrorsPerField_andSaveWhenValid() {
        launch()
        click("openSettings")
        rule.onNodeWithTag("set_defaultOverage").assertTextEquals("10")
        rule.onNodeWithTag("set_defaultMaxVehicle").assertTextEquals("0.1")

        rule.onNodeWithTag("set_defaultOverage").performTextReplacement("150")
        rule.onNodeWithTag("set_minPipetteUl").performTextReplacement("abc")
        click("settingsSave")
        rule.onNodeWithTag("error_defaultOverage").assertIsDisplayed()
        rule.onNodeWithTag("error_minPipetteUl").assertIsDisplayed()
        rule.onNodeWithText("Enter a number.").assertExists()
        rule.onNodeWithTag("error_defaultSpinLoss").assertDoesNotExist()
        assertEquals(0.10, runBlocking { settings.settings.first() }.defaultOverage, 1e-12)

        rule.onNodeWithTag("set_defaultOverage").performTextReplacement("12.5")
        rule.onNodeWithTag("set_minPipetteUl").performTextReplacement("1")
        click("settingsSave")
        waitFor { runBlocking { settings.settings.first() }.defaultOverage == 0.125 }
        assertEquals(1.0, runBlocking { settings.settings.first() }.minPipetteUl, 1e-12)
        rule.onNodeWithTag("settingsSaved").assertIsDisplayed()
    }

    @Test
    fun settings_changeReachesTheTools() {
        runBlocking { settings.save(runBlocking { settings.settings.first() }.copy(defaultOverage = 0.25)) }
        launch()
        open("seeding")
        waitFor { runCatching { rule.onNodeWithTag("overage").assertTextEquals("25") }.isSuccess }
    }
}

// ---- scenario A (spec §3.5), the same plate the protein module tests use ----------------

private val scenarioAOds: Map<String, Double> = mapOf(
    "A1" to 0.112, "B1" to 0.118, "C1" to 0.115,
    "A2" to 0.221, "B2" to 0.214, "C2" to 0.226,
    "A3" to 0.327, "B3" to 0.333, "C3" to 0.320,
    "A4" to 0.548, "B4" to 0.541, "C4" to 0.556,
    "A5" to 0.962, "B5" to 0.975, "C5" to 0.951,
    "A6" to 1.301, "B6" to 1.322, "C6" to 1.288,
    "A7" to 0.098, "B7" to 0.101, "C7" to 0.095,
    "E1" to 0.512, "F1" to 0.498, "G1" to 0.505,
    "E2" to 0.640, "F2" to 0.655, "G2" to 0.633,
    "E3" to 0.382, "F3" to 0.371, "G3" to 0.390,
    "E4" to 0.231, "F4" to 0.240, "G4" to 0.410,
)

private fun odBlock(ods: Map<String, Double>): String = (0 until 8).joinToString("\n") { r ->
    (1..12).joinToString("\t") { c -> ods["${'A' + r}$c"]?.toString().orEmpty() }
}

private fun pos(name: String) = WellPosition(name[0] - 'A', name.drop(1).toInt() - 1)

private fun ProteinViewModel.setUpScenarioA() {
    pasteOdBlock(odBlock(scenarioAOds))
    listOf("A6", "B6", "C6").forEach { onPlateEvent(PlateEvent.ToggleExcluded(pos(it))) }
    listOf("A7", "B7", "C7").forEach { onPlateEvent(PlateEvent.ToggleEmpty(pos(it))) }
    listOf("E", "F", "G").forEach { r ->
        onPlateEvent(PlateEvent.SetLabel(pos("${r}1"), "Ctrl"))
        onPlateEvent(PlateEvent.SetLabel(pos("${r}2"), "OTX-1"))
        onPlateEvent(PlateEvent.SetLabel(pos("${r}3"), "OTX-5"))
        onPlateEvent(PlateEvent.SetLabel(pos("${r}4"), "Dilute"))
    }
    onPlateEvent(PlateEvent.ToggleExcluded(pos("G4")))
    editForm {
        it.copy(
            waterAddedText = "4",
            samples = listOf(SampleForm("Ctrl", "1"), SampleForm("OTX-1", "1"), SampleForm("OTX-5", "2"), SampleForm("Dilute", "2")),
        )
    }
}
