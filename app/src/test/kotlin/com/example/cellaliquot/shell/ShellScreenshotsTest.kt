package com.example.cellaliquot.shell

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.cellaliquot.data.InMemorySettingsStore
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import com.example.labtools.data.LogEntryEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Saves the shell's own screens (home, settings, log, aliquot) to docs/screens/app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShellScreenshotsTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: LabToolsDatabase
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val app: Application = ApplicationProvider.getApplicationContext()
        db = LabToolsDatabase.inMemory(app)
        container = AppContainer(db, InMemorySettingsRepository(), InMemoryFavourites(), InMemorySettingsStore(),
            clock = { 1_765_400_000_000L })
    }

    @After
    fun tearDown() {
        rule.activityRule.scenario.close()
        db.close()
    }

    private fun launch() {
        rule.setContent { LabToolsTheme(dark = false) { LabToolsApp(container) } }
        rule.waitForIdle()
    }

    private fun click(tag: String) {
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    private fun save(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val dir = File("../docs/screens/app").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun home() {
        launch()
        click("star_protein")
        click("star_seeding")
        save("home")
    }

    @Test
    fun settings() {
        launch()
        click("openSettings")
        save("settings")
    }

    @Test
    fun log() {
        runBlocking {
            val dao = db.logEntryDao()
            dao.insert(LogEntryEntity(dateMillis = 1_765_300_000_000L, tool = "Seeding",
                inputsJson = "{}", protocolText = "1. Mix 275.0 µL cell suspension + 6.33 mL medium."))
            dao.insert(LogEntryEntity(dateMillis = 1_765_390_000_000L, tool = "BSA assay",
                inputsJson = "{}", protocolText = "1. READY – R = 0.9999, R² = 0.9998"))
        }
        launch()
        click("openLog")
        save("log")
    }

    @Test
    fun aliquot() {
        launch()
        click("tool_aliquot")
        save("aliquot")
    }
}
