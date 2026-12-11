package com.example.cellaliquot.shell

import com.example.labtools.core.ui.ScreenPlacemat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.core.ui.FieldErrorText
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.PrimaryButton
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.SheetField
import com.example.labtools.core.ui.SheetType
import com.example.labtools.data.Settings
import com.example.labtools.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Names of the fields, exactly as in [Settings]; also the keys of the error map. */
object SettingsField {
    const val MIN_PIPETTE = "minPipetteUl"
    const val PRECISION = "displayPrecisionUl"
    const val OVERAGE = "defaultOverage"
    const val MAX_VEHICLE = "defaultMaxVehicle"
    const val SPIN_LOSS = "defaultSpinLoss"
    const val ALIQUOT_OVERAGE = "aliquotOverage"
    const val HEAT = "heatBeforeLoading"
}

/** What the screen shows: text as typed (percent for the fractions), and an error per field. */
data class SettingsFormState(
    val loaded: Boolean = false,
    val values: Map<String, String> = emptyMap(),
    val errors: Map<String, String> = emptyMap(),
    val saved: Boolean = false,
)

private fun Settings.toForm(): Map<String, String> = mapOf(
    SettingsField.MIN_PIPETTE to plainNumber(minPipetteUl),
    SettingsField.PRECISION to plainNumber(displayPrecisionUl),
    SettingsField.OVERAGE to plainNumber(defaultOverage * 100.0),
    SettingsField.MAX_VEHICLE to plainNumber(defaultMaxVehicle * 100.0),
    SettingsField.SPIN_LOSS to plainNumber(defaultSpinLoss * 100.0),
    SettingsField.ALIQUOT_OVERAGE to plainNumber(aliquotOverage * 100.0),
    SettingsField.HEAT to heatBeforeLoading,
)

/** Settings screen (spec §0.3) on top of [SettingsRepository]. Nothing is saved while a field is invalid. */
class GlobalSettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    private val _state = MutableStateFlow(SettingsFormState())
    val state: StateFlow<SettingsFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val s = repository.settings.first()
            _state.update { it.copy(loaded = true, values = s.toForm()) }
        }
    }

    fun edit(field: String, text: String) {
        _state.update { it.copy(values = it.values + (field to text), errors = it.errors - field, saved = false) }
    }

    fun save() {
        val v = _state.value.values
        val errors = LinkedHashMap<String, String>()
        fun number(field: String, percent: Boolean): Double {
            val x = parseDecimal(v[field].orEmpty())
            if (x == null) {
                errors[field] = "Enter a number."
                return Double.NaN
            }
            return if (percent) x / 100.0 else x
        }
        val parsed = Settings(
            minPipetteUl = number(SettingsField.MIN_PIPETTE, false),
            displayPrecisionUl = number(SettingsField.PRECISION, false),
            defaultOverage = number(SettingsField.OVERAGE, true),
            defaultMaxVehicle = number(SettingsField.MAX_VEHICLE, true),
            defaultSpinLoss = number(SettingsField.SPIN_LOSS, true),
            aliquotOverage = number(SettingsField.ALIQUOT_OVERAGE, true),
            heatBeforeLoading = v[SettingsField.HEAT].orEmpty(),
        )
        viewModelScope.launch {
            // Unparseable fields are NaN, which the repository rejects; keep our own message for those.
            val repoErrors = repository.save(parsed)
            repoErrors.forEach { errors.putIfAbsent(it.field, it.message) }
            _state.update { it.copy(errors = errors, saved = errors.isEmpty()) }
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            repository.reset()
            val s = repository.settings.first()
            _state.update { it.copy(values = s.toForm(), errors = emptyMap(), saved = true) }
        }
    }
}

@Composable
fun GlobalSettingsScreen(vm: GlobalSettingsViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    val c = LocalSheet.current
    Column(
        modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        KickerRow("Settings")
        Text(
            "Defaults for every tool. The cell aliquot calculator uses the minimum pipetting volume, display precision and spin-down loss from here, and has its own overage.",
            style = SheetType.caption, color = c.inkMuted,
        )
        if (state.loaded) {
            SettingRow("Minimum pipetting volume (µL)", SettingsField.MIN_PIPETTE, state, vm)
            SettingRow("Display precision (µL)", SettingsField.PRECISION, state, vm)
            SettingRow("Default overage, other tools (%)", SettingsField.OVERAGE, state, vm)
            SettingRow("Cell aliquot overage (%)", SettingsField.ALIQUOT_OVERAGE, state, vm)
            SettingRow("Default maximum vehicle (DMSO) in the well (%)", SettingsField.MAX_VEHICLE, state, vm)
            SettingRow("Default spin-down loss (%)", SettingsField.SPIN_LOSS, state, vm)
            SettingRow("Heating step before loading", SettingsField.HEAT, state, vm, KeyboardType.Text)
            PrimaryButton("Save", vm::save, Modifier.fillMaxWidth().testTag("settingsSave"))
            OutlineButton("Reset to defaults", vm::resetToDefaults, Modifier.fillMaxWidth().testTag("settingsReset"))
            if (state.saved) {
                Text("Settings saved.", style = SheetType.caption, color = c.ink, modifier = Modifier.testTag("settingsSaved"))
            }
        }
        ScreenPlacemat(seed = 23)
    }
}

@Composable
private fun SettingRow(
    label: String,
    field: String,
    state: SettingsFormState,
    vm: GlobalSettingsViewModel,
    keyboardType: KeyboardType = KeyboardType.Decimal,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        SheetField(
            value = state.values[field].orEmpty(),
            onValueChange = { vm.edit(field, it) },
            description = label,
            modifier = Modifier.fillMaxWidth().testTag("set_$field"),
            keyboardType = keyboardType,
            isError = field in state.errors,
            errorText = state.errors[field],
        )
        FieldErrorText(state.errors[field], "error_$field")
    }
}
