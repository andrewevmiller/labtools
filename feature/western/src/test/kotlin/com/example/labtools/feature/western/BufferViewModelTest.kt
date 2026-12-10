package com.example.labtools.feature.western

import androidx.test.core.app.ApplicationProvider
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.core.ui.QuantityEntry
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BufferViewModelTest {
    private lateinit var db: LabToolsDatabase
    private lateinit var vm: BufferViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = LabToolsDatabase.inMemory(ApplicationProvider.getApplicationContext())
        vm = BufferViewModel(db.bufferRecipeDao())
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun await(match: (BufferUiState) -> Boolean): BufferUiState = runBlocking {
        withTimeout(5_000) { vm.uiState.first(match) }
    }

    private fun addStockComponent(name: String, stockX: String) {
        vm.addComponent()
        val key = vm.uiState.value.editor.components.last().key
        vm.editComponent(key) { copy(kind = ComponentKind.STOCK, name = name, stockX = stockX, finalX = "1") }
    }

    @Test
    fun seededLibrary_isListed() {
        val state = await { it.recipes.size >= 2 }
        assertEquals(
            setOf("1× TBST", "1× Tris-glycine-SDS running buffer"),
            state.recipes.map { it.name }.toSet(),
        )
    }

    @Test
    fun saveNewRecipe_insertsAndSelectsIt() {
        vm.setName("10x TBS")
        addStockComponent("Tris", "10")
        vm.save()
        val state = await { s -> s.recipes.any { it.name == "10x TBS" } }
        val row = state.recipes.single { it.name == "10x TBS" }
        assertEquals(row.id, state.editor.selectedId)
        assertEquals("Saved 10x TBS.", state.editor.message)
        assertNull(row.seedKey)
        assertEquals(false, row.isDefault)
    }

    @Test
    fun unnamedRecipe_isRejected() {
        addStockComponent("Tris", "10")
        vm.save()
        val state = await { it.editor.nameError != null }
        assertEquals("Name the recipe.", state.editor.nameError)
        assertTrue(state.recipes.none { it.name.isBlank() })
    }

    @Test
    fun invalidComponent_blocksSaving() {
        vm.setName("Broken")
        vm.addComponent()
        vm.save()
        val state = await { it.editor.message == "Fix the recipe before saving." }
        assertTrue(state.recipes.none { it.name == "Broken" })
    }

    @Test
    fun select_loadsComponentsIntoTheEditor() {
        val tbst = await { it.recipes.isNotEmpty() }.recipes.single { it.name == "1× TBST" }
        vm.select(tbst)
        val state = await { it.editor.selectedId == tbst.id }
        assertEquals("1× TBST", state.editor.name)
        assertEquals(listOf("10× TBS", "Tween-20"), state.editor.components.map { it.name })
        assertEquals(ComponentKind.STOCK, state.editor.components[0].kind)
        assertEquals("10.0", state.editor.components[0].stockX)
        assertEquals(ComponentKind.PERCENT_VV, state.editor.components[1].kind)
        assertEquals("0.1", state.editor.components[1].pct)
    }

    @Test
    fun saveSelected_updatesTheRowAndKeepsSeedFields() {
        val tbst = await { it.recipes.isNotEmpty() }.recipes.single { it.name == "1× TBST" }
        vm.select(tbst)
        await { it.editor.selectedId == tbst.id }
        vm.setName("1× TBST (lab)")
        vm.save()
        val state = await { s -> s.recipes.any { it.name == "1× TBST (lab)" } }
        assertEquals("Updated 1× TBST (lab).", state.editor.message)
        val stored = runBlocking { db.bufferRecipeDao().get(tbst.id) }
        assertEquals("1× TBST (lab)", stored?.name)
        assertEquals(tbst.seedKey, stored?.seedKey)
        assertEquals(tbst.isDefault, stored?.isDefault)
    }

    @Test
    fun deleteSelected_removesTheRecipe() {
        vm.setName("Temporary")
        addStockComponent("Tris", "10")
        vm.save()
        val row = await { s -> s.recipes.any { it.name == "Temporary" } }.recipes.single { it.name == "Temporary" }
        vm.select(row)
        await { it.editor.selectedId == row.id }
        vm.deleteSelected()
        val state = await { s -> s.recipes.none { it.name == "Temporary" } }
        assertNull(state.editor.selectedId)
        assertEquals("Deleted.", state.editor.message)
    }

    @Test
    fun finalVolumeAndFactorArePartOfTheScale() {
        addStockComponent("TBS", "10")
        vm.setFinalVol(QuantityEntry("500", VolumeUnit.ML))
        vm.setConcentration("2")
        val state = await { it.evaluation.scaled != null }
        assertEquals(500.0, state.evaluation.scaled!!.finalVolMl, 1e-9)
        assertEquals(2.0, state.evaluation.concentration!!, 1e-12)
        assertEquals(ConcUnit.MM, state.editor.components.first().molar.unit)
    }
}
