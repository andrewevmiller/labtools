package com.example.labtools.feature.cells

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.labtools.calc.cells.doublingTime
import com.example.labtools.calc.cells.validateDoublingTime
import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.core.ui.PrimaryButton
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.ProtocolCard
import com.example.labtools.core.ui.protocolPlainText
import com.example.labtools.data.logInputsJson
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.SciEntry
import com.example.labtools.core.ui.SciNumberField
import com.example.labtools.core.ui.SCI_PARSE_ERROR
import com.example.labtools.core.ui.cells
import com.example.labtools.data.CellLineDao
import com.example.labtools.data.CellLineEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DoublingForm(
    val n1: SciEntry = SciEntry("1", "6"),
    val n2: SciEntry = SciEntry("4", "6"),
    val deltaHours: String = "48",
    val cellLineId: Long? = null,
)

data class DoublingUiState(
    val form: DoublingForm,
    val cellLineOptions: List<Pair<Long, String>>,
    val selectedCellLineLabel: String,
    val errors: Map<String, String> = emptyMap(),
    /** Td in hours, when the inputs are valid. */
    val doublingHours: Double? = null,
    val steps: List<ProtocolStep> = emptyList(),
    val message: String? = null,
)

class DoublingTimeViewModel(private val cellLineDao: CellLineDao) : ViewModel() {

    private val form = MutableStateFlow(DoublingForm())
    private val lines = MutableStateFlow<List<CellLineEntity>>(emptyList())
    private val message = MutableStateFlow<String?>(null)

    val state: StateFlow<DoublingUiState> = combine(form, lines, message) { f, l, m -> compute(f, l, m) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, compute(form.value, lines.value, message.value))

    init {
        viewModelScope.launch { cellLineDao.observeAll().collect { lines.value = it } }
    }

    fun setN1(entry: SciEntry) { form.update { it.copy(n1 = entry) }; message.value = null }
    fun setN2(entry: SciEntry) { form.update { it.copy(n2 = entry) }; message.value = null }
    fun setDeltaHours(text: String) { form.update { it.copy(deltaHours = text) }; message.value = null }
    fun selectCellLine(id: Long) { form.update { it.copy(cellLineId = id) }; message.value = null }

    /** Saves the computed doubling time to the chosen cell line. */
    fun saveToCellLine() {
        val s = state.value
        val id = form.value.cellLineId
        val td = s.doublingHours
        if (id == null) {
            message.value = "Choose a cell line to save to."
            return
        }
        if (td == null) {
            message.value = "Enter valid counts and a time first."
            return
        }
        val name = lines.value.firstOrNull { it.id == id }?.name ?: "cell line"
        viewModelScope.launch {
            cellLineDao.updateDoublingTime(id, td)
            message.value = "Saved ${fixed(td, 1)} h to $name."
        }
    }

    private fun compute(f: DoublingForm, l: List<CellLineEntity>, m: String?): DoublingUiState {
        val errors = LinkedHashMap<String, String>()
        val n1 = sciValue(f.n1, "n1", errors)
        val n2 = sciValue(f.n2, "n2", errors)
        val dt = parseDecimal(f.deltaHours)
        if (dt == null) errors["deltaHours"] = "Enter a number of hours."
        var td: Double? = null
        var steps: List<ProtocolStep> = emptyList()
        if (errors.isEmpty() && n1 != null && n2 != null && dt != null) {
            validateDoublingTime(n1, n2, dt).forEach { errors.putIfAbsent(it.field, it.message) }
            if (errors.isEmpty()) {
                td = doublingTime(n1, n2, dt)
                steps = doublingSteps(td, n1, n2, dt)
            }
        }
        return DoublingUiState(
            form = f,
            cellLineOptions = l.map { it.id to it.name },
            selectedCellLineLabel = l.firstOrNull { it.id == f.cellLineId }?.name ?: "Choose a cell line",
            errors = errors,
            doublingHours = td,
            steps = steps,
            message = m,
        )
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
}

/** Entry point for the app shell: doubling time from two cell counts. */
@Composable
fun DoublingTimeRoute(
    cellLineDao: CellLineDao,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val vm: DoublingTimeViewModel = viewModel(
        factory = viewModelFactory { initializer { DoublingTimeViewModel(cellLineDao) } },
    )
    DoublingTimeScreen(vm, modifier, onSaveToLog)
}

@Composable
fun DoublingTimeScreen(
    vm: DoublingTimeViewModel,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val state by vm.state.collectAsState()
    val f = state.form
    val e = state.errors
    CellsColumn("Doubling time", modifier) {
        SciNumberField(
            label = "First count (N1)",
            entry = f.n1,
            onEntryChange = vm::setN1,
            unit = "cells",
            error = e["n1"],
            tag = "n1",
        )
        SciNumberField(
            label = "Second count (N2)",
            entry = f.n2,
            onEntryChange = vm::setN2,
            unit = "cells",
            error = e["n2"],
            tag = "n2",
        )
        LabeledTextField(
            label = "Time between counts (h)",
            value = f.deltaHours,
            onValueChange = vm::setDeltaHours,
            tag = "deltaHours",
            error = e["deltaHours"],
        )
        state.doublingHours?.let { td ->
            ResultTable(
                header = listOf("Quantity", "Value"),
                rows = listOf(cells("Doubling time", "${fixed(td, 1)} h")),
            )
            ProtocolCard(state.steps)
            if (onSaveToLog != null) {
                OutlineButton(
                    text = "Save to log",
                    onClick = {
                        onSaveToLog(
                            "Doubling time",
                            logInputsJson(
                                "n1" to "${f.n1.mantissa}e${f.n1.exponent}",
                                "n2" to "${f.n2.mantissa}e${f.n2.exponent}",
                                "deltaHours" to f.deltaHours,
                                "doublingTimeH" to td,
                            ),
                            protocolPlainText(state.steps, "Doubling time"),
                        )
                    },
                    modifier = Modifier.testTag("saveToLog"),
                )
            }
        }
        PickerField(
            label = "Cell line to save to",
            selectedLabel = state.selectedCellLineLabel,
            options = state.cellLineOptions,
            onSelect = vm::selectCellLine,
            tag = "saveLine",
        )
        PrimaryButton(
            text = "Save to cell line",
            onClick = vm::saveToCellLine,
            modifier = Modifier.testTag("saveToCellLine"),
        )
        state.message?.let { Text(it, modifier = Modifier.testTag("saveMessage")) }
    }
}
