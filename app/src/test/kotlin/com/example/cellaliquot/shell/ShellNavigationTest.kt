package com.example.cellaliquot.shell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.cellaliquot.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The hand-rolled back stack: pure logic, and rotation through the real activity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w800dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShellNavigationTest {

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun rotation_keepsTheBackStackAndTheTypedValues() {
        rule.onNodeWithTag("tool_split").performScrollTo().performClick()
        rule.onNodeWithTag("sourceArea").performScrollTo().performTextReplacement("150")
        rule.waitForIdle()

        rule.activityRule.scenario.recreate()
        rule.waitForIdle()

        // Still on Split, with what was typed.
        rule.onNodeWithTag("navBack").assertIsDisplayed()
        rule.onNodeWithTag("sourceArea").assertTextEquals("150")

        rule.onNodeWithTag("navBack").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tool_split").assertIsDisplayed()
    }

    @Test
    fun backStack_pushPopAndHome() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = com.example.labtools.data.LabToolsDatabase.inMemory(app)
        val vm = ShellViewModel(
            AppContainer(
                db, com.example.labtools.data.InMemorySettingsRepository(), InMemoryFavourites(),
                com.example.cellaliquot.data.InMemorySettingsStore(),
            ),
        )
        assertEquals(listOf<Destination>(Destination.Home), vm.stack.value.map { it.destination })
        vm.push(Destination.Passage)
        vm.deliver(ResultHandoff.ToSeeding(cellsPerVessel = 1e6))
        assertEquals(
            listOf(Destination.Home, Destination.Passage, Destination.Seeding),
            vm.stack.value.map { it.destination },
        )
        assertEquals(ResultHandoff.ToSeeding(cellsPerVessel = 1e6), vm.stack.value.last().handoff)
        // Every entry has its own ViewModel owner, and a popped one is dropped.
        val seedingOwner = vm.ownerFor(vm.stack.value.last().id)
        assertTrue(seedingOwner !== vm.ownerFor(vm.stack.value[1].id))
        vm.pop()
        assertEquals(Destination.Passage, vm.stack.value.last().destination)
        assertTrue(seedingOwner !== vm.ownerFor(2))
        vm.push(Destination.Seeding)
        vm.goHome()
        assertEquals(listOf<Destination>(Destination.Home), vm.stack.value.map { it.destination })
        vm.pop()
        assertEquals(1, vm.stack.value.size)
        db.close()
    }

    @Test
    fun orderTools_putsStarredFirst_keepingCatalogueOrder() {
        val ordered = orderTools(AllTools, setOf("buffer", "split")).map { it.id }
        assertEquals(listOf("split", "buffer"), ordered.take(2))
        assertEquals(AllTools.size, ordered.size)
        assertEquals(AllTools.map { it.id }.filter { it != "split" && it != "buffer" }, ordered.drop(2))
        assertEquals(AllTools.map { it.id }, orderTools(AllTools, emptySet()).map { it.id })
    }

    @Test
    fun favourites_persistInDataStore() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val file = java.io.File(app.cacheDir, "fav-test-${System.nanoTime()}.preferences_pb")
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
        val store = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = scope) { file }
        val repo = DataStoreFavourites(store)
        runBlocking {
            assertEquals(emptySet<String>(), repo.favourites.first())
            repo.toggle("seeding"); repo.toggle("buffer")
            assertEquals(setOf("seeding", "buffer"), DataStoreFavourites(store).favourites.first())
            repo.toggle("seeding")
            assertEquals(setOf("buffer"), repo.favourites.first())
        }
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }
}
