package com.example.labtools.feature.cells

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.ProtocolCard
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.Segmented
import com.example.labtools.core.ui.SciNumberField
import com.example.labtools.core.ui.WarningCard
import com.example.labtools.core.ui.cells
import com.example.labtools.data.CellLineDao
import com.example.labtools.data.VesselDao

/** Entry point for the app shell: the passage planner (forward and backward). */
@Composable
fun PassageRoute(vesselDao: VesselDao, cellLineDao: CellLineDao, modifier: Modifier = Modifier) {
    val vm: PassageViewModel = viewModel(
        factory = viewModelFactory { initializer { PassageViewModel(vesselDao, cellLineDao) } },
    )
    PassageScreen(vm, modifier)
}

@Composable
fun PassageScreen(vm: PassageViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsState()
    val f = state.form
    val e = state.errors
    CellsColumn("Passage planner", modifier) {
        FieldLabel("Mode")
        Segmented(
            options = PassageModeKind.entries,
            selected = f.mode,
            label = { it.label },
            onSelect = vm::setMode,
            tagPrefix = "passageMode_",
        )
        PickerField(
            label = "Vessel",
            selectedLabel = state.selectedVesselLabel,
            options = state.vesselOptions,
            onSelect = vm::selectVessel,
            tag = "vessel",
        )
        LabeledTextField(
            label = "Vessel area (cm²)",
            value = f.area,
            onValueChange = vm::setArea,
            tag = "area",
            error = e["area"],
        )
        PickerField(
            label = "Cell line (fills the fields below)",
            selectedLabel = state.selectedCellLineLabel,
            options = state.cellLineOptions,
            onSelect = vm::selectCellLine,
            tag = "cellLine",
            error = e["cellLine"],
        )
        LabeledTextField(
            label = "Doubling time (h)",
            value = f.doublingTimeH,
            onValueChange = vm::setDoublingTime,
            tag = "doublingTime",
            error = e["doublingTime"],
        )
        LabeledTextField(
            label = "Lag (h)",
            value = f.lagH,
            onValueChange = vm::setLag,
            tag = "lag",
            error = e["lag"],
        )
        SciNumberField(
            label = "Confluent density",
            entry = f.confluentDensity,
            onEntryChange = vm::setConfluentDensity,
            unit = "cells/cm²",
            error = e["confluent"],
            tag = "confluent",
        )
        LabeledTextField(
            label = "Minimum seeding density (cells/cm², optional)",
            value = f.minSeeding,
            onValueChange = vm::setMinSeeding,
            tag = "minSeeding",
            error = e["minSeeding"],
            keyboardType = KeyboardType.Decimal,
        )
        LabeledTextField(
            label = "Time (h from now)",
            value = f.hours,
            onValueChange = vm::setHours,
            tag = "hours",
            error = e["hours"],
        )
        if (f.mode == PassageModeKind.FORWARD) {
            SciNumberField(
                label = "Starting cells (N0)",
                entry = f.n0,
                onEntryChange = vm::setN0,
                unit = "cells",
                error = e["n0"],
                tag = "n0",
            )
        } else {
            LabeledTextField(
                label = "Target confluence (%)",
                value = f.targetConfluencePct,
                onValueChange = vm::setTargetConfluence,
                tag = "targetConfluence",
                error = e["targetConfluence"],
            )
            SciNumberField(
                label = "Current total cells (optional)",
                entry = f.currentCells,
                onEntryChange = vm::setCurrentCells,
                unit = "cells",
                error = e["currentCells"],
                tag = "currentCells",
            )
        }

        state.outcome?.let { o ->
            ResultTable(
                header = listOf("Quantity", "Value"),
                rows = o.tableRows.map { (k, v) -> cells(k, v) },
            )
            WarningCard(o.warnings)
            ProtocolCard(o.steps)
        }
    }
}
