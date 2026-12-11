package com.example.cellaliquot.shell

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.cellaliquot.data.InMemorySettingsStore
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Saves the screenshots used in the user guide (docs/guide) for the shell and the
 * cell aliquot tool. Each aliquot shot is produced by typing the worked example from
 * the spec's test table (module specs, cell aliquot spec section 8, row 1) into the real
 * screen, and each test asserts the result text the shot shows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuideScreenshotsTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: LabToolsDatabase
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val app: Application = ApplicationProvider.getApplicationContext()
        db = LabToolsDatabase.inMemory(app)
        container = AppContainer(
            db, InMemorySettingsRepository(), InMemoryFavourites(), InMemorySettingsStore(),
            clock = { 1_765_400_000_000L },
        )
    }

    @After
    fun tearDown() {
        rule.activityRule.scenario.close()
        db.close()
    }

    private fun launch(dark: Boolean = false) {
        rule.setContent { LabToolsTheme(dark = dark) { LabToolsApp(container) } }
        rule.waitForIdle()
    }

    private fun click(tag: String) {
        rule.onNodeWithTag(tag).performScrollTo().performClick()
        rule.waitForIdle()
    }

    /** For controls that are not inside a scrolling column (top bars, the home grid). */
    private fun tap(tag: String) {
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    private fun type(tag: String, text: String) {
        rule.onNodeWithTag(tag).performScrollTo().performTextClearance()
        rule.onNodeWithTag(tag).performTextInput(text)
    }

    /** Spec row 1: Cs = 2.4e6 cells/mL, Vs = 10 mL, Ct = 1e6 cells/mL, Va = 1 mL, overage 0. */
    private fun enterSpecRow1() {
        type("stockMantissa", "2.4"); type("stockExponent", "6")
        type("stockVolume", "10")
        type("targetMantissa", "1"); type("targetExponent", "6")
        type("aliquotVolume", "1")
        click("advancedToggle")
        type("overage", "0")
    }

    private fun calculate() {
        click("calculate")
        rule.onNodeWithTag("headline").assertTextEquals("24 aliquots of 1.00 mL")
        rule.onNodeWithText("Combine 10.00 mL cell stock + 14.00 mL medium (24.00 mL total).").assertIsDisplayed()
        rule.onNodeWithText("416.7 µL").assertIsDisplayed()
    }

    private fun save(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val dir = File("../docs/guide/img/app").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun home() {
        launch()
        tap("star_protein")
        tap("star_seeding")
        save("home")
    }

    @Test
    fun settings() {
        launch()
        tap("openSettings")
        save("settings")
    }

    @Test
    fun aliquotInputs() {
        launch()
        tap("tool_aliquot")
        enterSpecRow1()
        rule.waitForIdle()
        save("aliquot-inputs")
    }

    @Test
    fun aliquotResults() {
        launch()
        tap("tool_aliquot")
        enterSpecRow1()
        calculate()
        save("aliquot-results")
    }

    /** Saves the aliquot result to the log through the real button, then shows the log and one entry. */
    @Test
    fun logListAndEntry() {
        launch()
        tap("tool_aliquot")
        enterSpecRow1()
        calculate()
        click("saveToLog")
        tap("navHome")
        tap("openLog")
        save("log-list")

        val entries = runBlocking { db.logEntryDao().getAllChronological() }
        assertEquals(1, entries.size)
        tap("log_${entries.single().id}")
        rule.onNodeWithTag("logProtocol").assertTextContains("Combine 10.00 mL", substring = true)
        save("log-entry")
    }
}
