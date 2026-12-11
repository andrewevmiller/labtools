package com.example.labtools.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.labtools.calc.cells.DEFAULT_VESSELS
import com.example.labtools.calc.protein.Plate
import com.example.labtools.calc.western.BufferComponent
import com.example.labtools.calc.western.BufferRecipe

/**
 * Seed data written when the database is first created.
 *
 * - Every vessel in DEFAULT_VESSELS (spec §0.5, U1), in the spec's order.
 * - Two buffer recipes only (U6): the W9 1× Tris-glycine-SDS running buffer
 *   and 1× TBST from 10× TBS (W10). The other templates wait for the lab's recipes.
 * - The default plate template (Plate.defaultTemplate(), spec §3.0).
 * - No gel templates: the gel recipe tool was removed (U3: precast gels).
 *
 * Every seeded row is marked isDefault with an "Editable — verify …" note.
 * Seeding is idempotent: each row has a unique seedKey and is inserted with
 * CONFLICT_IGNORE, so running [seed] again adds nothing and leaves the
 * user's edits to seeded rows alone.
 */
object SeedData {

    /** Spec §3.5 W9. */
    val RUNNING_BUFFER: BufferRecipe = BufferRecipe(
        "1× Tris-glycine-SDS running buffer",
        listOf(
            BufferComponent.Molar("Tris", mM = 25.0, mwGPerMol = 121.14),
            BufferComponent.Molar("Glycine", mM = 192.0, mwGPerMol = 75.07),
            BufferComponent.PercentWV("SDS", pct = 0.1)
        )
    )

    /** Spec §3.5 W10. */
    val TBST: BufferRecipe = BufferRecipe(
        "1× TBST",
        listOf(
            BufferComponent.FromStock("10× TBS", stockX = 10.0),
            BufferComponent.PercentVV("Tween-20", pct = 0.1)
        )
    )

    val BUFFER_RECIPES: List<BufferRecipe> = listOf(RUNNING_BUFFER, TBST)

    const val DEFAULT_PLATE_TEMPLATE_NAME = "Default: S0–S5 in rows A–C"

    fun vesselSeedKey(name: String) = "vessel:$name"
    fun bufferSeedKey(name: String) = "buffer:$name"
    const val PLATE_TEMPLATE_SEED_KEY = "plate:default"

    fun seed(db: SupportSQLiteDatabase) {
        db.beginTransaction()
        try {
            DEFAULT_VESSELS.forEachIndexed { i, v ->
                insertIgnore(db, "vessels", ContentValues().apply {
                    put("name", v.name)
                    put("areaCm2", v.areaCm2)
                    put("workingVolMl", v.workingVolMl)
                    put("isDefault", 1)
                    put("note", SEED_NOTE_VENDOR)
                    put("sortOrder", i)
                    put("seedKey", vesselSeedKey(v.name))
                })
            }
            for (recipe in BUFFER_RECIPES) {
                insertIgnore(db, "buffer_recipes", ContentValues().apply {
                    put("name", recipe.name)
                    put("components", StorageCodec.encodeBufferComponents(recipe.components.map { it.toDto() }))
                    put("isDefault", 1)
                    put("note", SEED_NOTE_PROTOCOL)
                    put("seedKey", bufferSeedKey(recipe.name))
                })
            }
            insertIgnore(db, "plate_templates", ContentValues().apply {
                put("name", DEFAULT_PLATE_TEMPLATE_NAME)
                put("layout", StorageCodec.encodePlateLayout(Plate.defaultTemplate().toLayoutDto()))
                put("isDefault", 1)
                put("note", SEED_NOTE_PROTOCOL)
                put("seedKey", PLATE_TEMPLATE_SEED_KEY)
            })
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun insertIgnore(db: SupportSQLiteDatabase, table: String, values: ContentValues) {
        db.insert(table, SQLiteDatabase.CONFLICT_IGNORE, values)
    }
}

/**
 * Seeds this database again (idempotent; see [SeedData]): puts back any seeded
 * row the user deleted, and leaves edited ones alone. Call it off the main
 * thread. It writes through the open helper, so open Flows may not re-emit
 * until the next change Room tracks.
 */
fun LabToolsDatabase.reseed() {
    SeedData.seed(openHelper.writableDatabase)
}
