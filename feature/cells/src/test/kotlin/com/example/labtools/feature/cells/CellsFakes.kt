package com.example.labtools.feature.cells

import com.example.labtools.data.CellLineDao
import com.example.labtools.data.CellLineEntity
import com.example.labtools.data.VesselDao
import com.example.labtools.data.VesselEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory vessel library for ViewModel and UI tests. Only the reads are used. */
class FakeVesselDao(initial: List<VesselEntity> = DEFAULT_TEST_VESSELS) : VesselDao {
    private val state = MutableStateFlow(initial)

    override fun observeAll(): Flow<List<VesselEntity>> = state
    override fun observe(id: Long): Flow<VesselEntity?> = state.map { l -> l.firstOrNull { it.id == id } }
    override suspend fun get(id: Long): VesselEntity? = state.value.firstOrNull { it.id == id }
    override suspend fun getAll(): List<VesselEntity> = state.value
    override suspend fun insert(entity: VesselEntity): Long = error("not used in these tests")
    override suspend fun update(entity: VesselEntity) = error("not used in these tests")
    override suspend fun delete(entity: VesselEntity) = error("not used in these tests")
    override suspend fun deleteById(id: Long) = error("not used in these tests")
}

/** In-memory cell-line library. Records doubling-time saves for assertions. */
class FakeCellLineDao(initial: List<CellLineEntity> = DEFAULT_TEST_LINES) : CellLineDao {
    private val state = MutableStateFlow(initial)
    val savedDoublingTimes = mutableListOf<Pair<Long, Double>>()

    override fun observeAll(): Flow<List<CellLineEntity>> = state
    override fun observe(id: Long): Flow<CellLineEntity?> = state.map { l -> l.firstOrNull { it.id == id } }
    override suspend fun get(id: Long): CellLineEntity? = state.value.firstOrNull { it.id == id }
    override suspend fun insert(entity: CellLineEntity): Long = error("not used in these tests")
    override suspend fun update(entity: CellLineEntity) = error("not used in these tests")
    override suspend fun delete(entity: CellLineEntity) = error("not used in these tests")
    override suspend fun deleteById(id: Long) = error("not used in these tests")

    override suspend fun updateDoublingTime(id: Long, doublingTimeH: Double): Int {
        savedDoublingTimes += id to doublingTimeH
        return if (state.value.any { it.id == id }) 1 else 0
    }
}

/** Ids: 1 = 96-well, 2 = 6-well, 3 = T25, 4 = T75. */
val DEFAULT_TEST_VESSELS: List<VesselEntity> = listOf(
    VesselEntity(id = 1, name = "96-well", areaCm2 = 0.32, workingVolMl = 0.1),
    VesselEntity(id = 2, name = "6-well", areaCm2 = 9.5, workingVolMl = 2.0),
    VesselEntity(id = 3, name = "T25", areaCm2 = 25.0, workingVolMl = 5.0),
    VesselEntity(id = 4, name = "T75", areaCm2 = 75.0, workingVolMl = 15.0),
)

/**
 * Ids: 1 = HeLa (min seeding 1e5/cm², so low densities warn),
 * 2 = no minimum. Confluent density 1e5 cells/cm².
 */
val DEFAULT_TEST_LINES: List<CellLineEntity> = listOf(
    CellLineEntity(id = 1, name = "HeLa", doublingTimeH = 24.0, lagH = 0.0,
        confluentDensityPerCm2 = 1e5, minSeedingDensityPerCm2 = 1e5),
    CellLineEntity(id = 2, name = "HEK293", doublingTimeH = 30.0, lagH = 0.0,
        confluentDensityPerCm2 = 1e5, minSeedingDensityPerCm2 = null),
)
