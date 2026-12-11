package com.example.labtools.feature.compounds

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Assert.assertTrue
import com.example.labtools.data.CompoundDao
import com.example.labtools.data.CompoundEntity
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The rule every compounds UI test uses: a Compose host activity that can be drawn for screenshots. */
fun composeHostRule() = createAndroidComposeRule<ComponentActivity>()

/** An in-memory [CompoundDao] for ViewModel and UI tests. */
class FakeCompoundDao(initial: List<CompoundEntity> = emptyList()) : CompoundDao {
    private val rows = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1

    /** The current rows, for assertions. */
    val all: List<CompoundEntity> get() = rows.value

    override fun observeAll(): Flow<List<CompoundEntity>> =
        rows.map { list -> list.sortedBy { it.name.lowercase() } }

    override fun observe(id: Long): Flow<CompoundEntity?> = rows.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun get(id: Long): CompoundEntity? = rows.value.firstOrNull { it.id == id }

    override suspend fun insert(entity: CompoundEntity): Long {
        val id = nextId++
        rows.update { it + entity.copy(id = id) }
        return id
    }

    override suspend fun update(entity: CompoundEntity) {
        rows.update { list -> list.map { if (it.id == entity.id) entity else it } }
    }

    override suspend fun delete(entity: CompoundEntity) {
        rows.update { list -> list.filterNot { it.id == entity.id } }
    }

    override suspend fun deleteById(id: Long) {
        rows.update { list -> list.filterNot { it.id == id } }
    }
}

/** Asserts that some text on screen contains [fragment]. Protocol steps are plain text rows, so this searches the merged tree. */
fun AndroidComposeTestRule<*, ComponentActivity>.assertShows(fragment: String) {
    assertTrue("\"$fragment\" is not on screen", onAllNodesWithText(fragment, substring = true).fetchSemanticsNodes().isNotEmpty())
}

/**
 * Saves the current screen as `docs/screens/compounds/<name>.png`. The module
 * directory is the working directory, so the path is `../../docs/...`.
 *
 * The screen is drawn from the activity's decor view. `captureToImage()` waits
 * for a redraw that never comes under Robolectric's paused looper, so it times out.
 */
fun AndroidComposeTestRule<*, ComponentActivity>.saveScreenshot(name: String) {
    waitForIdle()
    val view = activity.window.decorView
    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(bitmap))
    val dir = File("../../docs/screens/compounds")
    dir.mkdirs()
    FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
