package com.example.cellaliquot.shell

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.IOException

/** Which tools the user has starred, by [Tool.id]. */
interface FavouritesRepository {
    val favourites: Flow<Set<String>>
    suspend fun toggle(toolId: String)
}

private val Context.favouritesStore: DataStore<Preferences> by preferencesDataStore(name = "labtools_favourites")

/** Favourites kept in their own DataStore file. */
class DataStoreFavourites(private val dataStore: DataStore<Preferences>) : FavouritesRepository {
    constructor(context: Context) : this(context.applicationContext.favouritesStore)

    private val key = stringSetPreferencesKey("favourite_tools")

    override val favourites: Flow<Set<String>> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[key] ?: emptySet() }

    override suspend fun toggle(toolId: String) {
        dataStore.edit { p ->
            val now = p[key] ?: emptySet()
            p[key] = if (toolId in now) now - toolId else now + toolId
        }
    }
}

/** In-memory favourites for tests. */
class InMemoryFavourites(initial: Set<String> = emptySet()) : FavouritesRepository {
    private val state = MutableStateFlow(initial)
    override val favourites: Flow<Set<String>> = state
    override suspend fun toggle(toolId: String) {
        state.update { if (toolId in it) it - toolId else it + toolId }
    }
}
