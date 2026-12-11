package com.example.labtools.feature.western

import androidx.test.core.app.ApplicationProvider
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.western.BlockingAgent
import com.example.labtools.data.AntibodyDilutionDto
import com.example.labtools.data.AntibodyEntity
import com.example.labtools.data.AntibodyKind
import com.example.labtools.data.InMemorySettingsRepository
import com.example.labtools.data.LabToolsDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AntibodyViewModelTest {
    private lateinit var db: LabToolsDatabase
    private lateinit var vm: AntibodyViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = LabToolsDatabase.inMemory(ApplicationProvider.getApplicationContext())
        vm = AntibodyViewModel(db.antibodyDao(), InMemorySettingsRepository())
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    /** Waits until the state matches (the database answers on its own thread). */
    private fun await(match: (AntibodyUiState) -> Boolean): AntibodyUiState = runBlocking {
        withTimeout(5_000) { vm.uiState.first(match) }
    }

    @Test
    fun saveAsNew_storesTheDilutionAndListsIt() {
        vm.edit { copy(ratio = "5000") }
        vm.setDraftName("anti-GAPDH")
        vm.setDraftHost("rabbit")
        vm.saveAsNew()
        val state = await { s -> s.saved.any { it.name == "anti-GAPDH" } }
        val saved = state.saved.single { it.name == "anti-GAPDH" }
        assertEquals("rabbit", saved.host)
        assertEquals(AntibodyDilutionDto.Ratio(5000.0), saved.dilution)
        assertEquals(AntibodyKind.PRIMARY, saved.kind)
        assertEquals("Saved anti-GAPDH.", state.draft.message)
    }

    @Test
    fun blankName_isRejectedAndNothingIsSaved() {
        vm.saveAsNew()
        val state = await { it.draft.nameError != null }
        assertEquals("Enter a name for the antibody.", state.draft.nameError)
        assertTrue(state.saved.isEmpty())
    }

    @Test
    fun unreadableDilution_isNotSaved() {
        vm.edit { copy(ratio = "abc") }
        vm.setDraftName("bad")
        vm.saveAsNew()
        val state = await { it.draft.message == "Fix the dilution before saving." }
        assertTrue(state.saved.isEmpty())
    }

    @Test
    fun select_loadsTheFormAndTheSaveFields() {
        runBlocking {
            db.antibodyDao().insert(
                AntibodyEntity(
                    name = "anti-tubulin", host = "mouse",
                    dilution = AntibodyDilutionDto.Concentration(stockMgPerMl = 1.0, targetUgPerMl = 0.5),
                    blockingAgent = BlockingAgent.BSA, blockingPct = 5.0, kind = AntibodyKind.SECONDARY,
                ),
            )
        }
        val entity = await { it.saved.isNotEmpty() }.saved.single()
        vm.select(entity)
        val state = await { it.form.kind == DilutionKind.CONCENTRATION }
        assertEquals(1.0, checkNotNull(state.form.stock.value), 1e-12)
        assertEquals(ConcUnit.MG_PER_ML, state.form.stock.unit)
        assertEquals(0.5, checkNotNull(state.form.target.value), 1e-12)
        assertEquals("5.0", state.form.blockingPct)
        assertEquals(BlockingAgent.BSA, state.form.blockingAgent)
        assertEquals(entity.id, state.draft.selectedId)
        assertEquals(AntibodyKind.SECONDARY, state.draft.kind)
        assertEquals("Loaded anti-tubulin.", state.draft.message)
    }

    @Test
    fun updateSelected_rewritesTheSameRow() {
        vm.edit { copy(ratio = "1000") }
        vm.setDraftName("anti-actin")
        vm.saveAsNew()
        val saved = await { s -> s.saved.any { it.name == "anti-actin" } }.saved.single { it.name == "anti-actin" }
        vm.select(saved)
        await { it.draft.selectedId == saved.id }
        vm.edit { copy(ratio = "2000") }
        vm.updateSelected()
        await { it.draft.message == "Updated anti-actin." }
        val stored = runBlocking { db.antibodyDao().get(saved.id) }
        assertEquals(AntibodyDilutionDto.Ratio(2000.0), stored?.dilution)
        assertEquals(1, await { true }.saved.size)
    }

    @Test
    fun deleteSelected_removesTheRow() {
        vm.setDraftName("anti-old")
        vm.saveAsNew()
        val saved = await { s -> s.saved.any { it.name == "anti-old" } }.saved.single()
        vm.select(saved)
        vm.deleteSelected()
        val state = await { it.saved.isEmpty() }
        assertEquals("Deleted.", state.draft.message)
        assertEquals(null, state.draft.selectedId)
    }

    @Test
    fun minimumPipetteVolume_comesFromSettings() {
        assertEquals(2.0, await { true }.minPipetteUl, 1e-12)
    }
}
