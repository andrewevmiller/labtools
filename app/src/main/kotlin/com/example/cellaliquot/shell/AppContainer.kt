package com.example.cellaliquot.shell

import android.content.Context
import com.example.cellaliquot.data.DataStoreSettingsStore
import com.example.cellaliquot.data.SettingsStore
import com.example.labtools.data.DataStoreSettingsRepository
import com.example.labtools.data.LabToolsDatabase
import com.example.labtools.data.SettingsRepository

/**
 * What the shell needs, handed in by [com.example.cellaliquot.MainActivity] (or a test).
 * No DI framework: it is five fields.
 *
 * [settings] is the LabTools global settings (spec §0.3). [aliquotStore] is the
 * aliquot calculator's own settings and presets, kept separate on purpose.
 */
class AppContainer(
    val db: LabToolsDatabase,
    val settings: SettingsRepository,
    val favourites: FavouritesRepository,
    val aliquotStore: SettingsStore,
    val clock: () -> Long = System::currentTimeMillis,
) {
    companion object {
        fun create(context: Context): AppContainer = AppContainer(
            db = LabToolsDatabase.get(context),
            settings = DataStoreSettingsRepository(context),
            favourites = DataStoreFavourites(context),
            aliquotStore = DataStoreSettingsStore(context.applicationContext),
        )
    }
}
