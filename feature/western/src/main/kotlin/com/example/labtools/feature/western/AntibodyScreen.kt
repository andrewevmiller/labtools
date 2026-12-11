package com.example.labtools.feature.western

import com.example.labtools.core.ui.ScreenPlacemat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.western.BlockingAgent
import com.example.labtools.core.ui.FieldErrorText
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.MinTouch
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.PrimaryButton
import com.example.labtools.core.ui.ProtocolCard
import com.example.labtools.core.ui.protocolPlainText
import com.example.labtools.data.logInputsJson
import com.example.labtools.core.ui.QuantityField
import com.example.labtools.core.ui.QuantityUnits
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.Segmented
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SheetField
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.TableCell
import com.example.labtools.core.ui.WarningCard
import com.example.labtools.data.AntibodyDao
import com.example.labtools.data.AntibodyEntity
import com.example.labtools.data.AntibodyKind
import com.example.labtools.data.SettingsRepository

private val MassConcUnits = QuantityUnits.concentration(QuantityUnits.MASS_CONC_UNITS)
private val VolumeUnits = QuantityUnits.volume(listOf(VolumeUnit.UL, VolumeUnit.ML, VolumeUnit.L))

/**
 * The antibody dilution screen (spec §3.3). Wrap it in [com.example.labtools.core.ui.LabToolsTheme]
 * (the app shell does). The minimum pipette volume comes from [settings].
 *
 * Test tags: see the composables below (`ratio`, `stock`, `target`, `membranes`, `volume`,
 * `blockingPct`, `saveName`, `saveNew`, `saveUpdate`, `deleteSaved`, `message`, `resultTable`, `warnings`).
 */
@Composable
fun AntibodyRoute(
    antibodyDao: AntibodyDao,
    settings: SettingsRepository,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val vm: AntibodyViewModel = viewModel(
        factory = viewModelFactory { initializer { AntibodyViewModel(antibodyDao, settings) } },
    )
    val state by vm.uiState.collectAsState()
    AntibodyContent(state, vm, modifier, onSaveToLog)
}

@Composable
internal fun AntibodyContent(
    state: AntibodyUiState,
    vm: AntibodyViewModel,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val c = LocalSheet.current
    val ev = state.evaluation
    Column(
        modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        KickerRow("Antibody dilution")
        SavedSection(state, vm)
        DilutionSection(state.form, ev.errors, vm)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldLabel("Membranes and volume")
            SheetField(
                state.form.membranes, { t -> vm.edit { copy(membranes = t) } },
                description = "Number of membranes or strips",
                modifier = Modifier.fillMaxWidth().testTag("membranes"),
                isError = ev.errors.containsKey(AntibodyField.MEMBRANES),
            )
            FieldErrorText(ev.errors[AntibodyField.MEMBRANES], "error_membranes")
            QuantityField(
                "Volume per membrane", state.form.volume, { e -> vm.edit { copy(volume = e) } },
                VolumeUnits, modifier = Modifier.fillMaxWidth(), error = ev.errors[AntibodyField.VOLUME], tag = "volume",
            )
        }
        BlockingSection(state.form, ev.errors, vm)
        ResultSection(state, ev, onSaveToLog)
        SaveSection(state, vm)
        Text(
            "Minimum pipetting volume: ${fixed(state.minPipetteUl, 0)} µL (from Settings).",
            style = SheetType.caption, color = c.inkMuted,
        )
        FieldErrorText(ev.errors[AntibodyField.FORM], "error_form")
        ScreenPlacemat(seed = 89)
    }
}

@Composable
private fun SavedSection(state: AntibodyUiState, vm: AntibodyViewModel) {
    val c = LocalSheet.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Saved antibodies")
        if (state.saved.isEmpty()) {
            Text("None saved yet.", style = SheetType.caption, color = c.inkMuted)
        }
        state.saved.forEach { ab ->
            val on = ab.id == state.draft.selectedId
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(min = MinTouch)
                    .border(Hairline, c.hairline)
                    .background(if (on) c.frameEmpty else c.ground)
                    .clickable(role = Role.Button) { vm.select(ab) }
                    .padding(12.dp)
                    .testTag("saved_${ab.name}"),
            ) {
                Text(ab.name, style = SheetType.body.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp), color = c.ink)
                Text(describeAntibody(ab), style = SheetType.caption, color = c.inkMuted)
            }
        }
        state.draft.message?.let { Text(it, style = SheetType.caption, color = c.ink, modifier = Modifier.testTag("message")) }
        if (state.draft.selectedId != null) {
            OutlineButton("Delete saved antibody", { vm.deleteSelected() }, Modifier.fillMaxWidth().testTag("deleteSaved"))
        }
    }
}

@Composable
private fun DilutionSection(form: AntibodyForm, errors: Map<String, String>, vm: AntibodyViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Dilution")
        Segmented(
            options = DilutionKind.entries,
            selected = form.kind,
            label = { it.label },
            onSelect = { k -> vm.edit { copy(kind = k) } },
            tagPrefix = "kind_",
            modifier = Modifier.fillMaxWidth(),
        )
        if (form.kind == DilutionKind.RATIO) {
            FieldLabel("Dilution 1 : N")
            SheetField(
                form.ratio, { t -> vm.edit { copy(ratio = t) } },
                description = "Dilution N in 1 to N",
                modifier = Modifier.fillMaxWidth().testTag("ratio"),
                isError = errors.containsKey(AntibodyField.RATIO),
            )
            FieldErrorText(errors[AntibodyField.RATIO], "error_ratio")
        } else {
            QuantityField(
                "Stock concentration", form.stock, { e -> vm.edit { copy(stock = e) } },
                MassConcUnits, modifier = Modifier.fillMaxWidth(), error = errors[AntibodyField.STOCK], tag = "stock",
            )
            QuantityField(
                "Target concentration", form.target, { e -> vm.edit { copy(target = e) } },
                MassConcUnits, modifier = Modifier.fillMaxWidth(), error = errors[AntibodyField.TARGET], tag = "target",
            )
        }
    }
}

@Composable
private fun BlockingSection(form: AntibodyForm, errors: Map<String, String>, vm: AntibodyViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Blocking agent (optional)")
        Segmented(
            options = BlockingAgent.entries,
            selected = form.blockingAgent,
            label = { it.label },
            onSelect = { a -> vm.edit { copy(blockingAgent = a) } },
            tagPrefix = "agent_",
            modifier = Modifier.fillMaxWidth(),
        )
        SheetField(
            form.blockingPct, { t -> vm.edit { copy(blockingPct = t) } },
            description = "Blocking agent percent in TBST, blank for none",
            modifier = Modifier.fillMaxWidth().testTag("blockingPct"),
            isError = errors.containsKey(AntibodyField.BLOCKING),
            placeholder = "none",
        )
        FieldErrorText(errors[AntibodyField.BLOCKING], "error_blockingPct")
    }
}

@Composable
private fun ResultSection(
    state: AntibodyUiState,
    ev: AntibodyEvaluation,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)?,
) {
    val plan = ev.plan ?: return
    val input = ev.input ?: return
    val pre = plan.intermediate != null
    Column(verticalArrangement = Arrangement.spacedBy(SectionGap)) {
        WarningCard(plan.warnings)
        ResultTable(
            header = listOf("Item", "Amount"),
            rows = buildList {
                add(listOf(TableCell("Total volume"), TableCell(millilitres(plan.totalMl))))
                add(listOf(TableCell("Antibody"), TableCell(microlitres(plan.antibodyUl), highlighted = pre)))
                // With a pre-dilution the diluent splits between the two steps, so the protocol shows it instead.
                if (!pre) add(listOf(TableCell("Diluent (TBST)"), TableCell(millilitres(plan.diluentMl))))
                plan.blockingAgentG?.let {
                    add(listOf(TableCell("${input.blockingAgent.label} to weigh"), TableCell(grams(it))))
                }
            },
            highlightDescription = "Below the minimum pipetting volume",
        )
        if (!pre) {
            ProtocolCard(directProtocol(plan, input), title = "Antibody dilution")
        } else {
            ProtocolCard(preDiluteProtocol(plan, input), title = "Option A: pre-dilute")
            ev.raised?.let { r ->
                ProtocolCard(
                    raisedProtocol(r, input),
                    title = "Option B: raise the total to ${millilitres(r.totalMl)}",
                )
            }
        }
        if (onSaveToLog != null) {
            val steps = if (!pre) directProtocol(plan, input) else preDiluteProtocol(plan, input)
            val f = state.form
            OutlineButton(
                "Save to log", {
                    onSaveToLog(
                        "Antibody dilution",
                        logInputsJson(
                            "antibody" to state.draft.name,
                            "kind" to f.kind.name,
                            "ratio" to f.ratio,
                            "stock" to "${f.stock.text} ${f.stock.unit}",
                            "target" to "${f.target.text} ${f.target.unit}",
                            "membranes" to f.membranes,
                            "volume" to "${f.volume.text} ${f.volume.unit}",
                            "blockingPct" to f.blockingPct,
                        ),
                        protocolPlainText(steps, "Antibody dilution"),
                    )
                },
                Modifier.fillMaxWidth().testTag("saveToLog"),
            )
        }
    }
}

@Composable
private fun SaveSection(state: AntibodyUiState, vm: AntibodyViewModel) {
    val draft = state.draft
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Save this antibody")
        SheetField(
            draft.name, { t -> vm.setDraftName(t) },
            description = "Antibody name",
            modifier = Modifier.fillMaxWidth().testTag("saveName"),
            keyboardType = KeyboardType.Text,
            isError = draft.nameError != null,
            placeholder = "Name, for example anti-GAPDH",
        )
        FieldErrorText(draft.nameError, "error_saveName")
        SheetField(
            draft.host, { t -> vm.setDraftHost(t) },
            description = "Host species",
            modifier = Modifier.fillMaxWidth().testTag("saveHost"),
            keyboardType = KeyboardType.Text,
            placeholder = "Host, for example rabbit",
        )
        Segmented(
            options = AntibodyKind.entries,
            selected = draft.kind,
            label = { it.label() },
            onSelect = { k -> vm.setDraftKind(k) },
            tagPrefix = "saveKind_",
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Save as new", { vm.saveAsNew() }, Modifier.weight(1f).testTag("saveNew"))
            if (draft.selectedId != null) {
                OutlineButton("Update selected", { vm.updateSelected() }, Modifier.weight(1f).testTag("saveUpdate"))
            }
        }
    }
}
