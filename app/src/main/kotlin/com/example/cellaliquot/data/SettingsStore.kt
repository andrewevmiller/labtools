package com.example.cellaliquot.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.cellaliquot.calc.VolumeUnit
import com.example.labtools.data.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The aliquot calculator's view of the settings. Fractions are fractions (0.05 = 5 %). */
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

/**
 * The app's store. The values the aliquot calculator shares with every tool (min
 * pipette, display precision, spin loss) and its own overage live in the one
 * LabTools [SettingsRepository]. Only the forced display unit and the presets
 * stay in this DataStore.
 *
 * Settings saved here before the merge are moved to [shared] the first time
 * the store is read or written, then deleted here.
 */
class DataStoreSettingsStore(
    private val own: DataStore<Preferences>,
    private val shared: SettingsRepository,
) : SettingsStore {

    constructor(context: Context, shared: SettingsRepository) : this(context.applicationContext.dataStore, shared)

    private object Keys {
        // Where these four lived before the merge. Read once by migrateLegacy(), then removed.
        val legacyMinPipette = doublePreferencesKey("min_pipette_ul")
        val legacyPrecision = doublePreferencesKey("precision_ul")
        val legacyOverage = doublePreferencesKey("default_overage")
        val legacySpinLoss = doublePreferencesKey("default_spin_loss")
        val forcedUnit = stringPreferencesKey("forced_unit")
        val presets = stringPreferencesKey("presets")
    }

    private val migration = Mutex()
    private var migrated = false

    /** Moves pre-merge settings into [shared] (they win over its values), once. */
    internal suspend fun migrateLegacy() = migration.withLock {
        if (migrated) return@withLock
        val p = own.data.first()
        val legacy = listOf(Keys.legacyMinPipette, Keys.legacyPrecision, Keys.legacyOverage, Keys.legacySpinLoss)
        if (legacy.any { p[it] != null }) {
            val g = shared.settings.first()
            // The old screen used the same ranges, so this passes validation; if a value
            // somehow doesn't, the shared value is kept and the old one is dropped.
            shared.save(
                g.copy(
                    minPipetteUl = p[Keys.legacyMinPipette] ?: g.minPipetteUl,
                    displayPrecisionUl = p[Keys.legacyPrecision] ?: g.displayPrecisionUl,
                    aliquotOverage = p[Keys.legacyOverage] ?: g.aliquotOverage,
                    defaultSpinLoss = p[Keys.legacySpinLoss] ?: g.defaultSpinLoss,
                )
            )
            own.edit { e -> legacy.forEach { e.remove(it) } }
        }
        migrated = true
    }

    override val settings: Flow<Settings> = flow {
        migrateLegacy()
        emitAll(combine(shared.settings, own.data) { g, p ->
            Settings(
                minPipetteUl = g.minPipetteUl,
                precisionUl = g.displayPrecisionUl,
                defaultOverage = g.aliquotOverage,
                defaultSpinLoss = g.defaultSpinLoss,
                forcedUnit = p[Keys.forcedUnit]?.let { name -> VolumeUnit.entries.firstOrNull { it.name == name } }
            )
        })
    }

    override val presets: Flow<List<Preset>> = own.data.map { decodePresets(it[Keys.presets].orEmpty()) }

    override suspend fun saveSettings(settings: Settings) {
        migrateLegacy()
        val g = shared.settings.first()
        shared.save(
            g.copy(
                minPipetteUl = settings.minPipetteUl,
                displayPrecisionUl = settings.precisionUl,
                aliquotOverage = settings.defaultOverage,
                defaultSpinLoss = settings.defaultSpinLoss,
            )
        )
        own.edit { p ->
            if (settings.forcedUnit == null) p.remove(Keys.forcedUnit) else p[Keys.forcedUnit] = settings.forcedUnit.name
        }
    }

    override suspend fun savePreset(preset: Preset) {
        own.edit { p ->
            val list = decodePresets(p[Keys.presets].orEmpty()).filterNot { it.name == preset.name } + preset
            p[Keys.presets] = encodePresets(list)
        }
    }

    override suspend fun deletePreset(name: String) {
        own.edit { p ->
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
