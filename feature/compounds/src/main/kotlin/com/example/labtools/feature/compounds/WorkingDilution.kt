package com.example.labtools.feature.compounds

import com.example.labtools.core.ui.ScreenPlacemat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.convertVolume
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.calc.compounds.C1V1Input
import com.example.labtools.calc.compounds.C1V1Result
import com.example.labtools.calc.compounds.IntermediateDiluent
import com.example.labtools.calc.compounds.planC1V1
import com.example.labtools.calc.compounds.validateC1V1
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.ProtocolCard
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.testTag
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.PrimaryButton
import com.example.labtools.core.ui.protocolPlainText
import com.example.labtools.data.logInputsJson
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.QUANTITY_PARSE_ERROR
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.QuantityField
import com.example.labtools.core.ui.QuantityUnits
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.Segmented
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.WarningCard
import com.example.labtools.core.ui.cells
import com.example.labtools.data.CompoundDao
import com.example.labtools.data.CompoundEntity
import com.example.labtools.data.SettingsRepository
import com.example.labtools.data.maxAqueousConcOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The quantity the C1V1 calculator solves for. The other three are typed. */
enum class C1V1Target(val label: String) { C1("C1"), V1("V1"), C2("C2"), V2("V2") }

/** What the user has typed. Blank fields are null. */
data class C1V1Form(
    val compoundId: Long? = null,
    /** Batch MW in g/mol; needed only to convert between molar and mass units. */
    val mwText: String = "",
    val solveFor: C1V1Target = C1V1Target.V1,
    val c1: QuantityEntry<ConcUnit> = QuantityEntry("", ConcUnit.MM),
    val v1: QuantityEntry<VolumeUnit> = QuantityEntry("", VolumeUnit.UL),
    val c2: QuantityEntry<ConcUnit> = QuantityEntry("", ConcUnit.UM),
    val v2: QuantityEntry<VolumeUnit> = QuantityEntry("", VolumeUnit.ML),
    val intermediateDiluent: IntermediateDiluent = IntermediateDiluent.SOLVENT,
    /** True when the stock is in a vehicle (e.g. DMSO) that counts toward the final vehicle %. */
    val stockInVehicle: Boolean = true
)

/** The screen state. [errors] is keyed by calc field name; [result] is null until the inputs are valid. */
data class WorkingDilutionUiState(
    val compounds: List<CompoundEntity> = emptyList(),
    val form: C1V1Form = C1V1Form(),
    val minPipetteUl: Double = Defaults.MIN_PIPETTE_UL,
    val maxVehicle: Double = Defaults.MAX_VEHICLE,
    val maxAqueous: Conc? = null,
    val errors: Map<String, String> = emptyMap(),
    val result: C1V1Result? = null,
    val protocol: List<ProtocolStep> = emptyList()
)

/**
 * Working dilution, C1V1 (spec §2.2–2.3). Minimum pipette volume and max
 * vehicle come from the settings; the compound supplies MW and the max
 * aqueous concentration.
 */
class WorkingDilutionViewModel(
    private val compoundDao: CompoundDao,
    private val settings: SettingsRepository,
    /** Optional prefill from the Stock maker: the compound and the stock concentration in mM. */
    private val initialCompoundId: Long? = null,
    initialStockConcMm: Double? = null
) : ViewModel() {
    private var fillMwFromCompound = initialCompoundId != null
    private val _state = MutableStateFlow(
        WorkingDilutionUiState(
            form = C1V1Form(
                compoundId = initialCompoundId,
                c1 = if (initialStockConcMm != null) QuantityEntry(plainNumber(initialStockConcMm), ConcUnit.MM)
                else QuantityEntry("", ConcUnit.MM)
            )
        )
    )
    val state: StateFlow<WorkingDilutionUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            compoundDao.observeAll().collect { list ->
                _state.update { st ->
                    val prefill = list.firstOrNull { it.id == initialCompoundId }
                    val form = if (fillMwFromCompound && prefill != null) {
                        fillMwFromCompound = false
                        st.form.copy(mwText = plainNumber(prefill.mwGPerMol))
                    } else st.form
                    recompute(st.copy(compounds = list, form = form))
                }
            }
        }
        viewModelScope.launch {
            settings.settings.collect { s ->
                _state.update { recompute(it.copy(minPipetteUl = s.minPipetteUl, maxVehicle = s.defaultMaxVehicle)) }
            }
        }
    }

    fun edit(transform: (C1V1Form) -> C1V1Form) {
        _state.update { recompute(it.copy(form = transform(it.form))) }
    }

    /** Choosing a compound fills in its MW; null keeps what is typed. */
    fun selectCompound(compound: CompoundEntity?) = edit { f ->
        if (compound == null) f.copy(compoundId = null)
        else f.copy(compoundId = compound.id, mwText = plainNumber(compound.mwGPerMol))
    }

    private fun recompute(s: WorkingDilutionUiState): WorkingDilutionUiState {
        val f = s.form
        val compound = s.compounds.firstOrNull { it.id == f.compoundId }
        val maxAqueous = compound?.maxAqueousConcOrNull()
        val errors = mutableMapOf<String, String>()

        // MW is optional: it is needed only when the C units differ in kind. The calc reports that.
        val mwTrimmed = f.mwText.trim()
        val mw = parseDecimal(mwTrimmed)
        if (mwTrimmed.isNotEmpty() && mw == null) errors["mwGPerMol"] = QUANTITY_PARSE_ERROR

        val c1 = if (f.solveFor == C1V1Target.C1) null
        else f.c1.requiredNumber("c1", errors)?.let { Conc(it, f.c1.unit) }
        val c2 = if (f.solveFor == C1V1Target.C2) null
        else f.c2.requiredNumber("c2", errors)?.let { Conc(it, f.c2.unit) }
        val v1 = if (f.solveFor == C1V1Target.V1) null
        else f.v1.requiredNumber("v1Ul", errors)?.let { convertVolume(it, f.v1.unit, VolumeUnit.UL) }
        val v2 = if (f.solveFor == C1V1Target.V2) null
        else f.v2.requiredNumber("v2Ul", errors)?.let { convertVolume(it, f.v2.unit, VolumeUnit.UL) }

        var result: C1V1Result? = null
        var protocol = emptyList<ProtocolStep>()
        if (errors.isEmpty()) {
            val input = C1V1Input(
                c1 = c1,
                v1Ul = v1,
                c2 = c2,
                v2Ul = v2,
                mwGPerMol = mw,
                minPipetteUl = s.minPipetteUl,
                maxVehicle = s.maxVehicle,
                stockInVehicle = f.stockInVehicle,
                intermediateDiluent = f.intermediateDiluent,
                maxAqueousConc = maxAqueous
            )
            errors.addFieldErrors(validateC1V1(input))
            if (errors.isEmpty()) {
                val r = planC1V1(input)
                result = r
                protocol = c1v1Protocol(
                    r,
                    if (f.intermediateDiluent == IntermediateDiluent.SOLVENT) "the stock solvent" else "aqueous diluent"
                )
            }
        }
        return s.copy(
            form = f,
            maxAqueous = maxAqueous,
            errors = errors.toMap(),
            result = result,
            protocol = protocol
        )
    }
}

/** Working dilution screen. Pass the app's [CompoundDao] and [SettingsRepository]. */
@Composable
fun WorkingDilutionRoute(
    compoundDao: CompoundDao,
    settings: SettingsRepository,
    modifier: Modifier = Modifier,
    initialCompoundId: Long? = null,
    initialStockConcMm: Double? = null,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null
) {
    val vm: WorkingDilutionViewModel = viewModel(
        factory = viewModelFactory {
            initializer { WorkingDilutionViewModel(compoundDao, settings, initialCompoundId, initialStockConcMm) }
        }
    )
    val state by vm.state.collectAsState()
    WorkingDilutionContent(state, vm, modifier, onSaveToLog)
}

@Composable
private fun WorkingDilutionContent(
    state: WorkingDilutionUiState,
    vm: WorkingDilutionViewModel,
    modifier: Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)?
) {
    val c = LocalSheet.current
    val f = state.form
    val mwForUnits = parseDecimal(f.mwText)
    val concUnits = QuantityUnits.concentration(ConcUnit.entries, mwForUnits)
    Column(
        modifier
            .fillMaxSize()
            .background(c.ground)
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap)
    ) {
        KickerRow("Working dilution")
        CompoundPicker(state.compounds, f.compoundId, { vm.selectCompound(it) }, tag = "compound")
        LabeledField(
            "Batch MW (g/mol, for molar and mass units)", f.mwText, { t -> vm.edit { it.copy(mwText = t) } }, "mw",
            error = state.errors["mwGPerMol"]
        )
        state.maxAqueous?.let {
            Text(
                "Max aqueous concentration: ${fmtConc(it)}", style = SheetType.caption, color = c.inkMuted
            )
        }

        FieldTitle("Solve for")
        Segmented(
            options = C1V1Target.entries,
            selected = f.solveFor,
            label = { it.label },
            onSelect = { t -> vm.edit { it.copy(solveFor = t) } },
            tagPrefix = "solve_"
        )
        if (f.solveFor != C1V1Target.C1) {
            QuantityField(
                "C1 (stock)", f.c1, { e -> vm.edit { it.copy(c1 = e) } }, concUnits,
                error = state.errors["c1"], tag = "c1"
            )
        }
        if (f.solveFor != C1V1Target.V1) {
            QuantityField(
                "V1 (stock volume)", f.v1, { e -> vm.edit { it.copy(v1 = e) } },
                QuantityUnits.volume(listOf(VolumeUnit.NL, VolumeUnit.UL, VolumeUnit.ML, VolumeUnit.L)),
                error = state.errors["v1Ul"], tag = "v1"
            )
        }
        if (f.solveFor != C1V1Target.C2) {
            QuantityField(
                "C2 (final)", f.c2, { e -> vm.edit { it.copy(c2 = e) } }, concUnits,
                error = state.errors["c2"], tag = "c2"
            )
        }
        if (f.solveFor != C1V1Target.V2) {
            QuantityField(
                "V2 (final volume)", f.v2, { e -> vm.edit { it.copy(v2 = e) } },
                QuantityUnits.volume(listOf(VolumeUnit.NL, VolumeUnit.UL, VolumeUnit.ML, VolumeUnit.L)),
                error = state.errors["v2Ul"], tag = "v2"
            )
        }

        FieldTitle("Stock is in")
        Segmented(
            options = listOf(true, false),
            selected = f.stockInVehicle,
            label = { if (it) "Vehicle" else "Aqueous" },
            onSelect = { t -> vm.edit { it.copy(stockInVehicle = t) } },
            tagPrefix = "stock_"
        )
        FieldTitle("Intermediate diluent")
        Segmented(
            options = IntermediateDiluent.entries,
            selected = f.intermediateDiluent,
            label = { if (it == IntermediateDiluent.SOLVENT) "Solvent" else "Aqueous" },
            onSelect = { t -> vm.edit { it.copy(intermediateDiluent = t) } },
            tagPrefix = "diluent_"
        )
        Text(
            "Min pipetting volume ${fmtUl(state.minPipetteUl)} and max vehicle " +
                "${fmtPercent(state.maxVehicle, 2)} come from Settings.",
            style = SheetType.caption, color = c.inkMuted
        )

        state.result?.let { r -> ResultBlock(r, f.solveFor) }
        state.result?.let { WarningCard(it.warnings) }
        if (state.protocol.isNotEmpty()) {
            ProtocolCard(state.protocol, title = "Working dilution")
        }
        if (state.result != null && onSaveToLog != null && state.protocol.isNotEmpty()) {
            OutlineButton(
                "Save to log",
                {
                    val r = state.result
                    onSaveToLog(
                        "Working dilution",
                        logInputsJson(
                            "solveFor" to f.solveFor.label,
                            "c1" to "${f.c1.text} ${f.c1.unit}",
                            "v1" to "${f.v1.text} ${f.v1.unit}",
                            "c2" to "${f.c2.text} ${f.c2.unit}",
                            "v2" to "${f.v2.text} ${f.v2.unit}",
                            "v1Ul" to r.v1Ul,
                            "v2Ul" to r.v2Ul
                        ),
                        protocolPlainText(state.protocol, "Working dilution")
                    )
                },
                Modifier.fillMaxWidth().testTag("saveToLog")
            )
        }
        ScreenPlacemat(seed = 43)
    }
}

@Composable
private fun ResultBlock(r: C1V1Result, solveFor: C1V1Target) {
    KickerRow("Result")
    ResultTable(
        header = listOf("Quantity", "Value"),
        rows = listOf(
            cells(solvedLabel(C1V1Target.C1, "C1", solveFor), fmtConc(r.c1)),
            cells(solvedLabel(C1V1Target.V1, "V1", solveFor), fmtUl(r.v1Ul)),
            cells(solvedLabel(C1V1Target.C2, "C2", solveFor), fmtConc(r.c2)),
            cells(solvedLabel(C1V1Target.V2, "V2", solveFor), fmtVolumeUl(r.v2Ul)),
            // With an intermediate step, the diluent you add is V2 minus the
            // intermediate transferred, not V2 − V1 (which nobody pipettes).
            cells(
                if (r.intermediate != null) "Diluent (V2 − transfer)" else "Diluent (V2 − V1)",
                fmtVolumeUl(r.finalDiluentUl),
            ),
            cells("Final vehicle", fmtPercent(r.vehicleFraction, 2)),
        )
    )
    val inter = r.intermediate
    val interConc = r.intermediateConc
    if (inter != null && interConc != null) {
        KickerRow("Intermediate")
        ResultTable(
            header = listOf("Step", "Pipette", "Diluent", "Gives"),
            rows = listOf(
                cells("1. Make 1:${inter.factor}", "${fmtUl(inter.stockUl)} stock", fmtUl(inter.diluentUl), fmtConc(interConc)),
                cells("2. Final", "${fmtUl(r.finalTransferUl)} intermediate", fmtVolumeUl(r.finalDiluentUl), fmtConc(r.c2)),
            )
        )
    }
}

private fun solvedLabel(target: C1V1Target, label: String, solveFor: C1V1Target): String =
    if (target == solveFor) "$label (solved)" else label

@Composable
private fun FieldTitle(text: String) {
    Text(text.uppercase(), style = SheetType.kicker, color = LocalSheet.current.inkMuted)
}
