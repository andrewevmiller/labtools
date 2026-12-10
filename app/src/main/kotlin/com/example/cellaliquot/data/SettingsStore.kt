package com.example.cellaliquot.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.cellaliquot.calc.VolumeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** User settings. Fractions are stored as fractions (0.05 = 5 %). */
data class Settings(
    val minPipetteUl: Double = 2.0,
    val precisionUl: Double = 0.1,
    val defaultOverage: Double = 0.05,
    val defaultSpinLoss: Double = 0.15,
    /** null = automatic mL/µL choice. */
    val forcedUnit: VolumeUnit? = null
)

/** A named preset: cell line + target concentration + aliquot volume. */
data class Preset(
    val name: String,
    val targetMantissa: String,
    val targetExponent: String,
    val aliquotVolume: String,
    val aliquotUnit: VolumeUnit
)

/** Persistence seam, so the ViewModel can be tested with an in-memory store. */
interface SettingsStore {
    val settings: Flow<Settings>
    val presets: Flow<List<Preset>>
    suspend fun saveSettings(settings: Settings)
    suspend fun savePreset(preset: Preset)
    suspend fun deletePreset(name: String)
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** DataStore-backed store used by the app. */
class DataStoreSettingsStore(private val context: Context) : SettingsStore {
    private object Keys {
        val minPipette = doublePreferencesKey("min_pipette_ul")
        val precision = doublePreferencesKey("precision_ul")
        val overage = doublePreferencesKey("default_overage")
        val spinLoss = doublePreferencesKey("default_spin_loss")
        val forcedUnit = stringPreferencesKey("forced_unit")
        val presets = stringPreferencesKey("presets")
    }

    private val defaults = Settings()

    override val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            minPipetteUl = p[Keys.minPipette] ?: defaults.minPipetteUl,
            precisionUl = p[Keys.precision] ?: defaults.precisionUl,
            defaultOverage = p[Keys.overage] ?: defaults.defaultOverage,
            defaultSpinLoss = p[Keys.spinLoss] ?: defaults.defaultSpinLoss,
            forcedUnit = p[Keys.forcedUnit]?.let { name -> VolumeUnit.entries.firstOrNull { it.name == name } }
        )
    }

    override val presets: Flow<List<Preset>> = context.dataStore.data.map { decodePresets(it[Keys.presets].orEmpty()) }

    override suspend fun saveSettings(settings: Settings) {
        context.dataStore.edit { p ->
            p[Keys.minPipette] = settings.minPipetteUl
            p[Keys.precision] = settings.precisionUl
            p[Keys.overage] = settings.defaultOverage
            p[Keys.spinLoss] = settings.defaultSpinLoss
            if (settings.forcedUnit == null) p.remove(Keys.forcedUnit) else p[Keys.forcedUnit] = settings.forcedUnit.name
        }
    }

    override suspend fun savePreset(preset: Preset) {
        context.dataStore.edit { p ->
            val list = decodePresets(p[Keys.presets].orEmpty()).filterNot { it.name == preset.name } + preset
            p[Keys.presets] = encodePresets(list)
        }
    }

    override suspend fun deletePreset(name: String) {
        context.dataStore.edit { p ->
            p[Keys.presets] = encodePresets(decodePresets(p[Keys.presets].orEmpty()).filterNot { it.name == name })
        }
    }
}

/** In-memory store for tests and previews. */
class InMemorySettingsStore(initial: Settings = Settings(), initialPresets: List<Preset> = emptyList()) : SettingsStore {
    private val s = MutableStateFlow(initial)
    private val p = MutableStateFlow(initialPresets)
    override val settings: Flow<Settings> = s
    override val presets: Flow<List<Preset>> = p
    override suspend fun saveSettings(settings: Settings) { s.value = settings }
    override suspend fun savePreset(preset: Preset) { p.update { list -> list.filterNot { it.name == preset.name } + preset } }
    override suspend fun deletePreset(name: String) { p.update { list -> list.filterNot { it.name == name } } }
}

// One preset per line, fields separated by tabs. Tabs and newlines are
// stripped from fields when saving, so the format stays unambiguous.
private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').trim()

internal fun encodePresets(list: List<Preset>): String = list.joinToString("\n") {
    listOf(it.name, it.targetMantissa, it.targetExponent, it.aliquotVolume, it.aliquotUnit.name).joinToString("\t") { f -> clean(f) }
}

internal fun decodePresets(text: String): List<Preset> = text.lineSequence().mapNotNull { line ->
    val f = line.split('\t')
    if (f.size != 5) return@mapNotNull null
    val unit = VolumeUnit.entries.firstOrNull { it.name == f[4] } ?: return@mapNotNull null
    Preset(f[0], f[1], f[2], f[3], unit)
}.toList()
