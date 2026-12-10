package com.example.labtools.feature.compounds

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.core.ui.LabToolsTheme
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.data.CompoundEntity
import com.example.labtools.data.toStored
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun draft(name: String = "Compound C", mw: String = "450.5") = CompoundDraft(
    name = name, mwText = mw, purityText = "99", solvent = "DMSO", stockConcsText = "10; 50"
)

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CompoundLibraryViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun save_newCompound_storesPurityAsFractionAndStockList() {
        val dao = FakeCompoundDao()
        val vm = CompoundLibraryViewModel(dao)
        vm.startNew()
        vm.editDraft { draft() }
        vm.save()
        val saved = dao.all.single()
        assertEquals("Compound C", saved.name)
        assertEquals(450.5, saved.mwGPerMol, 1e-9)
        assertEquals(0.99, saved.purity, 1e-9)
        assertEquals(listOf(10.0, 50.0), saved.stockConcsMm)
        assertEquals(null, vm.state.value.draft)
    }

    @Test
    fun save_invalid_keepsDraftAndShowsErrors() {
        val dao = FakeCompoundDao()
        val vm = CompoundLibraryViewModel(dao)
        vm.startNew()
        vm.editDraft { draft(name = "  ", mw = "0") }
        vm.save()
        assertTrue(vm.state.value.errors.containsKey("name"))
        assertTrue(vm.state.value.errors.containsKey("mwGPerMol"))
        assertNotNull(vm.state.value.draft)
        assertTrue(dao.all.isEmpty())
    }

    @Test
    fun purityAbove100_isRejected() {
        val (entity, errors) = draft().copy(purityText = "101").toEntity()
        assertEquals(null, entity)
        assertTrue(errors.containsKey("purity"))
    }

    @Test
    fun maxSolubilityAndAqueous_areStoredInTheirUnits() {
        val (entity, errors) = draft().copy(
            maxSolubility = QuantityEntry("0.5", ConcUnit.MM),
            maxAqueous = QuantityEntry("20", ConcUnit.UM)
        ).toEntity()
        assertTrue(errors.isEmpty())
        assertEquals(0.5, entity!!.maxSolubilityMm!!, 1e-12)
        assertEquals("UM", entity.maxAqueousConc!!.unit)
        assertEquals(20.0, entity.maxAqueousConc!!.value, 1e-12)
    }

    @Test
    fun edit_updatesExistingRow() {
        val dao = FakeCompoundDao(listOf(CompoundEntity(id = 5, name = "Old", mwGPerMol = 100.0)))
        val vm = CompoundLibraryViewModel(dao)
        vm.startEdit(dao.all.single())
        vm.editDraft { it.copy(name = "New") }
        vm.save()
        assertEquals("New", dao.all.single().name)
        assertEquals(5L, dao.all.single().id)
    }

    @Test
    fun delete_removesRow() {
        val dao = FakeCompoundDao(listOf(CompoundEntity(id = 5, name = "Old", mwGPerMol = 100.0)))
        val vm = CompoundLibraryViewModel(dao)
        vm.delete(5)
        assertTrue(dao.all.isEmpty())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompoundLibraryScreenTest {
    @get:org.junit.Rule val rule = composeHostRule()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun addEditDelete_throughUi_andScreenshot() {
        val dao = FakeCompoundDao(
            listOf(
                CompoundEntity(
                    id = 1, name = "Compound A", mwGPerMol = 450.5, purity = 0.98, solvent = "DMSO",
                    stockConcsMm = listOf(10.0), maxSolubilityMm = 5.0,
                    maxAqueousConc = Conc(20.0, ConcUnit.UM).toStored()
                ),
                CompoundEntity(id = 2, name = "Compound B", mwGPerMol = 300.0),
            )
        )
        rule.setContent { LabToolsTheme { CompoundLibraryRoute(dao) } }
        rule.waitForIdle()

        rule.onNodeWithTag("compound_1").assertTextContains("Compound A", substring = true)
        rule.onNodeWithTag("compound_1").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("mw").assertTextContains("450.5")
        rule.onNodeWithTag("mw").performTextReplacement("451")
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        assertEquals(451.0, dao.all.first { it.id == 1L }.mwGPerMol, 1e-9)

        rule.onNodeWithTag("addCompound").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("name").performTextReplacement("")
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("error_name").assertIsDisplayed()
        rule.onNodeWithTag("mw").performTextReplacement("1,5")
        rule.onNodeWithTag("name").performTextReplacement("Compound D")
        rule.onNodeWithTag("save").performClick()
        rule.waitForIdle()
        assertTrue(dao.all.any { it.name == "Compound D" && it.mwGPerMol == 1.5 })

        rule.onNodeWithTag("compound_2").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("delete").performClick()
        rule.onNodeWithTag("confirmDelete").performClick()
        rule.waitForIdle()
        assertTrue(dao.all.none { it.id == 2L })

        rule.saveScreenshot("compound_library")
    }
}
