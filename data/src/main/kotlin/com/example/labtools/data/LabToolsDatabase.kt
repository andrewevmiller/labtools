package com.example.labtools.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The LabTools Room database (module spec §0.5, §3.0, §4.2). Version 1; the
 * exported schema is committed in data/schemas/.
 *
 * Seed data ([SeedData]) is written when the database file is first created.
 */
@Database(
    entities = [
        CellLineEntity::class,
        CompoundEntity::class,
        VesselEntity::class,
        AntibodyEntity::class,
        BufferRecipeEntity::class,
        AssayRunEntity::class,
        PlateTemplateEntity::class,
        LogEntryEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class LabToolsDatabase : RoomDatabase() {
    abstract fun cellLineDao(): CellLineDao
    abstract fun compoundDao(): CompoundDao
    abstract fun vesselDao(): VesselDao
    abstract fun antibodyDao(): AntibodyDao
    abstract fun bufferRecipeDao(): BufferRecipeDao
    abstract fun assayRunDao(): AssayRunDao
    abstract fun plateTemplateDao(): PlateTemplateDao
    abstract fun logEntryDao(): LogEntryDao

    companion object {
        const val NAME = "labtools.db"

        @Volatile
        private var instance: LabToolsDatabase? = null

        /** The app's single database, seeded on first creation. */
        fun get(context: Context): LabToolsDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, LabToolsDatabase::class.java, NAME)
                    .addCallback(SeedCallback)
                    .build()
                    .also { instance = it }
            }

        /** An in-memory database with the seed data, for tests and previews. */
        fun inMemory(context: Context): LabToolsDatabase =
            Room.inMemoryDatabaseBuilder(context, LabToolsDatabase::class.java)
                .addCallback(SeedCallback)
                .build()
    }
}

/** Seeds a newly created database, inside Room's creation transaction. */
object SeedCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        SeedData.seed(db)
    }
}
