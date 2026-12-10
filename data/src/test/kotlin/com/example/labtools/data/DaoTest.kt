package com.example.labtools.data

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.protein.AssayInput
import com.example.labtools.calc.protein.LoadingSettings
import com.example.labtools.calc.protein.Plate
import com.example.labtools.calc.protein.Sample
import com.example.labtools.calc.protein.analyzeAssay
import com.example.labtools.calc.western.BlockingAgent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Every DAO: insert, query (list and by id), update, delete, and the list
 * Flow re-emitting after each change. Uses an unseeded in-memory database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DaoTest {
    private lateinit var db: LabToolsDatabase

    @Before
    fun setUp() {
        db = emptyDb()
    }

    @After
    fun tearDown() {
        db.close()
    }

    /**
     * The shared CRUD script. [insert] returns the new id; [edit] changes a
     * row; [id] reads an entity's id. Checks the list Flow after each step.
     */
    private fun <E> crud(
        observeAll: () -> Flow<List<E>>,
        observe: (Long) -> Flow<E?>,
        get: suspend (Long) -> E?,
        insert: suspend (E) -> Long,
        update: suspend (E) -> Unit,
        delete: suspend (E) -> Unit,
        deleteById: suspend (Long) -> Unit,
        id: (E) -> Long,
        first: E,
        second: E,
        edit: (E) -> E
    ) = runBlocking {
        val list = FlowRecorder(observeAll(), this)
        list.awaitMatching { it.isEmpty() }

        val id1 = insert(first)
        val stored1 = get(id1)!!
        assertEquals(id1, id(stored1))
        list.awaitMatching { it.size == 1 && id(it[0]) == id1 }
        assertEquals(stored1, observe(id1).first())

        val id2 = insert(second)
        list.awaitMatching { it.size == 2 }

        val edited = edit(stored1)
        update(edited)
        assertEquals(edited, get(id1))
        list.awaitMatching { rows -> rows.any { it == edited } }

        delete(edited)
        assertNull(get(id1))
        list.awaitMatching { it.size == 1 && id(it[0]) == id2 }

        deleteById(id2)
        assertNull(get(id2))
        assertNull(observe(id2).first())
        list.awaitMatching { it.isEmpty() }
        list.cancel()
    }

    @Test
    fun cellLineDao_crudAndFlow() {
        val dao = db.cellLineDao()
        crud(
            dao::observeAll, dao::observe, dao::get, dao::insert, dao::update, dao::delete, dao::deleteById,
            id = { it.id },
            first = CellLineEntity(name = "HeLa", doublingTimeH = 24.0, lagH = 6.0, confluentDensityPerCm2 = 1.5e5, minSeedingDensityPerCm2 = 5e3, notes = "ATCC CCL-2"),
            second = CellLineEntity(name = "HEK293", doublingTimeH = 30.0, confluentDensityPerCm2 = 2e5),
            edit = { it.copy(notes = "edited", lagH = 8.0) }
        )
    }

    @Test
    fun cellLineDao_updateDoublingTime() = runBlocking {
        val dao = db.cellLineDao()
        val id = dao.insert(CellLineEntity(name = "HeLa", doublingTimeH = 24.0, confluentDensityPerCm2 = 1.5e5))
        assertEquals(1, dao.updateDoublingTime(id, 21.7))
        assertEquals(21.7, dao.get(id)!!.doublingTimeH, 0.0)
        assertEquals(0, dao.updateDoublingTime(id + 100, 10.0))
    }

    @Test
    fun cellLineDao_listIsSortedByNameIgnoringCase() = runBlocking {
        val dao = db.cellLineDao()
        listOf("mcf7", "A549", "HeLa").forEach { dao.insert(CellLineEntity(name = it, doublingTimeH = 24.0, confluentDensityPerCm2 = 1e5)) }
        assertEquals(listOf("A549", "HeLa", "mcf7"), dao.observeAll().first().map { it.name })
    }

    @Test
    fun compoundDao_crudAndFlow() {
        val dao = db.compoundDao()
        crud(
            dao::observeAll, dao::observe, dao::get, dao::insert, dao::update, dao::delete, dao::deleteById,
            id = { it.id },
            first = CompoundEntity(
                name = "Staurosporine", mwGPerMol = 466.53, purity = 0.98, solvent = "DMSO",
                stockConcsMm = listOf(10.0, 1.0), maxSolubilityMm = 20.0,
                maxAqueousConc = Conc(5.0, ConcUnit.UM).toStored(), storageNotes = "−20 °C, dark"
            ),
            second = CompoundEntity(name = "Cisplatin", mwGPerMol = 300.05, solvent = "0.9% NaCl"),
            edit = { it.copy(stockConcsMm = listOf(5.0), maxAqueousConc = null) }
        )
    }

    @Test
    fun compoundDao_storesListsAndConcentration() = runBlocking {
        val dao = db.compoundDao()
        val id = dao.insert(
            CompoundEntity(name = "X", mwGPerMol = 100.0, stockConcsMm = listOf(10.0, 0.5),
                maxAqueousConc = Conc(2.5, ConcUnit.UG_PER_ML).toStored())
        )
        val row = dao.get(id)!!
        assertEquals(listOf(10.0, 0.5), row.stockConcsMm)
        assertEquals(Conc(2.5, ConcUnit.UG_PER_ML), row.maxAqueousConcOrNull())
        assertNull(row.maxSolubilityMm)
    }

    @Test
    fun vesselDao_crudAndFlow() {
        val dao = db.vesselDao()
        crud(
            dao::observeAll, dao::observe, dao::get, dao::insert, dao::update, dao::delete, dao::deleteById,
            id = { it.id },
            first = VesselEntity(name = "384-well", areaCm2 = 0.056, workingVolMl = 0.05),
            second = VesselEntity(name = "T225", areaCm2 = 225.0, workingVolMl = 45.0),
            edit = { it.copy(areaCm2 = 0.06) }
        )
    }

    @Test
    fun antibodyDao_crudAndFlow() {
        val dao = db.antibodyDao()
        crud(
            dao::observeAll, dao::observe, dao::get, dao::insert, dao::update, dao::delete, dao::deleteById,
            id = { it.id },
            first = AntibodyEntity(
                name = "anti-β-actin", host = "mouse", dilution = AntibodyDilutionDto.Ratio(5000.0),
                blockingAgent = BlockingAgent.MILK, blockingPct = 5.0, kind = AntibodyKind.PRIMARY
            ),
            second = AntibodyEntity(
                name = "anti-mouse HRP", host = "goat",
                dilution = AntibodyDilutionDto.Concentration(stockMgPerMl = 1.0, targetUgPerMl = 0.1),
                kind = AntibodyKind.SECONDARY
            ),
            edit = { it.copy(dilution = AntibodyDilutionDto.Ratio(10000.0), blockingAgent = BlockingAgent.BSA) }
        )
    }

    @Test
    fun antibodyDao_observeByKind() = runBlocking {
        val dao = db.antibodyDao()
        dao.insert(AntibodyEntity(name = "p", dilution = AntibodyDilutionDto.Ratio(1000.0), kind = AntibodyKind.PRIMARY))
        dao.insert(AntibodyEntity(name = "s", dilution = AntibodyDilutionDto.Ratio(5000.0), kind = AntibodyKind.SECONDARY))
        assertEquals(listOf("s"), dao.observeByKind(AntibodyKind.SECONDARY).first().map { it.name })
        assertEquals(listOf("p"), dao.observeByKind(AntibodyKind.PRIMARY).first().map { it.name })
    }

    @Test
    fun bufferRecipeDao_crudAndFlow() {
        val dao = db.bufferRecipeDao()
        crud(
            dao::observeAll, dao::observe, dao::get, dao::insert, dao::update, dao::delete, dao::deleteById,
            id = { it.id },
            first = SeedData.RUNNING_BUFFER.toEntity(),
            second = SeedData.TBST.toEntity(),
            edit = { it.copy(components = it.components + BufferComponentDto.PercentWV("NaCl", 0.8)) }
        )
    }

    @Test
    fun assayRunDao_crudAndFlow() {
        val dao = db.assayRunDao()
        val input = AssayInput(plate = Plate.defaultTemplate(), samples = listOf(Sample("Ctrl", gel = 1)))
        val result = analyzeAssay(input)
        crud(
            dao::observeAll, dao::observe, dao::get, dao::insert, dao::update, dao::delete, dao::deleteById,
            id = { it.id },
            first = assayRunEntity("Run 1", 1_000L, input, result, LoadingSettings(targetUg = 30.0)),
            second = assayRunEntity("Run 2", 2_000L, input, result),
            edit = { it.copy(name = "Run 1 (repeat)", loadingSettings = null) }
        )
    }

    @Test
    fun assayRunDao_newestFirst() = runBlocking {
        val dao = db.assayRunDao()
        val input = AssayInput(plate = Plate.blank(), samples = emptyList())
        val result = analyzeAssay(input)
        dao.insert(assayRunEntity("old", 1L, input, result))
        dao.insert(assayRunEntity("new", 2L, input, result))
        assertEquals(listOf("new", "old"), dao.observeAll().first().map { it.name })
    }

    @Test
    fun plateTemplateDao_crudAndFlow() {
        val dao = db.plateTemplateDao()
        val plate = Plate.defaultTemplate().update("E1") { it.copy(label = "Ctrl") }
        crud(
            dao::observeAll, dao::observe, dao::get, dao::insert, dao::update, dao::delete, dao::deleteById,
            id = { it.id },
            first = plate.toTemplateEntity("Mine"),
            second = Plate.blank().toTemplateEntity("Blank"),
            edit = { it.copy(layout = it.toPlate().update("H12") { w -> w.copy(empty = true) }.toLayoutDto()) }
        )
    }

    @Test
    fun logEntryDao_crudAndFlow() {
        val dao = db.logEntryDao()
        crud(
            dao::observeAll, dao::observe, dao::get, dao::insert, dao::update, dao::delete, dao::deleteById,
            id = { it.id },
            first = LogEntryEntity(dateMillis = 10L, tool = "Seeding", inputsJson = """{"nWells":96}""", protocolText = "1. Mix.\n2. Seed."),
            second = LogEntryEntity(dateMillis = 20L, tool = "C1V1", inputsJson = "{}", protocolText = "Dilute."),
            edit = { it.copy(protocolText = "edited") }
        )
    }

    @Test
    fun logEntryDao_ordersAndDeleteAll() = runBlocking {
        val dao = db.logEntryDao()
        dao.insert(LogEntryEntity(dateMillis = 30L, tool = "b", inputsJson = "{}", protocolText = ""))
        dao.insert(LogEntryEntity(dateMillis = 10L, tool = "a", inputsJson = "{}", protocolText = ""))
        assertEquals(listOf("b", "a"), dao.observeAll().first().map { it.tool })
        assertEquals(listOf("a", "b"), dao.getAllChronological().map { it.tool })
        dao.deleteAll()
        assertEquals(emptyList<LogEntryEntity>(), dao.getAllChronological())
    }
}
