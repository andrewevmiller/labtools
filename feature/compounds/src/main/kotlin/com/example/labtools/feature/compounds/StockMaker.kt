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
import com.example.labtools.calc.common.MassUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.convertConc
import com.example.labtools.calc.common.convertMass
import com.example.labtools.calc.common.convertVolume
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.calc.compounds.StockInput
import com.example.labtools.calc.compounds.StockResult
import com.example.labtools.calc.compounds.planStock
import com.example.labtools.calc.compounds.validateStock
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The quantity the stock maker solves for. The other two are typed. */
enum class StockTarget(val label: String) { MASS("Mass"), VOLUME("Volume"), CONCENTRATION("Concentration") }

/** What the user has typed. Blank fields are null. */
data class StockForm(
    val compoundId: Long? = null,
    val mwText: String = "",
    /** Purity in percent, as typed (100 = 100 %). */
    val purityText: String = "100",
    val solveFor: StockTarget = StockTarget.VOLUME,
    val mass: QuantityEntry<MassUnit> = QuantityEntry("", MassUnit.MG),
    val volume: QuantityEntry<VolumeUnit> = QuantityEntry("", VolumeUnit.ML),
    val conc: QuantityEntry<ConcUnit> = QuantityEntry("", ConcUnit.MM),
    val aliquot: QuantityEntry<VolumeUnit> = QuantityEntry("", VolumeUnit.UL)
)

/**
 * The screen state. [errors] is keyed by calc field name. [result] is null
 * until the inputs are complete and valid.
 */
data class StockUiState(
    val compounds: List<CompoundEntity> = emptyList(),
    val form: StockForm = StockForm(),
    val errors: Map<String, String> = emptyMap(),
    val result: StockResult? = null,
    val protocol: List<ProtocolStep> = emptyList(),
    val warnings: List<String> = emptyList(),
    /** The selected compound's max solubility in its solvent, mM; null if none is set. */
    val solubilityMm: Double? = null,
    val solventName: String = "solvent",
    val compoundName: String? = null
)

/**
 * Stock maker (spec §2.1). The compound library fills in MW and purity; the
 * calc does the arithmetic and the solubility check.
 */
class StockMakerViewModel(private val compoundDao: CompoundDao) : ViewModel() {
    private val _state = MutableStateFlow(StockUiState())
    val state: StateFlow<StockUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            compoundDao.observeAll().collect { list ->
                _state.update { recompute(it.copy(compounds = list)) }
            }
        }
    }

    fun edit(transform: (StockForm) -> StockForm) {
        _state.update { recompute(it.copy(form = transform(it.form))) }
    }

    /** Choosing a compound fills in its MW and purity; null keeps what is typed. */
    fun selectCompound(compound: CompoundEntity?) = edit { f ->
        if (compound == null) {
            f.copy(compoundId = null)
        } else {
            f.copy(
                compoundId = compound.id,
                mwText = plainNumber(compound.mwGPerMol),
                purityText = plainNumber(compound.purity * 100.0)
            )
        }
    }

    private fun recompute(s: StockUiState): StockUiState {
        val f = s.form
        val compound = s.compounds.firstOrNull { it.id == f.compoundId }
        val errors = mutableMapOf<String, String>()

        val mw = parseRequired(f.mwText, "mwGPerMol", errors, "Enter the batch MW (g/mol).")
        val purityPct = parseRequired(f.purityText, "purity", errors, "Enter the purity in percent.")
        val mass = if (f.solveFor == StockTarget.MASS) null
        else f.mass.requiredNumber("massMg", errors)?.let { convertMass(it, f.mass.unit, MassUnit.MG) }
        val volume = if (f.solveFor == StockTarget.VOLUME) null
        else f.volume.requiredNumber("volumeMl", errors)?.let { convertVolume(it, f.volume.unit, VolumeUnit.ML) }
        val conc = if (f.solveFor == StockTarget.CONCENTRATION) null
        else f.conc.requiredNumber("concMm", errors)?.let { convertConc(Conc(it, f.conc.unit), ConcUnit.MM) }
        val aliquotUl = f.aliquot.optionalNumber("aliquotVolUl", errors)
            ?.let { convertVolume(it, f.aliquot.unit, VolumeUnit.UL) }

        var result: StockResult? = null
        var protocol = emptyList<ProtocolStep>()
        var warnings = emptyList<String>()
        if (errors.isEmpty() && mw != null && purityPct != null) {
            val input = StockInput(
                mwGPerMol = mw,
                purity = purityPct / 100.0,
                massMg = mass,
                volumeMl = volume,
                concMm = conc,
                maxSolubilityMm = compound?.maxSolubilityMm,
                aliquotVolUl = aliquotUl
            )
            errors.addFieldErrors(validateStock(input))
            if (errors.isEmpty()) {
                val r = planStock(input)
                result = r
                val solventName = compound?.solvent?.takeIf { it.isNotBlank() } ?: "solvent"
                protocol = stockProtocol(r, mw, purityPct / 100.0, compound?.name, solventName, aliquotUl)
                val extra = mutableListOf<String>()
                if (aliquotUl != null && aliquotUl > r.volumeMl * 1000.0) {
                    extra += "The aliquot size (${fmtUl(aliquotUl)}) is larger than the stock volume " +
                        "(${fmtVolumeUl(r.volumeMl * 1000.0)}), so no aliquot is made."
                }
                warnings = r.warnings + extra
            }
        }
        return s.copy(
            form = f,
            errors = errors.toMap(),
            result = result,
            protocol = protocol,
            warnings = warnings,
            solubilityMm = compound?.maxSolubilityMm,
            solventName = compound?.solvent?.takeIf { it.isNotBlank() } ?: "solvent",
            compoundName = compound?.name
        )
    }
}

/** Stock maker screen. Pass the app's [CompoundDao]. */
@Composable
fun StockMakerRoute(
    compoundDao: CompoundDao,
    modifier: Modifier = Modifier,
    /** "Use in Working dilution": called with the compound id (if any) and the stock concentration in mM. */
    onUseInWorkingDilution: ((compoundId: Long?, stockConcMm: Double) -> Unit)? = null,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val vm: StockMakerViewModel = viewModel(factory = viewModelFactory { initializer { StockMakerViewModel(compoundDao) } })
    val state by vm.state.collectAsState()
    StockMakerContent(state, vm, modifier, onUseInWorkingDilution, onSaveToLog)
}

@Composable
private fun StockMakerContent(
    state: StockUiState,
    vm: StockMakerViewModel,
    modifier: Modifier,
    onUseInWorkingDilution: ((compoundId: Long?, stockConcMm: Double) -> Unit)?,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)?,
) {
    val c = LocalSheet.current
    val f = state.form
    Column(
        modifier
            .fillMaxSize()
            .background(c.ground)
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap)
    ) {
        KickerRow("Stock maker")
        CompoundPicker(state.compounds, f.compoundId, { vm.selectCompound(it) }, tag = "compound")
        LabeledField(
            "Batch MW (g/mol)", f.mwText, { t -> vm.edit { it.copy(mwText = t) } }, "mw",
            error = state.errors["mwGPerMol"]
        )
        LabeledField(
            "Purity (%)", f.purityText, { t -> vm.edit { it.copy(purityText = t) } }, "purity",
            error = state.errors["purity"]
        )
        FieldTitle("Solve for")
        Segmented(
            options = StockTarget.entries,
            selected = f.solveFor,
            label = { it.label },
            onSelect = { t -> vm.edit { it.copy(solveFor = t) } },
            tagPrefix = "solveFor_"
        )
        if (f.solveFor != StockTarget.MASS) {
            QuantityField(
                "Mass", f.mass, { e -> vm.edit { it.copy(mass = e) } }, QuantityUnits.mass(),
                error = state.errors["massMg"], tag = "mass"
            )
        }
        if (f.solveFor != StockTarget.VOLUME) {
            QuantityField(
                "Volume", f.volume, { e -> vm.edit { it.copy(volume = e) } },
                QuantityUnits.volume(listOf(VolumeUnit.UL, VolumeUnit.ML, VolumeUnit.L)),
                error = state.errors["volumeMl"], tag = "volume"
            )
        }
        if (f.solveFor != StockTarget.CONCENTRATION) {
            QuantityField(
                "Stock concentration", f.conc, { e -> vm.edit { it.copy(conc = e) } },
                QuantityUnits.concentration(QuantityUnits.MOLAR_UNITS),
                error = state.errors["concMm"], tag = "conc"
            )
        }
        QuantityField(
            "Aliquot size (optional)", f.aliquot, { e -> vm.edit { it.copy(aliquot = e) } },
            QuantityUnits.volume(listOf(VolumeUnit.UL, VolumeUnit.ML)),
            error = state.errors["aliquotVolUl"], tag = "aliquot"
        )
        state.solubilityMm?.let {
            Text(
                "Max solubility in ${state.solventName}: ${fmtConc(Conc(it, ConcUnit.MM))}",
                style = SheetType.caption, color = c.inkMuted
            )
        }

        state.result?.let { r ->
            KickerRow("Result")
            ResultTable(
                header = listOf("Quantity", "Value"),
                rows = buildList {
                    add(cells(rowLabel(StockTarget.MASS, "Mass", f.solveFor), fmtMg(r.massMg)))
                    add(cells(rowLabel(StockTarget.VOLUME, "Volume", f.solveFor), fmtVolumeUl(r.volumeMl * 1000.0)))
                    add(cells(rowLabel(StockTarget.CONCENTRATION, "Concentration", f.solveFor), fmtConc(Conc(r.concMm, ConcUnit.MM))))
                    add(cells("Mass concentration", fmtMgPerMl(r.mgPerMl)))
                    r.nAliquots?.let { add(cells("Aliquots", "$it")) }
                },
            )
        }
        WarningCard(state.warnings)
        if (state.protocol.isNotEmpty()) {
            ProtocolCard(state.protocol, title = "Stock solution")
        }
        val r = state.result
        if (r != null && onUseInWorkingDilution != null) {
            PrimaryButton(
                "Use in Working dilution",
                { onUseInWorkingDilution(f.compoundId, r.concMm) },
                Modifier.fillMaxWidth().testTag("useInWorkingDilution")
            )
        }
        if (r != null && onSaveToLog != null && state.protocol.isNotEmpty()) {
            OutlineButton(
                "Save to log",
                {
                    onSaveToLog(
                        "Stock maker",
                        logInputsJson(
                            "compound" to state.compoundName,
                            "mwGPerMol" to f.mwText,
                            "purityPct" to f.purityText,
                            "massMg" to r.massMg,
                            "volumeMl" to r.volumeMl,
                            "concMm" to r.concMm,
                        ),
                        protocolPlainText(state.protocol, "Stock solution")
                    )
                },
                Modifier.fillMaxWidth().testTag("saveToLog")
            )
        }
        ScreenPlacemat(seed = 41)
    }
}

private fun rowLabel(target: StockTarget, label: String, solveFor: StockTarget): String =
    if (target == solveFor) "$label (solved)" else label

@Composable
private fun FieldTitle(text: String) {
    Text(text.uppercase(), style = SheetType.kicker, color = LocalSheet.current.inkMuted)
}
