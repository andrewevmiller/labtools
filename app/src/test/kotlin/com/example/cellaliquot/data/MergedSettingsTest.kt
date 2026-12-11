package com.example.cellaliquot.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.cellaliquot.calc.VolumeUnit
import com.example.labtools.data.InMemorySettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.example.labtools.data.Settings as GlobalSettings

/** The aliquot calculator's settings now live in the one LabTools settings store. */
class MergedSettingsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val own: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { tmp.root.resolve("settings.preferences_pb") })
    }
    private val shared = InMemorySettingsRepository()
    private val store by lazy { DataStoreSettingsStore(own, shared) }

    @After fun tearDown() = scope.cancel()

    @Test fun defaults_aliquotOverageIs5_otherToolsAre10() = runBlocking {
        assertEquals(0.05, store.settings.first().defaultOverage, 0.0)
        assertEquals(0.10, shared.settings.first().defaultOverage, 0.0)
    }

    @Test fun legacyValues_moveToSharedStore_once() = runBlocking {
        // What the user's phone held before the merge.
        own.edit {
            it[doublePreferencesKey("min_pipette_ul")] = 2.5
            it[doublePreferencesKey("precision_ul")] = 0.01
            it[doublePreferencesKey("default_overage")] = 0.07
            it[doublePreferencesKey("default_spin_loss")] = 0.0
            it[stringPreferencesKey("forced_unit")] = VolumeUnit.ML.name
        }
        store.savePreset(Preset("HeLa", "1", "6", "1", VolumeUnit.ML))

        val s = store.settings.first()
        assertEquals(Settings(2.5, 0.01, 0.07, 0.0, VolumeUnit.ML), s)

        val g = shared.settings.first()
        assertEquals(2.5, g.minPipetteUl, 0.0)
        assertEquals(0.01, g.displayPrecisionUl, 0.0)
        assertEquals(0.07, g.aliquotOverage, 0.0)
        assertEquals(0.0, g.defaultSpinLoss, 0.0)
        assertEquals("other tools keep their overage", 0.10, g.defaultOverage, 0.0)

        val p = own.data.first()
        assertNull(p[doublePreferencesKey("min_pipette_ul")])
        assertNull(p[doublePreferencesKey("default_overage")])
        assertEquals(listOf("HeLa"), store.presets.first().map { it.name })
    }

    @Test fun aliquotSave_updatesSharedValues_andKeepsTheRest() = runBlocking {
        shared.save(GlobalSettings(defaultMaxVehicle = 0.002, heatBeforeLoading = "95 °C for 5 min"))
        store.saveSettings(Settings(minPipetteUl = 1.0, precisionUl = 0.5, defaultOverage = 0.08, defaultSpinLoss = 0.2, forcedUnit = VolumeUnit.UL))

        val g = shared.settings.first()
        assertEquals(1.0, g.minPipetteUl, 0.0)
        assertEquals(0.5, g.displayPrecisionUl, 0.0)
        assertEquals(0.08, g.aliquotOverage, 0.0)
        assertEquals(0.2, g.defaultSpinLoss, 0.0)
        assertEquals(0.10, g.defaultOverage, 0.0)
        assertEquals(0.002, g.defaultMaxVehicle, 0.0)
        assertEquals("95 °C for 5 min", g.heatBeforeLoading)
        assertEquals(VolumeUnit.UL, store.settings.first().forcedUnit)
    }

    @Test fun globalSave_isSeenByTheAliquotCalculator() = runBlocking {
        shared.save(GlobalSettings(minPipetteUl = 5.0, defaultSpinLoss = 0.3, aliquotOverage = 0.02))
        val s = store.settings.first()
        assertEquals(5.0, s.minPipetteUl, 0.0)
        assertEquals(0.3, s.defaultSpinLoss, 0.0)
        assertEquals(0.02, s.defaultOverage, 0.0)
    }
}
