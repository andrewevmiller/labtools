package com.example.labtools.data

import com.example.labtools.calc.cells.DEFAULT_VESSELS
import com.example.labtools.calc.protein.Plate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class SeedTest {
    private lateinit var db: LabToolsDatabase

    @Before
    fun setUp() {
        db = seededDb()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun vessels_matchDefaultVesselsExactly() = runBlocking {
        val rows = db.vesselDao().getAll()
        assertEquals(DEFAULT_VESSELS, rows.map { it.toVessel() })
        assertTrue(rows.all { it.isDefault && it.note == SEED_NOTE_VENDOR && it.seedKey != null })
        assertEquals(DEFAULT_VESSELS.indices.toList(), rows.map { it.sortOrder })
    }

    @Test
    fun buffers_onlyTheTwoU6Recipes() = runBlocking {
        val rows = db.bufferRecipeDao().getAll()
        assertEquals(
            setOf(SeedData.RUNNING_BUFFER, SeedData.TBST),
            rows.map { it.toBufferRecipe() }.toSet()
        )
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.isDefault && it.note == SEED_NOTE_PROTOCOL })
    }

    @Test
    fun runningBuffer_isTheW9Composition() {
        val r = SeedData.RUNNING_BUFFER.components.map { it.toDto() }
        assertEquals(
            listOf(
                BufferComponentDto.Molar("Tris", 25.0, 121.14),
                BufferComponentDto.Molar("Glycine", 192.0, 75.07),
                BufferComponentDto.PercentWV("SDS", 0.1)
            ),
            r
        )
        assertEquals(
            listOf(BufferComponentDto.FromStock("10× TBS", 10.0, 1.0), BufferComponentDto.PercentVV("Tween-20", 0.1)),
            SeedData.TBST.components.map { it.toDto() }
        )
    }

    @Test
    fun plateTemplate_isTheDefaultTemplate() = runBlocking {
        val rows = db.plateTemplateDao().getAll()
        assertEquals(1, rows.size)
        val t = rows.single()
        assertEquals(SeedData.DEFAULT_PLATE_TEMPLATE_NAME, t.name)
        assertEquals(Plate.defaultTemplate(), t.toPlate())
        assertTrue(t.isDefault)
        assertEquals(SEED_NOTE_PROTOCOL, t.note)
    }

    @Test
    fun userTables_startEmpty() = runBlocking {
        assertTrue(db.cellLineDao().observeAll().first().isEmpty())
        assertTrue(db.compoundDao().observeAll().first().isEmpty())
        assertTrue(db.antibodyDao().observeAll().first().isEmpty())
        assertTrue(db.assayRunDao().observeAll().first().isEmpty())
        assertTrue(db.logEntryDao().observeAll().first().isEmpty())
    }

    @Test
    fun seedingTwice_addsNoRows() = runBlocking {
        val before = snapshot()
        db.reseed()
        db.reseed()
        assertEquals(before, snapshot())
    }

    @Test
    fun reseeding_keepsTheUsersEditsToSeededRows() = runBlocking {
        val dao = db.vesselDao()
        val t75 = dao.getAll().single { it.name == "T75" }
        dao.update(t75.copy(areaCm2 = 80.0, workingVolMl = 20.0))
        db.reseed()
        val rows = dao.getAll()
        assertEquals(DEFAULT_VESSELS.size, rows.size)
        assertEquals(80.0, rows.single { it.name == "T75" }.areaCm2, 0.0)
    }

    @Test
    fun seedingAnEmptyDatabase_addsTheSameRows() = runBlocking {
        val empty = emptyDb()
        try {
            SeedData.seed(empty.openHelper.writableDatabase)
            SeedData.seed(empty.openHelper.writableDatabase)
            assertEquals(DEFAULT_VESSELS, empty.vesselDao().getAll().map { it.toVessel() })
            assertEquals(2, empty.bufferRecipeDao().getAll().size)
            assertEquals(1, empty.plateTemplateDao().getAll().size)
        } finally {
            empty.close()
        }
    }

    private suspend fun snapshot() = listOf(
        db.vesselDao().getAll(),
        db.bufferRecipeDao().getAll(),
        db.plateTemplateDao().getAll()
    )
}
