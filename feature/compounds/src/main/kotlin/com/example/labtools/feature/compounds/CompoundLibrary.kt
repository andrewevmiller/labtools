package com.example.labtools.feature.compounds

import com.example.labtools.core.ui.ScreenPlacemat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.convertConc
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.PrimaryButton
import com.example.labtools.core.ui.QUANTITY_PARSE_ERROR
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.QuantityField
import com.example.labtools.core.ui.QuantityUnits
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.TextAction
import com.example.labtools.data.CompoundDao
import com.example.labtools.data.CompoundEntity
import com.example.labtools.data.maxAqueousConcOrNull
import com.example.labtools.data.toStored
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A compound being added or edited. Text fields hold what the user typed;
 * [id] is null for a new compound.
 */
data class CompoundDraft(
    val id: Long? = null,
    val name: String = "",
    val mwText: String = "",
    val purityText: String = "100",
    val solvent: String = "DMSO",
    /** Stock concentrations in mM, separated by semicolons (for example "10; 50"). */
    val stockConcsText: String = "",
    val maxSolubility: QuantityEntry<ConcUnit> = QuantityEntry("", ConcUnit.MM),
    val maxAqueous: QuantityEntry<ConcUnit> = QuantityEntry("", ConcUnit.UM),
    val storageNotes: String = ""
)

data class CompoundLibraryUiState(
    val compounds: List<CompoundEntity> = emptyList(),
    /** Null while the list is showing. */
    val draft: CompoundDraft? = null,
    val errors: Map<String, String> = emptyMap()
)

/** Converts a stored compound into the editable draft. */
internal fun CompoundEntity.toDraft(): CompoundDraft = CompoundDraft(
    id = id,
    name = name,
    mwText = plainNumber(mwGPerMol),
    purityText = plainNumber(purity * 100.0),
    solvent = solvent,
    stockConcsText = stockConcsMm.joinToString("; ") { plainNumber(it) },
    maxSolubility = maxSolubilityMm?.let { QuantityEntry(plainNumber(it), ConcUnit.MM) } ?: QuantityEntry("", ConcUnit.MM),
    maxAqueous = maxAqueousConcOrNull()?.let { QuantityEntry(plainNumber(it.value), it.unit) }
        ?: QuantityEntry("", ConcUnit.UM),
    storageNotes = storageNotes
)

/**
 * Validates a draft and builds the entity to store. Returns the entity, or
 * null with the errors keyed by the entity's field names.
 */
internal fun CompoundDraft.toEntity(): Pair<CompoundEntity?, Map<String, String>> {
    val errors = mutableMapOf<String, String>()
    val trimmedName = name.trim()
    if (trimmedName.isEmpty()) errors["name"] = "Enter a name."

    val mw = parseDecimal(mwText)
    when {
        mwText.isBlank() -> errors["mwGPerMol"] = "Enter the batch MW (g/mol)."
        mw == null -> errors["mwGPerMol"] = QUANTITY_PARSE_ERROR
        mw <= 0.0 -> errors["mwGPerMol"] = "MW must be a number greater than 0."
    }

    val purityPct = parseDecimal(purityText)
    val purity = when {
        purityPct == null -> { errors["purity"] = "Enter a purity from 0 to 100 %."; null }
        purityPct <= 0.0 || purityPct > 100.0 -> {
            errors["purity"] = "Purity must be above 0 % and at most 100 %."; null
        }
        else -> purityPct / 100.0
    }

    val trimmedSolvent = solvent.trim()
    if (trimmedSolvent.isEmpty()) errors["solvent"] = "Enter the solvent."

    val stockParts = if (stockConcsText.isBlank()) emptyList() else stockConcsText.split(';').map { parseDecimal(it.trim()) }
    if (stockParts.any { it == null || it <= 0.0 }) {
        errors["stockConcsMm"] = "Enter concentrations above 0 in mM, separated by semicolons (for example 10; 50)."
    }

    val maxSolMm = maxSolubility.optionalNumber("maxSolubilityMm", errors)
        ?.let { convertConc(Conc(it, maxSolubility.unit), ConcUnit.MM) }
    val maxAq = maxAqueous.optionalNumber("maxAqueousConc", errors)
        ?.let { Conc(it, maxAqueous.unit).toStored() }

    if (errors.isNotEmpty() || mw == null || purity == null) return null to errors.toMap()
    return CompoundEntity(
        id = id ?: 0L,
        name = trimmedName,
        mwGPerMol = mw,
        purity = purity,
        solvent = trimmedSolvent,
        stockConcsMm = stockParts.filterNotNull(),
        maxSolubilityMm = maxSolMm,
        maxAqueousConc = maxAq,
        storageNotes = storageNotes.trim()
    ) to emptyMap()
}

/** Compound library: list, add, edit and delete (spec §0.5). */
class CompoundLibraryViewModel(private val compoundDao: CompoundDao) : ViewModel() {
    private val _state = MutableStateFlow(CompoundLibraryUiState())
    val state: StateFlow<CompoundLibraryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            compoundDao.observeAll().collect { list -> _state.update { it.copy(compounds = list) } }
        }
    }

    fun startNew() = _state.update { it.copy(draft = CompoundDraft(), errors = emptyMap()) }

    fun startEdit(entity: CompoundEntity) = _state.update { it.copy(draft = entity.toDraft(), errors = emptyMap()) }

    fun cancel() = _state.update { it.copy(draft = null, errors = emptyMap()) }

    fun editDraft(transform: (CompoundDraft) -> CompoundDraft) =
        _state.update { s -> s.copy(draft = s.draft?.let(transform)) }

    /** Saves the draft if it is valid; otherwise shows the errors and keeps it open. */
    fun save() {
        val draft = _state.value.draft ?: return
        val (entity, errors) = draft.toEntity()
        if (entity == null) {
            _state.update { it.copy(errors = errors) }
            return
        }
        viewModelScope.launch {
            if (entity.id == 0L) compoundDao.insert(entity) else compoundDao.update(entity)
            _state.update { it.copy(draft = null, errors = emptyMap()) }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            compoundDao.deleteById(id)
            _state.update { s -> if (s.draft?.id == id) s.copy(draft = null, errors = emptyMap()) else s }
        }
    }
}

/** Compound library screen. Pass the app's [CompoundDao]. */
@Composable
fun CompoundLibraryRoute(compoundDao: CompoundDao, modifier: Modifier = Modifier) {
    val vm: CompoundLibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { CompoundLibraryViewModel(compoundDao) } }
    )
    val state by vm.state.collectAsState()
    val draft = state.draft
    if (draft == null) {
        CompoundListContent(state.compounds, vm, modifier)
    } else {
        CompoundEditorContent(draft, state.errors, vm, modifier)
    }
}

@Composable
private fun CompoundListContent(compounds: List<CompoundEntity>, vm: CompoundLibraryViewModel, modifier: Modifier) {
    val c = LocalSheet.current
    Column(
        modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap)
    ) {
        KickerRow("Compound library")
        PrimaryButton("Add compound", { vm.startNew() }, Modifier.fillMaxWidth().testTag("addCompound"))
        if (compounds.isEmpty()) {
            Text("No compounds yet.", style = SheetType.body, color = c.inkMuted)
        }
        compounds.forEach { comp ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .border(Hairline, c.hairline)
                    .clickable(role = Role.Button) { vm.startEdit(comp) }
                    .padding(12.dp)
                    .testTag("compound_${comp.id}"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(comp.name, style = SheetType.body.copy(fontWeight = FontWeight.Bold), color = c.ink)
                Text(
                    "MW ${plainNumber(comp.mwGPerMol)} g/mol · purity ${fmtPercent(comp.purity, 1)} · ${comp.solvent}",
                    style = SheetType.caption, color = c.inkMuted
                )
                comp.maxSolubilityMm?.let {
                    Text("Max solubility ${fmtConc(Conc(it, ConcUnit.MM))}", style = SheetType.caption, color = c.inkMuted)
                }
            }
        }
        ScreenPlacemat(seed = 47)
    }
}

@Composable
private fun CompoundEditorContent(
    draft: CompoundDraft,
    errors: Map<String, String>,
    vm: CompoundLibraryViewModel,
    modifier: Modifier
) {
    val c = LocalSheet.current
    var confirmDelete by remember { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap)
    ) {
        KickerRow(if (draft.id == null) "New compound" else "Edit compound")
        LabeledField(
            "Name", draft.name, { t -> vm.editDraft { it.copy(name = t) } }, "name",
            error = errors["name"], keyboardType = KeyboardType.Text
        )
        LabeledField(
            "Batch MW (g/mol, from the CoA)", draft.mwText, { t -> vm.editDraft { it.copy(mwText = t) } }, "mw",
            error = errors["mwGPerMol"]
        )
        LabeledField(
            "Purity (%)", draft.purityText, { t -> vm.editDraft { it.copy(purityText = t) } }, "purity",
            error = errors["purity"]
        )
        LabeledField(
            "Solvent", draft.solvent, { t -> vm.editDraft { it.copy(solvent = t) } }, "solvent",
            error = errors["solvent"], keyboardType = KeyboardType.Text
        )
        LabeledField(
            "Stock concentrations, mM (separate with ;)", draft.stockConcsText,
            { t -> vm.editDraft { it.copy(stockConcsText = t) } }, "stockConcs",
            error = errors["stockConcsMm"], keyboardType = KeyboardType.Text
        )
        QuantityField(
            "Max solubility in solvent (optional)", draft.maxSolubility,
            { e -> vm.editDraft { it.copy(maxSolubility = e) } },
            QuantityUnits.concentration(QuantityUnits.MOLAR_UNITS),
            error = errors["maxSolubilityMm"], tag = "maxSolubility"
        )
        QuantityField(
            "Max aqueous concentration (optional)", draft.maxAqueous,
            { e -> vm.editDraft { it.copy(maxAqueous = e) } },
            QuantityUnits.concentration(),
            error = errors["maxAqueousConc"], tag = "maxAqueous"
        )
        LabeledField(
            "Storage notes", draft.storageNotes, { t -> vm.editDraft { it.copy(storageNotes = t) } }, "storageNotes",
            keyboardType = KeyboardType.Text
        )
        PrimaryButton("Save", { vm.save() }, Modifier.fillMaxWidth().testTag("save"))
        OutlineButton("Cancel", { vm.cancel() }, Modifier.fillMaxWidth().testTag("cancel"))
        if (draft.id != null) {
            TextAction("Delete compound", { confirmDelete = true }, Modifier.testTag("delete"))
        }
        ScreenPlacemat(seed = 53)
    }
    val id = draft.id
    if (confirmDelete && id != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this compound?", style = SheetType.body, color = c.ink) },
            text = { Text("It is removed from the library. Stocks already made are not changed.", style = SheetType.caption, color = c.ink) },
            confirmButton = {
                TextButton(
                    onClick = { confirmDelete = false; vm.delete(id) },
                    modifier = Modifier.testTag("confirmDelete")
                ) { Text("Delete", color = c.ink) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Keep", color = c.ink) }
            },
            containerColor = c.ground
        )
    }
}
