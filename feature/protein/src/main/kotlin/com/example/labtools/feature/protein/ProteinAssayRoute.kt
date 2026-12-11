package com.example.labtools.feature.protein

import com.example.labtools.core.ui.kickerCase
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.calc.protein.AssayResult
import com.example.labtools.calc.protein.MAX_SAMPLES
import com.example.labtools.calc.protein.Plate
import com.example.labtools.calc.protein.PLATE_COLS
import com.example.labtools.calc.protein.PLATE_ROWS
import com.example.labtools.calc.protein.SampleConcentration
import com.example.labtools.calc.protein.WellResult
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.data.logInputsJson
import com.example.labtools.core.ui.PlateGrid
import com.example.labtools.core.ui.PlateLegend
import com.example.labtools.core.ui.PlateMap
import com.example.labtools.core.ui.PlateWell
import com.example.labtools.core.ui.PrimaryButton
import com.example.labtools.core.ui.ProtocolCard
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.Segmented
import com.example.labtools.core.ui.SheetField
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.TableCell
import com.example.labtools.core.ui.TextAction
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.calc.protein.analyzeAssay

/** The five assay screens (spec §3.0). */
enum class AssayTab(val label: String) {
    SETUP("Setup"), PLATE("Plate"), CURVE("Curve"), RESULTS("Results"), METHODS("Methods")
}

/**
 * The BSA assay: the five assay screens around one shared [ProteinViewModel].
 * "Send to Loading" calls [onSendToLoading]; the app shell passes the list to [LoadingRoute].
 */
@Composable
fun ProteinAssayRoute(
    viewModel: ProteinViewModel,
    onSendToLoading: (List<SampleConcentration>) -> Unit,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(AssayTab.SETUP) }
    Column(modifier.fillMaxWidth()) {
        StatusBanner(state.derived.assay.status.text, Modifier.padding(horizontal = ScreenPadding, vertical = 8.dp))
        Segmented(
            options = AssayTab.entries,
            selected = tab,
            label = { it.label },
            onSelect = { tab = it },
            tagPrefix = "tab_",
            segmentMinWidth = 56.dp,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
        )
        when (tab) {
            AssayTab.SETUP -> SetupScreen(state, viewModel)
            AssayTab.PLATE -> PlateScreen(state, viewModel)
            AssayTab.CURVE -> CurveScreen(state)
            AssayTab.RESULTS -> ResultsScreen(state, viewModel, onSendToLoading, onSaveToLog)
            AssayTab.METHODS -> MethodsScreen(state)
        }
    }
}

@Composable
private fun SetupScreen(state: ProteinUiState, vm: ProteinViewModel) {
    val f = state.form
    val a = state.derived.assay
    ScreenColumn(seed = 61) {
        KickerRow("Settings")
        SheetFieldRow("Experiment name", f.experimentName, "experiment", KeyboardType.Text) { v ->
            vm.editForm { it.copy(experimentName = v) }
        }
        NumberField("Reagent per standard well (mL)", f.reagentVolText, "reagentVol", { v -> vm.editForm { it.copy(reagentVolText = v) } })
        NumberField("BSA source Csrc (µg/µL)", f.csrcText, "csrc", { v -> vm.editForm { it.copy(csrcText = v) } })
        NumberField("Volume loaded per sample well Vload (µL)", f.loadVolText, "loadVol", { v -> vm.editForm { it.copy(loadVolText = v) } })
        NumberField("Flag below (µg/µL)", f.flagBelowText, "flagBelow", { v -> vm.editForm { it.copy(flagBelowText = v) } })
        NumberField("Flag above (µg/µL)", f.flagAboveText, "flagAbove", { v -> vm.editForm { it.copy(flagAboveText = v) } })

        KickerRow("Sample dilution")
        NumberField("Initial sample volume Vinit (µL)", f.initialVolText, "initialVol", { v -> vm.editForm { it.copy(initialVolText = v) } })
        NumberField("Water added to sample Vsw (µL)", f.waterAddedText, "waterAdded", { v -> vm.editForm { it.copy(waterAddedText = v) } })
        Text(
            "Dilution factor (Vinit + Vsw) / Vinit = ${fmt(a.dilutionFactor, 3)}",
            style = SheetType.caption,
            color = LocalSheet.current.ink,
            modifier = Modifier.testTag("dilutionFactor"),
        )

        KickerRow("Standards")
        f.standards.forEachIndexed { i, st ->
            val r = a.standards[i]
            Column(Modifier.fillMaxWidth().testTag("std_${st.id}"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(st.id, style = SheetType.body, color = LocalSheet.current.ink, modifier = Modifier.width(44.dp))
                    NumberField("BSA µL ${st.id}", st.bsaText, "bsa_${st.id}", { v ->
                        vm.editForm { ff -> ff.copy(standards = ff.standards.replaceAt(i, st.copy(bsaText = v))) }
                    }, Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    NumberField("Water µL ${st.id}", st.waterText, "water_${st.id}", { v ->
                        vm.editForm { ff -> ff.copy(standards = ff.standards.replaceAt(i, st.copy(waterText = v))) }
                    }, Modifier.weight(1f))
                }
                Text(
                    "Mass ${fmt(r.massUg, 2)} µg · well ${fmt(r.wellVolMl, 3)} mL · in well ${fmt(r.concInWellUgPerMl, 2)} µg/mL",
                    style = SheetType.caption,
                    color = LocalSheet.current.inkMuted,
                )
            }
        }

        KickerRow("Samples")
        Text("${f.samples.size} of $MAX_SAMPLES", style = SheetType.caption, color = LocalSheet.current.inkMuted)
        f.samples.forEachIndexed { i, s ->
            Row(Modifier.fillMaxWidth().testTag("sample_$i"), verticalAlignment = Alignment.CenterVertically) {
                SheetField(
                    value = s.name,
                    onValueChange = { v -> vm.editForm { ff -> ff.copy(samples = ff.samples.replaceAt(i, s.copy(name = v))) } },
                    description = "Sample name ${i + 1}",
                    modifier = Modifier.weight(1f).testTag("sample_name_$i"),
                    keyboardType = KeyboardType.Text,
                )
                Spacer(Modifier.width(8.dp))
                SheetField(
                    value = s.gelText,
                    onValueChange = { v -> vm.editForm { ff -> ff.copy(samples = ff.samples.replaceAt(i, s.copy(gelText = v))) } },
                    description = "Gel for sample ${i + 1}",
                    modifier = Modifier.width(88.dp).testTag("sample_gel_$i"),
                    keyboardType = KeyboardType.Number,
                )
                TextAction("Remove", onClick = { vm.removeSample(i) }, modifier = Modifier.testTag("sample_remove_$i"))
            }
        }
        OutlineButton("Add sample", onClick = { vm.addSample() }, modifier = Modifier.testTag("add_sample"))
    }
}

@Composable
private fun SheetFieldRow(label: String, value: String, tag: String, keyboard: KeyboardType, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag(tag)) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        SheetField(value, onChange, label, Modifier.fillMaxWidth().testTag("$tag.input"), keyboardType = keyboard)
    }
}

@Composable
private fun PlateScreen(state: ProteinUiState, vm: ProteinViewModel) {
    val context = LocalContext.current
    val map = remember(state.plate) { state.plate.toPlateMap() }
    var templateName by rememberSaveable { mutableStateOf("") }
    ScreenColumn(seed = 67) {
        KickerRow("Plate")
        Text(
            "Labels: standards S0–S10 or sample names. Tap in Label mode to apply the brush label.",
            style = SheetType.caption,
            color = LocalSheet.current.inkMuted,
        )
        PrimaryButton(
            "Paste OD block from clipboard",
            onClick = { vm.pasteOdBlock(clipboardText(context)) },
            modifier = Modifier.testTag("pasteOds"),
        )
        state.message?.let { Text(it, style = SheetType.caption, color = LocalSheet.current.ink, modifier = Modifier.testTag("message")) }
        PlateGrid(
            plate = map,
            mode = state.mode,
            onModeChange = { vm.setMode(it) },
            onEvent = { vm.onPlateEvent(it) },
            brushLabel = state.brushLabel,
            onBrushLabelChange = { vm.setBrushLabel(it) },
        )
        PlateLegend()

        KickerRow("Templates")
        SheetField(
            value = templateName,
            onValueChange = { templateName = it },
            description = "Template name",
            modifier = Modifier.fillMaxWidth().testTag("templateName"),
            keyboardType = KeyboardType.Text,
        )
        OutlineButton("Save template", onClick = { vm.saveTemplate(templateName) }, modifier = Modifier.testTag("saveTemplate"))
        state.templates.forEach { t ->
            TextAction("Load ${t.name}", onClick = { vm.loadTemplate(t) }, modifier = Modifier.testTag("template_${t.name}"))
        }
    }
}

@Composable
private fun CurveScreen(state: ProteinUiState) {
    val a = state.derived.assay
    val fit = a.fit
    val used = a.standards.filter { it.used }
    val maxMass = used.maxOfOrNull { it.massUg ?: 0.0 } ?: 0.0
    val xMax = maxMass * 1.05
    ScreenColumn(seed = 71) {
        KickerRow("Curve")
        val slope = fit.slope
        val intercept = fit.intercept
        val eq = if (fit.ok && slope != null && intercept != null) {
            "y = ${fixed(slope, 8)} x + ${fixed(intercept, 8)}"
        } else {
            "No curve yet"
        }
        Text(eq, style = SheetType.figure, color = LocalSheet.current.ink, modifier = Modifier.testTag("equation"))
        Text("Slope: ${fmt(fit.slope, 8)}", style = SheetType.body, color = LocalSheet.current.ink, modifier = Modifier.testTag("slope"))
        Text("Intercept: ${fmt(fit.intercept, 8)}", style = SheetType.body, color = LocalSheet.current.ink, modifier = Modifier.testTag("intercept"))
        Text("R: ${fmt(fit.r, 8)}", style = SheetType.body, color = LocalSheet.current.ink, modifier = Modifier.testTag("r"))
        Text("R²: ${fmt(fit.r2, 8)}", style = SheetType.body, color = LocalSheet.current.ink, modifier = Modifier.testTag("r2"))
        Text(
            "Standards used: ${used.joinToString { it.id }.ifEmpty { "none" }}",
            style = SheetType.body, color = LocalSheet.current.ink,
        )
        Text("Blank OD: ${fixed(a.blankOd, 4)} (empty wells used: ${a.nEmpty})", style = SheetType.body, color = LocalSheet.current.ink)
        CurveChart(
            points = used.map { (it.massUg ?: 0.0) to (it.meanOd ?: 0.0) },
            slope = fit.slope.takeIf { fit.ok },
            intercept = fit.intercept.takeIf { fit.ok },
            xMax = xMax,
        )
    }
}

@Composable
private fun ResultsScreen(
    state: ProteinUiState,
    vm: ProteinViewModel,
    onSendToLoading: (List<SampleConcentration>) -> Unit,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)?,
) {
    val a = state.derived.assay
    val settings = state.derived.assayInput.settings
    var runName by rememberSaveable { mutableStateOf("") }
    ScreenColumn(seed = 73) {
        KickerRow("Per-well concentration (µg/µL)")
        val header = listOf("") + PLATE_COLS.map { it.toString() }
        val rows = PLATE_ROWS.map { r ->
            listOf(TableCell(r.toString())) + PLATE_COLS.map { c ->
                val res = a.wells["$r$c"]
                val out = res is WellResult.Value &&
                    (res.ugPerUl < settings.flagBelowUgPerUl || res.ugPerUl > settings.flagAboveUgPerUl)
                TableCell(res?.text.orEmpty(), highlighted = out)
            }
        }
        ResultTable(header, rows, highlightDescription = "Outside the flag range")

        KickerRow("Samples")
        ResultTable(
            header = listOf("Sample", "Gel", "Wells", "Mean OD", "µg/well", "µg/µL", "Flag", "Excl."),
            rows = a.samples.map { s ->
                listOf(
                    TableCell(s.name),
                    TableCell(s.gel?.toString() ?: "–"),
                    TableCell(s.n.toString()),
                    TableCell(fmt(s.meanOd, 4)),
                    TableCell(fmt(s.ugPerWell, 4)),
                    TableCell(fmt(s.ugPerUl, 3)),
                    TableCell(s.flag, highlighted = s.flag != "OK"),
                    TableCell(s.excludedCount.toString()),
                )
            },
            highlightDescription = "Flagged",
        )

        PrimaryButton(
            "Send to Loading",
            onClick = { onSendToLoading(vm.sendToLoading()) },
            modifier = Modifier.testTag("sendToLoading"),
        )
        SheetField(
            value = runName,
            onValueChange = { runName = it },
            description = "Run name",
            modifier = Modifier.fillMaxWidth().testTag("runName"),
            keyboardType = KeyboardType.Text,
        )
        OutlineButton("Save run", onClick = { vm.saveRun(runName) }, modifier = Modifier.testTag("saveRun"))
        if (onSaveToLog != null) {
            OutlineButton(
                "Save to log",
                onClick = {
                    val f = state.form
                    onSaveToLog(
                        "BSA protein assay",
                        logInputsJson(
                            "experiment" to f.experimentName,
                            "csrcUgPerUl" to f.csrcText,
                            "reagentVolMl" to f.reagentVolText,
                            "loadVolUl" to f.loadVolText,
                            "initialVolUl" to f.initialVolText,
                            "waterAddedUl" to f.waterAddedText,
                            "samples" to a.samples.joinToString("; ") { "${it.name}=${fmt(it.ugPerUl, 3)} µg/µL" },
                        ),
                        a.toCsv(),
                    )
                },
                modifier = Modifier.testTag("saveToLog"),
            )
        }

        KickerRow("Export")
        val csv = a.toCsv()
        ProtocolCard(
            steps = csv.lines().filter { it.isNotBlank() }.map { ProtocolStep.plain(it) },
            title = "Results (CSV)",
            plainText = csv,
            onCopied = { vm.setMessage("Copied the results.") },
        )
    }
}

@Composable
private fun MethodsScreen(state: ProteinUiState) {
    val a = state.derived.assay
    val settings = state.derived.assayInput.settings
    val fit = a.fit
    val s = a.samples.firstOrNull()
    // The first used standard with BSA in it: S0 (0 µL) would show "1 × 0 = 0".
    val bsaStd = a.standards.firstOrNull { it.used && (it.bsaVolUl ?: 0.0) > 0.0 } ?: a.standards.firstOrNull { it.used }
    ScreenColumn(seed = 79) {
        KickerRow("Methods")
        Text(
            "Worked examples use the first sample in the list.",
            style = SheetType.caption,
            color = LocalSheet.current.inkMuted,
        )
        MethodBlock(
            "Blank OD",
            "mean OD of the empty wells",
            "${fixed(a.blankOd, 4)} from ${a.nEmpty} well(s)",
        )
        MethodBlock(
            "Standard mass",
            "Csrc × BSA volume (µg per well)",
            if (bsaStd != null) "${bsaStd.id}: ${plainNumber(settings.bsaSourceConcUgPerUl ?: 0.0)} × ${plainNumber(bsaStd.bsaVolUl ?: 0.0)} = ${fmt(bsaStd.massUg, 4)} µg" else "needs a standard with a BSA volume",
        )
        MethodBlock(
            "Sample mean OD",
            "mean of usable wells − blank OD",
            if (s?.meanOd != null) "${s.name}: ${fmt(s.meanOd!! + a.blankOd, 4)} − ${fmt(a.blankOd, 4)} = ${fmt(s.meanOd, 4)}" else "label and read this sample's wells",
        )
        MethodBlock(
            "Curve",
            "least squares: y = slope × x + intercept",
            "slope ${fmt(fit.slope, 8)}, intercept ${fmt(fit.intercept, 8)}, R ${fmt(fit.r, 8)}",
        )
        MethodBlock(
            "µg per well",
            "(mean OD − intercept) / slope",
            if (s?.meanOd != null && fit.ok) "(${fmt(s.meanOd, 4)} − ${fmt(fit.intercept, 4)}) / ${fmt(fit.slope, 4)} = ${fmt(s.ugPerWell, 4)} µg" else "needs a fitted curve and this sample's mean OD",
        )
        MethodBlock(
            "µg/µL of lysate",
            "µg per well / Vload × DF",
            if (s?.ugPerWell != null) "${fmt(s.ugPerWell, 4)} / ${plainNumber(settings.loadVolUl)} × ${fmt(a.dilutionFactor, 3)} = ${fmt(s.ugPerUl, 4)} µg/µL" else "needs µg per well",
        )
        MethodBlock(
            "Flag",
            "Below ${plainNumber(settings.flagBelowUgPerUl)} / Above ${plainNumber(settings.flagAboveUgPerUl)} µg/µL, else OK",
            s?.let { "${it.name}: ${it.flag}" } ?: "no sample",
        )
    }
}

@Composable
private fun MethodBlock(title: String, formula: String, example: String) {
    val c = LocalSheet.current
    Column(Modifier.fillMaxWidth().border(Hairline, c.hairline).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title.kickerCase(), style = SheetType.kicker, color = c.ink)
        Text(formula, style = SheetType.body, color = c.ink)
        Text("Example: $example", style = SheetType.caption, color = c.inkMuted, modifier = Modifier.testTag("example_$title"))
    }
}

// ---------------------------------------------------------------------------
// Display helpers
// ---------------------------------------------------------------------------

private fun <T> List<T>.replaceAt(index: Int, value: T): List<T> = mapIndexed { i, x -> if (i == index) value else x }

/** The 96-well grid for the plate screen: labels and flags from the plate, OD as the text under each label. */
internal fun Plate.toPlateMap(): PlateMap = PlateMap(
    rows = 8,
    cols = 12,
    wells = wells.map { w ->
        PlateWell(
            label = w.label,
            excluded = w.excluded,
            empty = w.empty,
            text = w.od?.let { fixed(it, 3) },
        )
    },
)

/** Per-sample results as CSV (plain numbers, full precision up to 6 decimals). */
internal fun AssayResult.toCsv(): String = buildString {
    appendLine("sample,gel,wells,mean_od,ug_per_well,ug_per_ul,flag,wells_excluded")
    samples.forEach { s ->
        val cells = listOf(
            csvCell(s.name),
            s.gel?.toString().orEmpty(),
            s.n.toString(),
            s.meanOd?.let { plainNumber(it) }.orEmpty(),
            s.ugPerWell?.let { plainNumber(it) }.orEmpty(),
            s.ugPerUl?.let { plainNumber(it) }.orEmpty(),
            csvCell(s.flag),
            s.excludedCount.toString(),
        )
        appendLine(cells.joinToString(","))
    }
}

private fun csvCell(text: String): String =
    if (text.any { it == ',' || it == '"' || it == '\n' }) "\"" + text.replace("\"", "\"\"") + "\"" else text
