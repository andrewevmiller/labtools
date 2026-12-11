package com.example.labtools.feature.cells

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.labtools.calc.cells.SplitCountInput
import com.example.labtools.calc.cells.SplitPlan
import com.example.labtools.calc.cells.SplitRatioInput
import com.example.labtools.calc.cells.SplitTarget
import com.example.labtools.calc.cells.planSplitByCount
import com.example.labtools.calc.cells.planSplitByRatio
import com.example.labtools.calc.cells.validateSplitCount
import com.example.labtools.calc.cells.validateSplitRatio
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.QUANTITY_PARSE_ERROR
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.SCI_PARSE_ERROR
import com.example.labtools.core.ui.SciEntry
import com.example.labtools.data.VesselDao
import com.example.labtools.data.VesselEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.example.labtools.calc.common.convertVolume

enum class SplitModeKind(val label: String) { RATIO("Split ratio"), COUNT("Cell count") }

enum class SplitTargetKind(val label: String) { PER_VESSEL("cells/vessel"), PER_CM2("cells/cm²") }

/** What the split screen has typed. Areas are cm², volumes carry their unit. */
data class SplitForm(
    val mode: SplitModeKind = SplitModeKind.RATIO,
    val sourceArea: String = "75",
    val resuspended: QuantityEntry<VolumeUnit> = QuantityEntry("10", VolumeUnit.ML),
    val ratioN: String = "5",
    val destVesselId: Long? = null,
    /** The vessel last picked to fill the source area; the area stays editable. */
    val sourceVesselId: Long? = null,
    val destArea: String = "75",
    val destVol: QuantityEntry<VolumeUnit> = QuantityEntry("15", VolumeUnit.ML),
    val stockConc: SciEntry = SciEntry("1.2", "6"),
    val targetKind: SplitTargetKind = SplitTargetKind.PER_VESSEL,
    val target: SciEntry = SciEntry("2", "6"),
)

data class SplitOutcome(val plan: SplitPlan, val steps: List<ProtocolStep>, val warnings: List<String>, val ratioText: String?)

data class SplitUiState(
    val form: SplitForm,
    val vesselOptions: List<Pair<Long, String>>,
    val selectedDestLabel: String,
    val selectedSourceLabel: String = "Choose to fill the area",
    val errors: Map<String, String> = emptyMap(),
    val outcome: SplitOutcome? = null,
)

class SplitViewModel(private val vesselDao: VesselDao) : ViewModel() {

    private val form = MutableStateFlow(SplitForm())
    private val vessels = MutableStateFlow<List<VesselEntity>>(emptyList())

    val state: StateFlow<SplitUiState> = combine(form, vessels) { f, v -> computeSplit(f, v) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, computeSplit(form.value, vessels.value))

    init {
        viewModelScope.launch {
            vesselDao.observeAll().collect { vessels.value = it }
        }
    }

    fun setMode(mode: SplitModeKind) = form.update { it.copy(mode = mode) }
    fun setSourceArea(text: String) = form.update { it.copy(sourceArea = text) }
    fun setResuspended(entry: QuantityEntry<VolumeUnit>) = form.update { it.copy(resuspended = entry) }
    fun setRatioN(text: String) = form.update { it.copy(ratioN = text) }
    fun setDestArea(text: String) = form.update { it.copy(destArea = text) }
    fun setDestVol(entry: QuantityEntry<VolumeUnit>) = form.update { it.copy(destVol = entry) }
    fun setStockConc(entry: SciEntry) = form.update { it.copy(stockConc = entry) }
    fun setTargetKind(kind: SplitTargetKind) = form.update { it.copy(targetKind = kind) }
    fun setTarget(entry: SciEntry) = form.update { it.copy(target = entry) }

    /** Picks a destination vessel and fills its area and working volume (both stay editable). */
    fun selectDest(id: Long) {
        val v = vessels.value.firstOrNull { it.id == id } ?: return
        form.update { f ->
            f.copy(
                destVesselId = id,
                destArea = plainNumber(v.areaCm2),
                destVol = QuantityEntry(mlToEntryText(v.workingVolMl, f.destVol.unit), f.destVol.unit),
            )
        }
    }

    /** Fills the source area from a vessel (the source is any vessel the user holds). */
    fun selectSource(id: Long) {
        val v = vessels.value.firstOrNull { it.id == id } ?: return
        form.update { it.copy(sourceVesselId = id, sourceArea = plainNumber(v.areaCm2)) }
    }
}

internal fun splitKey(field: String): String = when (field) {
    "resuspendedVolMl" -> "resuspended"
    "sourceAreaCm2" -> "sourceArea"
    "destAreaCm2" -> "destArea"
    "destWorkingVolMl" -> "destVol"
    else -> field
}

private fun decimal(text: String, key: String, errors: MutableMap<String, String>): Double? {
    val v = parseDecimal(text)
    if (v == null) errors[key] = "Enter a number."
    return v
}

private fun volumeMl(e: QuantityEntry<VolumeUnit>, key: String, errors: MutableMap<String, String>): Double? {
    if (e.isInvalid) {
        errors[key] = QUANTITY_PARSE_ERROR
        return null
    }
    val v = e.value
    if (v == null) errors[key] = "Enter a volume."
    return v?.let { convertVolume(it, e.unit, VolumeUnit.ML) }
}

internal fun computeSplit(f: SplitForm, vessels: List<VesselEntity>): SplitUiState {
    val errors = LinkedHashMap<String, String>()
    val dest = vessels.firstOrNull { it.id == f.destVesselId }
    val destName = dest?.name ?: "the destination vessel"
    if (f.destVesselId != null && dest == null) errors["destVessel"] = "Choose a vessel."
    val destArea = decimal(f.destArea, "destArea", errors)
    val destVol = volumeMl(f.destVol, "destVol", errors)

    var outcome: SplitOutcome? = null
    val options = vessels.map { it.id to it.name }
    if (f.mode == SplitModeKind.RATIO) {
        val sourceArea = decimal(f.sourceArea, "sourceArea", errors)
        val ratioN = decimal(f.ratioN, "ratioN", errors)
        val resus = volumeMl(f.resuspended, "resuspended", errors)
        if (errors.isEmpty() && sourceArea != null && ratioN != null && resus != null && destArea != null && destVol != null) {
            val input = SplitRatioInput(resus, sourceArea, ratioN, destArea, destVol)
            val fieldErrors = validateSplitRatio(input)
            fieldErrors.forEach { errors.putIfAbsent(splitKey(it.field), it.message) }
            if (errors.isEmpty()) {
                val plan = planSplitByRatio(input)
                val ratioText = plainNumber(ratioN)
                outcome = SplitOutcome(plan, splitSteps(plan, destName, ratioText), plan.warnings, ratioText)
            }
        }
    } else {
        val stock = if (f.stockConc.isInvalid) { errors["stockConc"] = SCI_PARSE_ERROR; null } else f.stockConc.value
        if (stock == null && !errors.containsKey("stockConc")) errors["stockConc"] = "Enter a value."
        val targetValue = if (f.target.isInvalid) { errors["target"] = SCI_PARSE_ERROR; null } else f.target.value
        if (targetValue == null && !errors.containsKey("target")) errors["target"] = "Enter a value."
        val resus = if (f.resuspended.text.isBlank()) null else volumeMl(f.resuspended, "resuspended", errors)
        if (errors.isEmpty() && stock != null && targetValue != null && destArea != null && destVol != null) {
            val target = when (f.targetKind) {
                SplitTargetKind.PER_VESSEL -> SplitTarget.CellsPerVessel(targetValue)
                SplitTargetKind.PER_CM2 -> SplitTarget.CellsPerCm2(targetValue)
            }
            val input = SplitCountInput(stock, target, destArea, destVol, resus)
            validateSplitCount(input).forEach { errors.putIfAbsent(splitKey(it.field), it.message) }
            if (errors.isEmpty()) {
                val plan = planSplitByCount(input)
                outcome = SplitOutcome(plan, splitSteps(plan, destName, null), plan.warnings, null)
            }
        }
    }

    return SplitUiState(
        form = f,
        vesselOptions = options,
        selectedDestLabel = dest?.name ?: "Choose a vessel",
        selectedSourceLabel = vessels.firstOrNull { it.id == f.sourceVesselId }?.name ?: "Choose to fill the area",
        errors = errors,
        outcome = outcome,
    )
}
