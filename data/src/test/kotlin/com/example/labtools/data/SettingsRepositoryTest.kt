package com.example.labtools.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import com.example.labtools.calc.common.Defaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val dataStore by lazy {
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { tmp.root.resolve("test.preferences_pb") })
    }
    private val repo by lazy { DataStoreSettingsRepository(dataStore) }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun defaults_comeFromCalcDefaults() = runBlocking {
        val s = repo.settings.first()
        assertEquals(Defaults.MIN_PIPETTE_UL, s.minPipetteUl, 0.0)
        assertEquals(Defaults.DISPLAY_PRECISION_UL, s.displayPrecisionUl, 0.0)
        assertEquals(Defaults.OVERAGE, s.defaultOverage, 0.0)
        assertEquals(Defaults.MAX_VEHICLE, s.defaultMaxVehicle, 0.0)
        assertEquals(Defaults.SPIN_LOSS, s.defaultSpinLoss, 0.0)
        assertEquals("70 °C for 10 min", s.heatBeforeLoading)
        assertEquals(Settings(), s)
    }

    @Test
    fun specDefaults_section03() {
        // Spec §0.3: 2 µL, 0.1 µL, 10 %, 0.1 %, 15 %.
        val s = Settings()
        assertEquals(2.0, s.minPipetteUl, 0.0)
        assertEquals(0.1, s.displayPrecisionUl, 0.0)
        assertEquals(0.10, s.defaultOverage, 0.0)
        assertEquals(0.001, s.defaultMaxVehicle, 0.0)
        assertEquals(0.15, s.defaultSpinLoss, 0.0)
    }

    @Test
    fun save_persistsAndEmits() = runBlocking {
        val custom = Settings(
            minPipetteUl = 1.0,
            displayPrecisionUl = 0.01,
            defaultOverage = 0.05,
            defaultMaxVehicle = 0.005,
            defaultSpinLoss = 0.2,
            heatBeforeLoading = "95 °C for 5 min"
        )
        assertEquals(emptyList<Any>(), repo.save(custom))
        assertEquals(custom, repo.settings.first())
        // A second repository on the same store reads the saved values.
        assertEquals(custom, DataStoreSettingsRepository(dataStore).settings.first())
    }

    @Test
    fun save_trimsTheHeatingText() = runBlocking {
        repo.save(Settings(heatBeforeLoading = "  37 °C for 30 min \n"))
        assertEquals("37 °C for 30 min", repo.settings.first().heatBeforeLoading)
    }

    @Test
    fun save_rejectsInvalidAndKeepsThePreviousValues() = runBlocking {
        val good = Settings(minPipetteUl = 1.5)
        repo.save(good)
        val bad = Settings(
            minPipetteUl = 0.0,
            displayPrecisionUl = Double.NaN,
            defaultOverage = 1.0,
            defaultMaxVehicle = 0.0,
            defaultSpinLoss = -0.1,
            heatBeforeLoading = "   "
        )
        val errors = repo.save(bad)
        assertEquals(
            listOf("minPipetteUl", "displayPrecisionUl", "defaultOverage", "defaultMaxVehicle", "defaultSpinLoss", "heatBeforeLoading"),
            errors.map { it.field }
        )
        assertEquals(good, repo.settings.first())
    }

    @Test
    fun validate_boundaries() {
        assertTrue(validateSettings(Settings(defaultOverage = 0.0, defaultSpinLoss = 0.0)).isEmpty())
        assertTrue(validateSettings(Settings(defaultOverage = 0.999, defaultMaxVehicle = 0.999, defaultSpinLoss = 0.999)).isEmpty())
        assertEquals(listOf("defaultMaxVehicle"), validateSettings(Settings(defaultMaxVehicle = 1.0)).map { it.field })
        assertEquals(listOf("minPipetteUl"), validateSettings(Settings(minPipetteUl = Double.POSITIVE_INFINITY)).map { it.field })
        assertEquals(
            listOf("heatBeforeLoading"),
            validateSettings(Settings(heatBeforeLoading = "x".repeat(Settings.MAX_HEAT_TEXT_LENGTH + 1))).map { it.field }
        )
        assertTrue(validateSettings(Settings(heatBeforeLoading = "x".repeat(Settings.MAX_HEAT_TEXT_LENGTH))).isEmpty())
    }

    @Test
    fun reset_restoresDefaults() = runBlocking {
        repo.save(Settings(minPipetteUl = 5.0, heatBeforeLoading = "none"))
        repo.reset()
        assertEquals(Settings(), repo.settings.first())
    }

    @Test
    fun invalidStoredValue_fallsBackToItsDefault() = runBlocking {
        repo.save(Settings(defaultOverage = 0.2))
        dataStore.edit { it[doublePreferencesKey("min_pipette_ul")] = -3.0 }
        assertEquals(Settings(defaultOverage = 0.2), repo.settings.first())
    }

    @Test
    fun inMemory_validatesLikeDataStore() = runBlocking {
        val mem = InMemorySettingsRepository()
        assertEquals(listOf("minPipetteUl"), mem.save(Settings(minPipetteUl = -1.0)).map { it.field })
        assertEquals(Settings(), mem.settings.first())
        assertEquals(emptyList<Any>(), mem.save(Settings(heatBeforeLoading = " 70 °C ")))
        assertEquals("70 °C", mem.settings.first().heatBeforeLoading)
        mem.reset()
        assertEquals(Settings(), mem.settings.first())
    }
}
