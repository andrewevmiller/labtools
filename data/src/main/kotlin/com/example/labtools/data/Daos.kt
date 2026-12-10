package com.example.labtools.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/*
 * DAOs. Every list is a Flow that re-emits when its table changes. Each DAO
 * has the same core: observeAll(), observe(id), get(id), insert (returns the
 * new id), update, delete, deleteById. Libraries sort by name; dated tables
 * (runs, log) newest first.
 */

@Dao
interface CellLineDao {
    @Query("SELECT * FROM cell_lines ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<CellLineEntity>>

    @Query("SELECT * FROM cell_lines WHERE id = :id")
    fun observe(id: Long): Flow<CellLineEntity?>

    @Query("SELECT * FROM cell_lines WHERE id = :id")
    suspend fun get(id: Long): CellLineEntity?

    @Insert
    suspend fun insert(entity: CellLineEntity): Long

    @Update
    suspend fun update(entity: CellLineEntity)

    @Delete
    suspend fun delete(entity: CellLineEntity)

    @Query("DELETE FROM cell_lines WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Spec §1.4: save a measured doubling time back to the profile. Returns rows changed (0 or 1). */
    @Query("UPDATE cell_lines SET doublingTimeH = :doublingTimeH WHERE id = :id")
    suspend fun updateDoublingTime(id: Long, doublingTimeH: Double): Int
}

@Dao
interface CompoundDao {
    @Query("SELECT * FROM compounds ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<CompoundEntity>>

    @Query("SELECT * FROM compounds WHERE id = :id")
    fun observe(id: Long): Flow<CompoundEntity?>

    @Query("SELECT * FROM compounds WHERE id = :id")
    suspend fun get(id: Long): CompoundEntity?

    @Insert
    suspend fun insert(entity: CompoundEntity): Long

    @Update
    suspend fun update(entity: CompoundEntity)

    @Delete
    suspend fun delete(entity: CompoundEntity)

    @Query("DELETE FROM compounds WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface VesselDao {
    /** Seeded vessels first in the spec table's order, then the user's by name. */
    @Query("SELECT * FROM vessels ORDER BY sortOrder, name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<VesselEntity>>

    @Query("SELECT * FROM vessels WHERE id = :id")
    fun observe(id: Long): Flow<VesselEntity?>

    @Query("SELECT * FROM vessels WHERE id = :id")
    suspend fun get(id: Long): VesselEntity?

    @Query("SELECT * FROM vessels ORDER BY sortOrder, name COLLATE NOCASE, id")
    suspend fun getAll(): List<VesselEntity>

    @Insert
    suspend fun insert(entity: VesselEntity): Long

    @Update
    suspend fun update(entity: VesselEntity)

    @Delete
    suspend fun delete(entity: VesselEntity)

    @Query("DELETE FROM vessels WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AntibodyDao {
    @Query("SELECT * FROM antibodies ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<AntibodyEntity>>

    @Query("SELECT * FROM antibodies WHERE kind = :kind ORDER BY name COLLATE NOCASE, id")
    fun observeByKind(kind: AntibodyKind): Flow<List<AntibodyEntity>>

    @Query("SELECT * FROM antibodies WHERE id = :id")
    fun observe(id: Long): Flow<AntibodyEntity?>

    @Query("SELECT * FROM antibodies WHERE id = :id")
    suspend fun get(id: Long): AntibodyEntity?

    @Insert
    suspend fun insert(entity: AntibodyEntity): Long

    @Update
    suspend fun update(entity: AntibodyEntity)

    @Delete
    suspend fun delete(entity: AntibodyEntity)

    @Query("DELETE FROM antibodies WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BufferRecipeDao {
    @Query("SELECT * FROM buffer_recipes ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<BufferRecipeEntity>>

    @Query("SELECT * FROM buffer_recipes WHERE id = :id")
    fun observe(id: Long): Flow<BufferRecipeEntity?>

    @Query("SELECT * FROM buffer_recipes WHERE id = :id")
    suspend fun get(id: Long): BufferRecipeEntity?

    @Query("SELECT * FROM buffer_recipes ORDER BY name COLLATE NOCASE, id")
    suspend fun getAll(): List<BufferRecipeEntity>

    @Insert
    suspend fun insert(entity: BufferRecipeEntity): Long

    @Update
    suspend fun update(entity: BufferRecipeEntity)

    @Delete
    suspend fun delete(entity: BufferRecipeEntity)

    @Query("DELETE FROM buffer_recipes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AssayRunDao {
    @Query("SELECT * FROM assay_runs ORDER BY dateMillis DESC, id DESC")
    fun observeAll(): Flow<List<AssayRunEntity>>

    @Query("SELECT * FROM assay_runs WHERE id = :id")
    fun observe(id: Long): Flow<AssayRunEntity?>

    @Query("SELECT * FROM assay_runs WHERE id = :id")
    suspend fun get(id: Long): AssayRunEntity?

    @Insert
    suspend fun insert(entity: AssayRunEntity): Long

    @Update
    suspend fun update(entity: AssayRunEntity)

    @Delete
    suspend fun delete(entity: AssayRunEntity)

    @Query("DELETE FROM assay_runs WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PlateTemplateDao {
    /** The default template first, then the user's by name. */
    @Query("SELECT * FROM plate_templates ORDER BY isDefault DESC, name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<PlateTemplateEntity>>

    @Query("SELECT * FROM plate_templates WHERE id = :id")
    fun observe(id: Long): Flow<PlateTemplateEntity?>

    @Query("SELECT * FROM plate_templates WHERE id = :id")
    suspend fun get(id: Long): PlateTemplateEntity?

    @Query("SELECT * FROM plate_templates ORDER BY isDefault DESC, name COLLATE NOCASE, id")
    suspend fun getAll(): List<PlateTemplateEntity>

    @Insert
    suspend fun insert(entity: PlateTemplateEntity): Long

    @Update
    suspend fun update(entity: PlateTemplateEntity)

    @Delete
    suspend fun delete(entity: PlateTemplateEntity)

    @Query("DELETE FROM plate_templates WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface LogEntryDao {
    /** Newest first. */
    @Query("SELECT * FROM log_entries ORDER BY dateMillis DESC, id DESC")
    fun observeAll(): Flow<List<LogEntryEntity>>

    /** Oldest first, for export. */
    @Query("SELECT * FROM log_entries ORDER BY dateMillis, id")
    suspend fun getAllChronological(): List<LogEntryEntity>

    @Query("SELECT * FROM log_entries WHERE id = :id")
    fun observe(id: Long): Flow<LogEntryEntity?>

    @Query("SELECT * FROM log_entries WHERE id = :id")
    suspend fun get(id: Long): LogEntryEntity?

    @Insert
    suspend fun insert(entity: LogEntryEntity): Long

    @Update
    suspend fun update(entity: LogEntryEntity)

    @Delete
    suspend fun delete(entity: LogEntryEntity)

    @Query("DELETE FROM log_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM log_entries")
    suspend fun deleteAll()
}
