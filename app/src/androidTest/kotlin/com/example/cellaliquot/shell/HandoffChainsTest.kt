package com.example.cellaliquot.shell

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cellaliquot.data.InMemorySettingsStore
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.core.ui.PlateEvent
import com.example.labtools.core.ui.WellPosition
import com.example.labtools.data.CompoundEntity
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import com.example.labtools.feature.protein.ProteinViewModel
import com.example.labtools.feature.protein.SampleForm
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The handoff chains on a device, through the real shell and an in-memory
 * database. Same flows as the Robolectric ShellEndToEndTest; CI runs these.
 */
@RunWith(AndroidJUnit4::class)
class HandoffChainsTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: LabToolsDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = LabToolsDatabase.inMemory(context)
        val container = AppContainer(db, InMemorySettingsRepository(), InMemoryFavourites(), InMemorySettingsStore())
        rule.setContent { LabToolsTheme(dark = false) { LabToolsApp(container) } }
        rule.waitForIdle()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun click(tag: String) {
        runCatching { rule.onNodeWithTag(tag).performScrollTo() }
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performScrollTo().performTextClearance()
        rule.onNodeWithTag(tag).performTextInput(text)
    }

    /** Cells chain: aliquot calculator, then Seeding with Cs and viability; Passage, then Seeding with N0. */
    @Test
    fun cellsChain_aliquotAndPassageIntoSeeding() {
        click("tool_aliquot")
        type("stockMantissa", "2.4"); type("stockExponent", "6"); type("stockVolume", "10")
        type("targetMantissa", "1"); type("targetExponent", "6"); type("aliquotVolume", "1")
        click("advancedToggle")
        type("viability", "90")
        click("calculate")
        click("useInSeeding")
        rule.onNodeWithTag("stockConcMantissa").assertTextEquals("2.4")
        rule.onNodeWithTag("viability").assertTextEquals("90")

        click("navHome")
        click("tool_passage")
        type("n0Mantissa", "3"); type("n0Exponent", "5")
        click("useInSeeding")
        rule.onNodeWithTag("amountMantissa").assertTextEquals("3")
        rule.onNodeWithTag("amountExponent").assertTextEquals("5")
    }

    /** Compounds chain: Stock maker into Working dilution. Protein chain: BSA assay into Loading. */
    @Test
    fun compoundsAndProteinChains() {
        val compound = CompoundEntity(name = "Testamide", mwGPerMol = 300.0, purity = 0.98)
        val id = runBlocking { db.compoundDao().insert(compound) }
        click("tool_stock")
        click("compound")
        rule.onNodeWithTag("compoundOption_$id").performClick()
        type("mass", "5")
        type("conc", "10")
        click("useInWorkingDilution")
        rule.onNodeWithTag("c1").assertTextEquals("10")
        rule.onNodeWithTag("mw").assertTextEquals("300")

        click("navHome")
        click("tool_protein")
        val vm = ViewModelProvider(rule.activity)[ProteinViewModel::class.java]
        rule.runOnUiThread { vm.setUpScenarioA() }
        rule.waitForIdle()
        click("tab_Results")
        click("sendToLoading")
        rule.onNodeWithText("Below target: lane holds only 16.22 µg").assertExists()
    }
}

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

private fun pos(name: String) = WellPosition(name[0] - 'A', name.drop(1).toInt() - 1)

private fun ProteinViewModel.setUpScenarioA() {
    pasteOdBlock(
        (0 until 8).joinToString("\n") { r ->
            (1..12).joinToString("\t") { c -> scenarioAOds["${'A' + r}$c"]?.toString().orEmpty() }
        },
    )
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
