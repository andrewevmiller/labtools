package com.example.labtools.feature.cells

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.fixed
import com.example.labtools.core.ui.FieldLabel
import androidx.compose.ui.platform.testTag
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.ProtocolCard
import com.example.labtools.core.ui.protocolPlainText
import com.example.labtools.data.logInputsJson
import com.example.labtools.core.ui.QuantityField
import com.example.labtools.core.ui.QuantityUnits
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.Segmented
import com.example.labtools.core.ui.SciNumberField
import com.example.labtools.core.ui.WarningCard
import com.example.labtools.core.ui.cells
import com.example.labtools.data.VesselDao

/** Entry point for the app shell: the split calculator (mode A ratio, mode B count). */
@Composable
fun SplitRoute(
    vesselDao: VesselDao,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val vm: SplitViewModel = viewModel(factory = viewModelFactory { initializer { SplitViewModel(vesselDao) } })
    SplitScreen(vm, modifier, onSaveToLog)
}

@Composable
fun SplitScreen(
    vm: SplitViewModel,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val state by vm.state.collectAsState()
    val f = state.form
    val e = state.errors
    CellsColumn("Split", modifier) {
        FieldLabel("Mode")
        Segmented(
            options = SplitModeKind.entries,
            selected = f.mode,
            label = { it.label },
            onSelect = vm::setMode,
            tagPrefix = "splitMode_",
        )
        if (f.mode == SplitModeKind.RATIO) {
            LabeledTextField(
                label = "Source vessel area (cm²)",
                value = f.sourceArea,
                onValueChange = vm::setSourceArea,
                tag = "sourceArea",
                error = e["sourceArea"],
            )
            QuantityField(
                label = "Resuspended cell volume",
                entry = f.resuspended,
                onEntryChange = vm::setResuspended,
                units = QuantityUnits.volume(listOf(VolumeUnit.UL, VolumeUnit.ML)),
                error = e["resuspended"],
                tag = "resuspended",
            )
            LabeledTextField(
                label = "Split ratio 1:N",
                value = f.ratioN,
                onValueChange = vm::setRatioN,
                tag = "ratioN",
                error = e["ratioN"],
            )
        } else {
            SciNumberField(
                label = "Cell stock concentration (Cs)",
                entry = f.stockConc,
                onEntryChange = vm::setStockConc,
                unit = "cells/mL",
                error = e["stockConc"],
                tag = "stockConc",
            )
            FieldLabel("Target")
            Segmented(
                options = SplitTargetKind.entries,
                selected = f.targetKind,
                label = { it.label },
                onSelect = vm::setTargetKind,
                tagPrefix = "targetKind_",
            )
            SciNumberField(
                label = "Target",
                entry = f.target,
                onEntryChange = vm::setTarget,
                unit = f.targetKind.label,
                error = e["target"],
                tag = "target",
            )
            QuantityField(
                label = "Resuspended cell volume (optional)",
                entry = f.resuspended,
                onEntryChange = vm::setResuspended,
                units = QuantityUnits.volume(listOf(VolumeUnit.UL, VolumeUnit.ML)),
                error = e["resuspended"],
                tag = "resuspended",
            )
        }
        PickerField(
            label = "Source vessel (fills the area)",
            selectedLabel = "Choose to fill the area",
            options = state.vesselOptions,
            onSelect = vm::selectSource,
            tag = "sourceVessel",
        )
        PickerField(
            label = "Destination vessel",
            selectedLabel = state.selectedDestLabel,
            options = state.vesselOptions,
            onSelect = vm::selectDest,
            tag = "destVessel",
            error = e["destVessel"],
        )
        LabeledTextField(
            label = "Destination area (cm²)",
            value = f.destArea,
            onValueChange = vm::setDestArea,
            tag = "destArea",
            error = e["destArea"],
            keyboardType = KeyboardType.Decimal,
        )
        QuantityField(
            label = "Destination working volume",
            entry = f.destVol,
            onEntryChange = vm::setDestVol,
            units = QuantityUnits.volume(listOf(VolumeUnit.UL, VolumeUnit.ML)),
            error = e["destVol"],
            tag = "destVol",
        )

        state.outcome?.let { o ->
            val p = o.plan
            ResultTable(
                header = listOf("Quantity", "Value"),
                rows = listOfNotNull(
                    cells("Transfer volume", fmtMl(p.transferVolMl)),
                    cells("Medium to add", fmtMl(p.mediumVolMl)),
                    p.fraction?.let { cells("Transfer fraction", fixed(it, 3)) },
                    p.maxVessels?.let { cells("Max vessels", it.toString()) },
                ),
            )
            WarningCard(o.warnings)
            ProtocolCard(o.steps)
            if (onSaveToLog != null) {
                OutlineButton(
                    text = "Save to log",
                    onClick = {
                        onSaveToLog(
                            "Split",
                            logInputsJson(
                                "mode" to f.mode.label,
                                "sourceAreaCm2" to f.sourceArea,
                                "ratioN" to f.ratioN,
                                "destAreaCm2" to f.destArea,
                                "destVolume" to "${f.destVol.text} ${f.destVol.unit}",
                            ),
                            protocolPlainText(o.steps, "Split"),
                        )
                    },
                    modifier = Modifier.testTag("saveToLog"),
                )
            }
        }
    }
}
