package com.example.labtools.feature.cells

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.labtools.calc.cells.CellLine
import com.example.labtools.calc.cells.PassageBackwardInput
import com.example.labtools.calc.cells.PassageForwardInput
import com.example.labtools.calc.cells.planPassageBackward
import com.example.labtools.calc.cells.planPassageForward
import com.example.labtools.calc.cells.validatePassageBackward
import com.example.labtools.calc.cells.validatePassageForward
import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.common.formatPercent
import com.example.labtools.calc.common.formatSci
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.SCI_PARSE_ERROR
import com.example.labtools.core.ui.SciEntry
import com.example.labtools.data.CellLineDao
import com.example.labtools.data.CellLineEntity
import com.example.labtools.data.VesselDao
import com.example.labtools.data.VesselEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

enum class PassageModeKind(val label: String) {
    FORWARD("What will I have?"),
    BACKWARD("Ready at a given time"),
}

/**
 * What the passage screen has typed. The cell line fields are prefilled from
 * a library line, but stay editable. Confluence is a percent, as typed.
 */
data class PassageForm(
    val mode: PassageModeKind = PassageModeKind.FORWARD,
    val vesselId: Long? = null,
    val area: String = "0.32",
    val cellLineId: Long? = null,
    val doublingTimeH: String = "24",
    val lagH: String = "0",
    val confluentDensity: SciEntry = SciEntry("1", "5"),
    val minSeeding: String = "",
    val n0: SciEntry = SciEntry("1", "6"),
    val hours: String = "48",
    val targetConfluencePct: String = "80",
    val currentCells: SciEntry = SciEntry("", ""),
)

/** A valid passage result: the numbers for the table, the protocol, and warnings. */
data class PassageOutcome(
    val tableRows: List<Pair<String, String>>,
    val steps: List<ProtocolStep>,
    val warnings: List<String>,
    /** N0 in cells per vessel: the starting cells (forward) or the cells to seed now (backward). */
    val n0: Double? = null,
)

data class PassageUiState(
    val form: PassageForm,
    val vesselOptions: List<Pair<Long, String>>,
    val cellLineOptions: List<Pair<Long, String>>,
    val selectedVesselLabel: String,
    val selectedCellLineLabel: String,
    val errors: Map<String, String> = emptyMap(),
    val outcome: PassageOutcome? = null,
)

class PassageViewModel(
    private val vesselDao: VesselDao,
    private val cellLineDao: CellLineDao,
) : ViewModel() {

    private val form = MutableStateFlow(PassageForm())
    private val vessels = MutableStateFlow<List<VesselEntity>>(emptyList())
    private val cellLines = MutableStateFlow<List<CellLineEntity>>(emptyList())

    val state: StateFlow<PassageUiState> = combine(form, vessels, cellLines) { f, v, c -> computePassage(f, v, c) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, computePassage(form.value, vessels.value, cellLines.value))

    init {
        viewModelScope.launch { vesselDao.observeAll().collect { vessels.value = it } }
        viewModelScope.launch { cellLineDao.observeAll().collect { cellLines.value = it } }
    }

    fun setMode(mode: PassageModeKind) = form.update { it.copy(mode = mode) }
    fun setArea(text: String) = form.update { it.copy(area = text) }
    fun setDoublingTime(text: String) = form.update { it.copy(doublingTimeH = text) }
    fun setLag(text: String) = form.update { it.copy(lagH = text) }
    fun setConfluentDensity(entry: SciEntry) = form.update { it.copy(confluentDensity = entry) }
    fun setMinSeeding(text: String) = form.update { it.copy(minSeeding = text) }
    fun setN0(entry: SciEntry) = form.update { it.copy(n0 = entry) }
    fun setHours(text: String) = form.update { it.copy(hours = text) }
    fun setTargetConfluence(text: String) = form.update { it.copy(targetConfluencePct = text) }
    fun setCurrentCells(entry: SciEntry) = form.update { it.copy(currentCells = entry) }

    /** Fills the vessel's area. */
    fun selectVessel(id: Long) {
        val v = vessels.value.firstOrNull { it.id == id } ?: return
        form.update { it.copy(vesselId = id, area = plainNumber(v.areaCm2)) }
    }

    /** Picks a library cell line and fills its growth parameters. */
    fun selectCellLine(id: Long) {
        val line = cellLines.value.firstOrNull { it.id == id } ?: return
        form.update {
            it.copy(
                cellLineId = id,
                doublingTimeH = plainNumber(line.doublingTimeH),
                lagH = plainNumber(line.lagH),
                confluentDensity = sciEntryOf(line.confluentDensityPerCm2),
                minSeeding = line.minSeedingDensityPerCm2?.let { plainNumber(it) } ?: "",
            )
        }
    }
}

/** A value as a mantissa and exponent, for SciNumberField: 100000.0 → ("1", "5"). */
internal fun sciEntryOf(x: Double): SciEntry {
    if (x == 0.0 || !x.isFinite()) return SciEntry(plainNumber(x), "")
    val exp = floor(log10(kotlin.math.abs(x))).toInt()
    return SciEntry(plainNumber(x / 10.0.pow(exp)), exp.toString())
}

internal fun passageKey(field: String): String = when (field) {
    "areaCm2" -> "area"
    "cellLine" -> "cellLine"
    "targetConfluence" -> "targetConfluence"
    else -> field
}

internal fun computePassage(f: PassageForm, vessels: List<VesselEntity>, lines: List<CellLineEntity>): PassageUiState {
    val errors = LinkedHashMap<String, String>()
    val vessel = vessels.firstOrNull { it.id == f.vesselId }
    val line = lines.firstOrNull { it.id == f.cellLineId }

    val area = decimal(f.area, "area", errors)
    val hours = decimal(f.hours, "hours", errors)
    val td = decimal(f.doublingTimeH, "doublingTime", errors)
    val lag = decimal(f.lagH, "lag", errors)
    val confluent = sciValue(f.confluentDensity, "confluent", errors)
    val minSeeding = if (f.minSeeding.isBlank()) null else decimal(f.minSeeding, "minSeeding", errors)

    var outcome: PassageOutcome? = null
    if (errors.isEmpty() && area != null && hours != null && td != null && lag != null && confluent != null) {
        val cellLine = CellLine(
            name = line?.name ?: "Cell line",
            doublingTimeH = td,
            lagH = lag,
            confluentDensityPerCm2 = confluent,
            minSeedingDensityPerCm2 = minSeeding,
        )
        if (f.mode == PassageModeKind.FORWARD) {
            val n0 = sciValue(f.n0, "n0", errors)
            if (n0 != null) {
                val input = PassageForwardInput(n0, area, cellLine, hours)
                validatePassageForward(input).forEach { errors.putIfAbsent(passageKey(it.field), it.message) }
                if (errors.isEmpty()) {
                    val fc = planPassageForward(input)
                    outcome = PassageOutcome(
                        tableRows = listOf(
                            "Predicted cells" to formatSci(fc.cells),
                            "Confluent cells" to formatSci(fc.confluentCells),
                            "Confluence" to formatPercent(fc.confluence, 1),
                        ),
                        steps = passageForwardSteps(hours, fc.cells, fc.confluence, area),
                        warnings = fc.warnings,
                        n0 = n0,
                    )
                }
            }
        } else {
            val target = decimal(f.targetConfluencePct, "targetConfluence", errors)?.div(100.0)
            val current = if (f.currentCells.isBlank) null else sciValue(f.currentCells, "currentCells", errors)
            if (target != null) {
                val input = PassageBackwardInput(area, cellLine, target, hours, current)
                validatePassageBackward(input).forEach { errors.putIfAbsent(passageKey(it.field), it.message) }
                if (errors.isEmpty()) {
                    val plan = planPassageBackward(input)
                    val rows = mutableListOf(
                        "Target cells" to formatSci(plan.targetCells),
                        "Seed now (N0)" to formatSci(plan.n0, 4),
                    )
                    plan.splitRatio?.let { rows += "Equivalent split" to "≈1:${fixed(it, 1)}" }
                    outcome = PassageOutcome(
                        tableRows = rows,
                        steps = passageBackwardSteps(plan, hours, target, area),
                        warnings = plan.warnings,
                        n0 = plan.n0,
                    )
                }
            }
        }
    }

    return PassageUiState(
        form = f,
        vesselOptions = vessels.map { it.id to it.name },
        cellLineOptions = lines.map { it.id to it.name },
        selectedVesselLabel = vessel?.name ?: "Choose a vessel",
        selectedCellLineLabel = line?.name ?: "Choose a cell line",
        errors = errors,
        outcome = outcome,
    )
}

private fun decimal(text: String, key: String, errors: MutableMap<String, String>): Double? {
    val v = parseDecimal(text)
    if (v == null) errors[key] = "Enter a number."
    return v
}

private fun sciValue(e: SciEntry, key: String, errors: MutableMap<String, String>): Double? {
    if (e.isInvalid) {
        errors[key] = SCI_PARSE_ERROR
        return null
    }
    val v = e.value
    if (v == null) errors[key] = "Enter a value."
    return v
}
