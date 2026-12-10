package com.example.labtools.feature.cells

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.ProtocolCard
import com.example.labtools.core.ui.protocolPlainText
import com.example.labtools.data.logInputsJson
import com.example.labtools.core.ui.QuantityField
import com.example.labtools.core.ui.QuantityUnits
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.Segmented
import com.example.labtools.core.ui.SciNumberField
import com.example.labtools.core.ui.TableCell
import com.example.labtools.core.ui.WarningCard
import com.example.labtools.core.ui.cells
import com.example.labtools.calc.cells.SeedingPlan
import com.example.labtools.calc.common.formatSci
import com.example.labtools.data.CellLineDao
import com.example.labtools.data.SettingsRepository
import com.example.labtools.data.VesselDao

/** Entry point for the app shell: the seeding calculator. */
@Composable
fun SeedingRoute(
    vesselDao: VesselDao,
    cellLineDao: CellLineDao,
    settingsRepository: SettingsRepository,
    modifier: Modifier = Modifier,
    /** Prefills from another tool: Cs (cells/mL), viability (%), cells per well. */
    initialStockConc: Double? = null,
    initialViabilityPct: Double? = null,
    initialCellsPerWell: Double? = null,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val vm: SeedingViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SeedingViewModel(
                    vesselDao, cellLineDao, settingsRepository,
                    initialStockConc, initialViabilityPct, initialCellsPerWell,
                )
            }
        },
    )
    SeedingScreen(vm, modifier, onSaveToLog)
}

@Composable
fun SeedingScreen(
    vm: SeedingViewModel,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val state by vm.state.collectAsState()
    val f = state.form
    val e = state.errors
    CellsColumn("Seeding", modifier) {
        PickerField(
            label = "Vessel",
            selectedLabel = state.selectedVesselLabel,
            options = state.vesselOptions,
            onSelect = vm::selectVessel,
            tag = "vessel",
            error = e["vessel"],
        )
        LabeledTextField(
            label = "Number of wells",
            value = f.nWells,
            onValueChange = vm::setNWells,
            tag = "nWells",
            error = e["nWells"],
            keyboardType = KeyboardType.Number,
        )
        FieldLabel("Seeding amount")
        Segmented(
            options = SeedingModeKind.entries,
            selected = f.modeKind,
            label = { it.label },
            onSelect = vm::setMode,
            tagPrefix = "mode_",
        )
        if (!f.seriesEnabled) {
            SciNumberField(
                label = "Amount",
                entry = f.amount,
                onEntryChange = vm::setAmount,
                unit = f.modeKind.label,
                error = e["amount"],
                tag = "amount",
            )
        }
        QuantityField(
            label = "Working volume per well",
            entry = f.workingVol,
            onEntryChange = vm::setWorkingVol,
            units = QuantityUnits.volume(listOf(VolumeUnit.UL, VolumeUnit.ML)),
            error = e["workingVol"],
            tag = "workingVol",
        )
        SciNumberField(
            label = "Cell stock concentration (Cs)",
            entry = f.stockConc,
            onEntryChange = vm::setStockConc,
            unit = "cells/mL",
            error = e["stockConc"],
            tag = "stockConc",
        )
        LabeledTextField(
            label = "Viability (%, optional)",
            value = f.viability,
            onValueChange = vm::setViability,
            tag = "viability",
            error = e["viability"],
        )
        QuantityField(
            label = "Stock volume available (optional)",
            entry = f.stockVol,
            onEntryChange = vm::setStockVol,
            units = QuantityUnits.volume(),
            error = e["stockVol"],
            tag = "stockVol",
        )
        LabeledTextField(
            label = "Overage (%)",
            value = f.overage,
            onValueChange = vm::setOverage,
            tag = "overage",
            error = e["overage"],
        )
        PickerField(
            label = "Cell line (optional, for density warnings)",
            selectedLabel = state.selectedCellLineLabel,
            options = state.cellLineOptions,
            onSelect = vm::selectCellLine,
            tag = "cellLine",
            error = e["cellLine"],
        )
        FieldLabel("Single amount or density series")
        Segmented(
            options = listOf(false, true),
            selected = f.seriesEnabled,
            label = { if (it) "Series" else "Single" },
            onSelect = vm::setSeriesEnabled,
            tagPrefix = "seriesMode_",
        )
        if (f.seriesEnabled) {
            f.seriesRows.forEachIndexed { i, row ->
                SciNumberField(
                    label = "Row ${i + 1} amount",
                    entry = row.amount,
                    onEntryChange = { vm.setSeriesRow(i, row.copy(amount = it)) },
                    unit = f.modeKind.label,
                    error = e["series_$i"],
                    tag = "seriesAmount_$i",
                )
                LabeledTextField(
                    label = "Row ${i + 1} wells",
                    value = row.nWells,
                    onValueChange = { vm.setSeriesRow(i, row.copy(nWells = it)) },
                    tag = "seriesWells_$i",
                    error = null,
                    keyboardType = KeyboardType.Number,
                )
                OutlineButton(
                    text = "Remove row",
                    onClick = { vm.removeSeriesRow(i) },
                    modifier = Modifier.testTag("seriesRemove_$i"),
                )
            }
            OutlineButton(
                text = "Add row",
                onClick = vm::addSeriesRow,
                modifier = Modifier.testTag("seriesAdd"),
            )
        }

        state.outcome?.let { outcome ->
            outcome.rows.forEach { row ->
                ResultTable(
                    header = listOf(row.label ?: "Result", "Value"),
                    rows = seedingRows(row.plan),
                )
            }
            WarningCard(outcome.warnings)
            ProtocolCard(outcome.steps)
            if (onSaveToLog != null) {
                OutlineButton(
                    text = "Save to log",
                    onClick = {
                        onSaveToLog(
                            "Seeding",
                            logInputsJson(
                                "vessel" to state.selectedVesselLabel,
                                "wells" to f.nWells,
                                "mode" to f.modeKind.label,
                                "amount" to if (f.seriesEnabled) null else "${f.amount.mantissa}e${f.amount.exponent}",
                                "workingVolume" to "${f.workingVol.text} ${f.workingVol.unit}",
                                "stockConcCellsPerMl" to "${f.stockConc.mantissa}e${f.stockConc.exponent}",
                                "viabilityPct" to f.viability,
                                "overagePct" to f.overage,
                            ),
                            protocolPlainText(outcome.steps, "Seeding"),
                        )
                    },
                    modifier = Modifier.testTag("saveToLog"),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** The table rows for one seeding plan. Values are display text only. */
internal fun seedingRows(plan: SeedingPlan): List<List<TableCell>> = when (plan) {
    is SeedingPlan.Direct -> listOf(
        cells("Cells per well", formatSci(plan.cellsPerWell)),
        cells("Seed concentration", "${formatSci(plan.seedConc)} cells/mL"),
        cells("Total volume", fmtMl(plan.totalVolMl)),
        cells("Total cells", formatSci(plan.totalCells)),
        cells("Cell suspension", fmtUl(plan.stockVolMl * 1000.0)),
        cells("Medium", fmtMl(plan.mediumVolMl)),
    )
    is SeedingPlan.Concentrate -> listOf(
        cells("Cells per well", formatSci(plan.cellsPerWell)),
        cells("Seed concentration", "${formatSci(plan.seedConc)} cells/mL"),
        cells("Total cells", formatSci(plan.totalCells)),
        cells("Spin down", fmtMl(plan.spinStockMl)),
        cells("Resuspend in", fmtMl(plan.resuspendMl)),
    )
    is SeedingPlan.Insufficient -> listOf(
        cells("Cells per well", formatSci(plan.cellsPerWell)),
        cells("Cells needed", formatSci(plan.totalCells)),
        cells("Cells available", formatSci(plan.availableCells)),
        cells("Max wells", plan.maxWells.toString()),
    )
}
