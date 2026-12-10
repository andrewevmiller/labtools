package com.example.cellaliquot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cellaliquot.calc.AliquotInput
import com.example.cellaliquot.calc.AliquotPlan
import com.example.cellaliquot.calc.DisplayOptions
import com.example.cellaliquot.calc.ValidationError.Field
import com.example.cellaliquot.calc.VolumeUnit
import com.example.cellaliquot.calc.convertVolumeText
import com.example.cellaliquot.calc.decimalsFor
import com.example.cellaliquot.calc.parseDecimal
import com.example.cellaliquot.calc.parseSci
import com.example.cellaliquot.calc.planAliquots
import com.example.cellaliquot.calc.plainNumber
import com.example.cellaliquot.calc.validate
import com.example.cellaliquot.data.Preset
import com.example.cellaliquot.data.Settings
import com.example.cellaliquot.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { INPUT, RESULTS, SETTINGS }

/** Exactly what the user typed. Parsed only when Calculate is pressed. */
data class FormState(
    val stockMantissa: String = "",
    val stockExponent: String = "6",
    val stockVolume: String = "",
    val stockUnit: VolumeUnit = VolumeUnit.ML,
    val targetMantissa: String = "",
    val targetExponent: String = "6",
    val aliquotVolume: String = "",
    val aliquotUnit: VolumeUnit = VolumeUnit.ML,
    val specificN: Boolean = false,
    val nText: String = "",
    val overagePct: String = "5",
    val viabilityPct: String = "",
    val spinLossPct: String = "15",
    val advancedOpen: Boolean = false
)

data class ResultState(val input: AliquotInput, val plan: AliquotPlan, val options: DisplayOptions)

data class UiState(
    val screen: Screen = Screen.INPUT,
    val form: FormState = FormState(),
    /** One message per field that failed parsing or validation. */
    val errors: Map<Field, String> = emptyMap(),
    val result: ResultState? = null,
    val settings: Settings = Settings(),
    val presets: List<Preset> = emptyList(),
    /** A one-off message for a snackbar, cleared once shown. */
    val message: String? = null
)

/** The single ViewModel: holds the form, runs the calculator, owns navigation. */
class AliquotViewModel(private val store: SettingsStore) : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var defaultsApplied = false

    init {
        viewModelScope.launch {
            store.settings.collect { s ->
                _state.update { st ->
                    // Defaults seed the form once; after that the user's typing wins.
                    val form = if (defaultsApplied) st.form else st.form.copy(
                        overagePct = plainNumber(s.defaultOverage * 100),
                        spinLossPct = plainNumber(s.defaultSpinLoss * 100)
                    )
                    defaultsApplied = true
                    st.copy(settings = s, form = form)
                }
            }
        }
        viewModelScope.launch { store.presets.collect { p -> _state.update { it.copy(presets = p) } } }
    }

    fun updateForm(change: FormState.() -> FormState) =
        _state.update { it.copy(form = it.form.change(), errors = emptyMap()) }

    /** Flips a volume unit and converts the typed value so the volume is unchanged. */
    fun setStockUnit(unit: VolumeUnit) = updateForm {
        copy(stockVolume = convertVolumeText(stockVolume, stockUnit, unit), stockUnit = unit)
    }

    fun setAliquotUnit(unit: VolumeUnit) = updateForm {
        copy(aliquotVolume = convertVolumeText(aliquotVolume, aliquotUnit, unit), aliquotUnit = unit)
    }

    fun navigate(screen: Screen) = _state.update { it.copy(screen = screen) }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun showMessage(text: String) = _state.update { it.copy(message = text) }

    fun calculate() {
        val st = _state.value
        val f = st.form
        val errors = linkedMapOf<Field, String>()
        val need = "Enter a number."

        val cs = parseSci(f.stockMantissa, f.stockExponent).also { if (it == null) errors[Field.STOCK_CONC] = need }
        val vs = parseDecimal(f.stockVolume)?.let(f.stockUnit::toMl).also { if (it == null) errors[Field.STOCK_VOL] = need }
        val ct = parseSci(f.targetMantissa, f.targetExponent).also { if (it == null) errors[Field.TARGET_CONC] = need }
        val va = parseDecimal(f.aliquotVolume)?.let(f.aliquotUnit::toMl).also { if (it == null) errors[Field.ALIQUOT_VOL] = need }
        val n: Int? = if (!f.specificN) null else f.nText.trim().toIntOrNull().also {
            if (it == null) errors[Field.N] = "Enter a whole number, or choose Max aliquots."
        }
        // Blank optional fields fall back to the defaults (overage, spin loss) or off (viability).
        val overage = if (f.overagePct.isBlank()) st.settings.defaultOverage
        else parseDecimal(f.overagePct)?.div(100).also { if (it == null) errors[Field.OVERAGE] = need }
        val viability = if (f.viabilityPct.isBlank()) null
        else parseDecimal(f.viabilityPct)?.div(100).also { if (it == null) errors[Field.VIABILITY] = need }
        val spinLoss = if (f.spinLossPct.isBlank()) st.settings.defaultSpinLoss
        else parseDecimal(f.spinLossPct)?.div(100).also { if (it == null) errors[Field.SPIN_LOSS] = need }

        if (errors.isNotEmpty()) return fail(errors)

        val input = AliquotInput(
            stockConc = cs!!, stockVolMl = vs!!, targetConc = ct!!, aliquotVolMl = va!!,
            nRequested = n, overage = overage!!, viability = viability, spinLoss = spinLoss!!,
            minPipetteUl = st.settings.minPipetteUl
        )
        val invalid = validate(input)
        if (invalid.isNotEmpty()) {
            // Keep the first message per field.
            invalid.forEach { e -> errors.putIfAbsent(e.field, e.message) }
            return fail(errors)
        }
        val options = DisplayOptions(forcedUnit = st.settings.forcedUnit, ulDecimals = decimalsFor(st.settings.precisionUl))
        _state.update {
            it.copy(errors = emptyMap(), result = ResultState(input, planAliquots(input), options), screen = Screen.RESULTS)
        }
    }

    private fun fail(errors: Map<Field, String>) {
        val advancedError = errors.keys.any { it == Field.OVERAGE || it == Field.VIABILITY || it == Field.SPIN_LOSS }
        _state.update {
            it.copy(errors = errors, form = if (advancedError) it.form.copy(advancedOpen = true) else it.form)
        }
    }

    fun saveSettings(settings: Settings) {
        viewModelScope.launch {
            store.saveSettings(settings)
            _state.update { it.copy(screen = Screen.INPUT, message = "Settings saved") }
        }
    }

    fun savePreset(name: String) {
        val f = _state.value.form
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            store.savePreset(Preset(clean, f.targetMantissa, f.targetExponent, f.aliquotVolume, f.aliquotUnit))
            _state.update { it.copy(message = "Preset \"$clean\" saved") }
        }
    }

    fun applyPreset(p: Preset) = updateForm {
        copy(targetMantissa = p.targetMantissa, targetExponent = p.targetExponent, aliquotVolume = p.aliquotVolume, aliquotUnit = p.aliquotUnit)
    }

    fun deletePreset(name: String) {
        viewModelScope.launch { store.deletePreset(name) }
    }
}
