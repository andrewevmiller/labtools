package com.example.labtools.feature.protein

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.calc.protein.AssayInput
import com.example.labtools.calc.protein.AssayResult
import com.example.labtools.calc.protein.AssaySettings
import com.example.labtools.calc.protein.DEFAULT_STANDARDS
import com.example.labtools.calc.protein.Lane
import com.example.labtools.calc.protein.LoadingInput
import com.example.labtools.calc.protein.LoadingPlan
import com.example.labtools.calc.protein.LoadingSettings
import com.example.labtools.calc.protein.MAX_SAMPLES
import com.example.labtools.calc.protein.Plate
import com.example.labtools.calc.protein.Sample
import com.example.labtools.calc.protein.SampleConcentration
import com.example.labtools.calc.protein.Standard
import com.example.labtools.calc.protein.analyzeAssay
import com.example.labtools.calc.protein.laneMaps
import com.example.labtools.calc.protein.planLoading
import com.example.labtools.calc.protein.toSampleConcentrations
import com.example.labtools.calc.protein.parsePlateBlock
import com.example.labtools.core.ui.PlateEvent
import com.example.labtools.core.ui.PlateMode
import com.example.labtools.data.AssayRunDao
import com.example.labtools.data.PlateTemplateDao
import com.example.labtools.data.PlateTemplateEntity
import com.example.labtools.data.Settings
import com.example.labtools.data.SettingsRepository
import com.example.labtools.data.assayRunEntity
import com.example.labtools.data.toPlate
import com.example.labtools.data.toTemplateEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Form state: what the user typed. Numbers stay as text until they are parsed
// for the calc API. Display text is never parsed back into a calculation
// except through these parsers.
// ---------------------------------------------------------------------------

/** One standard row on Setup. Blank BSA = not used. */
data class StandardForm(val id: String, val bsaText: String, val waterText: String)

/** One sample row on Setup. */
data class SampleForm(val name: String, val gelText: String)

/** The BSA assay settings, standards and samples as typed. */
data class AssayForm(
    val experimentName: String,
    val reagentVolText: String,
    val csrcText: String,
    val loadVolText: String,
    val flagBelowText: String,
    val flagAboveText: String,
    val initialVolText: String,
    val waterAddedText: String,
    val standards: List<StandardForm>,
    val samples: List<SampleForm>,
) {
    companion object {
        /** Workbook defaults (spec §3.0), taken from [AssaySettings] and [DEFAULT_STANDARDS]. */
        fun defaults(
            settings: AssaySettings = AssaySettings(),
            standards: List<Standard> = DEFAULT_STANDARDS,
        ): AssayForm = AssayForm(
            experimentName = settings.experimentName,
            reagentVolText = plainNumber(settings.reagentVolPerWellMl),
            csrcText = settings.bsaSourceConcUgPerUl?.let { plainNumber(it) }.orEmpty(),
            loadVolText = plainNumber(settings.loadVolUl),
            flagBelowText = plainNumber(settings.flagBelowUgPerUl),
            flagAboveText = plainNumber(settings.flagAboveUgPerUl),
            initialVolText = plainNumber(settings.initialSampleVolUl),
            waterAddedText = plainNumber(settings.waterAddedUl),
            standards = standards.map {
                StandardForm(
                    it.id,
                    it.bsaVolUl?.let { v -> plainNumber(v) }.orEmpty(),
                    it.waterVolUl?.let { v -> plainNumber(v) }.orEmpty(),
                )
            },
            samples = emptyList(),
        )
    }
}

/** One manual or handed-over sample on the Loading screen. [fixedUgPerUl] is set for samples from the assay. */
data class LoadingSampleForm(
    val name: String,
    val concText: String,
    val gelText: String,
    val fixedUgPerUl: Double? = null,
)

/** The Loading inputs as typed (spec §3.1 defaults). */
data class LoadingForm(
    val targetText: String,
    val repsText: String,
    val finalText: String,
    val ldsText: String,
    val raText: String,
    val availableText: String,
    val adjustToLowest: Boolean,
    val samples: List<LoadingSampleForm>,
) {
    companion object {
        fun defaults(settings: LoadingSettings = LoadingSettings()): LoadingForm = LoadingForm(
            targetText = plainNumber(settings.targetUg),
            repsText = settings.replicates.toString(),
            finalText = plainNumber(settings.finalVolUl),
            ldsText = plainNumber(settings.ldsUl),
            raText = plainNumber(settings.reducingAgentUl),
            availableText = "",
            adjustToLowest = settings.adjustToLowest,
            samples = emptyList(),
        )
    }
}

/** True when [text] is typed but is not a number. Blank is not an error. */
fun isNumberError(text: String): Boolean = text.isNotBlank() && parseDecimal(text) == null

private fun number(text: String, fallback: Double): Double = parseDecimal(text) ?: fallback

/** Parses the Setup form into the calc input. Invalid numbers fall back to the workbook default (the field shows the error). */
fun AssayForm.toAssayInput(plate: Plate): AssayInput {
    val d = AssaySettings()
    val settings = AssaySettings(
        experimentName = experimentName.trim().ifEmpty { d.experimentName },
        reagentVolPerWellMl = number(reagentVolText, d.reagentVolPerWellMl),
        // Blank or invalid Csrc is not a default: it stays missing and the status asks for it.
        bsaSourceConcUgPerUl = parseDecimal(csrcText),
        loadVolUl = number(loadVolText, d.loadVolUl),
        flagBelowUgPerUl = number(flagBelowText, d.flagBelowUgPerUl),
        flagAboveUgPerUl = number(flagAboveText, d.flagAboveUgPerUl),
        initialSampleVolUl = number(initialVolText, d.initialSampleVolUl),
        waterAddedUl = number(waterAddedText, d.waterAddedUl),
    )
    return AssayInput(
        plate = plate,
        standards = standards.map { Standard(it.id, parseDecimal(it.bsaText), parseDecimal(it.waterText)) },
        samples = samples.mapNotNull { s ->
            s.name.trim().takeIf { it.isNotEmpty() }?.let { Sample(it, s.gelText.trim().toIntOrNull()) }
        },
        settings = settings,
    )
}

/** Parses the Loading form into the calc input. [minPipetteUl] is the global setting (spec §0.3). */
fun LoadingForm.toLoadingInput(minPipetteUl: Double): LoadingInput {
    val d = LoadingSettings()
    val settings = LoadingSettings(
        targetUg = number(targetText, d.targetUg),
        replicates = repsText.trim().toIntOrNull()?.takeIf { it >= 1 } ?: d.replicates,
        finalVolUl = number(finalText, d.finalVolUl),
        ldsUl = number(ldsText, d.ldsUl),
        reducingAgentUl = number(raText, d.reducingAgentUl),
        availableLysateUl = parseDecimal(availableText),
        adjustToLowest = adjustToLowest,
        minPipetteUl = minPipetteUl,
    )
    val rows = samples
        .filter { it.name.isNotBlank() || it.concText.isNotBlank() || it.fixedUgPerUl != null }
        .mapIndexed { i, s ->
            SampleConcentration(
                name = s.name.trim().ifEmpty { "Sample ${i + 1}" },
                // Blank or unparseable concentration = NaN, which planLoading reports as "No concentration".
                ugPerUl = s.fixedUgPerUl ?: parseDecimal(s.concText) ?: Double.NaN,
                gel = s.gelText.trim().toIntOrNull(),
                source = if (s.fixedUgPerUl != null) "BSA assay" else "Manual",
            )
        }
    return LoadingInput(rows, settings)
}

/** Everything computed from the inputs. Recomputed whenever an input changes. */
data class ProteinDerived(
    val assayInput: AssayInput,
    val assay: AssayResult,
    val loadingInput: LoadingInput,
    val loadingPlan: LoadingPlan,
    val laneMaps: Map<Int, List<Lane>>,
) {
    companion object {
        fun compute(form: AssayForm, plate: Plate, loading: LoadingForm, settings: Settings): ProteinDerived {
            val assayInput = form.toAssayInput(plate)
            val loadingInput = loading.toLoadingInput(settings.minPipetteUl)
            val plan = planLoading(loadingInput)
            return ProteinDerived(
                assayInput = assayInput,
                assay = analyzeAssay(assayInput),
                loadingInput = loadingInput,
                loadingPlan = plan,
                laneMaps = laneMaps(plan, loadingInput.settings.replicates),
            )
        }
    }
}

/** The one state the protein screens share. */
data class ProteinUiState(
    val form: AssayForm = AssayForm.defaults(),
    val plate: Plate = Plate.defaultTemplate(),
    val mode: PlateMode = PlateMode.LABEL,
    val brushLabel: String = "S0",
    val templates: List<PlateTemplateEntity> = emptyList(),
    /** One-line feedback: pasted, saved, loaded, copied. */
    val message: String? = null,
    val loadingForm: LoadingForm = LoadingForm.defaults(),
    val settings: Settings = Settings(),
    val derived: ProteinDerived = ProteinDerived.compute(form, plate, loadingForm, settings),
)

/**
 * The shared protein ViewModel: the assay screens and the Loading screen read
 * one [StateFlow]. Takes its DAOs and [SettingsRepository] as constructor
 * parameters (no DI framework).
 */
class ProteinViewModel(
    private val assayRunDao: AssayRunDao,
    private val plateTemplateDao: PlateTemplateDao,
    private val settingsRepository: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _state = MutableStateFlow(ProteinUiState())
    val state: StateFlow<ProteinUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { s -> edit { it.copy(settings = s) } }
        }
        viewModelScope.launch {
            plateTemplateDao.observeAll().collect { t -> _state.update { it.copy(templates = t) } }
        }
    }

    private fun edit(change: (ProteinUiState) -> ProteinUiState) {
        _state.update { old ->
            val next = change(old)
            next.copy(derived = ProteinDerived.compute(next.form, next.plate, next.loadingForm, next.settings))
        }
    }

    // Setup

    fun editForm(change: (AssayForm) -> AssayForm) = edit { it.copy(form = change(it.form)) }

    fun addSample() = editForm { f ->
        if (f.samples.size >= MAX_SAMPLES) f else f.copy(samples = f.samples + SampleForm("", ""))
    }

    fun removeSample(index: Int) = editForm { f ->
        f.copy(samples = f.samples.filterIndexed { i, _ -> i != index })
    }

    // Plate

    fun setMode(mode: PlateMode) = edit { it.copy(mode = mode) }

    fun setBrushLabel(label: String) = edit { it.copy(brushLabel = label) }

    fun onPlateEvent(event: PlateEvent) = edit { s -> s.copy(plate = applyPlateEvent(s.plate, event)) }

    /** Paste an 8 × 12 OD block (spec §3.0). Labels, flags and templates are kept. */
    fun pasteOdBlock(text: String) = edit { s ->
        val grid = parsePlateBlock(text)
        val readings = grid.sumOf { row -> row.count { it != null } }
        s.copy(
            plate = s.plate.withOds(grid),
            message = if (readings == 0) "No numbers found in the pasted text."
            else "Pasted $readings readings.",
        )
    }

    fun saveTemplate(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            setMessage("Enter a name for the template.")
            return
        }
        val entity = state.value.plate.toTemplateEntity(clean)
        viewModelScope.launch {
            plateTemplateDao.insert(entity)
            setMessage("Saved template \"$clean\".")
        }
    }

    /** Loads a template's labels and flags. The ODs on the plate are kept. */
    fun loadTemplate(template: PlateTemplateEntity) = edit { s ->
        val layout = template.toPlate()
        val merged = Plate(layout.wells.zip(s.plate.wells) { t, current -> t.copy(od = current.od) })
        s.copy(plate = merged, message = "Loaded template \"${template.name}\".")
    }

    // Results

    /** Passes the quantified samples to Loading (spec §4.1). */
    fun sendToLoading(): List<SampleConcentration> = state.value.derived.assay.toSampleConcentrations()

    fun saveRun(name: String) {
        val s = state.value
        val runName = name.trim().ifEmpty { "BSA run" }
        val entity = assayRunEntity(runName, clock(), s.derived.assayInput, s.derived.assay)
        viewModelScope.launch {
            assayRunDao.insert(entity)
            setMessage("Saved run \"$runName\".")
        }
    }

    fun setMessage(text: String?) = edit { it.copy(message = text) }

    // Loading

    fun editLoading(change: (LoadingForm) -> LoadingForm) = edit { it.copy(loadingForm = change(it.loadingForm)) }

    /** Replaces the Loading samples with the handed-over concentrations (spec §4.1). */
    fun replaceLoadingSamples(rows: List<SampleConcentration>) = editLoading { f ->
        f.copy(
            samples = rows.map { r ->
                LoadingSampleForm(name = r.name, concText = "", gelText = r.gel?.toString().orEmpty(), fixedUgPerUl = r.ugPerUl)
            },
        )
    }

    private fun applyPlateEvent(plate: Plate, event: PlateEvent): Plate = plate.update(event.well.name) { w ->
        when (event) {
            is PlateEvent.SetLabel -> w.copy(label = event.label?.trim()?.ifEmpty { null })
            is PlateEvent.ToggleExcluded -> w.copy(excluded = !w.excluded)
            is PlateEvent.ToggleEmpty -> w.copy(empty = !w.empty)
        }
    }
}
