package com.example.labtools.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.FieldError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Global settings (module spec §0.3), plus the plan's "heat before loading"
 * text. (The plan's "Hand-cast gels" toggle was dropped with the gel recipe
 * tool: the user uses precast gels, U3.) Fractions are
 * fractions: defaultOverage 0.10 = 10 %, defaultMaxVehicle 0.001 = 0.1 %.
 *
 * This is the app's one settings store: the cell aliquot calculator reads its
 * min pipette, precision and spin loss from here too. Its overage stays separate
 * ([aliquotOverage], 5 % per the aliquot spec), because the module spec's §0.3
 * default of 10 % applies to the other tools. The user chose to keep both.
 */
data class Settings(
    val minPipetteUl: Double = Defaults.MIN_PIPETTE_UL,
    val displayPrecisionUl: Double = Defaults.DISPLAY_PRECISION_UL,
    val defaultOverage: Double = Defaults.OVERAGE,
    val defaultMaxVehicle: Double = Defaults.MAX_VEHICLE,
    val defaultSpinLoss: Double = Defaults.SPIN_LOSS,
    /** Overage for the cell aliquot calculator (aliquot spec: 5 %). */
    val aliquotOverage: Double = DEFAULT_ALIQUOT_OVERAGE,
    /** Shown in the loading reminder. Editable. */
    val heatBeforeLoading: String = DEFAULT_HEAT_BEFORE_LOADING
) {
    companion object {
        const val DEFAULT_HEAT_BEFORE_LOADING = "70 °C for 10 min"
        const val DEFAULT_ALIQUOT_OVERAGE = 0.05
        const val MAX_HEAT_TEXT_LENGTH = 200
    }
}

/**
 * Every hard error in [settings]. [FieldError.field] is the [Settings]
 * property name. The ranges match the existing app's settings screen:
 * volumes > 0; overage and spin loss 0 to below 100 %; max vehicle above 0
 * and below 100 %; the heating text non-blank and at most
 * [Settings.MAX_HEAT_TEXT_LENGTH] characters.
 */
fun validateSettings(settings: Settings): List<FieldError> {
    val errors = mutableListOf<FieldError>()
    with(settings) {
        if (!(minPipetteUl.isFinite() && minPipetteUl > 0)) {
            errors += FieldError("minPipetteUl", "Enter a volume above 0.")
        }
        if (!(displayPrecisionUl.isFinite() && displayPrecisionUl > 0)) {
            errors += FieldError("displayPrecisionUl", "Enter a volume above 0.")
        }
        if (!isFractionBelowOne(defaultOverage, allowZero = true)) {
            errors += FieldError("defaultOverage", "Enter 0 to below 100 %.")
        }
        if (!isFractionBelowOne(defaultMaxVehicle, allowZero = false)) {
            errors += FieldError("defaultMaxVehicle", "Enter above 0 and below 100 %.")
        }
        if (!isFractionBelowOne(defaultSpinLoss, allowZero = true)) {
            errors += FieldError("defaultSpinLoss", "Enter 0 to below 100 %.")
        }
        if (!isFractionBelowOne(aliquotOverage, allowZero = true)) {
            errors += FieldError("aliquotOverage", "Enter 0 to below 100 %.")
        }
        if (heatBeforeLoading.isBlank()) {
            errors += FieldError("heatBeforeLoading", "Enter the heating step, for example \"70 °C for 10 min\".")
        } else if (heatBeforeLoading.trim().length > Settings.MAX_HEAT_TEXT_LENGTH) {
            errors += FieldError("heatBeforeLoading", "Keep it to ${Settings.MAX_HEAT_TEXT_LENGTH} characters.")
        }
    }
    return errors
}

private fun isFractionBelowOne(x: Double, allowZero: Boolean): Boolean =
    x.isFinite() && x < 1.0 && (if (allowZero) x >= 0.0 else x > 0.0)

/** Persistence seam, so ViewModels can be tested with [InMemorySettingsRepository]. */
interface SettingsRepository {
    /** The current settings; defaults until the user saves. */
    val settings: Flow<Settings>

    /**
     * Saves [settings] if [validateSettings] finds no errors (the heating text
     * is trimmed). Returns the errors; nothing is saved unless the list is empty.
     */
    suspend fun save(settings: Settings): List<FieldError>

    /** Back to the defaults. */
    suspend fun reset()
}

private val Context.labToolsSettings: DataStore<Preferences> by preferencesDataStore(name = "labtools_settings")

/** DataStore-backed settings used by the app. */
class DataStoreSettingsRepository(private val dataStore: DataStore<Preferences>) : SettingsRepository {

    /** Uses the app's "labtools_settings" DataStore. */
    constructor(context: Context) : this(context.applicationContext.labToolsSettings)

    private object Keys {
        val minPipette = doublePreferencesKey("min_pipette_ul")
        val precision = doublePreferencesKey("display_precision_ul")
        val overage = doublePreferencesKey("default_overage")
        val maxVehicle = doublePreferencesKey("default_max_vehicle")
        val spinLoss = doublePreferencesKey("default_spin_loss")
        val aliquotOverage = doublePreferencesKey("aliquot_overage")
        val heat = stringPreferencesKey("heat_before_loading")
    }

    override val settings: Flow<Settings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p -> read(p) }

    override suspend fun save(settings: Settings): List<FieldError> {
        val clean = settings.copy(heatBeforeLoading = settings.heatBeforeLoading.trim())
        val errors = validateSettings(clean)
        if (errors.isNotEmpty()) return errors
        dataStore.edit { p ->
            p[Keys.minPipette] = clean.minPipetteUl
            p[Keys.precision] = clean.displayPrecisionUl
            p[Keys.overage] = clean.defaultOverage
            p[Keys.maxVehicle] = clean.defaultMaxVehicle
            p[Keys.spinLoss] = clean.defaultSpinLoss
            p[Keys.aliquotOverage] = clean.aliquotOverage
            p[Keys.heat] = clean.heatBeforeLoading
        }
        return emptyList()
    }

    override suspend fun reset() {
        dataStore.edit { it.clear() }
    }

    /** Missing keys take the default. A stored value that no longer validates also falls back to its default. */
    private fun read(p: Preferences): Settings {
        val d = Settings()
        val s = Settings(
            minPipetteUl = p[Keys.minPipette] ?: d.minPipetteUl,
            displayPrecisionUl = p[Keys.precision] ?: d.displayPrecisionUl,
            defaultOverage = p[Keys.overage] ?: d.defaultOverage,
            defaultMaxVehicle = p[Keys.maxVehicle] ?: d.defaultMaxVehicle,
            defaultSpinLoss = p[Keys.spinLoss] ?: d.defaultSpinLoss,
            aliquotOverage = p[Keys.aliquotOverage] ?: d.aliquotOverage,
            heatBeforeLoading = p[Keys.heat] ?: d.heatBeforeLoading
        )
        val bad = validateSettings(s).map { it.field }.toSet()
        if (bad.isEmpty()) return s
        return s.copy(
            minPipetteUl = if ("minPipetteUl" in bad) d.minPipetteUl else s.minPipetteUl,
            displayPrecisionUl = if ("displayPrecisionUl" in bad) d.displayPrecisionUl else s.displayPrecisionUl,
            defaultOverage = if ("defaultOverage" in bad) d.defaultOverage else s.defaultOverage,
            defaultMaxVehicle = if ("defaultMaxVehicle" in bad) d.defaultMaxVehicle else s.defaultMaxVehicle,
            defaultSpinLoss = if ("defaultSpinLoss" in bad) d.defaultSpinLoss else s.defaultSpinLoss,
            aliquotOverage = if ("aliquotOverage" in bad) d.aliquotOverage else s.aliquotOverage,
            heatBeforeLoading = if ("heatBeforeLoading" in bad) d.heatBeforeLoading else s.heatBeforeLoading
        )
    }
}

/** In-memory settings for tests and previews. Validates like the DataStore one. */
class InMemorySettingsRepository(initial: Settings = Settings()) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: Flow<Settings> = state

    override suspend fun save(settings: Settings): List<FieldError> {
        val clean = settings.copy(heatBeforeLoading = settings.heatBeforeLoading.trim())
        val errors = validateSettings(clean)
        if (errors.isEmpty()) state.value = clean
        return errors
    }

    override suspend fun reset() {
        state.value = Settings()
    }
}
