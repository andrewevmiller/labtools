package com.example.labtools.feature.cells

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.labtools.calc.cells.SeedingInput
import com.example.labtools.calc.cells.SeedingMode
import com.example.labtools.calc.cells.SeedingPlan
import com.example.labtools.calc.cells.SeriesRow
import com.example.labtools.calc.cells.planSeeding
import com.example.labtools.calc.cells.validateSeeding
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.convertVolume
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.core.ui.QUANTITY_PARSE_ERROR
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.SCI_PARSE_ERROR
import com.example.labtools.core.ui.SciEntry
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.data.CellLineDao
import com.example.labtools.data.CellLineEntity
import com.example.labtools.data.Settings
import com.example.labtools.data.SettingsRepository
import com.example.labtools.data.VesselDao
import com.example.labtools.data.VesselEntity
import com.example.labtools.data.toVessel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which seeding amount the user typed. */
enum class SeedingModeKind(val label: String) {
    PER_WELL("cells/well"),
    PER_CM2("cells/cm²"),
    PER_ML("cells/mL"),
}

/** One row of the density series: its amount and well count. */
data class SeriesRowForm(val amount: SciEntry = SciEntry("1", "4"), val nWells: String = "10")

/** Everything the seeding screen has typed. Text stays as typed until a calculation reads it. */
data class SeedingForm(
    val vesselId: Long? = null,
    val nWells: String = "60",
    val modeKind: SeedingModeKind = SeedingModeKind.PER_WELL,
    val amount: SciEntry = SciEntry("5", "3"),
    val workingVol: QuantityEntry<VolumeUnit> = QuantityEntry("", VolumeUnit.ML),
    val stockConc: SciEntry = SciEntry("1.2", "6"),
    val viability: String = "",
    /** Blank = stock volume not given, so no sufficiency check. */
    val stockVol: QuantityEntry<VolumeUnit> = QuantityEntry("", VolumeUnit.ML),
    /** Percent, as typed. */
    val overage: String = "10",
    /** Once the user types here, a later settings change no longer replaces it. */
    val overageEdited: Boolean = false,
    val cellLineId: Long? = null,
    val seriesEnabled: Boolean = false,
    val seriesRows: List<SeriesRowForm> = listOf(
        SeriesRowForm(SciEntry("1", "4"), "10"),
        SeriesRowForm(SciEntry("5", "3"), "10"),
    ),
)

/** One computed row: its input, and the plan the calc module returned for it. */
data class SeedingRowOutcome(val label: String?, val input: SeedingInput, val plan: SeedingPlan)

/** A valid seeding result, ready to show. */
data class SeedingOutcome(
    val rows: List<SeedingRowOutcome>,
    val steps: List<ProtocolStep>,
    val warnings: List<String>,
)

/**
 * What the seeding screen shows. [errors] is keyed by field name for the
 * screen (for example "nWells", "amount", "series_1"). [outcome] is null while
 * any error is present.
 */
data class SeedingUiState(
    val form: SeedingForm,
    val vesselOptions: List<Pair<Long, String>>,
    val cellLineOptions: List<Pair<Long?, String>>,
    val selectedVesselLabel: String,
    val selectedCellLineLabel: String,
    val errors: Map<String, String> = emptyMap(),
    val outcome: SeedingOutcome? = null,
)

class SeedingViewModel(
    private val vesselDao: VesselDao,
    private val cellLineDao: CellLineDao,
    private val settingsRepository: SettingsRepository,
    /** Optional prefill from another tool (the app's ResultHandoff). Cs in cells/mL. */
    initialStockConc: Double? = null,
    /** Viability as a percent (92 = 92 %). */
    initialViabilityPct: Double? = null,
    /** Cells per well (or per vessel, with one well), from the passage planner. */
    initialCellsPerWell: Double? = null,
) : ViewModel() {

    private val form = MutableStateFlow(
        run {
            var f = SeedingForm()
            if (initialStockConc != null) f = f.copy(stockConc = sciEntryOf(initialStockConc))
            if (initialViabilityPct != null) f = f.copy(viability = plainNumber(initialViabilityPct))
            if (initialCellsPerWell != null) {
                f = f.copy(modeKind = SeedingModeKind.PER_WELL, amount = sciEntryOf(initialCellsPerWell), nWells = "1")
            }
            f
        },
    )
    private val vessels = MutableStateFlow<List<VesselEntity>>(emptyList())
    private val cellLines = MutableStateFlow<List<CellLineEntity>>(emptyList())
    private val settings = MutableStateFlow(Settings())

    val state: StateFlow<SeedingUiState> = combine(form, vessels, cellLines, settings) { f, v, c, s ->
        computeSeeding(f, v, c, s)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        computeSeeding(form.value, vessels.value, cellLines.value, settings.value),
    )

    init {
        viewModelScope.launch {
            vesselDao.observeAll().collect { list ->
                vessels.value = list
                form.update { f -> if (list.any { it.id == f.vesselId }) f else withVessel(f, list.firstOrNull()) }
            }
        }
        viewModelScope.launch {
            cellLineDao.observeAll().collect { cellLines.value = it }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { s ->
                settings.value = s
                form.update { f ->
                    if (f.overageEdited) f else f.copy(overage = plainNumber(s.defaultOverage * 100.0))
                }
            }
        }
    }

    fun selectVessel(id: Long) {
        val v = vessels.value.firstOrNull { it.id == id } ?: return
        form.update { withVessel(it, v) }
    }

    fun setNWells(text: String) = form.update { it.copy(nWells = text) }
    fun setMode(kind: SeedingModeKind) = form.update { it.copy(modeKind = kind) }
    fun setAmount(entry: SciEntry) = form.update { it.copy(amount = entry) }
    fun setWorkingVol(entry: QuantityEntry<VolumeUnit>) = form.update { it.copy(workingVol = entry) }
    fun setStockConc(entry: SciEntry) = form.update { it.copy(stockConc = entry) }
    fun setViability(text: String) = form.update { it.copy(viability = text) }
    fun setStockVol(entry: QuantityEntry<VolumeUnit>) = form.update { it.copy(stockVol = entry) }
    fun setOverage(text: String) = form.update { it.copy(overage = text, overageEdited = true) }
    fun selectCellLine(id: Long?) = form.update { it.copy(cellLineId = id) }
    fun setSeriesEnabled(enabled: Boolean) = form.update { it.copy(seriesEnabled = enabled) }

    fun setSeriesRow(index: Int, row: SeriesRowForm) = form.update { f ->
        f.copy(seriesRows = f.seriesRows.mapIndexed { i, r -> if (i == index) row else r })
    }

    fun addSeriesRow() = form.update { it.copy(seriesRows = it.seriesRows + SeriesRowForm()) }

    fun removeSeriesRow(index: Int) = form.update { f ->
        if (f.seriesRows.size <= 1) f else f.copy(seriesRows = f.seriesRows.filterIndexed { i, _ -> i != index })
    }

    private fun withVessel(f: SeedingForm, v: VesselEntity?): SeedingForm {
        if (v == null) return f.copy(vesselId = null)
        // The working volume defaults to the vessel's, in the unit the user already chose.
        val text = mlToEntryText(v.workingVolMl, f.workingVol.unit)
        return f.copy(vesselId = v.id, workingVol = QuantityEntry(text, f.workingVol.unit))
    }
}

/** Maps a calc field name to the key the screen shows the error under. */
internal fun seedingKey(field: String): String = when (field) {
    "mode" -> "amount"
    "nWells" -> "nWells"
    "workingVolMl" -> "workingVol"
    "stockConc" -> "stockConc"
    "viability" -> "viability"
    "stockVolMl" -> "stockVol"
    "overage" -> "overage"
    "cellLine" -> "cellLine"
    "vessel" -> "vessel"
    else -> "form"
}

/**
 * Turns the typed form into either a set of errors (keyed by field) or a
 * result. Parsing comes first, then the calc module's own validation.
 */
internal fun computeSeeding(
    f: SeedingForm,
    vessels: List<VesselEntity>,
    cellLines: List<CellLineEntity>,
    settings: Settings,
): SeedingUiState {
    val errors = LinkedHashMap<String, String>()
    val vessel = vessels.firstOrNull { it.id == f.vesselId }
    if (vessel == null) errors["vessel"] = "Choose a vessel."
    val line = f.cellLineId?.let { id -> cellLines.firstOrNull { it.id == id } }

    val wellsParsed = parseWholeCount(f.nWells)
    val nWells = wellsParsed ?: 0
    if (wellsParsed == null) errors["nWells"] = "Enter a whole number of wells (1 or more)."

    val workingVolMl = requiredVolumeMl(f.workingVol, "workingVol", errors)
    val stockConc = requiredSci(f.stockConc, "stockConc", errors)
    val viability = optionalPercent(f.viability, "viability", errors)
    val stockVolMl = optionalVolumeMl(f.stockVol, "stockVol", errors)
    val overage = parsePercentFraction(f.overage)
    if (overage == null) errors["overage"] = "Enter a percentage, 0 or more."

    val rowsRaw: List<Pair<SeedingMode?, Int?>>
    val series = f.seriesEnabled
    if (!series) {
        val amount = requiredSci(f.amount, "amount", errors)
        val m = amount?.let { modeFor(f.modeKind, it) }
        rowsRaw = listOf(m to wellsParsed)
    } else {
        rowsRaw = f.seriesRows.mapIndexed { i, row ->
            val amount = row.amount
            val key = "series_$i"
            val value = when {
                amount.isInvalid -> { errors[key] = SCI_PARSE_ERROR; null }
                amount.value == null -> { errors[key] = "Enter a value."; null }
                else -> amount.value
            }
            val wells = parseWholeCount(row.nWells)
            if (wells == null) errors.putIfAbsent(key, "Enter a whole number of wells (1 or more).")
            (value?.let { modeFor(f.modeKind, it) }) to wells
        }
    }
    val base = SeedingInput(
        vessel = vessel?.toVessel() ?: com.example.labtools.calc.cells.Vessel("", 1.0, 1.0),
        nWells = 1,
        mode = SeedingMode.CellsPerWell(1.0),
        workingVolMl = workingVolMl ?: 1.0,
        stockConc = stockConc ?: 1.0,
        viability = viability,
        stockVolMl = stockVolMl,
        overage = overage ?: 0.0,
        cellLine = line?.calcLine(),
        spinLoss = settings.defaultSpinLoss,
        minPipetteUl = settings.minPipetteUl,
    )

    val rows: List<SeriesRow> = rowsRaw.mapNotNull { (m, w) -> if (m != null && w != null) SeriesRow(m, w) else null }
    val allRowsPresent = rowsRaw.all { (m, w) -> m != null && w != null }
    if (errors.isEmpty() && allRowsPresent) {
        // The calc module's checks: shared inputs first, then each row's amount and count.
        for (e in validateSeeding(base)) {
            if (e.field == "mode" || e.field == "nWells") continue
            errors.putIfAbsent(seedingKey(e.field), e.message)
        }
        rows.forEachIndexed { i, row ->
            for (e in validateSeeding(base.copy(mode = row.mode, nWells = row.nWells))) {
                if (e.field == "mode" || e.field == "nWells") {
                    errors.putIfAbsent(if (series) "series_$i" else seedingKey(e.field), e.message)
                }
            }
        }
    }

    val outcome = if (errors.isEmpty() && allRowsPresent && rows.isNotEmpty() && vessel != null) {
        val results = rows.mapIndexed { i, row ->
            val label = if (series) "Row ${i + 1}" else null
            val input = base.copy(mode = row.mode, nWells = row.nWells)
            SeedingRowOutcome(label, input, planSeeding(input))
        }
        SeedingOutcome(
            rows = results,
            steps = results.flatMap { seedingSteps(it.input, it.plan, it.label) },
            warnings = results.flatMap { r -> r.plan.warnings.map { w -> if (r.label == null) w else "${r.label}: $w" } },
        )
    } else {
        null
    }
    return SeedingUiState(
        form = f,
        vesselOptions = vessels.map { it.id to it.name },
        cellLineOptions = listOf<Pair<Long?, String>>(null to "None") + cellLines.map { it.id to it.name },
        selectedVesselLabel = vessel?.name ?: "Choose a vessel",
        selectedCellLineLabel = line?.name ?: "None",
        errors = errors,
        outcome = outcome,
    )
}

private fun modeFor(kind: SeedingModeKind, value: Double): SeedingMode = when (kind) {
    SeedingModeKind.PER_WELL -> SeedingMode.CellsPerWell(value)
    SeedingModeKind.PER_CM2 -> SeedingMode.CellsPerCm2(value)
    SeedingModeKind.PER_ML -> SeedingMode.CellsPerMl(value)
}

private fun requiredSci(e: SciEntry, key: String, errors: MutableMap<String, String>): Double? {
    if (e.isInvalid) {
        errors[key] = SCI_PARSE_ERROR
        return null
    }
    val v = e.value
    if (v == null) errors[key] = "Enter a value."
    return v
}

private fun requiredVolumeMl(e: QuantityEntry<VolumeUnit>, key: String, errors: MutableMap<String, String>): Double? {
    if (e.isInvalid) {
        errors[key] = QUANTITY_PARSE_ERROR
        return null
    }
    val v = e.value
    if (v == null) {
        errors[key] = "Enter a volume."
        return null
    }
    return convertVolume(v, e.unit, VolumeUnit.ML)
}

private fun optionalVolumeMl(e: QuantityEntry<VolumeUnit>, key: String, errors: MutableMap<String, String>): Double? {
    if (e.text.isBlank()) return null
    return requiredVolumeMl(e, key, errors)
}

private fun optionalPercent(text: String, key: String, errors: MutableMap<String, String>): Double? {
    if (text.isBlank()) return null
    val v = parsePercentFraction(text)
    if (v == null) errors[key] = "Enter a percentage."
    return v
}
